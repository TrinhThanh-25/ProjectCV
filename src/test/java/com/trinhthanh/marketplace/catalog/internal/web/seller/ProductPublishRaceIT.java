package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantDelete;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit, PRD-34/35, PUB-34/35/40, VAR-51 and SHP-45 (P0): pinned interleavings between a Product
 * publication and a competing write. Product writes read the Shop first ({@code ShopApi.sellerShop}) and then lock the
 * Product row; a spy parks one request at that first read, the competing request commits, then the parked one resumes.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ProductPublishRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private @Nullable MethodGate gate;

    @MockitoSpyBean
    ShopApi shops;

    ProductPublishRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @AfterEach
    void stopWorkers() {
        if (gate != null) {
            gate.release();
        }
        pool.shutdownNow();
    }

    private record Setup(Tokens seller, UUID product, UUID variant, UUID image) {}

    /** A HIDDEN Product with one Image and one Variant. */
    private Setup hiddenProduct() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        String created = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, image)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID product = UUID.fromString(JsonPath.read(created, "$.id"));
        UUID variant = createSimpleVariant(
                mvc, seller, product, "SKU-" + product.toString().substring(0, 8), 3);
        return new Setup(seller, product, variant, image);
    }

    private MockHttpServletRequestBuilder publish(Setup s) {
        return post("/api/v1/seller/products/" + s.product() + "/publish")
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer());
    }

    private MockHttpServletRequestBuilder putImages(Setup s, String imageIdsJson) {
        return put("/api/v1/seller/products/" + s.product())
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Áo","categoryId":"%s","imageIds":%s}""".formatted(SeededCategories.LEAF, imageIdsJson));
    }

    /** Parks the first {@code sellerShop} read made by a request handled by {@code serviceMethod}. */
    private void parkAtShopReadOf(String serviceMethod) {
        gate = MethodGate.pauseBefore(
                call -> Arrays.stream(Thread.currentThread().getStackTrace())
                        .anyMatch(f -> f.getMethodName().equals(serviceMethod)
                                && f.getClassName().startsWith("com.trinhthanh.marketplace.catalog")));
        doAnswer(gate.answer())
                .when((ShopApi) AopTestUtils.getUltimateTargetObject(shops))
                .sellerShop(any());
    }

    private Future<MockHttpServletResponse> async(MockHttpServletRequestBuilder request) {
        return pool.submit(() -> mvc.perform(request).andReturn().getResponse());
    }

    private static MockHttpServletResponse await(Future<MockHttpServletResponse> future) throws Exception {
        return future.get(30, TimeUnit.SECONDS);
    }

    private String productStatus(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select status from products where id = ?", String.class, id));
    }

    private int imageCount(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select count(*) from product_images where product_id = ?", Integer.class, id));
    }

    @Test
    @DisplayName(
            "PRD-34/PUB-34: a publish that started before the last Image was removed finds no Image and is refused")
    void publishAfterTheLastImageWasRemovedIsRefused() throws Exception {
        // given a publish parked before it locks the Product
        Setup s = hiddenProduct();
        parkAtShopReadOf("publish");
        Future<MockHttpServletResponse> publish = async(publish(s));
        Objects.requireNonNull(gate).awaitParked();

        // when the Image list is emptied and committed, then the publish resumes
        assertThat(mvc.perform(putImages(s, "[]")).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = await(publish);

        // then no ACTIVE Product without an Image exists
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("CATALOG_PRODUCT_NOT_PUBLISHABLE");
        assertThat(productStatus(s.product())).isEqualTo("HIDDEN");
        assertThat(imageCount(s.product())).isZero();
        assertThat(jdbc.queryForObject(
                        "select first_published_at from products where id = ?", Object.class, s.product()))
                .isNull();
    }

    @Test
    @DisplayName("PRD-35/PUB-34: an Image-removing PUT that started while HIDDEN is refused once a publish committed")
    void imageRemovalAfterAPublishCommittedIsRefused() throws Exception {
        // given a PUT with no Images parked before it locks the (still HIDDEN) Product
        Setup s = hiddenProduct();
        parkAtShopReadOf("replace");
        Future<MockHttpServletResponse> put = async(putImages(s, "[]"));
        Objects.requireNonNull(gate).awaitParked();

        // when the publish commits, then the PUT resumes
        assertThat(mvc.perform(publish(s)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = await(put);

        // then the PUT is refused and the ACTIVE Product keeps its Image
        assertThat(response.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE");
        assertThat(productStatus(s.product())).isEqualTo("ACTIVE");
        assertThat(imageCount(s.product())).isEqualTo(1);
    }

    @Test
    @DisplayName("VAR-51: a Variant delete that started before a publish committed is refused, the Variant stays")
    void variantDeleteAfterAPublishCommittedIsRefused() throws Exception {
        // given a delete parked before it locks the Product
        Setup s = hiddenProduct();
        parkAtShopReadOf("delete");
        Future<MockHttpServletResponse> delete = async(variantDelete(s.seller(), s.product(), s.variant()));
        Objects.requireNonNull(gate).awaitParked();

        // when the publish commits, then the delete resumes
        assertThat(mvc.perform(publish(s)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = await(delete);

        // then a published Product keeps its Variant and its Stock
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("CATALOG_VARIANT_PUBLISHED");
        assertThat(productStatus(s.product())).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("select count(*) from variants where id = ?", Integer.class, s.variant()))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from stocks where variant_id = ?", Integer.class, s.variant()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("PUB-35: a publish that started before the final Variant was deleted is refused, nothing is ACTIVE")
    void publishAfterTheFinalVariantWasDeletedIsRefused() throws Exception {
        // given a publish parked before it locks the Product
        Setup s = hiddenProduct();
        parkAtShopReadOf("publish");
        Future<MockHttpServletResponse> publish = async(publish(s));
        Objects.requireNonNull(gate).awaitParked();

        // when the never-published Variant is deleted, then the publish resumes
        assertThat(mvc.perform(variantDelete(s.seller(), s.product(), s.variant()))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(204);
        Objects.requireNonNull(gate).release();
        MockHttpServletResponse response = await(publish);

        // then
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("CATALOG_PRODUCT_NOT_PUBLISHABLE");
        assertThat(productStatus(s.product())).isEqualTo("HIDDEN");
        assertThat(jdbc.queryForObject(
                        "select count(*) from variants where product_id = ?", Integer.class, s.product()))
                .isZero();
    }

    @Test
    @DisplayName(
            "SHP-45/PUB-40: a publish that read the Shop ACTIVE, then a committed deactivation: valid order, state coherent")
    void publishRacingShopDeactivationLeavesACoherentState() throws Exception {
        // given a publish parked right after it read the Shop as ACTIVE (plan #8: a valid serialisation either way)
        Setup s = hiddenProduct();
        parkAtShopReadOf("publish");
        Future<MockHttpServletResponse> publish = async(publish(s));
        Objects.requireNonNull(gate).awaitParked();

        // when the Shop deactivation commits, then the publish resumes
        assertThat(mvc.perform(post("/api/v1/seller/shop/deactivate")
                                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer()))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(200);
        Objects.requireNonNull(gate).release();
        int publishStatus = await(publish).getStatus();

        // then the publish serialised before the deactivation: the Product keeps the status the publish gave it,
        // and the deactivation did not touch it
        assertThat(publishStatus).isIn(200, 409);
        assertThat(productStatus(s.product())).isEqualTo(publishStatus == 200 ? "ACTIVE" : "HIDDEN");
        assertThat(JsonPath.<String>read(
                        mvc.perform(get("/api/v1/seller/shop")
                                        .header(
                                                HttpHeaders.AUTHORIZATION,
                                                s.seller().bearer()))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.status"))
                .isEqualTo("INACTIVE");

        // and a publish that starts after the committed deactivation is refused
        mvc.perform(post("/api/v1/seller/products/" + s.product() + "/hide")
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer()));
        MockHttpServletResponse later = mvc.perform(publish(s)).andReturn().getResponse();
        assertThat(later.getStatus()).isEqualTo(409);
        assertThat(productStatus(s.product())).isEqualTo("HIDDEN");
    }
}

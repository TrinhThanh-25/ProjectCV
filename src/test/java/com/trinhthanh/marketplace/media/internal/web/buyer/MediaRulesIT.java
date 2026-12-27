package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit phase 4: P2 media rules that need only HTTP, MinIO and the database (MED-08/09/10/12/16/42/53/54).
 */
@IntegrationTest
@AutoConfigureMockMvc
class MediaRulesIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    MediaRulesIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Test
    @DisplayName("MED-08/09/10: a new slot belongs to the caller, is PENDING, and has its own id and staging key")
    void slotRow() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID owner =
                Objects.requireNonNull(jdbc.queryForObject("select id from users where email = ?", UUID.class, email));
        ImageUploads.Slot a = uploads.requestSlot(t, "image/png", 1000);
        ImageUploads.Slot b = uploads.requestSlot(t, "image/png", 1000);
        assertThat(a.imageId()).isNotEqualTo(b.imageId());
        for (ImageUploads.Slot slot : List.of(a, b)) {
            var row = jdbc.queryForMap("select owner_id, status from images where id = ?", slot.imageId());
            assertThat(row.get("owner_id")).isEqualTo(owner);
            assertThat(row.get("status")).isEqualTo("PENDING");
        }
        assertThat((String) JsonPath.read(a.json(), "$.uploadUrl"))
                .isNotEqualTo(JsonPath.read(b.json(), "$.uploadUrl"));
    }

    @Test
    @DisplayName("MED-12: the presigned URL of one slot cannot write another slot's key")
    void presignedUrlIsBoundToItsKey() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        ImageUploads.Slot a = uploads.requestSlot(t, "image/png", 1000);
        ImageUploads.Slot b = uploads.requestSlot(t, "image/png", 1000);
        String forged = ((String) JsonPath.read(a.json(), "$.uploadUrl"))
                .replace(a.imageId().toString(), b.imageId().toString());
        int code = HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create(forged))
                                .PUT(BodyPublishers.ofByteArray(new byte[1000]))
                                .header("Content-Type", "image/png")
                                .timeout(Duration.ofSeconds(30))
                                .build(),
                        BodyHandlers.ofString())
                .statusCode();
        assertThat(code).isGreaterThanOrEqualTo(400);
    }

    @Test
    @DisplayName("MED-16: the pending-slot cap of one User does not limit another User")
    void pendingCapIsPerUser() throws Exception {
        Tokens a = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        int refused = 0;
        for (int i = 0; i < 25; i++) {
            int code = mvc.perform(post("/api/v1/me/images")
                            .header(HttpHeaders.AUTHORIZATION, a.bearer())
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content("""
                                    {"contentType":"image/png","sizeBytes":1000}"""))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            if (code != 201) {
                refused++;
            }
        }
        assertThat(refused).as("slot requests refused past the cap").isPositive();
        Tokens b = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        assertThat(uploads.requestSlot(b, "image/png", 1000).imageId()).isNotNull();
    }

    @Test
    @DisplayName("MED-42: a malformed image id on Confirm is a 400")
    void malformedImageId() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        assertThat(mvc.perform(post("/api/v1/me/images/not-a-uuid/confirm")
                                .header(HttpHeaders.AUTHORIZATION, t.bearer()))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("MED-53: a Confirm after the URL expiry but before cleanup (24 h) still works")
    void confirmAfterUrlExpiry() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID id = uploads.upload(t, "image/png", ImageFixtures.png(400, 300));
        clock.advance(Duration.ofHours(2));
        Tokens later = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        assertThat(uploads.confirm(later, id).andReturn().getResponse().getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("MED-54: concurrent Confirms of two different Images both succeed")
    void concurrentConfirmsOfDifferentImages() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        UUID one = uploads.upload(t, "image/png", ImageFixtures.png(400, 300));
        UUID two = uploads.upload(t, "image/png", ImageFixtures.png(300, 200));
        List<Integer> r = RaceSupport.raceAll(List.of(
                () -> uploads.confirm(t, one).andReturn().getResponse().getStatus(),
                () -> uploads.confirm(t, two).andReturn().getResponse().getStatus()));
        assertThat(r).containsExactly(200, 200);
        assertThat(jdbc.queryForList("select status from images where id in (?, ?)", String.class, one, two))
                .containsOnly("CONFIRMED");
    }
}

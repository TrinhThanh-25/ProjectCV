package com.example.demo.common.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.catalog.controller.ProductController;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.engagement.controller.FollowedShopController;
import com.example.demo.engagement.controller.ProductReviewController;
import com.example.demo.engagement.controller.WishlistController;
import com.example.demo.engagement.service.ReviewService;
import com.example.demo.engagement.service.UserShopFollowService;
import com.example.demo.engagement.service.WishlistService;
import com.example.demo.order.controller.OrderController;
import com.example.demo.order.service.OrderService;
import com.example.demo.promotion.controller.ShopVoucherController;
import com.example.demo.promotion.controller.UserPlatformVoucherController;
import com.example.demo.promotion.controller.VoucherController;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.shop.controller.ShopController;
import com.example.demo.shop.service.ShopService;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest({
    ProductController.class, ShopController.class, ProductReviewController.class,
    OrderController.class, WishlistController.class, FollowedShopController.class,
    VoucherController.class, ShopVoucherController.class, UserPlatformVoucherController.class
})
class PaginationControllerTest extends ControllerTestSupport {

    @MockitoBean
    ProductService productService;

    @MockitoBean
    ShopService shopService;

    @MockitoBean
    ReviewService reviewService;

    @MockitoBean
    OrderService orderService;

    @MockitoBean
    WishlistService wishlistService;

    @MockitoBean
    UserShopFollowService userShopFollowService;

    @MockitoBean
    PlatformVoucherService platformVoucherService;

    @MockitoBean
    ShopVoucherService shopVoucherService;

    @MockitoBean
    UserPlatformVoucherService userPlatformVoucherService;

    @ParameterizedTest(name = "{0}?{1}={2} → 400 before service")
    @MethodSource("invalidParameters")
    void getList_shouldReturnBadRequestWithoutCallingServices_whenPaginationIsInvalid(
        String path, String parameter, String value
    ) throws Exception {
        mvc.perform(get(path).param(parameter, value)).andExpect(status().isBadRequest());

        verifyNoInteractions(
            productService, shopService, reviewService, orderService, wishlistService,
            userShopFollowService, platformVoucherService, shopVoucherService, userPlatformVoucherService
        );
    }

    private static Stream<Arguments> invalidParameters() {
        List<String> paths = List.of(
            "/api/products", "/api/shops/1/products", "/api/products/1/reviews",
            "/api/me/orders", "/api/me/wishlist", "/api/me/followed-shops",
            "/api/platform-vouchers", "/api/shops/1/vouchers", "/api/me/platform-vouchers"
        );
        List<String[]> parameters = List.of(
            new String[] { "sort", "..." }, new String[] { "sort", ".,desc" },
            new String[] { "sort", "asc" }, new String[] { "sort", "DESC" },
            new String[] { "sort", "ignorecase" },
            new String[] { "sort", " id,asc" }, new String[] { "sort", "id ,asc" },
            new String[] { "sort", "id, desc" }, new String[] { "sort", "id,desc " },
            new String[] { "page", "-1" }, new String[] { "page", "invalid" },
            new String[] { "size", "-1" }, new String[] { "page", "2147483648" },
            new String[] { "page", "" }, new String[] { "size", "" },
            new String[] { "sort", "" }, new String[] { "sort", "id," },
            new String[] { "sort", "id,asc,id,desc" },
            new String[] { "size", "0" }, new String[] { "size", "101" },
            new String[] { "size", "invalid" }, new String[] { "sort", "password,asc" },
            new String[] { "sort", "id,invalid" }, new String[] { "sort", "id,asc,other" }
        );
        // Exercise every binding edge case through one representative MVC endpoint.
        Stream<Arguments> bindingCases = parameters.stream()
            .map(parameter -> Arguments.of(paths.getFirst(), parameter[0], parameter[1]));
        // Other endpoints only need to prove they apply all three validation categories.
        Stream<Arguments> endpointWiring = paths.stream().skip(1).flatMap(path -> Stream.of(
            Arguments.of(path, "page", "-1"),
            Arguments.of(path, "size", "101"),
            Arguments.of(path, "sort", "password,asc")
        ));
        return Stream.concat(bindingCases, endpointWiring);
    }
}

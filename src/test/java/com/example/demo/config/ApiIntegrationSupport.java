package com.example.demo.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.auth.service.JwtService;
import com.example.demo.fixture.auth.ApiAuthFixtures;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.media.MediaFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.payment.PaymentFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@AutoConfigureMockMvc
public abstract class ApiIntegrationSupport extends ServiceIntegrationSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    protected ApiAuthFixtures identities;
    protected UserFixtures users;
    protected ProductFixtures products;
    protected CartFixtures carts;
    protected VoucherFixtures vouchers;
    protected OrderFixtures orders;
    protected PaymentFixtures payments;
    protected EngagementFixtures engagement;
    protected ReviewFixtures reviews;
    protected MediaFixtures media;

    @BeforeEach
    void setUpApiFixtures() {
        identities = new ApiAuthFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        carts = new CartFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        payments = new PaymentFixtures(entityManager, transactionManager);
        engagement = new EngagementFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
        media = new MediaFixtures(entityManager, transactionManager);
    }

    protected Cookie accessToken(Long userId) {
        Authentication authentication = inTransaction(() -> {
            User user = entityManager.find(User.class, userId);
            return UsernamePasswordAuthenticationToken.authenticated(
                user.getUsername(),
                null,
                new CustomUserDetails(user).getAuthorities()
            );
        });
        String token = jwtService.generateAccessToken(authentication);
        return new Cookie("access_token", token);
    }

    /** Obtain the production CSRF cookie/token rather than installing a test-only token repository. */
    protected MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request)
        throws Exception {
        MockHttpServletResponse response = mvc
            .perform(get("/api/csrf"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        JsonNode token = objectMapper.readTree(response.getContentAsString());
        return request
            .cookie(response.getCookie("XSRF-TOKEN"))
            .header(token.get("headerName").asText(), token.get("token").asText());
    }
}

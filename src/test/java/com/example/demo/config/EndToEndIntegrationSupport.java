package com.example.demo.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.fixture.auth.ApiAuthFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.enums.PermissionName;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class EndToEndIntegrationSupport extends ServiceIntegrationSupport {

    protected static final String PASSWORD = "Password123!";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    protected ObjectMapper objectMapper;

    protected ProductFixtures products;
    protected VoucherFixtures vouchers;
    private final List<FlowHttpClient> clients = new ArrayList<>();

    @BeforeEach
    void prepareFlowReferenceData() {
        products = new ProductFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
        new ApiAuthFixtures(entityManager, transactionManager).defaultUserRole(
            PermissionName.PROFILE_MANAGE,
            PermissionName.ADDRESS_MANAGE,
            PermissionName.CART_MANAGE,
            PermissionName.ORDER_MANAGE,
            PermissionName.PAYMENT_MANAGE,
            PermissionName.PLATFORM_VOUCHER_READ
        );
    }

    protected FlowHttpClient browser() {
        FlowHttpClient browser = new FlowHttpClient(
            URI.create("http://localhost:" + port),
            objectMapper
        );
        clients.add(browser);
        return browser;
    }

    protected JsonNode json(HttpResponse<String> response, int expectedStatus) {
        assertThat(response.statusCode())
            .as("HTTP response: %s", response.body())
            .isEqualTo(expectedStatus);
        return objectMapper.readTree(response.body());
    }

    protected Long register(FlowHttpClient browser, String username) throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setPassword(PASSWORD);
        HttpResponse<String> response = browser.post("/api/auth/register", request);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        assertThat(String.join(";", response.headers().allValues("Set-Cookie"))).contains(
            "access_token=",
            "HttpOnly"
        );
        return json(browser.get("/api/me"), 200).get("id").asLong();
    }

    protected LoginRequest loginRequest(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    protected AddressRequest addressRequest(String text, boolean isDefault) {
        AddressRequest request = new AddressRequest();
        request.setRecipientName("Flow recipient");
        request.setRecipientPhone("0901234567");
        request.setAddressText(text);
        request.setIsDefault(isDefault);
        return request;
    }

    protected Long createAddress(FlowHttpClient browser, String text) throws Exception {
        return json(browser.post("/api/me/addresses", addressRequest(text, true), java.util.UUID.randomUUID().toString()), 201)
            .get("id")
            .asLong();
    }

    @AfterEach
    void closeBrowsers() {
        clients.forEach(FlowHttpClient::close);
        clients.clear();
    }
}

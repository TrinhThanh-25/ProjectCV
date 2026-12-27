package com.trinhthanh.marketplace.testsupport;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Serves {@link TestGoogleIdToken}'s keys as Google's JWKS, one server per JVM like the database container. The
 * application is pointed at it with {@code marketplace.google.jwks-uri}, so the key source is the only thing replaced:
 * the signature, issuer, audience, expiry and {@code email_verified} checks all run as in production.
 */
@TestConfiguration(proxyBeanMethods = false)
public class GoogleKeysTestServer {

    static final HttpServer SERVER = start();

    @Bean
    DynamicPropertyRegistrar googleKeysProperties() {
        return registry -> registry.add(
                "marketplace.google.jwks-uri",
                () -> "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/certs");
    }

    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] body = TestGoogleIdToken.jwks().getBytes(StandardCharsets.UTF_8);
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start the test Google key server", e);
        }
    }
}

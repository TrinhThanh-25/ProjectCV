package com.trinhthanh.marketplace.testsupport;

import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/** Configures the generated test public keys, so the context can verify tokens signed by {@link TestJwt}. */
public final class TestJwtKeysInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        Map<String, String> properties = new HashMap<>();
        TestJwt.configuredPublicKeys()
                .forEach((kid, pem) -> properties.put("marketplace.security.jwt.public-keys." + kid, pem));
        // The application signs with the first test key; the tests' own tokens are signed with either key.
        properties.put("marketplace.security.jwt.private-keys." + TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID));
        properties.put("marketplace.security.jwt.active-kid", TestJwt.KID);
        TestPropertyValues.of(properties).applyTo(context);
    }
}

package com.example.demo.auth.oauth2.user;

import java.util.Map;
import java.util.Objects;

public class GoogleOAuth2UserInfo implements OAuth2UserInfo {

    private final Map<String, Object> attributes;

    public GoogleOAuth2UserInfo(Map<String, Object> attributes) {
        this.attributes = Objects.requireNonNull(attributes, "attributes");
    }

    @Override
    public String getProviderUserId() {
        return stringAttribute("sub");
    }

    @Override
    public String getEmail() {
        return stringAttribute("email");
    }

    @Override
    public String getName() {
        return stringAttribute("name");
    }

    @Override
    public String getImageUrl() {
        return stringAttribute("picture");
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    private String stringAttribute(String key) {
        Object value = attributes.get(key);
        return value instanceof String text && !text.isBlank() ? text : null;
    }
}

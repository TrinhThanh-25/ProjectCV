package com.example.demo.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.auth.entity.RefreshToken;
import com.example.demo.media.entity.ImageUpload;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConstraintValidationTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();
    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    void validate_shouldRejectSessionExpirationNotAfterCreation_whenLifetimeInvalid(long seconds) {
        RefreshSession session = RefreshSession.builder()
            .createdAt(CREATED).expiresAt(CREATED.plusSeconds(seconds)).build();

        assertThat(VALIDATOR.validate(session))
            .anyMatch(v -> v.getPropertyPath().toString().equals("expiresAt"));
    }

    @Test
    void validate_shouldRejectSessionRevocationBeforeCreation() {
        RefreshSession session = RefreshSession.builder()
            .createdAt(CREATED).expiresAt(CREATED.plusSeconds(1))
            .revokedAt(CREATED.minusSeconds(1)).build();

        assertThat(VALIDATOR.validate(session))
            .anyMatch(v -> v.getPropertyPath().toString().equals("revokedAt"));
    }

    @Test
    void validate_shouldAcceptRevocationAtCreation() {
        RefreshSession session = RefreshSession.builder()
            .createdAt(CREATED).expiresAt(CREATED.plusSeconds(1)).revokedAt(CREATED).build();

        assertThat(VALIDATOR.validate(session))
            .noneMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof TimeOrder);
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    void validate_shouldRejectTokenExpirationNotAfterCreation_whenLifetimeInvalid(long seconds) {
        RefreshToken token = RefreshToken.builder()
            .createdAt(CREATED).expiresAt(CREATED.plusSeconds(seconds)).build();

        assertThat(VALIDATOR.validate(token))
            .anyMatch(v -> v.getPropertyPath().toString().equals("expiresAt"));
    }

    @Test
    void validate_shouldRejectTokenUsageBeforeCreation() {
        RefreshToken token = RefreshToken.builder().createdAt(CREATED)
            .expiresAt(CREATED.plusSeconds(1)).usedAt(CREATED.minusSeconds(1)).build();

        assertThat(VALIDATOR.validate(token))
            .anyMatch(v -> v.getPropertyPath().toString().equals("usedAt"));
    }

    @Test
    void validate_shouldAcceptTokenUsageAtCreation() {
        RefreshToken token = RefreshToken.builder().createdAt(CREATED)
            .expiresAt(CREATED.plusSeconds(1)).usedAt(CREATED).build();

        assertThat(VALIDATOR.validate(token))
            .noneMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof TimeOrder);
    }

    @Test
    void validate_shouldLeaveNullTimesToNotNullConstraints() {
        RefreshToken token = RefreshToken.builder().build();

        assertThat(VALIDATOR.validate(token))
            .noneMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof TimeOrder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "đ", "€", "😀"})
    void validate_shouldAcceptPasswordAtUtf8ByteLimit_whenDifferentEncodings(String character) {
        int bytes = character.getBytes(StandardCharsets.UTF_8).length;
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword(character.repeat(72 / bytes));

        assertThat(VALIDATOR.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"đ", "€", "😀"})
    void validate_shouldRejectPasswordOverUtf8Limit_whenCharacterCountFits(String character) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword(character.repeat(37));

        assertThat(VALIDATOR.validate(request))
            .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof Utf8Size);
    }

    @Test
    void validate_shouldRejectBothChangePasswordFieldsOverByteLimit() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("đ".repeat(37));
        request.setNewPassword("đ".repeat(37));

        assertThat(VALIDATOR.validate(request))
            .filteredOn(v -> v.getConstraintDescriptor().getAnnotation() instanceof Utf8Size)
            .extracting(v -> v.getPropertyPath().toString())
            .containsExactlyInAnyOrder("currentPassword", "newPassword");
    }

    @Test
    void validate_shouldRejectUnknownUploadStatus() {
        ImageUpload upload = upload("UNKNOWN", null);

        assertThat(VALIDATOR.validate(upload))
            .anyMatch(v -> v.getPropertyPath().toString().equals("status"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void validate_shouldRejectCompletedUploadWithoutFinalKey(String key) {
        assertThat(VALIDATOR.validate(upload("COMPLETED", key)))
            .anyMatch(v -> v.getPropertyPath().toString().equals("completedImageValid"));
    }

    @Test
    void validate_shouldRejectCompletedUploadWithNullFinalKey() {
        assertThat(VALIDATOR.validate(upload("COMPLETED", null))).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "EXPIRED"})
    void validate_shouldAcceptUnpublishedUploadWithoutFinalKey(String status) {
        assertThat(VALIDATOR.validate(upload(status, null))).isEmpty();
    }

    @Test
    void validate_shouldAcceptCompletedUploadWithFinalKey() {
        assertThat(VALIDATOR.validate(upload("COMPLETED", "images/test"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    void validate_shouldRejectUploadExpirationNotAfterCreation(long seconds) {
        ImageUpload upload = upload("PENDING", null);
        upload.setExpiresAt(CREATED.plusSeconds(seconds));

        assertThat(VALIDATOR.validate(upload))
            .anyMatch(v -> v.getPropertyPath().toString().equals("expiresAt"));
    }

    private ImageUpload upload(String status, String finalKey) {
        return ImageUpload.builder().stagingKey("staging/test").finalKey(finalKey)
            .contentType("image/png").status(status).createdAt(CREATED)
            .expiresAt(CREATED.plusSeconds(1)).build();
    }
}

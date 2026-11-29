package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.idempotency.config.IdempotencyProperties;
import com.example.demo.idempotency.fingerprint.CanonicalRequestEncoder;
import com.example.demo.idempotency.fingerprint.FingerprintService;
import com.example.demo.idempotency.application.IdempotencyKeyValidator;
import com.example.demo.idempotency.response.SnapshotSerializer;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class IdempotencyContractsTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final String secret = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void requiresExactlyOneOpaqueCaseSensitiveKey() {
        assertThat(IdempotencyKeyValidator.validate(List.of("Abc-._:09"))).isEqualTo("Abc-._:09");
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of())).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of("one", "one"))).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of("a".repeat(129)))).isInstanceOf(RuntimeException.class);
        assertThat(IdempotencyKeyValidator.validate(List.of("a".repeat(128)))).hasSize(128);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", " a", "a ", "a,b", "á", "a\nb", "a/b"})
    void rejectsInvalidKeysWithoutTrimming(String key) {
        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of(key))).isInstanceOf(RuntimeException.class);
    }

    @Test
    void canonicalizesPropertyOrderButPreservesArrayOrderExactStringsAndScope() {
        var encoder = new CanonicalRequestEncoder(mapper);
        Map<String,Object> one = new LinkedHashMap<>(); one.put("b", List.of(1L, 2L)); one.put("a", " secret ");
        Map<String,Object> two = new LinkedHashMap<>(); two.put("a", " secret "); two.put("b", List.of(1L, 2L));
        assertThat(encoder.encode(1L,"op",one,1)).isEqualTo(encoder.encode(1L,"op",two,1));
        assertThat(new String(encoder.encode(1L,"op",one,1),java.nio.charset.StandardCharsets.UTF_8))
            .isEqualTo("[1,1,\"op\",{\"a\":\" secret \",\"b\":[1,2]}]");
        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(2L,"op",one,1));
        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(1L,"other",one,1));
        two.put("b",List.of(2L,1L));
        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(1L,"op",two,1));
        assertThatThrownBy(() -> encoder.encode(1L,"op",one,2)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void fingerprintsAreKeyedHistoricalAndDoNotRetainCredentials() {
        var properties = new IdempotencyProperties("new", Map.of("old",secret,"new",Base64.getEncoder().encodeToString("different-secret-32-bytes-xxxxxxxx".getBytes())));
        var fingerprints = new FingerprintService(new CanonicalRequestEncoder(mapper), properties);
        var input=Map.<String,Object>of("currentPassword","password-that-must-not-be-stored");
        byte[] old=fingerprints.fingerprint(1L,"auth",input,1,"old");
        assertThat(HexFormat.of().formatHex(old)).isEqualTo("b0d391968eda6f640e40704413a7bb0f311e8417541ad0cf9238c4a11010ab51");
        assertThat(old).hasSize(32).isEqualTo(fingerprints.fingerprint(1L,"auth",input,1,"old"));
        assertThat(old).isNotEqualTo(fingerprints.fingerprint(1L,"auth",input,1,"new"));
        assertThat(properties.toString()).doesNotContain(secret);
        assertThatThrownBy(() -> fingerprints.fingerprint(1L,"auth",input,1,"lost")).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new IdempotencyProperties("missing",Map.of())).isInstanceOf(RuntimeException.class);
    }

    @Test
    void bindsDeploymentEnvironmentKeyringWithoutUsingJwtSecret() {
        var environment=new org.springframework.core.env.StandardEnvironment();
        environment.getPropertySources().replace("systemEnvironment",new org.springframework.core.env.SystemEnvironmentPropertySource("systemEnvironment",Map.of(
            "APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID","v1", "APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1",secret)));
        var bound=org.springframework.boot.context.properties.bind.Binder.get(environment)
            .bind("app.idempotency.fingerprint",IdempotencyProperties.class).get();
        assertThat(bound.activeKeyId()).isEqualTo("v1");assertThat(bound.keys()).containsKey("v1");
    }

    @Test
    void snapshotsPreserveBytesEmptyResponsesLocationAndExcludeSensitiveHeaders() {
        var codec=new SnapshotSerializer(mapper);
        var snapshot=codec.snapshot(201,Map.of("id",9),Map.of("Location",List.of("/api/me/addresses/9"),"Set-Cookie",List.of("secret"),"X-Request-ID",List.of("dynamic")));
        assertThat(snapshot.status()).isEqualTo(201);
        assertThat(snapshot.headers()).containsEntry("Location",List.of("/api/me/addresses/9")).doesNotContainKeys("Set-Cookie","X-Request-ID");
        byte[] original=snapshot.body(); original[0]=0;
        assertThat(snapshot.body()[0]).isEqualTo((byte)'{');
        assertThat(codec.snapshot(204,null,Map.of()).body()).isEmpty();
        assertThat(codec.snapshot(200,null,Map.of()).body()).isEmpty();
        assertThatThrownBy(() -> codec.snapshot(409,Map.of(),Map.of())).isInstanceOf(RuntimeException.class);
    }
}

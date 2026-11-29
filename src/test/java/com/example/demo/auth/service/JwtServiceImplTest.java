package com.example.demo.auth.service;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.auth.service.impl.JwtTokenServiceImpl;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class JwtServiceImplTest {

    @Mock
    JwtEncoder jwtEncoder;

    @Mock
    UserService userService;

    private JwtTokenServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JwtTokenServiceImpl(jwtEncoder, "https://issuer.test", 900, userService);
    }

    @Test
    void generateAccessToken_shouldEncodeIdentityRolesPermissionsAndExpiration() {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            "alice",
            null,
            List.of(
                new SimpleGrantedAuthority("ROLE_USER"),
                new SimpleGrantedAuthority("CART_MANAGE")
            )
        );
        when(userService.getUserEntity("alice")).thenReturn(activeUser());
        when(jwtEncoder.encode(any())).thenReturn(
            Jwt.withTokenValue("signed-token").header("alg", "HS256").subject("alice").build()
        );
        Instant before = Instant.now();

        assertThat(service.generateAccessToken(authentication)).isEqualTo("signed-token");

        Instant after = Instant.now();
        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(
            JwtEncoderParameters.class
        );

        verify(jwtEncoder).encode(captor.capture());

        JwtEncoderParameters parameters = captor.getValue();

        assertThat(parameters.getJwsHeader().getAlgorithm().getName()).isEqualTo("HS256");
        assertThat(parameters.getClaims().getSubject()).isEqualTo("alice");
        assertThat(parameters.getClaims().getIssuer().toString()).isEqualTo("https://issuer.test");

        Long userId = parameters.getClaims().getClaim("userId");

        assertThat(userId).isEqualTo(1L);
        assertThat(parameters.getClaims().getClaimAsStringList("roles")).containsExactly(
            "ROLE_USER"
        );
        assertThat(parameters.getClaims().getClaimAsStringList("permissions")).containsExactly(
            "CART_MANAGE"
        );
        assertThat(parameters.getClaims().getIssuedAt()).isBetween(before, after);
        assertThat(parameters.getClaims().getExpiresAt()).isEqualTo(
            parameters.getClaims().getIssuedAt().plusSeconds(900)
        );
    }
}

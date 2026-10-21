package com.example.demo.auth.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class OAuth2LoginFailureHandlerTest {

    private final OAuth2LoginFailureHandler handler = new OAuth2LoginFailureHandler(
        "https://frontend.test/?page=login&error=old"
    );

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "existing session={0}")
    @ValueSource(booleans = { true, false })
    void onAuthenticationFailure_shouldClearContextInvalidateSessionAndRedirectWithoutDetails(
        boolean hasSession
    ) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpSession session = new MockHttpSession();
        if (hasSession) request.setSession(session);
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of())
        );

        handler.onAuthenticationFailure(
            request,
            response,
            new BadCredentialsException("private detail")
        );

        assertThat(response.getRedirectedUrl()).isEqualTo(
            "https://frontend.test/?page=login&error=oauth2_login_failed"
        );
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        if (hasSession) assertThat(session.isInvalid()).isTrue();
        else assertThat(request.getSession(false)).isNull();
    }
}

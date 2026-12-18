package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit P1: a Seller registration whose token reissue fails after the role was inserted (SLR-28/29). The
 * role insert, the session change and the reissue are one transaction, so nothing may be left half done.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SellerRegistrationRollbackIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    @MockitoSpyBean
    SessionService sessions;

    SellerRegistrationRollbackIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    @AfterEach
    void clearFaults() {
        Mockito.reset(sessions);
    }

    @Test
    @DisplayName(
            "SLR-28/29: a fault in the token reissue rolls the SELLER role back, and the earlier tokens still work")
    void faultAfterTheRoleInsert() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        doThrow(new IllegalStateException("injected")).when(sessions).reissue(any(), any());

        assertThat(VerifyResetSupport.status(mvc, SellerSupport.registrationRequest(buyer, true)))
                .isGreaterThanOrEqualTo(500);

        assertThat(db.roles(email)).containsExactly("BUYER");
        Mockito.reset(sessions);
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(buyer.refreshToken())))
                .isEqualTo(200);
        assertThat(db.sessionRevokedAt(IdentityDb.sessionIdOf(buyer.accessToken())))
                .isNull();
    }
}

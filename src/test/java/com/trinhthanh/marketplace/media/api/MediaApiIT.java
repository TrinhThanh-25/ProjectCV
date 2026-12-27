package com.trinhthanh.marketplace.media.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.web.buyer.ImageUploads;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** {@code MediaApi.requireUsable}, called at the module's public boundary (media-upload issue 05, story 11). */
@IntegrationTest
@AutoConfigureMockMvc
class MediaApiIT {

    private final MockMvc mvc;
    private final ImageUploads uploads;
    private final MediaApi mediaApi;
    private final IdentityDb db;

    MediaApiIT(MockMvc mvc, MediaApi mediaApi, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.uploads = new ImageUploads(mvc);
        this.mediaApi = mediaApi;
        this.db = new IdentityDb(jdbc);
    }

    private UUID confirmed(Tokens tokens) throws Exception {
        UUID id = uploads.upload(tokens, "image/png", ImageFixtures.png(300, 200));
        uploads.confirm(tokens, id).andExpect(status().isOk());
        return id;
    }

    private UUID owner(String email) {
        return UUID.fromString(db.userId(email));
    }

    private void assertNotUsable(Set<UUID> ids, UUID owner) {
        assertThatThrownBy(() -> mediaApi.requireUsable(ids, owner))
                .isInstanceOfSatisfying(
                        DomainException.class,
                        e -> assertThat(e.code()).isEqualTo(MediaErrorCode.MEDIA_IMAGE_NOT_USABLE));
    }

    @Test
    @DisplayName("One or two of the owner's own confirmed Images pass")
    void ownConfirmedPass() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        UUID a = confirmed(tokens);
        UUID b = confirmed(tokens);

        // when / then
        assertThatCode(() -> mediaApi.requireUsable(Set.of(a), owner(email))).doesNotThrowAnyException();
        assertThatCode(() -> mediaApi.requireUsable(Set.of(a, b), owner(email))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("An own PENDING Image is not usable")
    void pendingRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        UUID pending = uploads.requestSlot(tokens, "image/png", 1000).imageId();

        // when / then
        assertNotUsable(Set.of(pending), owner(email));
    }

    @Test
    @DisplayName("Another User's confirmed Image is not usable")
    void foreignRefused() throws Exception {
        // given
        UUID theirs = confirmed(AuthSupport.registerMobile(mvc));
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        assertNotUsable(Set.of(theirs), owner(email));
    }

    @Test
    @DisplayName("An unknown ID is not usable")
    void unknownRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        assertNotUsable(Set.of(UUID.randomUUID()), owner(email));
    }

    @Test
    @DisplayName("One good ID and one bad ID together are refused")
    void mixRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        UUID good = confirmed(tokens);

        // when / then
        assertNotUsable(Set.of(good, UUID.randomUUID()), owner(email));
    }

    @Test
    @DisplayName("An empty set passes")
    void emptyPasses() {
        // when / then
        assertThatCode(() -> mediaApi.requireUsable(Set.of(), UUID.randomUUID()))
                .doesNotThrowAnyException();
    }
}

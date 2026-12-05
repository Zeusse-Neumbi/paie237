package cm.paie237.domain.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SessionTest {

    private static final Instant OUVERTURE = Instant.parse("2026-12-04T08:00:00Z");

    @Test
    void appliqueLaDureeDeVieParDefaut() {
        Session session = new Session(utilisateur(), OUVERTURE);

        assertThat(session.expireLe()).isEqualTo(OUVERTURE.plus(Duration.ofHours(8)));
        assertThat(session.estExpiree(OUVERTURE.plus(Duration.ofHours(8)).minusNanos(1)))
                .isFalse();
        assertThat(session.estExpiree(OUVERTURE.plus(Duration.ofHours(8)))).isTrue();
        assertThat(session.estExpiree(OUVERTURE.plus(Duration.ofHours(9)))).isTrue();
    }

    @Test
    void accepteUneExpirationExplicitePosterieure() {
        Instant expiration = OUVERTURE.plus(Duration.ofMinutes(30));

        Session session = new Session(utilisateur(), OUVERTURE, expiration);

        assertThat(session.expireLe()).isEqualTo(expiration);
        assertThat(session.estExpiree(OUVERTURE)).isFalse();
    }

    @Test
    void accepteLaBorneMaximaleDeDureeDeVie() {
        Session session = new Session(utilisateur(), OUVERTURE, OUVERTURE.plus(Session.DUREE_VIE));

        assertThat(session.expireLe()).isEqualTo(OUVERTURE.plus(Session.DUREE_VIE));
    }

    @Test
    void refuseUneExpirationAuDelaDeLaDureeDeVie() {
        Instant tropTard = OUVERTURE.plus(Session.DUREE_VIE).plusNanos(1);

        assertThatThrownBy(() -> new Session(utilisateur(), OUVERTURE, tropTard))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duree de vie");
    }

    @Test
    void refuseUneExpirationIncoherente() {
        assertThatThrownBy(() -> new Session(utilisateur(), OUVERTURE, OUVERTURE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expiration");
        assertThatThrownBy(() -> new Session(utilisateur(), OUVERTURE, OUVERTURE.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expiration");
    }

    @Test
    @SuppressWarnings("NullAway")
    void refuseLesValeursAbsentes() {
        assertThatThrownBy(() -> new Session(null, OUVERTURE))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("utilisateur");
        assertThatThrownBy(() -> new Session(utilisateur(), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("ouverture");
        assertThatThrownBy(() -> new Session(utilisateur(), OUVERTURE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("expiration");
    }

    private static Utilisateur utilisateur() {
        return new Utilisateur(1L, "admin", "hash", "Administrateur", Role.ADMIN, true, 0, null, null);
    }
}

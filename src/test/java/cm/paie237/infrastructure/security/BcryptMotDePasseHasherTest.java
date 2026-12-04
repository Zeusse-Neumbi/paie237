package cm.paie237.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BcryptMotDePasseHasherTest {

    private final BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);

    @Test
    void hacheEtVerifieUnMotDePasse() {
        String hash = hasher.hacher("Secret@237!2026");

        assertThat(hash).isNotEqualTo("Secret@237!2026");
        assertThat(hasher.verifier("Secret@237!2026", hash)).isTrue();
        assertThat(hasher.verifier("Mauvais@237", hash)).isFalse();
    }

    @Test
    void refuseUnCoutInvalide() {
        assertThatThrownBy(() -> new BcryptMotDePasseHasher(3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BcryptMotDePasseHasher(32)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void refuseLesEntreesInvalides() {
        assertThatThrownBy(() -> hasher.hacher(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> hasher.hacher("")).isInstanceOf(IllegalArgumentException.class);
        assertThat(hasher.verifier(null, "hash")).isFalse();
        assertThat(hasher.verifier("", "hash")).isFalse();
        assertThat(hasher.verifier("Secret@237!2026", null)).isFalse();
        assertThat(hasher.verifier("Secret@237!2026", " ")).isFalse();
        assertThat(hasher.verifier("Secret@237!2026", "hash-invalide")).isFalse();
    }
}

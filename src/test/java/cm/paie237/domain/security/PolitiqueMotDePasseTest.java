package cm.paie237.domain.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.MotDePasseInvalideException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PolitiqueMotDePasseTest {

    @Test
    void accepteUnMotDePasseConforme() {
        assertThatCode(() -> PolitiqueMotDePasse.verifier("Paie237!Solide")).doesNotThrowAnyException();
    }

    @Test
    void accepteDouzePointsDeCodeAvecCaracteresSupplementaires() {
        String motDePasse = "Aa1!" + "😀".repeat(8);

        assertThat(motDePasse.codePointCount(0, motDePasse.length())).isEqualTo(12);
        assertThatCode(() -> PolitiqueMotDePasse.verifier(motDePasse)).doesNotThrowAnyException();
    }

    @Test
    void refuseOnzePointsDeCodeAvecCaracteresSupplementaires() {
        String motDePasse = "Aa1!" + "😀".repeat(7);

        assertThat(motDePasse.codePointCount(0, motDePasse.length())).isEqualTo(11);
        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(motDePasse))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("12");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Court1!",
                "paie237!solide",
                "PAIE237!SOLIDE",
                "Paie237SolideX",
                "Paie237aSolide",
                "Paie 237 Solide",
            })
    void refuseUneComplexiteInsuffisante(String motDePasse) {
        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(motDePasse))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageNotContaining(motDePasse);
    }

    @Test
    void refuseUnEspaceInsecableCommeCaractereSpecial() {
        String motDePasse = "Aa1" + "\u00A0".repeat(9);

        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(motDePasse))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("caractere special");
    }

    @Test
    void refuseUnCaractereDeFormatCommeCaractereSpecial() {
        String motDePasse = "Aa1" + "\u200B".repeat(9);

        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(motDePasse))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("caractere special");
    }

    @Test
    void refuseUnMotDePasseAbsent() {
        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(null))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessage("Le mot de passe est obligatoire.");
        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(""))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessage("Le mot de passe est obligatoire.");
    }

    @Test
    void refuseUnMotDePasseTropLongPourBcrypt() {
        String exactement72Octets = "Aa1!" + "a".repeat(68);
        String tropLong = exactement72Octets + "a";

        assertThat(exactement72Octets.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .hasSize(PolitiqueMotDePasse.LONGUEUR_MAXIMALE_OCTETS);
        assertThatCode(() -> PolitiqueMotDePasse.verifier(exactement72Octets)).doesNotThrowAnyException();
        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(tropLong))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("72");
    }
}

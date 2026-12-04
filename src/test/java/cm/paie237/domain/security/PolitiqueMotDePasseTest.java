package cm.paie237.domain.security;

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
        String tropLong = "Aa1!" + "a".repeat(PolitiqueMotDePasse.LONGUEUR_MAXIMALE_OCTETS);

        assertThatThrownBy(() -> PolitiqueMotDePasse.verifier(tropLong))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("72");
    }
}

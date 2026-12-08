package cm.paie237.ui.component;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tests sans toolkit des contrats de modale et des variantes d'etats. */
class ModalOverlayTest {

    @Test
    void lesCinqTypesDeModaleSontCouverts() {
        assertThat(ModalOverlay.Type.values())
                .extracting(ModalOverlay.Type::classe)
                .containsExactly("succes", "erreur", "export", "validation", "confirmation");
    }

    @Test
    void leClicExterieurNeFermeQueLesModalesNonDestructives() {
        assertThat(ModalOverlay.fermetureExterieureAutorisee(false)).isTrue();
        assertThat(ModalOverlay.fermetureExterieureAutorisee(true)).isFalse();
    }

    @Test
    void lesVariantesPermissionEtAucunResultatSontExposees() {
        assertThat(Banner.Variante.PERMISSION.classe()).isEqualTo("permission");
        assertThat(Banner.Variante.PERMISSION.icone()).isEqualTo(IconName.VERROU);
        assertThat(EmptyState.Variante.PERMISSION.classe()).isEqualTo("permission");
        assertThat(EmptyState.Variante.PERMISSION.icone()).isEqualTo(IconName.VERROU);
        assertThat(EmptyState.Variante.AUCUN_RESULTAT.classe()).isEqualTo("aucun-resultat");
        assertThat(EmptyState.Variante.ERREUR.classe()).isEqualTo("erreur");
    }
}

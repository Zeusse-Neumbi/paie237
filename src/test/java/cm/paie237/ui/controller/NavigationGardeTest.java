package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.ui.GardeModifications;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

/** Verifie le blocage pendant un enregistrement et l'annulation d'une garde. */
class NavigationGardeTest {

    @Test
    void bloqueUneNavigationPendantUnEnregistrement() {
        GardeFactice garde = new GardeFactice(false, true, false);
        AtomicBoolean action = new AtomicBoolean();
        AtomicBoolean bloque = new AtomicBoolean();

        NavigationGarde.executer(garde, () -> action.set(true), () -> bloque.set(true));

        assertThat(action).isFalse();
        assertThat(bloque).isTrue();
    }

    @Test
    void annuleLaNavigationQuandLaGardeNeReprendPasLAction() {
        GardeFactice garde = new GardeFactice(true, false, false);
        AtomicBoolean action = new AtomicBoolean();

        NavigationGarde.executer(garde, () -> action.set(true), () -> {});

        assertThat(action).isFalse();
        assertThat(garde.confirmationDemandee).isTrue();
    }

    @Test
    void executeLaNavigationApresConfirmation() {
        GardeFactice garde = new GardeFactice(true, false, true);
        AtomicBoolean action = new AtomicBoolean();

        NavigationGarde.executer(garde, () -> action.set(true), () -> {});

        assertThat(action).isTrue();
        assertThat(garde.confirmationDemandee).isTrue();
    }

    @Test
    void executeSansGarde() {
        AtomicBoolean action = new AtomicBoolean();

        NavigationGarde.executer(null, () -> action.set(true), () -> {});

        assertThat(action).isTrue();
    }

    private static final class GardeFactice implements GardeModifications {

        private final boolean modifie;
        private final boolean occupe;
        private final boolean confirme;
        private boolean confirmationDemandee;

        GardeFactice(boolean modifie, boolean occupe, boolean confirme) {
            this.modifie = modifie;
            this.occupe = occupe;
            this.confirme = confirme;
        }

        @Override
        public boolean aDesModifications() {
            return modifie;
        }

        @Override
        public boolean estOccupe() {
            return occupe;
        }

        @Override
        public void confirmerAbandon(Runnable abandon) {
            confirmationDemandee = true;
            if (confirme) {
                abandon.run();
            }
        }
    }
}

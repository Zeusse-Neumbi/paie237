package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.ui.maintenance.EtatOperation;
import cm.paie237.ui.maintenance.ResultatOperation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests de la transition de session apres une restauration, sans toolkit JavaFX.
 *
 * <p>Une restauration reussie doit invalider la session et appeler le callback du shell
 * exactement une fois : le shell revient alors a la connexion et aucune route
 * (Maintenance, Parametres, navigation) ne reste accessible avec l'ancienne session.</p>
 */
class MaintenanceControllerTest {

    private static final Path SOURCE = Path.of("/tmp/paie237-maintenance/source.db");
    private static final Path SECURITE = Path.of("/tmp/paie237-maintenance/sauvegardes/avant.db");

    @Test
    void uneRestaurationReussieInvalideLaSessionEtTransmetLaSecurite() {
        List<String> messages = new ArrayList<>();
        ResultatOperation resultat =
                ResultatOperation.succesRestauration(SOURCE, new ResultatRestauration(SECURITE, 4));

        MaintenanceController.invaliderSession(resultat, messages::add);

        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst())
                .contains("version de schéma 4")
                .contains(SECURITE.toString())
                .contains("Reconnectez-vous pour continuer")
                .contains("revenir à l'état précédent");
    }

    @Test
    void unEchecOuUneAnnulationNeDoitPasInvaliderLaSession() {
        List<String> messages = new ArrayList<>();

        MaintenanceController.invaliderSession(ResultatOperation.echec("La base n'a pas été modifiée."), messages::add);
        MaintenanceController.invaliderSession(ResultatOperation.annule("Restauration annulée."), messages::add);

        assertThat(messages).isEmpty();
    }

    @Test
    void leMessageDeRestaurationResteLisibleSansDetails() {
        ResultatOperation resultat = new ResultatOperation(EtatOperation.SUCCES, "succès", null, null, null);

        assertThat(MaintenanceController.messageApresRestauration(resultat))
                .contains("version de schéma inconnue")
                .contains("Sauvegarde de sécurité : indisponible")
                .contains("Reconnectez-vous");
    }
}

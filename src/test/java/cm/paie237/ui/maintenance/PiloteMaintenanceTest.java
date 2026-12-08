package cm.paie237.ui.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests de la logique de l'ecran de maintenance, sans toolkit JavaFX.
 *
 * <p>Le faux service compte chaque appel et chaque entree d'audit qu'il aurait emise :
 * cela verifie que l'interface ne rejoue jamais l'audit et qu'une annulation ne touche
 * ni au fichier ni a la base. Le faux selecteur permet de simuler un dialogue annule
 * sans ouvrir de fenetre.</p>
 */
class PiloteMaintenanceTest {

    private static final Instant OUVERTURE = Instant.parse("2020-01-01T08:00:00Z");
    private static final Path DESTINATION = Path.of("/tmp/paie237-maintenance/paie237-20261208-090000.db");
    private static final Path SOURCE = Path.of("/tmp/paie237-maintenance/source.db");
    private static final Path SAUVEGARDE_SECURITE =
            Path.of("/tmp/paie237-maintenance/sauvegardes/sauvegarde-avant-restauration.db");

    @Test
    void leNomParDefautEstConstruitALExecution() {
        assertThat(PiloteMaintenance.nomSauvegardeParDefaut(LocalDateTime.of(2026, 12, 8, 9, 5, 7)))
                .isEqualTo("paie237-20261208-090507.db");
    }

    @Test
    void laConsequenceNommeLeFichierEtLaSauvegardeDeSecurite() {
        String consequence = PiloteMaintenance.consequenceRestauration(SOURCE);

        assertThat(consequence)
                .contains(SOURCE.toAbsolutePath().normalize().toString())
                .contains("Toutes les données actuelles seront remplacées")
                .contains("sauvegarde de sécurité sera créée avant le remplacement");
    }

    @Test
    void annulerLeChoixDeDestinationNeDeclencheAucuneOperation() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        FauxSelecteur selecteur = new FauxSelecteur(null, null);
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, selecteur);

        ResultatSelection selection = pilote.choisirDestination();

        assertThat(selection.etat()).isEqualTo(EtatSelection.ANNULE);
        assertThat(selection.chemin()).isNull();
        assertThat(selecteur.destinationsDemanded).isEqualTo(1);
        assertThat(operations.sauvegardes).isZero();
        assertThat(operations.audits).isZero();
    }

    @Test
    void annulerLeChoixDeSourceNeDeclencheAucuneOperation() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        FauxSelecteur selecteur = new FauxSelecteur(null, null);
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, selecteur);

        ResultatSelection selection = pilote.choisirSource();

        assertThat(selection.etat()).isEqualTo(EtatSelection.ANNULE);
        assertThat(selection.chemin()).isNull();
        assertThat(selecteur.sourcesDemandees).isEqualTo(1);
        assertThat(operations.restaurations).isZero();
        assertThat(operations.audits).isZero();
    }

    @Test
    void unComptableNePeutPasOuvrirLeDialogueDeSauvegarde() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        FauxSelecteur selecteur = new FauxSelecteur(DESTINATION, SOURCE);
        PiloteMaintenance pilote = pilote(Role.COMPTABLE, operations, selecteur);

        ResultatSelection selection = pilote.choisirDestination();

        assertThat(selection.etat()).isEqualTo(EtatSelection.REFUSE);
        assertThat(selecteur.destinationsDemanded).isZero();
        assertThat(operations.sauvegardes).isZero();
        assertThat(operations.audits).isZero();
    }

    @Test
    void unComptableNePeutNiSauvegarderNiRestaurer() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        PiloteMaintenance pilote = pilote(Role.COMPTABLE, operations, new FauxSelecteur(null, null));

        ResultatOperation sauvegarde = pilote.sauvegarder(DESTINATION);
        ResultatOperation restauration = pilote.restaurer(SOURCE, true);

        assertThat(sauvegarde.etat()).isEqualTo(EtatOperation.REFUSE);
        assertThat(sauvegarde.message()).isEqualTo(PiloteMaintenance.MESSAGE_REFUS);
        assertThat(restauration.etat()).isEqualTo(EtatOperation.REFUSE);
        assertThat(operations.sauvegardes).isZero();
        assertThat(operations.restaurations).isZero();
        assertThat(operations.audits).isZero();
    }

    @Test
    void uneSauvegardeReussieAppelleLeServiceEtRetourneLeChemin() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.sauvegarder(DESTINATION);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.SUCCES);
        assertThat(resultat.chemin()).isEqualTo(DESTINATION);
        assertThat(resultat.message()).contains(DESTINATION.toString()).contains("SAUVEGARDE_BASE");
        assertThat(operations.sauvegardes).isEqualTo(1);
        assertThat(operations.audits).isEqualTo(1);
    }

    @Test
    void uneSauvegardeEchoueeRemonteLeMessageSansRejouerLAudit() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.erreurSauvegarde = new IllegalStateException("Le dossier de destination n'existe pas.");
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.sauvegarder(DESTINATION);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.ECHEC);
        assertThat(resultat.message()).isEqualTo("Le dossier de destination n'existe pas.");
        assertThat(operations.sauvegardes).isEqualTo(1);
        assertThat(operations.audits).isEqualTo(1);
    }

    @Test
    void uneSessionExpireeEstSignaleePourRedirigerVersLaConnexion() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.erreurSauvegarde = new AccesRefuseException("Votre session a expiré. Reconnectez-vous.");
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.sauvegarder(DESTINATION);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.SESSION_EXPIREE);
        assertThat(resultat.message()).contains("session a expiré");
    }

    @Test
    void unRefusAdministrateurResteUnRefusEtNeRedirigePas() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.erreurSauvegarde =
                new AccesRefuseException("Seul un administrateur actif peut effectuer cette operation.");
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.sauvegarder(DESTINATION);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.REFUSE);
        assertThat(resultat.message()).contains("administrateur");
    }

    @Test
    void annulerLaConfirmationDeRestaurationNeTouchePasALaBase() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.restaurer(SOURCE, false);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.ANNULE);
        assertThat(resultat.message()).contains("n'a pas été modifiée");
        assertThat(operations.restaurations).isZero();
        assertThat(operations.audits).isZero();
    }

    @Test
    void uneRestaurationConfirmeeRetourneLaVersionEtLaSauvegardeDeSecurite() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.resultatRestauration = new ResultatRestauration(SAUVEGARDE_SECURITE, 4);
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.restaurer(SOURCE, true);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.SUCCES);
        assertThat(resultat.versionSource()).isEqualTo(4);
        assertThat(resultat.sauvegardeSecurite()).isEqualTo(SAUVEGARDE_SECURITE);
        assertThat(resultat.message())
                .contains("version de schéma 4")
                .contains(SAUVEGARDE_SECURITE.toString())
                .contains("RESTAURATION_BASE");
        assertThat(operations.restaurations).isEqualTo(1);
        assertThat(operations.audits).isEqualTo(1);
    }

    @Test
    void uneRestaurationEchoueeConserveLaBaseEtRemonteLeMessage() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.erreurRestauration = new IllegalStateException("La sauvegarde est corrompue.");
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.restaurer(SOURCE, true);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.ECHEC);
        assertThat(resultat.message()).isEqualTo("La sauvegarde est corrompue.");
        assertThat(operations.restaurations).isEqualTo(1);
        assertThat(operations.audits).isEqualTo(1);
    }

    @Test
    void uneRestaurationExpireeEstSignaleeSansSuccesFactice() {
        FauxOperations operations = new FauxOperations(DESTINATION);
        operations.erreurRestauration = new AccesRefuseException("Votre session a expiré. Reconnectez-vous.");
        PiloteMaintenance pilote = pilote(Role.ADMIN, operations, new FauxSelecteur(null, null));

        ResultatOperation resultat = pilote.restaurer(SOURCE, true);

        assertThat(resultat.etat()).isEqualTo(EtatOperation.SESSION_EXPIREE);
        assertThat(resultat.estSucces()).isFalse();
    }

    @Test
    void uneSelectionPreteExigeUnCheminEtUneAnnulationNEnPortePas() {
        assertThatThrownBy(() -> new ResultatSelection(EtatSelection.PRETE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ResultatSelection(EtatSelection.ANNULE, DESTINATION))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ResultatSelection.annulee().chemin()).isNull();
        assertThat(ResultatSelection.refusee().chemin()).isNull();
        assertThat(ResultatSelection.prete(DESTINATION).chemin()).isEqualTo(DESTINATION);
    }

    private static PiloteMaintenance pilote(Role role, FauxOperations operations, FauxSelecteur selecteur) {
        return new PiloteMaintenance(session(role), operations, selecteur);
    }

    private static Session session(Role role) {
        Utilisateur utilisateur = new Utilisateur(
                1L,
                role == Role.ADMIN ? "admin" : "comptable",
                "hash-test",
                "Compte de test",
                role,
                true,
                0,
                null,
                null);
        return new Session(utilisateur, OUVERTURE);
    }

    private static final class FauxSelecteur implements SelecteurSauvegarde {

        private final @Nullable Path destination;
        private final @Nullable Path source;
        private int destinationsDemanded;
        private int sourcesDemandees;

        private FauxSelecteur(@Nullable Path destination, @Nullable Path source) {
            this.destination = destination;
            this.source = source;
        }

        @Override
        public @Nullable Path choisirDestination(String nomPropose) {
            destinationsDemanded++;
            return destination;
        }

        @Override
        public @Nullable Path choisirSource() {
            sourcesDemandees++;
            return source;
        }
    }

    private static final class FauxOperations implements OperationsSauvegarde {

        private final Path resultatSauvegarde;
        private @Nullable RuntimeException erreurSauvegarde;
        private @Nullable RuntimeException erreurRestauration;
        private ResultatRestauration resultatRestauration = new ResultatRestauration(SAUVEGARDE_SECURITE, 4);
        private int sauvegardes;
        private int restaurations;
        private int audits;

        private FauxOperations(Path resultatSauvegarde) {
            this.resultatSauvegarde = resultatSauvegarde;
        }

        @Override
        public Path sauvegarder(Session session, Path destination) {
            sauvegardes++;
            audits++;
            if (erreurSauvegarde != null) {
                throw erreurSauvegarde;
            }
            return resultatSauvegarde;
        }

        @Override
        public ResultatRestauration restaurer(Session session, Path source) {
            restaurations++;
            audits++;
            if (erreurRestauration != null) {
                throw erreurRestauration;
            }
            return resultatRestauration;
        }
    }
}

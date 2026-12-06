package cm.paie237.ui.controller;

import cm.paie237.application.dto.ContratDto;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Etat de chargement de l'historique des contrats d'un employe.
 *
 * <p>Classe volontairement sans JavaFX : le controleur l'execute dans une tache de fond
 * et ne lit son etat qu'au retour sur le fil JavaFX. Elle conserve l'employe courant
 * pour qu'un reessai interroge le meme dossier.</p>
 */
final class HistoriqueContrats {

    private final Function<Long, List<ContratDto>> chargement;
    private long employeId = -1;
    private List<ContratDto> contrats = List.of();
    private boolean chargementEnCours;
    private boolean charge;
    private @Nullable String erreur;

    HistoriqueContrats(Function<Long, List<ContratDto>> chargement) {
        this.chargement = Objects.requireNonNull(chargement, "chargement");
    }

    /** Prepare l'etat de chargement pour un employe. A appeler sur le fil JavaFX. */
    void demarrer(long employeId) {
        this.employeId = employeId;
        this.contrats = List.of();
        this.chargementEnCours = true;
        this.charge = false;
        this.erreur = null;
    }

    /**
     * Charge l'historique en synchrone. A appeler hors du fil JavaFX.
     *
     * @throws RuntimeException si le chargement echoue ; l'erreur reste disponible pour
     *     l'affichage et le reessai
     */
    void charger(long employeId) {
        demarrer(employeId);
        try {
            contrats = List.copyOf(Objects.requireNonNull(chargement.apply(employeId), "historique"));
            charge = true;
        } catch (RuntimeException ex) {
            charge = false;
            erreur = message(ex);
            throw ex;
        } finally {
            chargementEnCours = false;
        }
    }

    /** Remplace l'historique apres une mutation de contrat, deja chargee par le service. */
    void remplacer(long employeId, List<ContratDto> resultat) {
        demarrer(employeId);
        contrats = List.copyOf(resultat);
        chargementEnCours = false;
        charge = true;
    }

    /** Reinitialise l'etat a la fermeture du dossier. */
    void reinitialiser() {
        employeId = -1;
        contrats = List.of();
        chargementEnCours = false;
        charge = false;
        erreur = null;
    }

    boolean correspondA(long candidat) {
        return employeId == candidat;
    }

    long employeId() {
        return employeId;
    }

    List<ContratDto> contrats() {
        return contrats;
    }

    boolean chargementEnCours() {
        return chargementEnCours;
    }

    boolean charge() {
        return charge;
    }

    @Nullable
    String erreur() {
        return erreur;
    }

    private static String message(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "L'historique des contrats n'a pas pu être chargé." : message;
    }
}

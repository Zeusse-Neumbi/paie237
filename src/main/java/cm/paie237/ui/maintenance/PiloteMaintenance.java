package cm.paie237.ui.maintenance;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Logique de presentation de l'ecran de maintenance.
 *
 * <p>Le pilote ne depend pas de JavaFX : il decide si une operation est autorisee,
 * ouvre le selecteur via {@link SelecteurSauvegarde}, delegue l'operation a
 * {@link OperationsSauvegarde} et traduit le resultat en un {@link ResultatOperation}.
 * Il ne journalise jamais : le service applicatif emet l'unique entree d'audit de
 * chaque operation, succes comme echec.</p>
 */
public final class PiloteMaintenance {

    /** Message affiche lorsqu'un profil non administrateur tente une operation. */
    public static final String MESSAGE_REFUS = "Accès réservé aux administrateurs. Aucune opération n'a été lancée.";

    /** Message de repli lorsqu'une session n'est plus valide sans message exploitable. */
    public static final String MESSAGE_SESSION = "Votre session n'est plus valide. Reconnectez-vous pour continuer.";

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.FRANCE);

    private final Session session;
    private final OperationsSauvegarde operations;
    private final SelecteurSauvegarde selecteur;

    public PiloteMaintenance(Session session, OperationsSauvegarde operations, SelecteurSauvegarde selecteur) {
        this.session = Objects.requireNonNull(session, "La session est obligatoire.");
        this.operations = Objects.requireNonNull(operations, "Les operations de sauvegarde sont obligatoires.");
        this.selecteur = Objects.requireNonNull(selecteur, "Le selecteur de sauvegarde est obligatoire.");
    }

    /**
     * Indication d'affichage seulement. Le service revalide le role a chaque operation.
     *
     * @return {@code true} si le role de la session est administrateur
     */
    public boolean estAdministrateur() {
        return session.role().estAdministrateur();
    }

    /**
     * Ouvre le dialogue de destination et retourne le chemin choisi.
     *
     * <p>Un profil non administrateur n'ouvre jamais le dialogue. Une annulation ne
     * declenche aucune operation et aucune ecriture d'audit.</p>
     *
     * @return selection prete, annulee ou refusee
     */
    public ResultatSelection choisirDestination() {
        if (!estAdministrateur()) {
            return ResultatSelection.refusee();
        }
        String nom = nomSauvegardeParDefaut(LocalDateTime.now(ZoneId.systemDefault()));
        Path chemin = selecteur.choisirDestination(nom);
        return chemin == null ? ResultatSelection.annulee() : ResultatSelection.prete(chemin);
    }

    /**
     * Ouvre le dialogue de fichier source et retourne le chemin choisi.
     *
     * @return selection prete, annulee ou refusee
     */
    public ResultatSelection choisirSource() {
        if (!estAdministrateur()) {
            return ResultatSelection.refusee();
        }
        Path chemin = selecteur.choisirSource();
        return chemin == null ? ResultatSelection.annulee() : ResultatSelection.prete(chemin);
    }

    /**
     * Cree la sauvegarde vers le chemin deja choisi.
     *
     * @param destination destination choisie par l'utilisateur
     * @return resultat de l'operation
     */
    public ResultatOperation sauvegarder(Path destination) {
        Objects.requireNonNull(destination, "La destination est obligatoire.");
        if (!estAdministrateur()) {
            return ResultatOperation.refuse(MESSAGE_REFUS);
        }
        try {
            return ResultatOperation.succesSauvegarde(operations.sauvegarder(session, destination));
        } catch (AccesRefuseException ex) {
            return traduireRefus(ex);
        } catch (RuntimeException ex) {
            return ResultatOperation.echec(messageErreur(ex, "La sauvegarde a échoué. Réessayez."));
        }
    }

    /**
     * Restaure la base apres confirmation explicite.
     *
     * @param source fichier choisi
     * @param confirmee {@code true} uniquement si l'utilisateur a confirme la modale
     *     destructive ; {@code false} ne declenche aucune operation
     * @return resultat de l'operation
     */
    public ResultatOperation restaurer(Path source, boolean confirmee) {
        Objects.requireNonNull(source, "La source est obligatoire.");
        if (!estAdministrateur()) {
            return ResultatOperation.refuse(MESSAGE_REFUS);
        }
        if (!confirmee) {
            return ResultatOperation.annule("Restauration annulée. La base n'a pas été modifiée.");
        }
        try {
            ResultatRestauration resultat = operations.restaurer(session, source);
            return ResultatOperation.succesRestauration(source, resultat);
        } catch (AccesRefuseException ex) {
            return traduireRefus(ex);
        } catch (RuntimeException ex) {
            return ResultatOperation.echec(messageErreur(
                    ex, "La restauration a échoué. Vérifiez l'état de la base et la sauvegarde de sécurité."));
        }
    }

    /**
     * Nom de sauvegarde par defaut, construit a l'execution.
     *
     * @param horodatage instant du choix
     * @return {@code paie237-<horodatage>.db}
     */
    public static String nomSauvegardeParDefaut(LocalDateTime horodatage) {
        return "paie237-"
                + Objects.requireNonNull(horodatage, "L'horodatage est obligatoire.")
                        .format(HORODATAGE) + ".db";
    }

    /**
     * Consequence exacte d'une restauration, affichee dans la confirmation destructive.
     *
     * @param source fichier choisi
     * @return phrase nommant le fichier, le remplacement et la sauvegarde de securite
     */
    public static String consequenceRestauration(Path source) {
        Path fichier = Objects.requireNonNull(source, "Le fichier source est obligatoire.")
                .toAbsolutePath()
                .normalize();
        return "Toutes les données actuelles seront remplacées par le contenu de « " + fichier
                + " ». Une sauvegarde de sécurité sera créée avant le remplacement.";
    }

    private ResultatOperation traduireRefus(AccesRefuseException ex) {
        String message = Objects.requireNonNullElse(ex.getMessage(), MESSAGE_SESSION);
        return estRefusAdministrateur(message)
                ? ResultatOperation.refuse(message)
                : ResultatOperation.sessionExpiree(message);
    }

    private static boolean estRefusAdministrateur(String message) {
        return message.toLowerCase(Locale.FRANCE).contains("administrateur");
    }

    private static String messageErreur(RuntimeException ex, String defaut) {
        @Nullable String message = ex.getMessage();
        return message == null || message.isBlank() ? defaut : message;
    }
}

package cm.paie237.ui.maintenance;

import cm.paie237.domain.model.ResultatRestauration;
import java.nio.file.Path;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Resultat d'une operation de maintenance, pret a etre affiche.
 *
 * <p>Le message ne contient jamais le contenu d'une sauvegarde ni un secret : seuls le
 * chemin, la version de schema et le chemin de la sauvegarde de securite sont
 * transportes.</p>
 *
 * @param etat etat final de l'operation
 * @param message message actionnable en francais
 * @param chemin sauvegarde creee ou fichier source restaure
 * @param versionSource version de schema du fichier restaure
 * @param sauvegardeSecurite copie de securite creee avant une restauration
 */
public record ResultatOperation(
        EtatOperation etat,
        String message,
        @Nullable Path chemin,
        @Nullable Integer versionSource,
        @Nullable Path sauvegardeSecurite) {

    public ResultatOperation {
        Objects.requireNonNull(etat, "L'etat de l'operation est obligatoire.");
        Objects.requireNonNull(message, "Le message de l'operation est obligatoire.");
    }

    /**
     * Succes d'une sauvegarde.
     *
     * @param destination chemin absolu du fichier cree
     * @return resultat pret a afficher
     */
    public static ResultatOperation succesSauvegarde(Path destination) {
        Objects.requireNonNull(destination, "Le chemin de la sauvegarde est obligatoire.");
        return new ResultatOperation(
                EtatOperation.SUCCES,
                "Sauvegarde créée : " + destination
                        + ". L'opération est enregistrée dans le journal d'audit (SAUVEGARDE_BASE).",
                destination,
                null,
                null);
    }

    /**
     * Succes d'une restauration.
     *
     * @param source fichier restaure
     * @param resultat version et sauvegarde de securite retournees par le service
     * @return resultat pret a afficher
     */
    public static ResultatOperation succesRestauration(Path source, ResultatRestauration resultat) {
        Objects.requireNonNull(source, "Le chemin source est obligatoire.");
        Objects.requireNonNull(resultat, "Le resultat de restauration est obligatoire.");
        return new ResultatOperation(
                EtatOperation.SUCCES,
                "Base restaurée depuis " + source + " (version de schéma " + resultat.versionSource()
                        + "). Sauvegarde de sécurité : " + resultat.sauvegardeSecurite()
                        + ". L'opération est enregistrée dans le journal d'audit (RESTAURATION_BASE). "
                        + "Reconnectez-vous pour continuer avec la base restaurée.",
                source,
                resultat.versionSource(),
                resultat.sauvegardeSecurite());
    }

    public static ResultatOperation annule(String message) {
        return new ResultatOperation(EtatOperation.ANNULE, message, null, null, null);
    }

    public static ResultatOperation refuse(String message) {
        return new ResultatOperation(EtatOperation.REFUSE, message, null, null, null);
    }

    public static ResultatOperation sessionExpiree(String message) {
        return new ResultatOperation(EtatOperation.SESSION_EXPIREE, message, null, null, null);
    }

    public static ResultatOperation echec(String message) {
        return new ResultatOperation(EtatOperation.ECHEC, message, null, null, null);
    }

    /**
     * Indique si l'operation a produit un fichier ou remplace la base.
     *
     * @return {@code true} pour un succes
     */
    public boolean estSucces() {
        return etat == EtatOperation.SUCCES;
    }
}

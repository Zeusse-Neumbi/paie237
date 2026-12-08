package cm.paie237.ui.maintenance;

import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;

/**
 * Port de l'ecran de maintenance vers le cas d'usage de sauvegarde.
 *
 * <p>L'interface ne connait que {@link Session} et des chemins : elle delegue
 * integralement la validation, les operations de fichiers et l'audit a
 * {@code SauvegardeService}. Un ecran ne doit jamais manipuler directement la base
 * SQLite ni produire sa propre entree d'audit.</p>
 */
public interface OperationsSauvegarde {

    /**
     * Cree une sauvegarde de la base vive.
     *
     * @param session session de l'administrateur actif
     * @param destination fichier de destination choisi par l'utilisateur
     * @return chemin absolu de la sauvegarde creee
     */
    Path sauvegarder(Session session, Path destination);

    /**
     * Restaure la base depuis une sauvegarde verifiee.
     *
     * @param session session de l'administrateur actif
     * @param source fichier de sauvegarde choisi par l'utilisateur
     * @return version de schema restauree et sauvegarde de securite
     */
    ResultatRestauration restaurer(Session session, Path source);
}

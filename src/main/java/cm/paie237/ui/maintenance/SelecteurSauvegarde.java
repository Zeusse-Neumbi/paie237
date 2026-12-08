package cm.paie237.ui.maintenance;

import java.nio.file.Path;
import org.jspecify.annotations.Nullable;

/**
 * Selection des fichiers de sauvegarde et de restauration.
 *
 * <p>Le selecteur ne realise aucune operation sur le fichier : il retourne seulement le
 * chemin choisi, ou {@code null} si l'utilisateur annule. Cette separation permet de
 * tester le parcours sans ouvrir de dialogue natif.</p>
 */
public interface SelecteurSauvegarde {

    /**
     * Choisit la destination d'une nouvelle sauvegarde.
     *
     * @param nomPropose nom de fichier pre-rempli, construit a l'execution
     * @return chemin choisi, ou {@code null} si l'utilisateur annule
     */
    @Nullable
    Path choisirDestination(String nomPropose);

    /**
     * Choisit un fichier de sauvegarde a restaurer.
     *
     * @return chemin choisi, ou {@code null} si l'utilisateur annule
     */
    @Nullable
    Path choisirSource();
}

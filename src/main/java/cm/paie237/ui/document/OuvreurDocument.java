package cm.paie237.ui.document;

import java.nio.file.Path;

/** Ouverture d'un document genere dans l'application associee du systeme. */
@FunctionalInterface
public interface OuvreurDocument {

    /**
     * Ouvre le document avec l'application par defaut du systeme.
     *
     * @param fichier document existant
     */
    void ouvrir(Path fichier);
}

package cm.paie237.ui.document;

import cm.paie237.domain.security.Session;
import java.io.OutputStream;

/** Generation d'un document vers un flux, sans choix de chemin. */
@FunctionalInterface
public interface GenerateurDocuments {

    /**
     * Ecrit le document dans le flux fourni, sans le fermer.
     *
     * @param document document a generer
     * @param session session ouverte
     * @param sortie flux de destination
     */
    void generer(DocumentLigne document, Session session, OutputStream sortie);
}

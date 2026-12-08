package cm.paie237.domain.document;

import java.nio.file.Path;

/**
 * Port de lecture d'un apercu de document deja genere.
 *
 * <p>Le port ne depend ni de PDFBox ni d'Apache POI : l'adaptateur d'infrastructure
 * choisit le moteur de rendu et retourne uniquement des octets et du texte. Le fichier
 * reste la propriete de l'appelant.</p>
 */
public interface LecteurApercuDocument {

    /**
     * Lit un apercu du document.
     *
     * @param fichier document PDF ou XLSX existant
     * @param format format attendu du document
     * @return apercu de la premiere page ou des premieres lignes
     */
    ApercuDocument lire(Path fichier, FormatDocument format);
}

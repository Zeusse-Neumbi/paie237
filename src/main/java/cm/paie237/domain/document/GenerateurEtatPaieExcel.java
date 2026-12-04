package cm.paie237.domain.document;

import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.PeriodePaie;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * Port de generation de l'etat des paies au format Excel (XLSX).
 *
 * <p>Le port ne connait aucune bibliotheque de tableur : l'adaptateur
 * {@code infrastructure.document} choisit le moteur d'ecriture. Le destinataire du flux
 * reste a la charge de l'appelant, afin que le nommage et les chemins soient decides par
 * le cas d'usage documentaire.</p>
 */
public interface GenerateurEtatPaieExcel {

    /**
     * Ecrit le classeur de l'etat des paies dans le flux fourni, sans le fermer.
     *
     * @param periode periode de paie affichee en en-tete
     * @param entreprise employeur affiche en en-tete
     * @param lignes bulletins figes et salaries concernes, dans l'ordre d'affichage
     * @param sortie flux de destination, non ferme par l'implementation
     * @throws IOException si la generation ou l'ecriture echoue
     */
    void generer(PeriodePaie periode, Entreprise entreprise, List<LigneEtatPaie> lignes, OutputStream sortie)
            throws IOException;
}

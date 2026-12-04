package cm.paie237.domain.document;

import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.PeriodePaie;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Port de generation d'un bulletin de paie au format PDF.
 *
 * <p>Le port ne connait aucune bibliotheque de documents : l'adaptateur
 * {@code infrastructure.document} choisit le moteur PDF et embarque la police. Le
 * destinataire du flux reste a la charge de l'appelant, afin que le nommage et les
 * chemins soient decides par le cas d'usage documentaire.</p>
 */
public interface GenerateurBulletinPdf {

    /**
     * Ecrit le PDF du bulletin dans le flux fourni, sans le fermer.
     *
     * @param bulletin bulletin fige, avec ses lignes et ses totaux
     * @param employe salarie concerne
     * @param periode periode de paie
     * @param entreprise employeur affiche dans l'en-tete
     * @param sortie flux de destination, non ferme par l'implementation
     * @throws IOException si la generation ou l'ecriture echoue
     */
    void generer(Bulletin bulletin, Employe employe, PeriodePaie periode, Entreprise entreprise, OutputStream sortie)
            throws IOException;
}

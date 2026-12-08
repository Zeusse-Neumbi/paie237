package cm.paie237.ui.document;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Ligne de la liste des documents d'une periode.
 *
 * <p>Le bulletin fige est conserve pour que la generation et l'apercu utilisent
 * exactement les donnees affichees, sans relire la base dans l'interface.</p>
 *
 * @param type type de document
 * @param titre titre lisible
 * @param sousTitre second niveau de lecture
 * @param nomFichier nom propose au telechargement
 * @param bulletin bulletin fige, obligatoire pour un PDF
 * @param periode periode de paie concernee
 */
public record DocumentLigne(
        TypeDocument type,
        String titre,
        String sousTitre,
        String nomFichier,
        @Nullable BulletinDto bulletin,
        PeriodePaieDto periode) {

    public DocumentLigne {
        Objects.requireNonNull(type, "Le type de document est obligatoire.");
        Objects.requireNonNull(titre, "Le titre du document est obligatoire.");
        Objects.requireNonNull(sousTitre, "Le sous-titre du document est obligatoire.");
        Objects.requireNonNull(nomFichier, "Le nom du document est obligatoire.");
        Objects.requireNonNull(periode, "La periode du document est obligatoire.");
        if (type.estBulletin() && bulletin == null) {
            throw new IllegalArgumentException("Un bulletin PDF exige un bulletin fige.");
        }
    }

    /** Construit la ligne de l'etat des paies d'une periode. */
    public static DocumentLigne etatPaie(PeriodePaieDto periode, int nombreBulletins) {
        String sousTitre =
                nombreBulletins + (nombreBulletins == 1 ? " bulletin" : " bulletins") + " · " + periode.libelle();
        return new DocumentLigne(
                TypeDocument.ETAT_PAIE_EXCEL,
                "État des paies — " + periode.libelle(),
                sousTitre,
                NomsDocuments.nomEtatPaie(periode.annee(), periode.mois()),
                null,
                periode);
    }

    /** Construit la ligne du PDF d'un bulletin fige. */
    public static DocumentLigne bulletin(BulletinDto bulletin, PeriodePaieDto periode) {
        Objects.requireNonNull(bulletin, "Le bulletin est obligatoire.");
        return new DocumentLigne(
                TypeDocument.BULLETIN_PDF,
                "Bulletin de paie — " + bulletin.nomComplet(),
                bulletin.numero() + " · " + periode.libelle(),
                NomsDocuments.nomBulletin(bulletin.numero()),
                bulletin,
                periode);
    }

    /** Indique si la ligne designe un bulletin individuel. */
    public boolean estBulletin() {
        return type.estBulletin();
    }
}

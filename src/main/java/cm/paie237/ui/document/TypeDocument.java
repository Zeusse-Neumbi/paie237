package cm.paie237.ui.document;

import cm.paie237.domain.document.FormatDocument;

/** Type de document propose par l'ecran Fiches de paie. */
public enum TypeDocument {
    /** Bulletin individuel au format PDF. */
    BULLETIN_PDF("Bulletin PDF", "Fichier PDF", "*.pdf", ".pdf", FormatDocument.PDF),
    /** Etat des paies de la periode au format Excel. */
    ETAT_PAIE_EXCEL("État des paies Excel", "Classeur Excel", "*.xlsx", ".xlsx", FormatDocument.EXCEL);

    private final String libelle;
    private final String descriptionFiltre;
    private final String motifFiltre;
    private final String extension;
    private final FormatDocument format;

    TypeDocument(
            String libelle, String descriptionFiltre, String motifFiltre, String extension, FormatDocument format) {
        this.libelle = libelle;
        this.descriptionFiltre = descriptionFiltre;
        this.motifFiltre = motifFiltre;
        this.extension = extension;
        this.format = format;
    }

    /** Libelle affiche dans la liste et les badges. */
    public String libelle() {
        return libelle;
    }

    /** Description du filtre du selecteur de fichier. */
    public String descriptionFiltre() {
        return descriptionFiltre;
    }

    /** Motif du filtre du selecteur de fichier. */
    public String motifFiltre() {
        return motifFiltre;
    }

    /** Extension attendue, avec le point. */
    public String extension() {
        return extension;
    }

    /** Format connu du lecteur d'apercu. */
    public FormatDocument format() {
        return format;
    }

    /** Indique si le document est un bulletin individuel. */
    public boolean estBulletin() {
        return this == BULLETIN_PDF;
    }
}

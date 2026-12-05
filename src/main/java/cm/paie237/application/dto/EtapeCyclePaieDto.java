package cm.paie237.application.dto;

/** Etape du cycle de paie affichee sur le tableau de bord. */
public record EtapeCyclePaieDto(String titre, String sousTitre, Etat etat) {

    /** Avancement de l'etape. */
    public enum Etat {
        TERMINEE,
        EN_COURS,
        A_VENIR
    }
}

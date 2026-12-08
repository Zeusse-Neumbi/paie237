package cm.paie237.domain.calculation;

/** Assiette d'un parametre de paie versionne. */
public enum AssiettePaie {
    BRUT("Brut"),
    BRUT_PLAFONNE("Brut plafonne"),
    BRUT_ARRONDI_MILLIER("Brut arrondi au millier"),
    IRPP("IRPP");

    private final String libelle;

    AssiettePaie(String libelle) {
        this.libelle = libelle;
    }

    /**
     * Libelle affichable de l'assiette.
     *
     * @return libelle en francais
     */
    public String libelle() {
        return libelle;
    }
}

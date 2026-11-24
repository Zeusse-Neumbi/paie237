package cm.paie237.domain.model;

/** Types de contrat retenus pour la version 1. */
public enum TypeContrat {
    CDI,
    CDD,
    STAGE;

    public boolean exigeDateFin() {
        return this == CDD;
    }
}

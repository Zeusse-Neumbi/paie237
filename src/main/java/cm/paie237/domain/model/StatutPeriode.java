package cm.paie237.domain.model;

/** Cycle de vie d'une periode de paie. */
public enum StatutPeriode {
    BROUILLON,
    CALCULEE,
    VALIDEE,
    CLOTUREE;

    public boolean accepteSaisie() {
        return this == BROUILLON;
    }

    public boolean accepteCalcul() {
        return this == BROUILLON || this == CALCULEE;
    }

    public boolean estCloturee() {
        return this == CLOTUREE;
    }
}

package cm.paie237.domain.model;

/**
 * Cycle de vie d'une periode de paie.
 *
 * <p>Transitions autorisees :</p>
 *
 * <pre>
 * BROUILLON -&gt; CALCULEE
 * CALCULEE  -&gt; CALCULEE (recalcul), BROUILLON (correction), VALIDEE
 * VALIDEE   -&gt; CLOTUREE
 * CLOTUREE  -&gt; aucune (statut terminal)
 * </pre>
 *
 * <p>La validation et la cloture sont reservees au role {@link Role#ADMIN}. Les autres
 * transitions sont ouvertes a tout utilisateur authentifie.</p>
 */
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

    /** Indique si le statut courant peut evoluer vers le statut cible. */
    public boolean peutTransitionnerVers(StatutPeriode cible) {
        return switch (this) {
            case BROUILLON -> cible == CALCULEE;
            case CALCULEE -> cible == CALCULEE || cible == BROUILLON || cible == VALIDEE;
            case VALIDEE -> cible == CLOTUREE;
            case CLOTUREE -> false;
        };
    }

    /** Indique si atteindre ce statut exige le role {@link Role#ADMIN}. */
    public boolean exigeAdministrateur() {
        return this == VALIDEE || this == CLOTUREE;
    }
}

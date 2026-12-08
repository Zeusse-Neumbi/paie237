package cm.paie237.application.dto;

import cm.paie237.domain.model.StatutPeriode;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Vue complete de l'etat des paies d'une periode.
 *
 * @param periode periode consultee
 * @param periodePrecedente periode de comparaison, ou {@code null}
 * @param lignes bulletins figes tries par matricule
 * @param variances ecarts significatifs tries par ecart absolu decroissant
 * @param totaux totaux derives des bulletins
 * @param variancesNonRevues nombre d'ecarts encore a examiner
 */
public record EtatPaieVueDto(
        PeriodePaieDto periode,
        @Nullable PeriodePaieDto periodePrecedente,
        List<LigneEtatPaieDto> lignes,
        List<VariancePaieDto> variances,
        EtatPaieDto totaux,
        int variancesNonRevues) {

    public EtatPaieVueDto {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(totaux, "Les totaux sont obligatoires.");
        lignes = List.copyOf(lignes);
        variances = List.copyOf(variances);
        if (variancesNonRevues < 0) {
            throw new IllegalArgumentException("Le nombre de variances non revues ne peut pas etre negatif.");
        }
    }

    /** Indique si la periode possede des bulletins figes. */
    public boolean calculee() {
        return !lignes.isEmpty();
    }

    /** Indique si l'ecran doit etre en lecture seule. */
    public boolean lectureSeule() {
        return periode.statut() == StatutPeriode.VALIDEE || periode.statut() == StatutPeriode.CLOTUREE;
    }

    /** Indique si la saisie est encore autorisee pour cette periode. */
    public boolean saisieAutorisee() {
        return periode.statut().accepteSaisie();
    }

    /** Indique si la periode peut etre validee depuis cet etat. */
    public boolean validationPossible() {
        return periode.statut() == StatutPeriode.CALCULEE && variancesNonRevues == 0;
    }
}

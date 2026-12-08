package cm.paie237.application.dto;

import cm.paie237.domain.model.StatutPeriode;
import java.util.List;
import java.util.Objects;

/**
 * Resultat des controles avant calcul d'une periode.
 *
 * @param periode periode concernee
 * @param employesActifs effectif actif non archive
 * @param employesEligibles employes actifs avec un contrat en vigueur a la fin
 * @param elementsSaisis nombre d'elements variables de la periode
 * @param employesAvecElements nombre d'employes ayant au moins un element
 * @param referentielDisponible vrai si le referentiel de paie a pu etre charge
 * @param diagnostics blocages et avertissements, blocages en tete
 */
public record ControleCalculDto(
        PeriodePaieDto periode,
        int employesActifs,
        int employesEligibles,
        int elementsSaisis,
        int employesAvecElements,
        boolean referentielDisponible,
        List<DiagnosticCalculDto> diagnostics) {

    public ControleCalculDto {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        diagnostics = List.copyOf(diagnostics);
    }

    /** Blocages qui empechent le calcul. */
    public List<DiagnosticCalculDto> blocages() {
        return diagnostics.stream().filter(DiagnosticCalculDto::estBlocage).toList();
    }

    /** Avertissements qui ne bloquent pas le calcul. */
    public List<DiagnosticCalculDto> avertissements() {
        return diagnostics.stream()
                .filter(diagnostic -> !diagnostic.estBlocage())
                .toList();
    }

    /** Indique si la periode peut etre calculee ou recalculee. */
    public boolean calculable() {
        return periode.accepteCalcul()
                && employesEligibles > 0
                && referentielDisponible
                && blocages().isEmpty();
    }

    /** Indique si des bulletins figes existent deja pour la periode. */
    public boolean dejaCalculee() {
        return periode.statut() == StatutPeriode.CALCULEE;
    }
}

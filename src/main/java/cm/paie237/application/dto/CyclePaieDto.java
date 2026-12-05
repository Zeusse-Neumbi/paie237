package cm.paie237.application.dto;

import cm.paie237.domain.model.StatutPeriode;
import java.util.List;

/** Etat reel du cycle de paie de la periode selectionnee. */
public record CyclePaieDto(
        String periodeLibelle, StatutPeriode statut, boolean calculable, List<EtapeCyclePaieDto> etapes) {

    public CyclePaieDto {
        etapes = List.copyOf(etapes);
    }

    /** Construit les trois etapes a partir du statut persiste de la periode. */
    public static CyclePaieDto depuis(PeriodePaieDto periode) {
        EtapeCyclePaieDto.Etat saisie = periode.statut() == StatutPeriode.BROUILLON
                ? EtapeCyclePaieDto.Etat.EN_COURS
                : EtapeCyclePaieDto.Etat.TERMINEE;
        EtapeCyclePaieDto.Etat calcul = switch (periode.statut()) {
            case BROUILLON -> EtapeCyclePaieDto.Etat.A_VENIR;
            case CALCULEE, VALIDEE, CLOTUREE -> EtapeCyclePaieDto.Etat.TERMINEE;
        };
        EtapeCyclePaieDto.Etat fiches = switch (periode.statut()) {
            case BROUILLON, CALCULEE -> EtapeCyclePaieDto.Etat.A_VENIR;
            case VALIDEE, CLOTUREE -> EtapeCyclePaieDto.Etat.TERMINEE;
        };
        return new CyclePaieDto(
                periode.libelle(),
                periode.statut(),
                periode.accepteCalcul(),
                List.of(
                        new EtapeCyclePaieDto("Saisir les éléments", "Primes, absences, retenues", saisie),
                        new EtapeCyclePaieDto("Calculer les salaires", "Contrôler les montants", calcul),
                        new EtapeCyclePaieDto("Éditer les fiches", "Finaliser et distribuer", fiches)));
    }
}

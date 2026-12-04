package cm.paie237.application.dto;

import java.util.List;

/** Donnees completes du tableau de bord pour une periode de paie. */
public record TableauBordDto(
        PeriodePaieDto periode,
        int effectifActif,
        int effectifSuspendu,
        EtatPaieDto etat,
        List<PointMasseSalarialeDto> evolution,
        List<AlerteTableauBordDto> alertes,
        CyclePaieDto cycle) {

    public TableauBordDto {
        evolution = List.copyOf(evolution);
        alertes = List.copyOf(alertes);
    }

    /** Indique si la periode contient des bulletins calcules. */
    public boolean estCalculee() {
        return etat.nombreBulletins() > 0;
    }
}

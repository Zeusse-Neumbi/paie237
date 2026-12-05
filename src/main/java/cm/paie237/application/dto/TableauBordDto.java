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

    /**
     * Points du graphique : le point de la periode selectionnee n'est expose que
     * lorsqu'elle est calculee, pour ne jamais afficher une barre a zero trompeuse.
     *
     * @return points a dessiner, dans l'ordre chronologique
     */
    public List<PointMasseSalarialeDto> pointsGraphique() {
        if (estCalculee()) {
            return evolution;
        }
        return evolution.stream().filter(point -> !point.courante()).toList();
    }

    /** Indique si une alerte empeche le calcul de la paie (#62). */
    public boolean calculBloque() {
        return alertes.stream().anyMatch(alerte -> alerte.type() == AlerteTableauBordDto.Type.SANS_CONTRAT_ACTIF);
    }
}

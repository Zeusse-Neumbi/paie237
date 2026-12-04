package cm.paie237.application.dto;

import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import java.time.LocalDate;
import java.util.Objects;

/** Vue d'une periode de paie pour le selecteur global et les ecrans. */
public record PeriodePaieDto(
        Long id, int annee, int mois, String libelle, LocalDate dateDebut, LocalDate dateFin, StatutPeriode statut) {

    public static PeriodePaieDto depuis(PeriodePaie periode) {
        return new PeriodePaieDto(
                Objects.requireNonNull(periode.id(), "Periode de paie sans identifiant."),
                periode.annee(),
                periode.mois(),
                periode.libelle(),
                periode.dateDebut(),
                periode.dateFin(),
                periode.statut());
    }

    /** Indique si le statut autorise un calcul ou un recalcul. */
    public boolean accepteCalcul() {
        return statut.accepteCalcul();
    }
}

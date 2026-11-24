package cm.paie237.domain.repository;

import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;

import java.util.List;
import java.util.Optional;

/** Port de persistance des periodes de paie. */
public interface PeriodePaieRepository {

    Optional<PeriodePaie> findById(long id);

    Optional<PeriodePaie> findByAnneeMois(int annee, int mois);

    List<PeriodePaie> findAll();

    PeriodePaie save(PeriodePaie periode);

    PeriodePaie changerStatut(long id, StatutPeriode statut);
}

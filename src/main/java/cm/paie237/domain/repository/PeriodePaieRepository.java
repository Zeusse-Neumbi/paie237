package cm.paie237.domain.repository;

import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Port de persistance des periodes de paie. */
public interface PeriodePaieRepository {

    Optional<PeriodePaie> findById(long id);

    Optional<PeriodePaie> findByAnneeMois(int annee, int mois);

    List<PeriodePaie> findAll();

    PeriodePaie save(PeriodePaie periode);

    /**
     * Change le statut d'une periode et horodate l'etape atteinte.
     *
     * @param id identifiant de la periode
     * @param statut statut cible
     * @param validePar utilisateur qui valide, persiste dans {@code valide_par} lorsque le
     *     statut cible est {@link StatutPeriode#VALIDEE} et efface lors d'un retour en brouillon
     */
    PeriodePaie changerStatut(long id, StatutPeriode statut, @Nullable Long validePar);
}

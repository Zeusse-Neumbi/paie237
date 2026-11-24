package cm.paie237.domain.repository;

import cm.paie237.domain.model.Bulletin;

import java.util.List;
import java.util.Optional;

/** Port de persistance des bulletins figes. */
public interface BulletinRepository {

    Optional<Bulletin> findByEmployeEtPeriode(long employeId, long periodeId);

    List<Bulletin> findByPeriode(long periodeId);

    /**
     * Remplace tous les bulletins d'une periode par les bulletins fournis.
     * L'operation est transactionnelle : un echec ne laisse aucun bulletin partiel.
     */
    List<Bulletin> remplacerPourPeriode(long periodeId, List<Bulletin> bulletins);

    boolean existePourPeriode(long periodeId);
}

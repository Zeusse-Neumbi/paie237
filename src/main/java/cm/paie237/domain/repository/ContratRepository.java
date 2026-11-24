package cm.paie237.domain.repository;

import cm.paie237.domain.model.Contrat;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Port de persistance des contrats. */
public interface ContratRepository {

    Optional<Contrat> findActifPour(long employeId, LocalDate date);

    List<Contrat> findByEmployeId(long employeId);

    Contrat save(Contrat contrat);
}

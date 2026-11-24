package cm.paie237.domain.repository;

import cm.paie237.domain.model.Employe;

import java.util.List;
import java.util.Optional;

/** Port de persistance des employes. */
public interface EmployeRepository {

    Optional<Employe> findById(long id);

    Optional<Employe> findByMatricule(String matricule);

    List<Employe> findAll();

    List<Employe> findActifs();

    List<Employe> rechercher(String terme);

    Employe save(Employe employe);

    void archiver(long id);
}

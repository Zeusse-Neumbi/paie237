package cm.paie237.domain.repository;

import cm.paie237.domain.model.Rubrique;

import java.util.List;
import java.util.Optional;

/** Port de persistance du referentiel des rubriques. */
public interface RubriqueRepository {

    Optional<Rubrique> findByCode(String code);

    List<Rubrique> findAllActives();
}

package cm.paie237.domain.repository;

import cm.paie237.domain.calculation.ReferentielPaie;

import java.time.LocalDate;

/** Port de chargement du referentiel versionne applicable a une date. */
public interface ReferentielRepository {

    ReferentielPaie charger(LocalDate date);
}

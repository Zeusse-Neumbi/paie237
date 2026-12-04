package cm.paie237.domain.repository;

import cm.paie237.domain.model.Entreprise;
import java.util.Optional;

/** Port de lecture de l'employeur affiche sur les documents de paie. */
public interface EntrepriseRepository {

    /** Retourne l'entreprise de l'installation, si elle est configuree. */
    Optional<Entreprise> charger();
}

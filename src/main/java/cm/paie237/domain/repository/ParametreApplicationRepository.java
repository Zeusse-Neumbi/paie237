package cm.paie237.domain.repository;

import java.util.Optional;

/** Port de lecture des parametres applicatifs stockes dans {@code parametre_app}. */
public interface ParametreApplicationRepository {

    /**
     * Lit la valeur d'un parametre.
     *
     * @param cle cle du parametre
     * @return valeur presente, ou vide
     */
    Optional<String> lire(String cle);
}

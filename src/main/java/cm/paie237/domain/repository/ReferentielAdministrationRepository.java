package cm.paie237.domain.repository;

import cm.paie237.domain.calculation.VersionReferentiel;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Port d'administration du referentiel versionne.
 *
 * <p>Les lectures sont separees du port de calcul {@link ReferentielRepository}. Une
 * creation insere l'integralite des parametres et des tranches dans la transaction
 * courante ; une version existante n'est jamais mise a jour ni supprimee.</p>
 */
public interface ReferentielAdministrationRepository {

    /**
     * Liste toutes les versions, de la plus ancienne a la plus recente.
     *
     * @return versions presentes en base, avec leur date de fin derivee
     */
    List<VersionReferentiel> listerVersions();

    /**
     * Retourne la version applicable a une date.
     *
     * @param date date de reference
     * @return version applicable, ou vide si aucune version ne couvre cette date
     */
    Optional<VersionReferentiel> trouverApplicable(LocalDate date);

    /**
     * Insere une nouvelle version datee, sans modifier les versions existantes.
     *
     * @param version version a inserer
     * @return version inseree
     */
    VersionReferentiel creerVersion(VersionReferentiel version);
}

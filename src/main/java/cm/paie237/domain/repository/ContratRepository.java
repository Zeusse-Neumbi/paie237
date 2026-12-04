package cm.paie237.domain.repository;

import cm.paie237.domain.model.Contrat;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Port de persistance des contrats. */
public interface ContratRepository {

    Optional<Contrat> findById(long contratId);

    /**
     * Contrat courant d'un employe, c'est-a-dire la ligne portant {@code actif = 1}.
     * L'index partiel {@code ux_contrat_actif} garantit qu'il en existe au plus un.
     */
    Optional<Contrat> findActif(long employeId);

    /**
     * Contrat qui couvre la date demandee : {@code dateDebut <= date <= dateFin}, avec une
     * date de fin absente pour un contrat sans terme. Le drapeau {@code actif} est ignore :
     * un contrat cloture reste retrouvable pour une paie historique.
     */
    Optional<Contrat> findEnVigueurPour(long employeId, LocalDate date);

    /** Historique des contrats de l'employe, du plus recent au plus ancien. */
    List<Contrat> findByEmployeId(long employeId);

    /**
     * Cree un contrat ou met a jour un contrat encore actif. La cloture passe
     * exclusivement par {@link #cloturer(long, LocalDate)}.
     */
    Contrat save(Contrat contrat);

    /**
     * Cloture un contrat actif en fixant sa date de fin et {@code actif = 0}.
     * La ligne est conservee dans l'historique ; une double cloture est refusee.
     */
    Contrat cloturer(long contratId, LocalDate dateFin);
}

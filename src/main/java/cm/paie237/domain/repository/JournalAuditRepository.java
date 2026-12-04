package cm.paie237.domain.repository;

import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import java.util.List;

/**
 * Port du journal d'audit, en insertion seule.
 *
 * <p>Aucune operation de mise a jour ou de suppression n'est exposee : le journal ne
 * peut etre qu'alimente puis consulte. La consultation est bornee et triee du plus
 * recent au plus ancien par l'adaptateur.</p>
 */
public interface JournalAuditRepository {

    void enregistrer(JournalAudit entree);

    /**
     * Consulte le journal selon les criteres fournis.
     *
     * @param filtre criteres combinables, limite et decalage de pagination
     * @return entrees correspondantes, de la plus recente a la plus ancienne
     */
    List<JournalAudit> rechercher(FiltreJournalAudit filtre);
}

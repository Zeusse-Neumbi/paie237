package cm.paie237.domain.repository;

import cm.paie237.domain.model.JournalAudit;

import java.util.List;

/** Port du journal d'audit, en insertion seule. */
public interface JournalAuditRepository {

    void enregistrer(JournalAudit entree);

    List<JournalAudit> findAll();
}

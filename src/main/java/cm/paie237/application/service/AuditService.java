package cm.paie237.application.service;

import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;

/**
 * Journalisation des operations sensibles, en insertion seule.
 *
 * <p>La consultation est reservee aux administrateurs et passe par
 * {@link ConsultationAuditService}.</p>
 */
public final class AuditService {

    private final JournalAuditRepository repository;
    private final Clock clock;

    public AuditService(JournalAuditRepository repository) {
        this(repository, Clock.system(ZoneId.systemDefault()));
    }

    public AuditService(JournalAuditRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void journaliser(
            @Nullable Session session,
            String action,
            String entite,
            @Nullable Long entiteId,
            @Nullable String avant,
            @Nullable String apres,
            String description) {
        journaliser(
                session == null ? null : session.utilisateurId(), action, entite, entiteId, avant, apres, description);
    }

    public void journaliser(
            @Nullable Long utilisateurId,
            String action,
            String entite,
            @Nullable Long entiteId,
            @Nullable String avant,
            @Nullable String apres,
            String description) {
        LocalDateTime maintenant = LocalDateTime.now(clock);
        repository.enregistrer(new JournalAudit(
                null,
                utilisateurId,
                action,
                entite,
                entiteId,
                avant,
                apres,
                maintenant,
                System.getProperty("user.name", "poste"),
                description));
    }
}

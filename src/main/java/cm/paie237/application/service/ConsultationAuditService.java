package cm.paie237.application.service;

import cm.paie237.application.dto.JournalAuditDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Consultation en lecture seule du journal d'audit.
 *
 * <p>L'acces est reserve a un administrateur actif. Le controle passe par
 * {@link SessionService}, qui revalide l'expiration, l'activation, le role courant et
 * l'absence de reinitialisation depuis l'ouverture : une session obsolete dont le compte
 * a ete desactive ou retrograde est refusee.</p>
 *
 * <p>Le service ne propose aucune operation de mise a jour ou de suppression. Les
 * entrees sont filtrees, triees du plus recent au plus ancien et paginees par
 * {@link FiltreJournalAudit}.</p>
 */
public final class ConsultationAuditService {

    private final JournalAuditRepository journalAuditRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SessionService sessionService;

    public ConsultationAuditService(
            JournalAuditRepository journalAuditRepository,
            UtilisateurRepository utilisateurRepository,
            SessionService sessionService) {
        this.journalAuditRepository = journalAuditRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.sessionService = sessionService;
    }

    /**
     * Consulte le journal selon le filtre fourni.
     *
     * @param filtre criteres combinables et pagination, obligatoire
     * @param session session de l'administrateur actif
     * @return entrees correspondantes, du plus recent au plus ancien
     * @throws AccesRefuseException si la session est absente ou n'est plus administrateur
     * @throws DonneesInvalidesException si le filtre est absent
     */
    public List<JournalAuditDto> consulter(@Nullable FiltreJournalAudit filtre, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        if (filtre == null) {
            throw new DonneesInvalidesException("Le filtre de consultation du journal est obligatoire.");
        }
        Map<Long, String> logins = loginsParUtilisateur();
        return journalAuditRepository.rechercher(filtre).stream()
                .map(entree -> JournalAuditDto.depuis(entree, login(entree, logins)))
                .toList();
    }

    private Map<Long, String> loginsParUtilisateur() {
        Map<Long, String> logins = new HashMap<>();
        for (Utilisateur utilisateur : utilisateurRepository.findAll()) {
            logins.put(
                    Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur manquant."), utilisateur.login());
        }
        return logins;
    }

    private static @Nullable String login(JournalAudit entree, Map<Long, String> logins) {
        return entree.utilisateurId() == null ? null : logins.get(entree.utilisateurId());
    }
}

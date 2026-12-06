package cm.paie237.application.service;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Controle central des sessions pour les operations sensibles.
 *
 * <p>Une session n'est acceptee que si :</p>
 *
 * <ul>
 *   <li>elle n'a pas depasse sa duree de vie ;</li>
 *   <li>le compte existe toujours et est actif ;</li>
 *   <li>le role en base est toujours celui attendu pour l'operation ;</li>
 *   <li>le hash du mot de passe n'a pas change depuis l'ouverture, ce qui invalide les
 *       sessions apres une reinitialisation.</li>
 * </ul>
 *
 * <p>Le role porte par {@link Session} n'est jamais utilise comme autorisation. Les refus
 * sont audites sans mot de passe, hash ni secret.</p>
 */
public final class SessionService {

    public static final String ACTION_SESSION_EXPIREE = "SESSION_EXPIREE";
    public static final String ACTION_SESSION_REFUSEE = "SESSION_REFUSEE";
    private static final String ENTITE = "UTILISATEUR";
    private static final String MESSAGE_CONNEXION = "Vous devez etre connecte.";
    private static final String MESSAGE_ADMIN = "Seul un administrateur actif peut effectuer cette operation.";

    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;
    private final Clock clock;

    public SessionService(UtilisateurRepository utilisateurRepository, AuditService auditService) {
        this(utilisateurRepository, auditService, Clock.system(ZoneId.systemDefault()));
    }

    public SessionService(UtilisateurRepository utilisateurRepository, AuditService auditService, Clock clock) {
        this.utilisateurRepository = utilisateurRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** Revalide une session sans exigence de role. */
    public Utilisateur revalider(@Nullable Session session) {
        return revalider(session, false);
    }

    /** Revalide une session et exige un administrateur actif en base. */
    public Utilisateur revaliderAdministrateur(@Nullable Session session) {
        return revalider(session, true);
    }

    /**
     * Revalide la session et, si demande, le role administrateur.
     *
     * @throws AccesRefuseException si la session est absente, expiree ou si le compte n'est
     *     plus autorise
     */
    public Utilisateur revalider(@Nullable Session session, boolean exigerAdministrateur) {
        if (session == null) {
            journaliserRefus(null, ACTION_SESSION_REFUSEE, "Session absente.");
            throw new AccesRefuseException(MESSAGE_CONNEXION);
        }
        Long id = session.utilisateurId();
        if (id == null) {
            journaliserRefus(null, ACTION_SESSION_REFUSEE, "Session sans utilisateur.");
            throw new AccesRefuseException(MESSAGE_CONNEXION);
        }
        if (session.estExpiree(Instant.now(clock))) {
            journaliserRefus(id, ACTION_SESSION_EXPIREE, "Session expiree.");
            throw new AccesRefuseException("Votre session a expire. Reconnectez-vous.");
        }
        Utilisateur courant = utilisateurRepository.findById(id).orElseThrow(() -> {
            journaliserRefus(null, ACTION_SESSION_REFUSEE, "Compte introuvable.");
            return new AccesRefuseException("Votre session n'est plus valide. Reconnectez-vous.");
        });
        if (!courant.actif()) {
            journaliserRefus(id, ACTION_SESSION_REFUSEE, "Compte desactive.");
            throw new AccesRefuseException("Votre compte a ete desactive.");
        }
        if (!Objects.equals(courant.motDePasseHash(), session.utilisateur().motDePasseHash())) {
            journaliserRefus(id, ACTION_SESSION_REFUSEE, "Mot de passe reinitialise.");
            throw new AccesRefuseException("Votre session n'est plus valide. Reconnectez-vous.");
        }
        if (exigerAdministrateur && !courant.role().estAdministrateur()) {
            journaliserRefus(id, ACTION_SESSION_REFUSEE, "Role insuffisant.");
            throw new AccesRefuseException(MESSAGE_ADMIN);
        }
        if (courant.role() != session.role()) {
            journaliserRefus(id, ACTION_SESSION_REFUSEE, "Role modifie depuis l'ouverture.");
            throw new AccesRefuseException("Votre session n'est plus valide. Reconnectez-vous.");
        }
        return courant;
    }

    private void journaliserRefus(@Nullable Long utilisateurId, String action, String description) {
        auditService.journaliser(utilisateurId, action, ENTITE, utilisateurId, null, null, description);
    }
}

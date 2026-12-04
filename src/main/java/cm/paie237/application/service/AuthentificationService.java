package cm.paie237.application.service;

import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Authentification par login et mot de passe, avec verrouillage temporaire apres cinq
 * echecs. Les messages d'erreur ne distinguent pas un login inconnu d'un mauvais mot de
 * passe.
 */
public final class AuthentificationService {

    public static final int MAX_TENTATIVES = 5;
    public static final Duration DUREE_VERROUILLAGE = Duration.ofMinutes(15);
    private static final String MESSAGE_GENERIQUE = "Identifiants invalides.";

    private final UtilisateurRepository utilisateurRepository;
    private final MotDePasseHasher hasher;
    private final AuditService auditService;
    private final Clock clock;

    public AuthentificationService(
            UtilisateurRepository utilisateurRepository, MotDePasseHasher hasher, AuditService auditService) {
        this(utilisateurRepository, hasher, auditService, Clock.system(ZoneId.systemDefault()));
    }

    public AuthentificationService(
            UtilisateurRepository utilisateurRepository,
            MotDePasseHasher hasher,
            AuditService auditService,
            Clock clock) {
        this.utilisateurRepository = utilisateurRepository;
        this.hasher = hasher;
        this.auditService = auditService;
        this.clock = clock;
    }

    public Session connecter(String login, String motDePasse) {
        if (login == null || login.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        Utilisateur utilisateur = utilisateurRepository
                .findByLogin(login.trim())
                .orElseThrow(() -> new AuthentificationException(MESSAGE_GENERIQUE));

        if (!utilisateur.actif()) {
            auditService.journaliser(
                    utilisateur.id(),
                    "CONNEXION_REFUSEE",
                    "UTILISATEUR",
                    utilisateur.id(),
                    null,
                    null,
                    "Compte inactif.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        LocalDateTime maintenant = LocalDateTime.now(clock);
        Utilisateur courant = utilisateur;
        if (courant.verrouilleJusqua() != null && !courant.estVerrouille(maintenant)) {
            courant = courant.avecVerrouillageExpire();
        }

        if (courant.estVerrouille(maintenant)) {
            auditService.journaliser(
                    courant.id(),
                    "CONNEXION_REFUSEE",
                    "UTILISATEUR",
                    courant.id(),
                    null,
                    null,
                    "Compte temporairement verrouille.");
            throw new AuthentificationException("Compte temporairement verrouille. Reessayez dans quelques minutes.");
        }

        boolean motDePasseValide;
        try {
            motDePasseValide = hasher.verifier(motDePasse, courant.motDePasseHash());
        } catch (RuntimeException ex) {
            motDePasseValide = false;
        }

        if (!motDePasseValide) {
            Utilisateur apresEchec = courant.avecEchec(maintenant, MAX_TENTATIVES, DUREE_VERROUILLAGE);
            long id = Objects.requireNonNull(courant.id(), "Identifiant utilisateur manquant.");
            utilisateurRepository.enregistrerTentativeEchouee(
                    id, apresEchec.tentatives(), apresEchec.verrouilleJusqua());
            auditService.journaliser(
                    courant.id(),
                    "ECHEC_CONNEXION",
                    "UTILISATEUR",
                    courant.id(),
                    null,
                    null,
                    "Mot de passe incorrect.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        long id = Objects.requireNonNull(courant.id(), "Identifiant utilisateur manquant.");
        if (!utilisateurRepository.enregistrerConnexionReussie(id, maintenant)) {
            auditService.journaliser(
                    id, "CONNEXION_REFUSEE", "UTILISATEUR", id, null, null, "Compte desactive pendant la connexion.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }
        Utilisateur apresSucces = courant.avecSucces(maintenant);
        Session session = new Session(apresSucces, Instant.now(clock));
        auditService.journaliser(
                session, "CONNEXION", "UTILISATEUR", apresSucces.id(), null, null, "Connexion reussie.");
        return session;
    }

    public void deconnecter(Session session) {
        if (session != null) {
            auditService.journaliser(
                    session, "DECONNEXION", "UTILISATEUR", session.utilisateurId(), null, null, "Deconnexion.");
        }
    }
}

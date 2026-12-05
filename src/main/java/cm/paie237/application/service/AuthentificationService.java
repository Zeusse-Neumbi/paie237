package cm.paie237.application.service;

import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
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
 *
 * <p>La connexion reussie relit le compte dans la transaction finale : le role, le hash et
 * l'activation utilises pour construire la session sont ceux de la base au moment de
 * l'ecriture. Une reinitialisation ou une desactivation concurrente ne peut donc pas
 * laisser passer une session obsolete. Le compteur d'echecs est incremente atomiquement,
 * sous condition du hash verifie, pour que des tentatives paralleles ne contournent pas le
 * verrouillage et qu'un echec calcule avant une reinitialisation ne reverrouille pas le
 * compte.</p>
 */
public final class AuthentificationService {

    public static final int MAX_TENTATIVES = 5;
    public static final Duration DUREE_VERROUILLAGE = Duration.ofMinutes(15);
    private static final String MESSAGE_GENERIQUE = "Identifiants invalides.";
    private static final String MESSAGE_VERROUILLE =
            "Compte temporairement verrouille. Reessayez dans quelques minutes.";

    private final UtilisateurRepository utilisateurRepository;
    private final MotDePasseHasher hasher;
    private final AuditService auditService;
    private final GestionnaireTransaction gestionnaireTransaction;
    private final Clock clock;

    public AuthentificationService(
            UtilisateurRepository utilisateurRepository,
            MotDePasseHasher hasher,
            AuditService auditService,
            GestionnaireTransaction gestionnaireTransaction) {
        this(
                utilisateurRepository,
                hasher,
                auditService,
                gestionnaireTransaction,
                Clock.system(ZoneId.systemDefault()));
    }

    public AuthentificationService(
            UtilisateurRepository utilisateurRepository,
            MotDePasseHasher hasher,
            AuditService auditService,
            GestionnaireTransaction gestionnaireTransaction,
            Clock clock) {
        this.utilisateurRepository = utilisateurRepository;
        this.hasher = hasher;
        this.auditService = auditService;
        this.gestionnaireTransaction = gestionnaireTransaction;
        this.clock = clock;
    }

    public Session connecter(String login, String motDePasse) {
        if (login == null || login.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            auditService.journaliser(
                    (Long) null,
                    "ECHEC_CONNEXION",
                    "UTILISATEUR",
                    null,
                    null,
                    null,
                    "Tentative de connexion invalide.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        Utilisateur lu = utilisateurRepository.findByLogin(login.trim()).orElse(null);
        if (lu == null) {
            auditService.journaliser(
                    (Long) null,
                    "ECHEC_CONNEXION",
                    "UTILISATEUR",
                    null,
                    null,
                    null,
                    "Tentative de connexion invalide.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        if (!lu.actif()) {
            auditService.journaliser(
                    lu.id(), "CONNEXION_REFUSEE", "UTILISATEUR", lu.id(), null, null, "Compte inactif.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        LocalDateTime maintenant = LocalDateTime.now(clock);
        if (lu.estVerrouille(maintenant)) {
            auditService.journaliser(
                    lu.id(),
                    "CONNEXION_REFUSEE",
                    "UTILISATEUR",
                    lu.id(),
                    null,
                    null,
                    "Compte temporairement verrouille.");
            throw new AuthentificationException(MESSAGE_VERROUILLE);
        }

        boolean motDePasseValide;
        try {
            motDePasseValide = hasher.verifier(motDePasse, lu.motDePasseHash());
        } catch (RuntimeException ex) {
            motDePasseValide = false;
        }

        long id = Objects.requireNonNull(lu.id(), "Identifiant utilisateur manquant.");
        if (!motDePasseValide) {
            enregistrerEchec(id, lu.motDePasseHash(), maintenant);
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        return gestionnaireTransaction.executer(() -> ouvrirSession(id, lu.motDePasseHash()));
    }

    private void enregistrerEchec(long id, String hashVerifie, LocalDateTime maintenant) {
        utilisateurRepository.enregistrerTentativeEchouee(
                id, maintenant, MAX_TENTATIVES, DUREE_VERROUILLAGE, hashVerifie);
        auditService.journaliser(id, "ECHEC_CONNEXION", "UTILISATEUR", id, null, null, "Mot de passe incorrect.");
    }

    private Session ouvrirSession(long id, String hashVerifie) {
        Utilisateur frais =
                utilisateurRepository.findById(id).orElseThrow(() -> new AuthentificationException(MESSAGE_GENERIQUE));
        if (!frais.actif()) {
            auditService.journaliser(
                    id, "CONNEXION_REFUSEE", "UTILISATEUR", id, null, null, "Compte desactive pendant la connexion.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }
        LocalDateTime maintenant = LocalDateTime.now(clock);
        if (frais.estVerrouille(maintenant)) {
            auditService.journaliser(
                    id, "CONNEXION_REFUSEE", "UTILISATEUR", id, null, null, "Compte verrouille pendant la connexion.");
            throw new AuthentificationException(MESSAGE_VERROUILLE);
        }
        if (!Objects.equals(frais.motDePasseHash(), hashVerifie)
                || !utilisateurRepository.enregistrerConnexionReussie(id, maintenant, hashVerifie)) {
            auditService.journaliser(
                    id,
                    "CONNEXION_REFUSEE",
                    "UTILISATEUR",
                    id,
                    null,
                    null,
                    "Mot de passe reinitialise ou compte modifie pendant la connexion.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        Utilisateur apres =
                utilisateurRepository.findById(id).orElseThrow(() -> new AuthentificationException(MESSAGE_GENERIQUE));
        if (!apres.actif() || !Objects.equals(apres.motDePasseHash(), hashVerifie)) {
            auditService.journaliser(
                    id, "CONNEXION_REFUSEE", "UTILISATEUR", id, null, null, "Compte modifie pendant la connexion.");
            throw new AuthentificationException(MESSAGE_GENERIQUE);
        }

        Instant ouverture = Instant.now(clock);
        Session session = new Session(apres, ouverture, ouverture.plus(Session.DUREE_VIE));
        auditService.journaliser(session, "CONNEXION", "UTILISATEUR", apres.id(), null, null, "Connexion reussie.");
        return session;
    }

    public void deconnecter(Session session) {
        if (session != null) {
            auditService.journaliser(
                    session, "DECONNEXION", "UTILISATEUR", session.utilisateurId(), null, null, "Deconnexion.");
        }
    }
}

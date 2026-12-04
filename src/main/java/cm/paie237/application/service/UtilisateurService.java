package cm.paie237.application.service;

import cm.paie237.application.dto.NouvelUtilisateurDto;
import cm.paie237.application.dto.UtilisateurDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.Session;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage d'administration des comptes : creation, consultation, modification,
 * changement de role, activation et reinitialisation de mot de passe.
 *
 * <p>Chaque operation est reservee a un administrateur actif. Le role est relu en base a
 * chaque appel pour qu'une session devenue obsolete ne conserve pas ses privileges. Les
 * operations sensibles alimentent le journal d'audit ; aucun mot de passe ni hash n'y est
 * ecrit.</p>
 */
public final class UtilisateurService {

    private static final String MESSAGE_ADMIN = "Seul un administrateur actif peut gerer les utilisateurs.";
    private static final String ENTITE = "UTILISATEUR";

    private final UtilisateurRepository utilisateurRepository;
    private final MotDePasseHasher hasher;
    private final AuditService auditService;

    public UtilisateurService(
            UtilisateurRepository utilisateurRepository, MotDePasseHasher hasher, AuditService auditService) {
        this.utilisateurRepository = utilisateurRepository;
        this.hasher = hasher;
        this.auditService = auditService;
    }

    public UtilisateurDto creer(NouvelUtilisateurDto dto, @Nullable Session session) {
        verifierAdministrateur(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de l'utilisateur sont obligatoires.");
        }
        String login = normaliser(dto.login(), "Le login est obligatoire.");
        String nomComplet = normaliser(dto.nomComplet(), "Le nom complet est obligatoire.");
        if (dto.role() == null) {
            throw new DonneesInvalidesException("Le role est obligatoire.");
        }
        validerMotDePasse(dto.motDePasse());
        verifierLoginDisponible(login, null);

        Utilisateur utilisateur = new Utilisateur(
                null, login, hasher.hacher(dto.motDePasse()), nomComplet, dto.role(), true, 0, null, null);
        Utilisateur enregistre = utilisateurRepository.save(utilisateur);
        long id = Objects.requireNonNull(enregistre.id(), "Identifiant utilisateur manquant apres enregistrement.");
        auditService.journaliser(
                session,
                "CREATION_UTILISATEUR",
                ENTITE,
                id,
                null,
                login + " (" + dto.role().name() + ")",
                "Creation de l'utilisateur " + login + ".");
        return UtilisateurDto.depuis(enregistre);
    }

    public List<UtilisateurDto> lister(@Nullable Session session) {
        verifierAdministrateur(session);
        return utilisateurRepository.findAll().stream()
                .map(UtilisateurDto::depuis)
                .toList();
    }

    public UtilisateurDto trouver(long id, @Nullable Session session) {
        verifierAdministrateur(session);
        return UtilisateurDto.depuis(charger(id));
    }

    public UtilisateurDto modifier(long id, String login, String nomComplet, @Nullable Session session) {
        verifierAdministrateur(session);
        Utilisateur cible = charger(id);
        String loginNormalise = normaliser(login, "Le login est obligatoire.");
        String nomNormalise = normaliser(nomComplet, "Le nom complet est obligatoire.");
        verifierLoginDisponible(loginNormalise, id);

        Utilisateur modifie = cible.avecIdentite(loginNormalise, nomNormalise);
        utilisateurRepository.save(modifie);
        auditService.journaliser(
                session,
                "MODIFICATION_UTILISATEUR",
                ENTITE,
                id,
                cible.login() + " / " + cible.nomComplet(),
                modifie.login() + " / " + modifie.nomComplet(),
                "Modification de l'utilisateur " + modifie.login() + ".");
        return UtilisateurDto.depuis(modifie);
    }

    public UtilisateurDto changerRole(long id, Role role, @Nullable Session session) {
        verifierAdministrateur(session);
        if (role == null) {
            throw new DonneesInvalidesException("Le role est obligatoire.");
        }
        Utilisateur cible = charger(id);
        if (cible.role() == role) {
            return UtilisateurDto.depuis(cible);
        }
        verifierDernierAdministrateurActif(cible);
        Utilisateur modifie = cible.avecRole(role);
        utilisateurRepository.save(modifie);
        auditService.journaliser(
                session,
                "CHANGEMENT_ROLE",
                ENTITE,
                id,
                cible.role().name(),
                modifie.role().name(),
                "Changement de role de l'utilisateur " + cible.login() + ".");
        return UtilisateurDto.depuis(modifie);
    }

    public UtilisateurDto activer(long id, @Nullable Session session) {
        return changerActivation(id, true, session);
    }

    public UtilisateurDto desactiver(long id, @Nullable Session session) {
        return changerActivation(id, false, session);
    }

    public void reinitialiserMotDePasse(long id, String nouveauMotDePasse, @Nullable Session session) {
        verifierAdministrateur(session);
        Utilisateur cible = charger(id);
        validerMotDePasse(nouveauMotDePasse);
        Utilisateur modifie = cible.avecMotDePasseReinitialise(hasher.hacher(nouveauMotDePasse));
        utilisateurRepository.save(modifie);
        auditService.journaliser(
                session,
                "REINITIALISATION_MOT_DE_PASSE",
                ENTITE,
                id,
                null,
                null,
                "Reinitialisation du mot de passe de l'utilisateur " + cible.login() + ".");
    }

    private UtilisateurDto changerActivation(long id, boolean actif, @Nullable Session session) {
        verifierAdministrateur(session);
        Utilisateur cible = charger(id);
        if (cible.actif() == actif) {
            return UtilisateurDto.depuis(cible);
        }
        if (!actif) {
            verifierDernierAdministrateurActif(cible);
        }
        Utilisateur modifie = cible.avecActivation(actif);
        utilisateurRepository.save(modifie);
        auditService.journaliser(
                session,
                actif ? "ACTIVATION_UTILISATEUR" : "DESACTIVATION_UTILISATEUR",
                ENTITE,
                id,
                actif ? "INACTIF" : "ACTIF",
                actif ? "ACTIF" : "INACTIF",
                (actif ? "Activation" : "Desactivation") + " de l'utilisateur " + cible.login() + ".");
        return UtilisateurDto.depuis(modifie);
    }

    /**
     * Relit le compte de la session en base : un compte desactive ou retrograde ne peut
     * plus administrer les utilisateurs, meme si sa session en memoire est obsolete.
     */
    private void verifierAdministrateur(@Nullable Session session) {
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte pour gerer les utilisateurs.");
        }
        Long idSession = session.utilisateurId();
        if (idSession == null) {
            throw new AccesRefuseException(MESSAGE_ADMIN);
        }
        Utilisateur courant =
                utilisateurRepository.findById(idSession).orElseThrow(() -> new AccesRefuseException(MESSAGE_ADMIN));
        if (!courant.actif() || !courant.role().estAdministrateur()) {
            throw new AccesRefuseException(MESSAGE_ADMIN);
        }
    }

    private Utilisateur charger(long id) {
        return utilisateurRepository
                .findById(id)
                .orElseThrow(() -> new DonneesInvalidesException("Utilisateur introuvable."));
    }

    private void verifierLoginDisponible(String login, @Nullable Long idCourant) {
        Optional<Utilisateur> existant = utilisateurRepository.findByLogin(login);
        if (existant.isPresent() && !Objects.equals(existant.get().id(), idCourant)) {
            throw new DonneesInvalidesException("Le login " + login + " est deja utilise.");
        }
    }

    /**
     * Empeche de supprimer le dernier administrateur actif en le desactivant ou en le
     * retrogradant : l'application resterait sans personne capable d'administrer.
     */
    private void verifierDernierAdministrateurActif(Utilisateur cible) {
        if (!cible.actif() || !cible.role().estAdministrateur()) {
            return;
        }
        long administrateursActifs = utilisateurRepository.findAll().stream()
                .filter(utilisateur -> utilisateur.actif() && utilisateur.role().estAdministrateur())
                .count();
        if (administrateursActifs <= 1) {
            throw new RegleMetierException("Impossible de retirer le dernier administrateur actif.");
        }
    }

    private static String normaliser(@Nullable String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new DonneesInvalidesException(message);
        }
        return valeur.trim();
    }

    /** Seule la presence d'un mot de passe est verifiee ici ; la politique releve de #37. */
    private static void validerMotDePasse(@Nullable String motDePasse) {
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new DonneesInvalidesException("Le mot de passe est obligatoire.");
        }
    }
}

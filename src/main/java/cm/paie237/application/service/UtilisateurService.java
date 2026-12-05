package cm.paie237.application.service;

import cm.paie237.application.dto.NouvelUtilisateurDto;
import cm.paie237.application.dto.UtilisateurDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.PolitiqueMotDePasse;
import cm.paie237.domain.security.Session;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage d'administration des comptes : creation, consultation, modification,
 * changement de role, activation et reinitialisation de mot de passe.
 *
 * <p>Chaque operation est reservee a un administrateur actif. Le controle passe par
 * {@link SessionService}, qui revalide l'expiration, l'activation, le role courant et
 * l'absence de reinitialisation depuis l'ouverture. Pour les mutations, cette
 * revalidation, la mutation ciblee et son entree d'audit sont validees ensemble : un echec
 * d'audit annule la mutation. Les mises a jour ne touchent que les colonnes visees, jamais
 * une ligne complete chargee avant un hachage BCrypt.</p>
 */
public final class UtilisateurService {

    private static final String ENTITE = "UTILISATEUR";

    private final UtilisateurRepository utilisateurRepository;
    private final MotDePasseHasher hasher;
    private final AuditService auditService;
    private final GestionnaireTransaction gestionnaireTransaction;
    private final SessionService sessionService;

    public UtilisateurService(
            UtilisateurRepository utilisateurRepository,
            MotDePasseHasher hasher,
            AuditService auditService,
            GestionnaireTransaction gestionnaireTransaction,
            SessionService sessionService) {
        this.utilisateurRepository = utilisateurRepository;
        this.hasher = hasher;
        this.auditService = auditService;
        this.gestionnaireTransaction = gestionnaireTransaction;
        this.sessionService = sessionService;
    }

    public UtilisateurDto creer(NouvelUtilisateurDto dto, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de l'utilisateur sont obligatoires.");
        }
        String login = normaliser(dto.login(), "Le login est obligatoire.");
        String nomComplet = normaliser(dto.nomComplet(), "Le nom complet est obligatoire.");
        if (dto.role() == null) {
            throw new DonneesInvalidesException("Le role est obligatoire.");
        }
        PolitiqueMotDePasse.verifier(dto.motDePasse());
        verifierLoginDisponible(login, null);
        String hash = hasher.hacher(dto.motDePasse());

        return gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            verifierLoginDisponible(login, null);
            Utilisateur utilisateur = new Utilisateur(null, login, hash, nomComplet, dto.role(), true, 0, null, null);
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
        });
    }

    public List<UtilisateurDto> lister(@Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        return utilisateurRepository.findAll().stream()
                .map(UtilisateurDto::depuis)
                .toList();
    }

    public UtilisateurDto trouver(long id, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        return UtilisateurDto.depuis(charger(id));
    }

    public UtilisateurDto modifier(long id, String login, String nomComplet, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        return gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            Utilisateur cible = charger(id);
            String loginNormalise = normaliser(login, "Le login est obligatoire.");
            String nomNormalise = normaliser(nomComplet, "Le nom complet est obligatoire.");
            verifierLoginDisponible(loginNormalise, id);
            utilisateurRepository.modifierIdentite(id, loginNormalise, nomNormalise);
            Utilisateur modifie = charger(id);
            auditService.journaliser(
                    session,
                    "MODIFICATION_UTILISATEUR",
                    ENTITE,
                    id,
                    cible.login() + " / " + cible.nomComplet(),
                    modifie.login() + " / " + modifie.nomComplet(),
                    "Modification de l'utilisateur " + modifie.login() + ".");
            return UtilisateurDto.depuis(modifie);
        });
    }

    public UtilisateurDto changerRole(long id, Role role, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        return gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            if (role == null) {
                throw new DonneesInvalidesException("Le role est obligatoire.");
            }
            Utilisateur cible = charger(id);
            if (cible.role() == role) {
                return UtilisateurDto.depuis(cible);
            }
            if (cible.actif() && cible.role().estAdministrateur() && !role.estAdministrateur()) {
                if (!utilisateurRepository.retrograderSaufDernierAdministrateur(id, role)) {
                    throw dernierAdministrateurException();
                }
            } else {
                utilisateurRepository.changerRole(id, role);
            }
            Utilisateur modifie = charger(id);
            auditService.journaliser(
                    session,
                    "CHANGEMENT_ROLE",
                    ENTITE,
                    id,
                    cible.role().name(),
                    modifie.role().name(),
                    "Changement de role de l'utilisateur " + cible.login() + ".");
            return UtilisateurDto.depuis(modifie);
        });
    }

    public UtilisateurDto activer(long id, @Nullable Session session) {
        return changerActivation(id, true, session);
    }

    public UtilisateurDto desactiver(long id, @Nullable Session session) {
        return changerActivation(id, false, session);
    }

    public void reinitialiserMotDePasse(long id, String nouveauMotDePasse, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        charger(id);
        PolitiqueMotDePasse.verifier(nouveauMotDePasse);
        String hash = hasher.hacher(nouveauMotDePasse);

        gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            Utilisateur cible = charger(id);
            utilisateurRepository.reinitialiserMotDePasse(id, hash);
            auditService.journaliser(
                    session,
                    "REINITIALISATION_MOT_DE_PASSE",
                    ENTITE,
                    id,
                    null,
                    null,
                    "Reinitialisation du mot de passe de l'utilisateur " + cible.login() + ".");
            return Boolean.TRUE;
        });
    }

    private UtilisateurDto changerActivation(long id, boolean actif, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        return gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            Utilisateur cible = charger(id);
            if (cible.actif() == actif) {
                return UtilisateurDto.depuis(cible);
            }
            if (!actif && cible.role().estAdministrateur()) {
                if (!utilisateurRepository.desactiverSaufDernierAdministrateur(id)) {
                    throw dernierAdministrateurException();
                }
            } else {
                utilisateurRepository.changerActivation(id, actif);
            }
            Utilisateur modifie = charger(id);
            auditService.journaliser(
                    session,
                    actif ? "ACTIVATION_UTILISATEUR" : "DESACTIVATION_UTILISATEUR",
                    ENTITE,
                    id,
                    actif ? "INACTIF" : "ACTIF",
                    actif ? "ACTIF" : "INACTIF",
                    (actif ? "Activation" : "Desactivation") + " de l'utilisateur " + cible.login() + ".");
            return UtilisateurDto.depuis(modifie);
        });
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

    private static RegleMetierException dernierAdministrateurException() {
        return new RegleMetierException("Impossible de retirer le dernier administrateur actif.");
    }

    private static String normaliser(@Nullable String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new DonneesInvalidesException(message);
        }
        return valeur.trim();
    }
}

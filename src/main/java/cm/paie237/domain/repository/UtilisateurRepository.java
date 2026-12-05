package cm.paie237.domain.repository;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Port de persistance des comptes applicatifs. */
public interface UtilisateurRepository {

    Optional<Utilisateur> findById(long id);

    Optional<Utilisateur> findByLogin(String login);

    /** Tous les comptes, tries par login, pour l'administration. */
    List<Utilisateur> findAll();

    Utilisateur save(Utilisateur utilisateur);

    /** Met a jour uniquement le login et le nom complet. */
    void modifierIdentite(long id, String login, String nomComplet);

    /** Met a jour uniquement le role. */
    void changerRole(long id, Role nouveauRole);

    /** Met a jour uniquement le drapeau d'activation. */
    void changerActivation(long id, boolean actif);

    /**
     * Desactive le compte seulement s'il ne s'agit pas du dernier administrateur actif.
     *
     * @return {@code true} si la ligne a ete mise a jour, {@code false} si la garde l'a
     *     refusee
     */
    boolean desactiverSaufDernierAdministrateur(long id);

    /**
     * Retrograde le role seulement si le compte n'est pas le dernier administrateur actif.
     *
     * @return {@code true} si la ligne a ete mise a jour, {@code false} si la garde l'a
     *     refusee
     */
    boolean retrograderSaufDernierAdministrateur(long id, Role nouveauRole);

    /**
     * Reinitialise uniquement le hash, les tentatives et le verrouillage. Le role,
     * l'activation, le login et le nom restent inchanges.
     */
    void reinitialiserMotDePasse(long id, String motDePasseHash);

    /**
     * Incremente atomiquement le compteur d'echecs d'un compte encore actif et pose le
     * verrouillage lorsque le seuil est atteint. L'ecriture n'est acceptee que si le hash
     * verifie est toujours celui du compte : un echec calcule avant une reinitialisation
     * ne peut donc pas reverrouiller le compte apres coup.
     *
     * @param maintenant instant de reference pour l'expiration d'un verrouillage anterior
     * @param maxTentatives seuil de verrouillage
     * @param dureeVerrouillage duree du verrouillage pose au seuil
     * @param hashVerifie hash utilise pour la verification du mot de passe
     * @return {@code true} si le compteur a ete mis a jour
     */
    boolean enregistrerTentativeEchouee(
            long id, LocalDateTime maintenant, int maxTentatives, Duration dureeVerrouillage, String hashVerifie);

    /**
     * Reinitialise atomiquement les tentatives et enregistre la connexion, uniquement si
     * le compte est encore actif, non verrouille et si le hash verifie est toujours celui
     * du compte.
     *
     * @return {@code false} si le compte a ete desactive, verrouille ou si son mot de passe
     *     a ete reinitialise entre la verification et l'ecriture
     */
    boolean enregistrerConnexionReussie(long id, LocalDateTime derniereConnexion, String hashVerifie);
}

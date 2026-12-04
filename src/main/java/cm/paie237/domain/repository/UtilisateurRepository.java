package cm.paie237.domain.repository;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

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
     * Met a jour uniquement les tentatives et le verrouillage d'un compte encore actif.
     * Aucune autre colonne n'est reecrite.
     */
    void enregistrerTentativeEchouee(long id, int tentatives, @Nullable LocalDateTime verrouilleJusqua);

    /**
     * Met a jour uniquement la date de connexion, les tentatives et le verrouillage d'un
     * compte encore actif.
     *
     * @return {@code false} si le compte a ete desactive entre la verification du mot de
     *     passe et l'ecriture
     */
    boolean enregistrerConnexionReussie(long id, LocalDateTime derniereConnexion);
}

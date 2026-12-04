package cm.paie237.domain.repository;

import cm.paie237.domain.model.Utilisateur;
import java.util.List;
import java.util.Optional;

/** Port de persistance des comptes applicatifs. */
public interface UtilisateurRepository {

    Optional<Utilisateur> findById(long id);

    Optional<Utilisateur> findByLogin(String login);

    /** Tous les comptes, tries par login, pour l'administration. */
    List<Utilisateur> findAll();

    Utilisateur save(Utilisateur utilisateur);
}

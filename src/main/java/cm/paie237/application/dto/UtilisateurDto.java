package cm.paie237.application.dto;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Vue d'un compte applicatif destinee a l'interface d'administration.
 *
 * <p>Le hash du mot de passe n'est jamais transporte par ce DTO.</p>
 */
public record UtilisateurDto(
        @Nullable Long id,
        String login,
        String nomComplet,
        Role role,
        boolean actif,
        int tentatives,
        @Nullable LocalDateTime verrouilleJusqua,
        @Nullable LocalDateTime derniereConnexion) {

    public static UtilisateurDto depuis(Utilisateur utilisateur) {
        return new UtilisateurDto(
                utilisateur.id(),
                utilisateur.login(),
                utilisateur.nomComplet(),
                utilisateur.role(),
                utilisateur.actif(),
                utilisateur.tentatives(),
                utilisateur.verrouilleJusqua(),
                utilisateur.derniereConnexion());
    }

    public boolean estAdministrateur() {
        return role.estAdministrateur();
    }
}

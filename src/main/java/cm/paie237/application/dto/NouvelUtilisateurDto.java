package cm.paie237.application.dto;

import cm.paie237.domain.model.Role;

/**
 * Donnees de creation d'un compte applicatif.
 *
 * <p>Le mot de passe en clair ne doit jamais etre journalise ni conserve au-dela du
 * hachage. Sa representation textuelle le masque.</p>
 */
public record NouvelUtilisateurDto(String login, String nomComplet, String motDePasse, Role role) {

    /** Masque le mot de passe pour eviter une fuite via un log accidentel. */
    @Override
    public String toString() {
        return "NouvelUtilisateurDto[login=" + login + ", nomComplet=" + nomComplet + ", motDePasse=***, role=" + role
                + "]";
    }
}

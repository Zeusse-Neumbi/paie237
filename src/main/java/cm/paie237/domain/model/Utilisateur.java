package cm.paie237.domain.model;

import java.time.LocalDateTime;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Compte applicatif et etat de verrouillage apres echecs de connexion. */
public record Utilisateur(
        @Nullable Long id,
        String login,
        String motDePasseHash,
        String nomComplet,
        Role role,
        boolean actif,
        int tentatives,
        @Nullable LocalDateTime verrouilleJusqua,
        @Nullable LocalDateTime derniereConnexion) {

    public Utilisateur {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Le login est obligatoire.");
        }
        if (motDePasseHash == null || motDePasseHash.isBlank()) {
            throw new IllegalArgumentException("Le hash du mot de passe est obligatoire.");
        }
        if (nomComplet == null || nomComplet.isBlank()) {
            throw new IllegalArgumentException("Le nom complet est obligatoire.");
        }
        Objects.requireNonNull(role, "Le role est obligatoire.");
        if (tentatives < 0) {
            throw new IllegalArgumentException("Le nombre de tentatives ne peut pas etre negatif.");
        }
        login = login.trim();
        nomComplet = nomComplet.trim();
    }

    public boolean estVerrouille(LocalDateTime maintenant) {
        return verrouilleJusqua != null && verrouilleJusqua.isAfter(maintenant);
    }

    public Utilisateur avecId(long nouvelId) {
        return new Utilisateur(
                nouvelId,
                login,
                motDePasseHash,
                nomComplet,
                role,
                actif,
                tentatives,
                verrouilleJusqua,
                derniereConnexion);
    }

    public Utilisateur avecEchec(LocalDateTime maintenant, int maxTentatives, java.time.Duration dureeVerrouillage) {
        int nouvellesTentatives = tentatives + 1;
        LocalDateTime verrouillage =
                nouvellesTentatives >= maxTentatives ? maintenant.plus(dureeVerrouillage) : verrouilleJusqua;
        return new Utilisateur(
                id,
                login,
                motDePasseHash,
                nomComplet,
                role,
                actif,
                nouvellesTentatives,
                verrouillage,
                derniereConnexion);
    }

    public Utilisateur avecSucces(LocalDateTime maintenant) {
        return new Utilisateur(id, login, motDePasseHash, nomComplet, role, actif, 0, null, maintenant);
    }

    public Utilisateur avecVerrouillageExpire() {
        return new Utilisateur(id, login, motDePasseHash, nomComplet, role, actif, 0, null, derniereConnexion);
    }

    /** Change le login et le nom complet sans toucher au mot de passe ni aux verrous. */
    public Utilisateur avecIdentite(String nouveauLogin, String nouveauNomComplet) {
        return new Utilisateur(
                id,
                nouveauLogin,
                motDePasseHash,
                nouveauNomComplet,
                role,
                actif,
                tentatives,
                verrouilleJusqua,
                derniereConnexion);
    }

    /** Change le role du compte. */
    public Utilisateur avecRole(Role nouveauRole) {
        return new Utilisateur(
                id,
                login,
                motDePasseHash,
                nomComplet,
                Objects.requireNonNull(nouveauRole, "Le role est obligatoire."),
                actif,
                tentatives,
                verrouilleJusqua,
                derniereConnexion);
    }

    /** Active ou desactive le compte. */
    public Utilisateur avecActivation(boolean nouveauActif) {
        return new Utilisateur(
                id,
                login,
                motDePasseHash,
                nomComplet,
                role,
                nouveauActif,
                tentatives,
                verrouilleJusqua,
                derniereConnexion);
    }

    /**
     * Remplace le hash apres une reinitialisation et leve le verrouillage de connexion.
     * Le hash fourni ne doit jamais etre journalise.
     */
    public Utilisateur avecMotDePasseReinitialise(String nouveauHash) {
        return new Utilisateur(id, login, nouveauHash, nomComplet, role, actif, 0, null, derniereConnexion);
    }

    /** Representation sure : le hash du mot de passe n'est jamais expose. */
    @Override
    public String toString() {
        return "Utilisateur[id=" + id + ", login=" + login + ", nomComplet=" + nomComplet + ", role=" + role
                + ", actif=" + actif + "]";
    }
}

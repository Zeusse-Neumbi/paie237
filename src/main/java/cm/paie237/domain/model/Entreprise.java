package cm.paie237.domain.model;

/** Identite de l'employeur, utilisee dans l'en-tete des bulletins. */
public record Entreprise(
        Long id,
        String nom,
        String adresse,
        String ville,
        String telephone,
        String email,
        String numContribuable,
        String numCnps
) {

    public Entreprise {
        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le nom de l'entreprise est obligatoire.");
        }
        nom = nom.trim();
    }
}

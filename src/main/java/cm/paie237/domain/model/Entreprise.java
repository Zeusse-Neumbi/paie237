package cm.paie237.domain.model;

import org.jspecify.annotations.Nullable;

/** Identite de l'employeur, utilisee dans l'en-tete des bulletins. */
public record Entreprise(
        @Nullable Long id,
        String nom,
        @Nullable String adresse,
        @Nullable String ville,
        @Nullable String telephone,
        @Nullable String email,
        @Nullable String numContribuable,
        @Nullable String numCnps) {

    public Entreprise {
        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le nom de l'entreprise est obligatoire.");
        }
        nom = nom.trim();
    }
}

package cm.paie237.application.dto;

import cm.paie237.domain.model.Entreprise;
import org.jspecify.annotations.Nullable;

/** Identite de l'employeur affichee dans le shell. */
public record EntrepriseDto(String nom, @Nullable String ville) {

    public static EntrepriseDto depuis(Entreprise entreprise) {
        return new EntrepriseDto(entreprise.nom(), entreprise.ville());
    }
}

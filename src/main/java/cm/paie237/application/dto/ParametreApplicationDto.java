package cm.paie237.application.dto;

import cm.paie237.domain.calculation.ParametreApplicationReference;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Parametre applicatif non versionne, affiche en lecture seule. */
public record ParametreApplicationDto(
        String cle, String valeur, @Nullable String description) {

    public ParametreApplicationDto {
        Objects.requireNonNull(cle, "La cle est obligatoire.");
        Objects.requireNonNull(valeur, "La valeur est obligatoire.");
    }

    public static ParametreApplicationDto depuis(ParametreApplicationReference parametre) {
        return new ParametreApplicationDto(parametre.cle(), parametre.valeur(), parametre.description());
    }
}

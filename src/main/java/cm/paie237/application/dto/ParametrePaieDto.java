package cm.paie237.application.dto;

import cm.paie237.domain.calculation.AssiettePaie;
import cm.paie237.domain.calculation.ParametrePaie;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Vue d'un parametre de paie versionne, en lecture seule dans l'interface. */
public record ParametrePaieDto(
        String code,
        String libelle,
        AssiettePaie assiette,
        BigDecimal tauxSalarie,
        BigDecimal tauxPatronal,
        @Nullable BigDecimal plafond,
        boolean utilisePlafond) {

    public ParametrePaieDto {
        Objects.requireNonNull(code, "Le code du parametre est obligatoire.");
        Objects.requireNonNull(libelle, "Le libelle du parametre est obligatoire.");
        Objects.requireNonNull(assiette, "L'assiette du parametre est obligatoire.");
        Objects.requireNonNull(tauxSalarie, "Le taux salarie est obligatoire.");
        Objects.requireNonNull(tauxPatronal, "Le taux patronal est obligatoire.");
    }

    public static ParametrePaieDto depuis(ParametrePaie parametre) {
        return new ParametrePaieDto(
                parametre.code(),
                parametre.libelle(),
                parametre.assiette(),
                parametre.tauxSalarie(),
                parametre.tauxPatronal(),
                parametre.plafond(),
                parametre.utilisePlafond());
    }
}

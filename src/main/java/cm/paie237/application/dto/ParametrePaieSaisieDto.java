package cm.paie237.application.dto;

import cm.paie237.domain.calculation.AssiettePaie;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** Saisie d'un parametre pour une nouvelle version du referentiel. */
public record ParametrePaieSaisieDto(
        @Nullable String code,
        @Nullable String libelle,
        @Nullable AssiettePaie assiette,
        @Nullable BigDecimal tauxSalarie,
        @Nullable BigDecimal tauxPatronal,
        @Nullable BigDecimal plafond) {}

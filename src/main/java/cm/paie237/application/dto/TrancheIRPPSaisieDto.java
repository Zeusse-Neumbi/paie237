package cm.paie237.application.dto;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** Saisie d'une tranche du bareme IRPP pour une nouvelle version. */
public record TrancheIRPPSaisieDto(
        @Nullable BigDecimal borneMin,
        @Nullable BigDecimal borneMax,
        @Nullable BigDecimal taux) {}

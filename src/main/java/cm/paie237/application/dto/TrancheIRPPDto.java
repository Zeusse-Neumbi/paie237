package cm.paie237.application.dto;

import cm.paie237.domain.calculation.TrancheIRPP;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Vue d'une tranche du bareme IRPP versionne. */
public record TrancheIRPPDto(BigDecimal borneMin, @Nullable BigDecimal borneMax, BigDecimal taux) {

    public TrancheIRPPDto {
        Objects.requireNonNull(borneMin, "La borne minimale est obligatoire.");
        Objects.requireNonNull(taux, "Le taux est obligatoire.");
    }

    public static TrancheIRPPDto depuis(TrancheIRPP tranche) {
        return new TrancheIRPPDto(tranche.borneMin(), tranche.borneMax(), tranche.taux());
    }
}

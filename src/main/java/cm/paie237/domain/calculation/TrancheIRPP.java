package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Une tranche du bareme progressif de l'IRPP. */
public record TrancheIRPP(BigDecimal borneMin, @Nullable BigDecimal borneMax, BigDecimal taux) {

    public TrancheIRPP {
        Objects.requireNonNull(borneMin, "La borne minimale est obligatoire.");
        Objects.requireNonNull(taux, "Le taux est obligatoire.");
        if (borneMin.signum() < 0) {
            throw new IllegalArgumentException("La borne minimale ne peut pas etre negative.");
        }
        if (borneMax != null && borneMax.compareTo(borneMin) <= 0) {
            throw new IllegalArgumentException("La borne maximale doit etre superieure a la borne minimale.");
        }
        if (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Le taux doit etre compris entre 0 et 1.");
        }
    }

    /** Part du revenu comprise dans cette tranche. */
    public BigDecimal baseImposable(@Nullable BigDecimal revenu) {
        if (revenu == null || revenu.compareTo(borneMin) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal plafond = borneMax == null ? revenu : revenu.min(borneMax);
        return plafond.subtract(borneMin).max(BigDecimal.ZERO);
    }

    /** Impot theorique de cette tranche, avec quatre decimales. */
    public BigDecimal impot(@Nullable BigDecimal revenu) {
        return ArrondiMonetaire.appliquerTaux(baseImposable(revenu), taux);
    }
}

package cm.paie237.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Ligne figee d'un bulletin : la base, le taux et le montant sont conserves. */
public record LigneBulletin(
        String codeRubrique,
        String libelle,
        SensLigne sens,
        BigDecimal base,
        @Nullable BigDecimal taux,
        BigDecimal montant,
        int ordre) {

    public LigneBulletin {
        if (codeRubrique == null || codeRubrique.isBlank()) {
            throw new IllegalArgumentException("Le code de rubrique est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle de la ligne est obligatoire.");
        }
        Objects.requireNonNull(sens, "Le sens de la ligne est obligatoire.");
        if (sens == SensLigne.INFORMATION) {
            throw new IllegalArgumentException("Une ligne de bulletin doit etre un gain ou une retenue.");
        }
        base = base == null ? BigDecimal.ZERO : base;
        montant = montant == null ? BigDecimal.ZERO : montant;
        if (base.signum() < 0 || montant.signum() < 0) {
            throw new IllegalArgumentException("La base et le montant doivent etre positifs ou nuls.");
        }
    }
}

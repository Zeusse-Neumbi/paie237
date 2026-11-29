package cm.paie237.domain.calculation;

import cm.paie237.domain.model.SensLigne;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Ligne calculee avant figement dans un bulletin. */
public record LigneCalculee(
        String code,
        String libelle,
        SensLigne sens,
        @Nullable BigDecimal base,
        @Nullable BigDecimal taux,
        BigDecimal montant,
        int ordre) {

    public LigneCalculee {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Le code de la ligne est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle de la ligne est obligatoire.");
        }
        Objects.requireNonNull(sens, "Le sens de la ligne est obligatoire.");
        Objects.requireNonNull(montant, "Le montant de la ligne est obligatoire.");
        if (base != null && base.signum() < 0) {
            throw new IllegalArgumentException("La base ne peut pas etre negative.");
        }
        if (montant.signum() < 0) {
            throw new IllegalArgumentException("Le montant ne peut pas etre negatif.");
        }
    }

    public LigneCalculee avecMontant(BigDecimal nouveauMontant) {
        return new LigneCalculee(code, libelle, sens, base, taux, nouveauMontant, ordre);
    }
}

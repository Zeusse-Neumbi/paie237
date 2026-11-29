package cm.paie237.domain.model;

import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Rubrique de paie : comportement fiscal et social d'une ligne de bulletin.
 */
public record Rubrique(
        @Nullable Long id,
        String code,
        String libelle,
        TypeRubrique type,
        boolean imposable,
        boolean soumisCnps,
        boolean soumisCfc,
        boolean multiple,
        int ordre,
        boolean actif) {

    public Rubrique {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Le code de rubrique est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle de rubrique est obligatoire.");
        }
        Objects.requireNonNull(type, "Le type de rubrique est obligatoire.");
        code = code.trim().toUpperCase(Locale.ROOT);
    }

    public boolean estGain() {
        return type == TypeRubrique.GAIN;
    }

    public boolean estRetenue() {
        return type == TypeRubrique.RETENUE;
    }
}

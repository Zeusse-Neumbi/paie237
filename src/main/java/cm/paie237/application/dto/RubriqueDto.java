package cm.paie237.application.dto;

import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.TypeRubrique;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Vue d'une rubrique de paie pour la grille de saisie.
 *
 * <p>Le DTO transporte le comportement fiscal et social de la rubrique afin que
 * l'interface n'ait jamais a coder un taux ou une regle.</p>
 */
public record RubriqueDto(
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

    public RubriqueDto {
        Objects.requireNonNull(code, "Le code de rubrique est obligatoire.");
        Objects.requireNonNull(libelle, "Le libelle de rubrique est obligatoire.");
        Objects.requireNonNull(type, "Le type de rubrique est obligatoire.");
    }

    public static RubriqueDto depuis(Rubrique rubrique) {
        Objects.requireNonNull(rubrique, "rubrique");
        return new RubriqueDto(
                rubrique.id(),
                rubrique.code(),
                rubrique.libelle(),
                rubrique.type(),
                rubrique.imposable(),
                rubrique.soumisCnps(),
                rubrique.soumisCfc(),
                rubrique.multiple(),
                rubrique.ordre(),
                rubrique.actif());
    }

    public boolean estGain() {
        return type == TypeRubrique.GAIN;
    }
}

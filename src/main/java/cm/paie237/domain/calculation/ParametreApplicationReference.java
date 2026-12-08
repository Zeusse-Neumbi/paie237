package cm.paie237.domain.calculation;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Parametre applicatif stocke dans {@code parametre_app}.
 *
 * <p>Ces valeurs ne sont pas versionnees par date d'effet : elles sont communes a
 * toutes les versions du referentiel et ne sont pas modifiables depuis l'ecran
 * d'administration. Elles sont affichees pour rester honnetes sur la source reelle
 * des taux.</p>
 */
public record ParametreApplicationReference(
        String cle, String valeur, @Nullable String description) {

    public ParametreApplicationReference {
        Objects.requireNonNull(cle, "La cle du parametre applicatif est obligatoire.");
        Objects.requireNonNull(valeur, "La valeur du parametre applicatif est obligatoire.");
        cle = cle.strip();
        if (cle.isEmpty()) {
            throw new IllegalArgumentException("La cle du parametre applicatif ne peut pas etre vide.");
        }
    }
}

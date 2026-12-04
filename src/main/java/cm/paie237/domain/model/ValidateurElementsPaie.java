package cm.paie237.domain.model;

import cm.paie237.domain.exception.RegleMetierException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Regles de saisie d'un lot d'elements de paie.
 *
 * <p>Un element doit appartenir a l'employe et a la periode du bulletin. Une rubrique
 * non multiple ne peut etre saisie qu'une seule fois pour ce couple ; une rubrique
 * multiple peut etre repetee (heures supplementaires, avances, etc.).</p>
 */
public final class ValidateurElementsPaie {

    private ValidateurElementsPaie() {}

    /**
     * Valide la coherence et l'unicite des elements saisis avant le calcul.
     *
     * @param elements elements a valider
     * @param employeId identifiant attendu, ou {@code null} si l'employe n'est pas encore persiste
     * @param periodeId identifiant attendu, ou {@code null} si la periode n'est pas encore persistee
     * @throws RegleMetierException si un element est rattache a un autre employe ou une autre
     *     periode, ou si une rubrique non multiple est saisie plusieurs fois
     */
    public static void valider(List<ElementPaie> elements, @Nullable Long employeId, @Nullable Long periodeId) {
        Objects.requireNonNull(elements, "La liste des elements de paie est obligatoire.");
        Map<String, Rubrique> rubriques = new HashMap<>();
        @Nullable Long employeReference = employeId;
        @Nullable Long periodeReference = periodeId;

        for (ElementPaie element : elements) {
            Objects.requireNonNull(element, "Un element de paie ne peut pas etre null.");
            Rubrique rubrique = element.rubrique();
            verifierRattachement(element, rubrique, employeReference, periodeReference);

            Rubrique existante = rubriques.putIfAbsent(rubrique.code(), rubrique);
            if (existante != null && (!existante.multiple() || !rubrique.multiple())) {
                throw new RegleMetierException("La rubrique " + rubrique.code()
                        + " est non multiple : elle ne peut etre saisie qu'une seule fois par employe et par periode.");
            }

            employeReference = element.employeId();
            periodeReference = element.periodeId();
        }
    }

    private static void verifierRattachement(
            ElementPaie element, Rubrique rubrique, @Nullable Long employeId, @Nullable Long periodeId) {
        if (employeId != null && !employeId.equals(element.employeId())) {
            throw new RegleMetierException("L'element de paie " + rubrique.code() + " est rattache a l'employe "
                    + element.employeId() + " au lieu de l'employe " + employeId + ".");
        }
        if (periodeId != null && !periodeId.equals(element.periodeId())) {
            throw new RegleMetierException("L'element de paie " + rubrique.code() + " est rattache a la periode "
                    + element.periodeId() + " au lieu de la periode " + periodeId + ".");
        }
    }
}

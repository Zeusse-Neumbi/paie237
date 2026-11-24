package cm.paie237.domain.calculation;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;

import java.util.List;
import java.util.Objects;

/**
 * Contexte complet d'un calcul de bulletin. Le moteur ne lit ni n'ecrit dans la base :
 * il recoit ce contexte et retourne un {@link BulletinCalcule}.
 */
public record ContextePaie(
        Employe employe,
        Contrat contrat,
        PeriodePaie periode,
        List<ElementPaie> elements,
        ReferentielPaie referentiel
) {

    public ContextePaie {
        Objects.requireNonNull(employe, "L'employe est obligatoire.");
        Objects.requireNonNull(contrat, "Le contrat est obligatoire.");
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(elements, "La liste des elements est obligatoire.");
        Objects.requireNonNull(referentiel, "Le referentiel est obligatoire.");
        if (employe.id() != null && contrat.employeId() != null
                && !employe.id().equals(contrat.employeId())) {
            throw new IllegalArgumentException("Le contrat ne correspond pas a l'employe.");
        }
        elements = List.copyOf(elements);
    }
}

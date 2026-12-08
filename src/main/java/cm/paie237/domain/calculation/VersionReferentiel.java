package cm.paie237.domain.calculation;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Version datee et immuable du referentiel de paie.
 *
 * <p>Une version est identifiee par sa date d'effet. Sa date de fin est derivee de la
 * version suivante par l'adaptateur de persistance ; la derniere version reste ouverte.
 * Une version existante n'est jamais modifiee : une evolution cree une nouvelle version
 * posterieure, ce qui preserve les bulletins deja figes et les recalculs historiques.</p>
 */
public record VersionReferentiel(
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        List<ParametrePaie> parametres,
        List<TrancheIRPP> baremeIrpp,
        List<ParametreApplicationReference> parametresApplication) {

    public VersionReferentiel {
        Objects.requireNonNull(dateDebut, "La date d'effet est obligatoire.");
        if (dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new IllegalArgumentException("La date de fin ne peut pas preceder la date d'effet.");
        }
        Objects.requireNonNull(parametres, "Les parametres de paie sont obligatoires.");
        Objects.requireNonNull(baremeIrpp, "Le bareme IRPP est obligatoire.");
        Objects.requireNonNull(parametresApplication, "Les parametres applicatifs sont obligatoires.");
        parametres = List.copyOf(parametres);
        baremeIrpp = List.copyOf(baremeIrpp);
        parametresApplication = List.copyOf(parametresApplication);
        if (parametres.isEmpty()) {
            throw new IllegalArgumentException("Une version doit contenir au moins un parametre de paie.");
        }
        if (baremeIrpp.isEmpty()) {
            throw new IllegalArgumentException("Une version doit contenir au moins une tranche IRPP.");
        }
        Set<String> codes = new HashSet<>();
        for (ParametrePaie parametre : parametres) {
            if (!codes.add(parametre.code())) {
                throw new IllegalArgumentException(
                        "Le code de parametre " + parametre.code() + " est present deux fois.");
            }
        }
    }

    /**
     * Indique si cette version s'applique a la date donnee.
     *
     * @param date date de reference
     * @return vrai si la date est dans l'intervalle d'effet, bornes incluses
     */
    public boolean estApplicable(LocalDate date) {
        Objects.requireNonNull(date, "La date de reference est obligatoire.");
        return !date.isBefore(dateDebut) && (dateFin == null || !date.isAfter(dateFin));
    }
}

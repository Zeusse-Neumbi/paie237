package cm.paie237.application.dto;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Totaux d'une periode de saisie, calcules a partir des elements persistes.
 *
 * <p>Le perimetre est celui du moteur de paie : employes actifs non archives et
 * rubriques actives. Les elements d'un employe suspendu, archive ou d'une rubrique
 * inactive restent consultables mais ne sont pas comptes.</p>
 *
 * <p>Les primes agregent les gains hors salaire de base et hors heures supplementaires.
 * Les absences sont exprimees en jours, les autres totaux en FCFA. Aucun montant n'est
 * code en dur : tout vient des lignes enregistrees.</p>
 */
public record TotauxElementsDto(
        int nombreEmployesAvecSaisie,
        int nombreElements,
        BigDecimal primes,
        BigDecimal heuresSupplementaires,
        BigDecimal absencesJours,
        BigDecimal avances) {

    public TotauxElementsDto {
        if (nombreEmployesAvecSaisie < 0) {
            throw new IllegalArgumentException("Le nombre d'employes saisis ne peut pas etre negatif.");
        }
        if (nombreElements < 0) {
            throw new IllegalArgumentException("Le nombre d'elements ne peut pas etre negatif.");
        }
        primes = Objects.requireNonNullElse(primes, BigDecimal.ZERO);
        heuresSupplementaires = Objects.requireNonNullElse(heuresSupplementaires, BigDecimal.ZERO);
        absencesJours = Objects.requireNonNullElse(absencesJours, BigDecimal.ZERO);
        avances = Objects.requireNonNullElse(avances, BigDecimal.ZERO);
    }

    /** Totaux vides d'une periode sans element. */
    public static TotauxElementsDto vide() {
        return new TotauxElementsDto(0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}

package cm.paie237.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Periode mensuelle de paie et son statut dans le cycle de vie. */
public record PeriodePaie(
        @Nullable Long id, int annee, int mois, LocalDate dateDebut, LocalDate dateFin, StatutPeriode statut) {

    public PeriodePaie {
        if (annee < 2000) {
            throw new IllegalArgumentException("L'annee de paie doit etre superieure ou egale a 2000.");
        }
        if (mois < 1 || mois > 12) {
            throw new IllegalArgumentException("Le mois doit etre compris entre 1 et 12.");
        }
        Objects.requireNonNull(dateDebut, "La date de debut est obligatoire.");
        Objects.requireNonNull(dateFin, "La date de fin est obligatoire.");
        if (dateFin.isBefore(dateDebut)) {
            throw new IllegalArgumentException("La date de fin ne peut pas preceder la date de debut.");
        }
        statut = statut == null ? StatutPeriode.BROUILLON : statut;
    }

    public String libelle() {
        return nomMois(mois) + " " + annee;
    }

    public boolean estCloturee() {
        return statut == StatutPeriode.CLOTUREE;
    }

    public PeriodePaie avecId(long nouvelId) {
        return new PeriodePaie(nouvelId, annee, mois, dateDebut, dateFin, statut);
    }

    public PeriodePaie avecStatut(StatutPeriode nouveauStatut) {
        return new PeriodePaie(id, annee, mois, dateDebut, dateFin, nouveauStatut);
    }

    public static String nomMois(int mois) {
        return switch (mois) {
            case 1 -> "janvier";
            case 2 -> "fevrier";
            case 3 -> "mars";
            case 4 -> "avril";
            case 5 -> "mai";
            case 6 -> "juin";
            case 7 -> "juillet";
            case 8 -> "aout";
            case 9 -> "septembre";
            case 10 -> "octobre";
            case 11 -> "novembre";
            case 12 -> "decembre";
            default -> throw new IllegalArgumentException("Mois invalide : " + mois);
        };
    }
}

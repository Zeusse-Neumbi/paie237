package cm.paie237.application.dto;

import cm.paie237.domain.calculation.VersionReferentiel;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Vue d'une version du referentiel de paie.
 *
 * @param dateDebut date d'effet
 * @param dateFin date de fin derivee de la version suivante, ou {@code null} pour la
 *     version ouverte
 * @param applicable vrai si la version s'applique a la date de consultation
 * @param future vrai si la date d'effet est posterieure a la date de consultation
 * @param parametres parametres versionnes
 * @param baremeIrpp tranches du bareme IRPP
 * @param parametresApplication parametres applicatifs communs, non versionnes
 */
public record VersionReferentielDto(
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        boolean applicable,
        boolean future,
        List<ParametrePaieDto> parametres,
        List<TrancheIRPPDto> baremeIrpp,
        List<ParametreApplicationDto> parametresApplication) {

    public VersionReferentielDto {
        Objects.requireNonNull(dateDebut, "La date d'effet est obligatoire.");
        Objects.requireNonNull(parametres, "Les parametres sont obligatoires.");
        Objects.requireNonNull(baremeIrpp, "Le bareme IRPP est obligatoire.");
        Objects.requireNonNull(parametresApplication, "Les parametres applicatifs sont obligatoires.");
        parametres = List.copyOf(parametres);
        baremeIrpp = List.copyOf(baremeIrpp);
        parametresApplication = List.copyOf(parametresApplication);
    }

    public static VersionReferentielDto depuis(VersionReferentiel version, LocalDate aujourdhui) {
        return new VersionReferentielDto(
                version.dateDebut(),
                version.dateFin(),
                version.estApplicable(aujourdhui),
                version.dateDebut().isAfter(aujourdhui),
                version.parametres().stream().map(ParametrePaieDto::depuis).toList(),
                version.baremeIrpp().stream().map(TrancheIRPPDto::depuis).toList(),
                version.parametresApplication().stream()
                        .map(ParametreApplicationDto::depuis)
                        .toList());
    }

    /** Vrai si la version est deja close et ne peut plus etre modifiee. */
    public boolean estHistorique() {
        return !applicable && !future;
    }
}

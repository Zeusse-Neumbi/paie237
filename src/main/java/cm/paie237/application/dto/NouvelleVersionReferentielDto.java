package cm.paie237.application.dto;

import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Saisie d'une nouvelle version datee du referentiel.
 *
 * <p>La version existante n'est jamais modifiee : ses codes et sa structure servent de
 * reference, puis la nouvelle version est inseree dans une transaction distincte avec
 * sa propre date d'effet.</p>
 */
public record NouvelleVersionReferentielDto(
        @Nullable LocalDate dateDebut,
        @Nullable List<ParametrePaieSaisieDto> parametres,
        @Nullable List<TrancheIRPPSaisieDto> baremeIrpp) {}

package cm.paie237.application.dto;

import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Donnees saisies pour creer un contrat ou remplacer le contrat actif.
 *
 * <p>Le salaire est arrondi au franc par le domaine. Un CDD exige une date de fin ; un
 * CDI ou un stage reste sans terme. Les observations ne sont pas modelisees par le
 * schema et ne font donc pas partie de ce DTO.</p>
 */
public record NouveauContratDto(
        TypeContrat type,
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        BigDecimal salaireBase,
        @Nullable String poste,
        @Nullable String service,
        @Nullable String categorie) {}

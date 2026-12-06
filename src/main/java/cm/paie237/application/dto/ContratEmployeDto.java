package cm.paie237.application.dto;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Resume en lecture seule du contrat courant d'un employe.
 *
 * <p>La creation, la modification et la cloture des contrats appartiennent a l'ecran
 * dedie (#23). Ce DTO ne sert qu'a afficher le contrat actif dans la liste et le
 * dossier employe.</p>
 */
public record ContratEmployeDto(
        @Nullable Long id,
        TypeContrat type,
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        BigDecimal salaireBase,
        @Nullable String poste,
        @Nullable String service,
        @Nullable String categorie,
        boolean actif) {

    public static ContratEmployeDto depuis(Contrat contrat) {
        return new ContratEmployeDto(
                contrat.id(),
                contrat.type(),
                contrat.dateDebut(),
                contrat.dateFin(),
                contrat.salaireBase(),
                contrat.poste(),
                contrat.service(),
                contrat.categorie(),
                contrat.actif());
    }
}

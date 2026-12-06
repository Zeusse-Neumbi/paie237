package cm.paie237.application.dto;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Contrat d'un employe, actif ou cloture, destine au dossier et a l'historique.
 *
 * <p>Le montant reste un {@link BigDecimal} arrondi au franc par le domaine. Le drapeau
 * {@code actif} distingue le contrat courant des contrats conserves dans l'historique.</p>
 */
public record ContratDto(
        @Nullable Long id,
        long employeId,
        TypeContrat type,
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        BigDecimal salaireBase,
        @Nullable String poste,
        @Nullable String service,
        @Nullable String categorie,
        boolean actif) {

    /** Convertit un contrat du domaine en vue applicative. */
    public static ContratDto depuis(Contrat contrat) {
        return new ContratDto(
                contrat.id(),
                contrat.employeId(),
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

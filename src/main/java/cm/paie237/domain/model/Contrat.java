package cm.paie237.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Contrat de travail. Le salaire de base est porte par le contrat, jamais par l'employe,
 * afin de conserver l'historique des augmentations.
 */
public record Contrat(
        @Nullable Long id,
        Long employeId,
        TypeContrat type,
        LocalDate dateDebut,
        @Nullable LocalDate dateFin,
        BigDecimal salaireBase,
        @Nullable String poste,
        @Nullable String service,
        @Nullable String categorie,
        boolean actif) {

    public Contrat {
        Objects.requireNonNull(employeId, "L'employe est obligatoire.");
        Objects.requireNonNull(type, "Le type de contrat est obligatoire.");
        Objects.requireNonNull(dateDebut, "La date de debut est obligatoire.");
        Objects.requireNonNull(salaireBase, "Le salaire de base est obligatoire.");
        salaireBase = salaireBase.setScale(0, RoundingMode.HALF_UP);
        if (salaireBase.signum() <= 0) {
            throw new IllegalArgumentException("Le salaire de base doit etre strictement positif.");
        }
        if (dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new IllegalArgumentException("La date de fin ne peut pas preceder la date de debut.");
        }
        if (type.exigeDateFin() && dateFin == null) {
            throw new IllegalArgumentException("Un contrat CDD doit avoir une date de fin.");
        }
    }

    public boolean estActifPour(LocalDate date) {
        return actif && !dateDebut.isAfter(date) && (dateFin == null || !dateFin.isBefore(date));
    }

    public Contrat avecId(long nouvelId) {
        return new Contrat(
                nouvelId, employeId, type, dateDebut, dateFin, salaireBase, poste, service, categorie, actif);
    }

    public Contrat desactiver() {
        return new Contrat(id, employeId, type, dateDebut, dateFin, salaireBase, poste, service, categorie, false);
    }

    /**
     * Cloture le contrat a la date demandee. L'historique est conserve : la ligne reste
     * en base avec {@code actif = false} et sa date de fin.
     */
    public Contrat cloturer(LocalDate dateFinCloture) {
        Objects.requireNonNull(dateFinCloture, "La date de fin de contrat est obligatoire.");
        if (dateFinCloture.isBefore(dateDebut)) {
            throw new IllegalArgumentException("La date de fin ne peut pas preceder la date de debut.");
        }
        return new Contrat(
                id, employeId, type, dateDebut, dateFinCloture, salaireBase, poste, service, categorie, false);
    }
}

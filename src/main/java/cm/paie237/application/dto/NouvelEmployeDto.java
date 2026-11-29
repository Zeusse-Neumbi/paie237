package cm.paie237.application.dto;

import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** Donnees de creation d'un employe et de son premier contrat. */
public record NouvelEmployeDto(
        String matricule,
        String nom,
        String prenom,
        @Nullable LocalDate dateNaissance,
        @Nullable String telephone,
        @Nullable String email,
        @Nullable String numCnps,
        LocalDate dateEmbauche,
        TypeContrat typeContrat,
        @Nullable LocalDate dateFinContrat,
        BigDecimal salaireBase,
        @Nullable String poste,
        @Nullable String service) {}

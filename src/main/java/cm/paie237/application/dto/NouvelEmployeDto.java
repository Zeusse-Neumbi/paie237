package cm.paie237.application.dto;

import cm.paie237.domain.model.TypeContrat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Donnees de creation d'un employe et de son premier contrat. */
public record NouvelEmployeDto(
        String matricule,
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String telephone,
        String email,
        String numCnps,
        LocalDate dateEmbauche,
        TypeContrat typeContrat,
        LocalDate dateFinContrat,
        BigDecimal salaireBase,
        String poste,
        String service
) {
}

package cm.paie237.application.dto;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Vue complete d'un employe destinee a la liste et au dossier. */
public record EmployeDto(
        @Nullable Long id,
        String matricule,
        String nom,
        String prenom,
        @Nullable LocalDate dateNaissance,
        @Nullable Sexe sexe,
        @Nullable String situationFamiliale,
        int nombreEnfants,
        @Nullable String adresse,
        @Nullable String telephone,
        @Nullable String email,
        @Nullable String numCnps,
        @Nullable String numContribuable,
        @Nullable String banque,
        @Nullable String numCompte,
        LocalDate dateEmbauche,
        StatutEmploye statut,
        boolean archive,
        @Nullable ContratEmployeDto contrat) {

    public static EmployeDto depuis(Employe employe, @Nullable Contrat contrat) {
        Objects.requireNonNull(employe, "employe");
        return new EmployeDto(
                employe.id(),
                employe.matricule(),
                employe.nom(),
                employe.prenom(),
                employe.dateNaissance(),
                employe.sexe(),
                employe.situationFamiliale(),
                employe.nombreEnfants(),
                employe.adresse(),
                employe.telephone(),
                employe.email(),
                employe.numCnps(),
                employe.numContribuable(),
                employe.banque(),
                employe.numCompte(),
                employe.dateEmbauche(),
                employe.statut(),
                employe.archive(),
                contrat == null ? null : ContratEmployeDto.depuis(contrat));
    }

    public String nomComplet() {
        return nom + " " + prenom;
    }
}

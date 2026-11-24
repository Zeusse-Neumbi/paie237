package cm.paie237.application.dto;

import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.StatutEmploye;

import java.time.LocalDate;

/** Vue d'un employe destinee a l'interface. */
public record EmployeDto(
        Long id,
        String matricule,
        String nom,
        String prenom,
        LocalDate dateEmbauche,
        StatutEmploye statut
) {

    public static EmployeDto depuis(Employe employe) {
        return new EmployeDto(employe.id(), employe.matricule(), employe.nom(),
                employe.prenom(), employe.dateEmbauche(), employe.statut());
    }

    public String nomComplet() {
        return nom + " " + prenom;
    }
}

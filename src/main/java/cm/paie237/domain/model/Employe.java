package cm.paie237.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Fiche administrative d'un salarie.
 *
 * <p>Les champs administratifs facultatifs sont persistes tels quels et restent nuls
 * lorsque la fiche n'est pas encore complete.</p>
 */
public record Employe(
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
        boolean archive) {

    public Employe {
        matricule = obligatoire(matricule, "matricule");
        nom = obligatoire(nom, "nom");
        prenom = obligatoire(prenom, "prenom");
        Objects.requireNonNull(dateEmbauche, "La date d'embauche est obligatoire.");
        if (nombreEnfants < 0) {
            throw new IllegalArgumentException("Le nombre d'enfants ne peut pas etre negatif.");
        }
        statut = statut == null ? StatutEmploye.ACTIF : statut;
    }

    public String nomComplet() {
        return nom + " " + prenom;
    }

    public boolean estActif() {
        return statut == StatutEmploye.ACTIF && !archive;
    }

    public Employe avecId(long nouvelId) {
        return new Employe(
                nouvelId,
                matricule,
                nom,
                prenom,
                dateNaissance,
                sexe,
                situationFamiliale,
                nombreEnfants,
                adresse,
                telephone,
                email,
                numCnps,
                numContribuable,
                banque,
                numCompte,
                dateEmbauche,
                statut,
                archive);
    }

    public Employe archiver() {
        return new Employe(
                id,
                matricule,
                nom,
                prenom,
                dateNaissance,
                sexe,
                situationFamiliale,
                nombreEnfants,
                adresse,
                telephone,
                email,
                numCnps,
                numContribuable,
                banque,
                numCompte,
                dateEmbauche,
                StatutEmploye.SORTI,
                true);
    }

    private static String obligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le champ " + champ + " est obligatoire.");
        }
        return valeur.trim();
    }
}

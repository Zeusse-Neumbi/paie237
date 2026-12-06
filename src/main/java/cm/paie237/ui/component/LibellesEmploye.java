package cm.paie237.ui.component;

import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.TypeContrat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Libelles francais communs a la liste et au dossier employe. */
public final class LibellesEmploye {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final String NON_RENSEIGNE = "Non renseigné";

    private LibellesEmploye() {}

    /** Libelle d'un type de contrat. */
    public static String typeContrat(TypeContrat type) {
        return switch (type) {
            case CDI -> "CDI";
            case CDD -> "CDD";
            case STAGE -> "Stage";
        };
    }

    /** Libelle d'un statut administratif. */
    public static String statut(StatutEmploye statut) {
        return switch (statut) {
            case ACTIF -> "Actif";
            case SUSPENDU -> "Suspendu";
            case SORTI -> "Sorti";
        };
    }

    /** Variante de badge associee a un statut. */
    public static Badge.Variante varianteStatut(StatutEmploye statut) {
        return switch (statut) {
            case ACTIF -> Badge.Variante.SUCCES;
            case SUSPENDU -> Badge.Variante.AVERTISSEMENT;
            case SORTI -> Badge.Variante.NEUTRE;
        };
    }

    /** Libelle administratif du sexe. */
    public static String sexe(@Nullable Sexe sexe) {
        if (sexe == null) {
            return NON_RENSEIGNE;
        }
        return switch (sexe) {
            case M -> "Masculin";
            case F -> "Féminin";
        };
    }

    /** Formatte une date au format dd/MM/yyyy. */
    public static String date(@Nullable LocalDate date) {
        return date == null ? NON_RENSEIGNE : DATE.format(date);
    }

    /** Retourne le texte ou le libelle « Non renseigne ». */
    public static String texte(@Nullable String valeur) {
        return valeur == null || valeur.isBlank() ? NON_RENSEIGNE : valeur;
    }

    /** Libelle du nombre d'enfants. */
    public static String enfants(int nombre) {
        return nombre + (nombre == 1 ? " enfant" : " enfants");
    }
}

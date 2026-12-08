package cm.paie237.application.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Diagnostic de preparation d'une periode de paie.
 *
 * <p>Un blocage empeche le calcul ; un avertissement ne l'empeche pas mais doit etre
 * controle. Le libelle et le detail sont affiches tels quels dans l'ecran Calcul.</p>
 *
 * @param type nature du diagnostic
 * @param gravite blocage ou avertissement
 * @param titre resume court
 * @param detail cause exacte et correction attendue
 * @param employeId employe concerne, ou {@code null} pour un diagnostic de periode
 * @param matricule matricule de l'employe concerne, ou {@code null}
 */
public record DiagnosticCalculDto(
        Type type,
        Gravite gravite,
        String titre,
        String detail,
        @Nullable Long employeId,
        @Nullable String matricule) {

    public DiagnosticCalculDto {
        Objects.requireNonNull(type, "Le type du diagnostic est obligatoire.");
        Objects.requireNonNull(gravite, "La gravite du diagnostic est obligatoire.");
        titre = obligatoire(titre, "titre");
        detail = obligatoire(detail, "detail");
    }

    /** Indique si le diagnostic bloque le calcul. */
    public boolean estBlocage() {
        return gravite == Gravite.BLOCAGE;
    }

    private static String obligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le champ " + champ + " du diagnostic est obligatoire.");
        }
        return valeur.strip();
    }

    /** Nature d'un diagnostic de preparation. */
    public enum Type {
        /** Aucun employe actif. */
        AUCUN_EMPLOYE_ACTIF,
        /** Statut de periode incompatible avec le calcul. */
        PERIODE_NON_CALCULABLE,
        /** Employe actif sans contrat en vigueur a la fin de la periode. */
        CONTRAT_ABSENT,
        /** Elements de paie refuses par le validateur du domaine. */
        ELEMENTS_INVALIDES,
        /** Referentiel de paie indisponible pour la periode. */
        REFERENTIEL_INDISPONIBLE,
        /** Numero CNPS manquant. */
        CNPS_MANQUANT,
        /** Contrat qui se termine pendant ou juste apres la periode. */
        FIN_CONTRAT_PROCHE,
        /** Salaire de base sous le SMIG configure. */
        SALAIRE_SOUS_SMIG
    }

    /** Gravite d'un diagnostic. */
    public enum Gravite {
        /** Empeche le calcul. */
        BLOCAGE,
        /** N'empeche pas le calcul. */
        AVERTISSEMENT
    }
}

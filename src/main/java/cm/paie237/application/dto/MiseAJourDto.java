package cm.paie237.application.dto;

import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Resultat d'une verification de mise a jour.
 *
 * <p>Le DTO ne contient aucun executable et ne declenche aucune installation. En cas
 * d'indisponibilite, {@link #etat()} vaut {@link EtatMiseAJour#INDISPONIBLE} et le
 * message explique l'incident sans exposer de detail technique.</p>
 */
public record MiseAJourDto(
        EtatMiseAJour etat,
        String versionActuelle,
        @Nullable String versionDisponible,
        @Nullable String urlRelease,
        Map<String, String> telechargements,
        String message) {

    /** Etat de la verification. */
    public enum EtatMiseAJour {
        /** L'application est a jour ou plus recente que la publication. */
        A_JOUR,
        /** Une version plus recente est publiee ; l'utilisateur decide de l'ouvrir. */
        DISPONIBLE,
        /** Le canal est injoignable ou invalide ; aucune conclusion n'est tiree. */
        INDISPONIBLE
    }

    public MiseAJourDto {
        Objects.requireNonNull(etat, "L'etat de mise a jour est obligatoire.");
        Objects.requireNonNull(versionActuelle, "La version actuelle est obligatoire.");
        Objects.requireNonNull(telechargements, "Les liens de telechargement sont obligatoires.");
        Objects.requireNonNull(message, "Le message est obligatoire.");
        if (versionActuelle.isBlank() || message.isBlank()) {
            throw new IllegalArgumentException("La version actuelle et le message ne peuvent pas etre vides.");
        }
        telechargements = Map.copyOf(telechargements);
    }

    public static MiseAJourDto aJour(String versionActuelle) {
        return new MiseAJourDto(
                EtatMiseAJour.A_JOUR,
                versionActuelle,
                null,
                null,
                Map.of(),
                "PAIE 237 est a jour (" + versionActuelle + ").");
    }

    public static MiseAJourDto disponible(
            String versionActuelle, String versionDisponible, String urlRelease, Map<String, String> telechargements) {
        return new MiseAJourDto(
                EtatMiseAJour.DISPONIBLE,
                versionActuelle,
                versionDisponible,
                urlRelease,
                telechargements,
                "La version " + versionDisponible + " est disponible.");
    }

    public static MiseAJourDto indisponible(String versionActuelle, String message) {
        return new MiseAJourDto(EtatMiseAJour.INDISPONIBLE, versionActuelle, null, null, Map.of(), message);
    }
}

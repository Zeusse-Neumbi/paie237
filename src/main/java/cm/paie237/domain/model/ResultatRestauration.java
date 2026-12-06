package cm.paie237.domain.model;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Resultat d'une restauration de la base.
 *
 * @param sauvegardeSecurite copie coherente de la base remplacee, conservee avant la
 *     restauration
 * @param versionSource version de schema du fichier restaure
 */
public record ResultatRestauration(Path sauvegardeSecurite, int versionSource) {

    public ResultatRestauration {
        Objects.requireNonNull(sauvegardeSecurite, "Le chemin de la sauvegarde de securite est obligatoire.");
        if (versionSource < 1) {
            throw new IllegalArgumentException("La version de schema restauree doit etre positive.");
        }
    }
}

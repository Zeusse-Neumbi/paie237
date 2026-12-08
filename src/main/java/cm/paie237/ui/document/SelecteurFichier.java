package cm.paie237.ui.document;

import java.nio.file.Path;
import org.jspecify.annotations.Nullable;

/** Choix du fichier de destination d'un telechargement. */
@FunctionalInterface
public interface SelecteurFichier {

    /**
     * Ouvre le selecteur d'enregistrement.
     *
     * @param titre titre du dialogue
     * @param nomPropose nom de fichier pre-rempli
     * @param type type de document et filtre d'extension
     * @return chemin choisi, ou {@code null} si l'utilisateur annule
     */
    @Nullable
    Path choisirDestination(String titre, String nomPropose, TypeDocument type);
}

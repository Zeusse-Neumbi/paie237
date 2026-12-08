package cm.paie237.ui.document;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/**
 * Selecteur de fichier JavaFX pour l'enregistrement d'un document.
 *
 * <p>Le dialogue propose le nom derive du document et filtre l'extension attendue. Le
 * dernier dossier choisi est reutilise pendant la session ; aucun chemin absolu n'est
 * code en dur.</p>
 */
public final class FileChooserSelecteur implements SelecteurFichier {

    private final Supplier<@Nullable Window> proprietaire;
    private @Nullable File dernierDossier;

    public FileChooserSelecteur(Supplier<@Nullable Window> proprietaire) {
        this.proprietaire = Objects.requireNonNull(proprietaire, "La fenetre proprietaire est obligatoire.");
    }

    @Override
    public @Nullable Path choisirDestination(String titre, String nomPropose, TypeDocument type) {
        Objects.requireNonNull(titre, "Le titre du dialogue est obligatoire.");
        Objects.requireNonNull(nomPropose, "Le nom propose est obligatoire.");
        Objects.requireNonNull(type, "Le type de document est obligatoire.");

        FileChooser selecteur = new FileChooser();
        selecteur.setTitle("Enregistrer — " + titre);
        selecteur.setInitialFileName(nomPropose);
        if (dernierDossier != null && dernierDossier.isDirectory()) {
            selecteur.setInitialDirectory(dernierDossier);
        }
        selecteur
                .getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(
                        type.descriptionFiltre() + " (" + type.motifFiltre() + ")", type.motifFiltre()));

        Window fenetre = proprietaire.get();
        File fichier = fenetre == null ? selecteur.showSaveDialog(null) : selecteur.showSaveDialog(fenetre);
        if (fichier == null) {
            return null;
        }
        dernierDossier = fichier.getParentFile();
        return fichier.toPath();
    }
}

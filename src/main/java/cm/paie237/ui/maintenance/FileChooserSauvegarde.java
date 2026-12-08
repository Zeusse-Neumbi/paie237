package cm.paie237.ui.maintenance;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/**
 * Selecteur JavaFX des sauvegardes SQLite.
 *
 * <p>Le dernier dossier choisi est reutilise pendant la session ; aucun chemin n'est
 * code en dur. Les deux dialogues filtrent les fichiers {@code .db} et retournent
 * {@code null} quand l'utilisateur annule.</p>
 */
public final class FileChooserSauvegarde implements SelecteurSauvegarde {

    private static final String DESCRIPTION_FILTRE = "Sauvegarde PAIE 237 (*.db)";
    private static final String MOTIF_FILTRE = "*.db";

    private final Supplier<@Nullable Window> proprietaire;
    private @Nullable File dernierDossier;

    public FileChooserSauvegarde(Supplier<@Nullable Window> proprietaire) {
        this.proprietaire = Objects.requireNonNull(proprietaire, "La fenetre proprietaire est obligatoire.");
    }

    @Override
    public @Nullable Path choisirDestination(String nomPropose) {
        Objects.requireNonNull(nomPropose, "Le nom de fichier propose est obligatoire.");
        FileChooser selecteur = new FileChooser();
        selecteur.setTitle("Enregistrer la sauvegarde de la base");
        selecteur.setInitialFileName(nomPropose);
        preparerDossier(selecteur);
        selecteur.getExtensionFilters().add(new FileChooser.ExtensionFilter(DESCRIPTION_FILTRE, MOTIF_FILTRE));
        Window fenetre = proprietaire.get();
        File fichier = fenetre == null ? selecteur.showSaveDialog(null) : selecteur.showSaveDialog(fenetre);
        return memoriser(fichier);
    }

    @Override
    public @Nullable Path choisirSource() {
        FileChooser selecteur = new FileChooser();
        selecteur.setTitle("Choisir une sauvegarde à restaurer");
        preparerDossier(selecteur);
        selecteur.getExtensionFilters().add(new FileChooser.ExtensionFilter(DESCRIPTION_FILTRE, MOTIF_FILTRE));
        Window fenetre = proprietaire.get();
        File fichier = fenetre == null ? selecteur.showOpenDialog(null) : selecteur.showOpenDialog(fenetre);
        return memoriser(fichier);
    }

    private void preparerDossier(FileChooser selecteur) {
        if (dernierDossier != null && dernierDossier.isDirectory()) {
            selecteur.setInitialDirectory(dernierDossier);
        }
    }

    private @Nullable Path memoriser(@Nullable File fichier) {
        if (fichier == null) {
            return null;
        }
        dernierDossier = fichier.getParentFile();
        return fichier.toPath();
    }
}

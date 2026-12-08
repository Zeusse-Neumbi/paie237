package cm.paie237.ui.document;

import cm.paie237.domain.exception.RegleMetierException;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Ouverture d'un document avec l'application associee du systeme.
 *
 * <p>JavaFX ne rend pas les PDF ou XLSX dans la page : l'action Ouvrir passe donc par le
 * bureau du systeme. Si aucune application n'est associee, l'utilisateur recoit un
 * message explicite au lieu d'un echec silencieux.</p>
 */
public final class DesktopOuvreurDocument implements OuvreurDocument {

    @Override
    public void ouvrir(Path fichier) {
        Objects.requireNonNull(fichier, "Le document a ouvrir est obligatoire.");
        if (!Files.isRegularFile(fichier)) {
            throw new RegleMetierException("Le document n'existe plus. Regenerez l'aperçu puis reessayez.");
        }
        if (!Desktop.isDesktopSupported()) {
            throw new RegleMetierException(
                    "L'ouverture automatique n'est pas disponible sur ce systeme. Ouvrez le document depuis le dossier enregistre.");
        }
        try {
            Desktop bureau = Desktop.getDesktop();
            if (!bureau.isSupported(Desktop.Action.OPEN)) {
                throw new RegleMetierException(
                        "Aucune application n'est associee a ce type de document. Installez un lecteur PDF ou un tableur.");
            }
            bureau.open(fichier.toFile());
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible d'ouvrir le document avec l'application associee.", ex);
        } catch (UnsupportedOperationException | SecurityException ex) {
            throw new RegleMetierException("Le systeme refuse l'ouverture automatique du document.", ex);
        }
    }
}

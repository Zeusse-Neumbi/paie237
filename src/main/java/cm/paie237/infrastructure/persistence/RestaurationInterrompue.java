package cm.paie237.infrastructure.persistence;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Protocole de reprise d'une restauration interrompue.
 *
 * <p>Le remplacement atomique ne laisse jamais la base sans fichier. Sur un systeme de
 * fichiers qui ne supporte pas {@code ATOMIC_MOVE}, la bascule passe par un marqueur
 * {@code <base>.restauration-en-cours} et une copie {@code <base>.restauration-bak}.
 * Si le processus s'arrete entre le marqueur et la fin de la bascule, la prochaine
 * initialisation remet la copie d'origine en place avant toute connexion applicative.</p>
 */
final class RestaurationInterrompue {

    static final String SUFFIXE_MARQUEUR = ".restauration-en-cours";
    static final String SUFFIXE_SAUVEGARDE = ".restauration-bak";

    private static final Logger LOG = LoggerFactory.getLogger(RestaurationInterrompue.class);

    private RestaurationInterrompue() {}

    static Path marqueur(Path base) {
        return Path.of(base + SUFFIXE_MARQUEUR);
    }

    static Path sauvegarde(Path base) {
        return Path.of(base + SUFFIXE_SAUVEGARDE);
    }

    /**
     * Repare une restauration non atomique interrompue. Sans marqueur, ne fait rien.
     *
     * @throws DataAccessException si le verrou inter-processus ou la reprise echoue
     */
    @SuppressWarnings("try")
    static void reparer(Path base) {
        Path marqueur = marqueur(base);
        if (!Files.exists(marqueur)) {
            return;
        }
        try (VerrouInstance verrou = VerrouInstance.acquerir(base)) {
            reparerSousVerrou(base, marqueur);
        } catch (IOException ex) {
            throw new DataAccessException("Reprise de restauration impossible : " + base, ex);
        }
    }

    private static void reparerSousVerrou(Path base, Path marqueur) throws IOException {
        Path sauvegarde = sauvegarde(base);
        if (!Files.exists(sauvegarde)) {
            if (Files.exists(base)) {
                Files.deleteIfExists(marqueur);
                LOG.warn("Marqueur de restauration sans copie de secours supprime : {}", base);
                return;
            }
            throw new DataAccessException("Restauration interrompue sans copie de secours ni base vive : " + base);
        }
        supprimerFichiersTravail(base);
        deplacerAvecRemplacement(sauvegarde, base);
        Files.deleteIfExists(marqueur);
        LOG.warn("Restauration interrompue : la base d'origine a ete remise en place dans {}", base);
    }

    /** Supprime les fichiers annexes SQLite d'une base fermee. */
    static void supprimerFichiersTravail(Path base) throws IOException {
        Files.deleteIfExists(Path.of(base + "-wal"));
        Files.deleteIfExists(Path.of(base + "-shm"));
        Files.deleteIfExists(Path.of(base + "-journal"));
    }

    /**
     * Remplace {@code destination} par {@code source} atomiquement, ou au mieux sur un
     * systeme de fichiers sans {@code ATOMIC_MOVE}. Le marqueur eventuel reste en place
     * jusqu'a la fin de l'operation et permet une nouvelle tentative au demarrage.
     */
    static void deplacerAvecRemplacement(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException | FileAlreadyExistsException ex) {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Supprime le marqueur et la copie de secours apres une operation reussie. Un echec
     * est fatal : il doit etre traite avant toute initialisation de la base.
     */
    static void nettoyer(Path base) throws IOException {
        Files.deleteIfExists(marqueur(base));
        Files.deleteIfExists(sauvegarde(base));
    }

    /** Refuse de poursuivre si un marqueur a survecu au nettoyage. */
    static void exigerAucunMarqueur(Path base) {
        Path marqueur = marqueur(base);
        if (Files.exists(marqueur)) {
            throw new DataAccessException("Marqueur de restauration encore present : " + marqueur);
        }
    }
}

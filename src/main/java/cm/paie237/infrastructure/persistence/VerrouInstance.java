package cm.paie237.infrastructure.persistence;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Verrou exclusif inter-processus sur le fichier {@code <base>.lock}.
 *
 * <p>L'application le prend au demarrage et le conserve pendant toute sa duree de vie :
 * deux processus PAIE 237 ne peuvent pas ouvrir la meme base. La restauration et la
 * reprise le reprennent egalement pour couvrir leur section critique.</p>
 *
 * <p>Les verrous de fichiers sont partages par processus : une seconde acquisition dans
 * la meme JVM reutilise le verrou deja ouvert et ne peut donc pas echouer sur un
 * chevauchement. Le compteur de references ne libere le verrou systeme qu'a la derniere
 * fermeture.</p>
 */
public final class VerrouInstance implements AutoCloseable {

    private static final String SUFFIXE = ".lock";
    private static final Map<Path, Partage> PARTAGES = new HashMap<>();
    private static final Object REGISTRE = new Object();

    private final Path fichier;
    private final Partage partage;
    private boolean ferme;

    private VerrouInstance(Path fichier, Partage partage) {
        this.fichier = fichier;
        this.partage = partage;
    }

    public static Path fichier(Path base) {
        return Path.of(base + SUFFIXE);
    }

    public static VerrouInstance acquerir(Path base) throws IOException {
        Path fichier = fichier(base).toAbsolutePath().normalize();
        synchronized (REGISTRE) {
            Partage existant = PARTAGES.get(fichier);
            if (existant != null) {
                existant.references++;
                return new VerrouInstance(fichier, existant);
            }

            Path parent = fichier.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            FileChannel canal = FileChannel.open(fichier, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            try {
                @Nullable FileLock verrou = canal.tryLock();
                if (verrou == null) {
                    throw new DataAccessException("La base est deja ouverte par une autre instance de PAIE 237.");
                }
                Partage partage = new Partage(canal, verrou);
                partage.references = 1;
                PARTAGES.put(fichier, partage);
                return new VerrouInstance(fichier, partage);
            } catch (OverlappingFileLockException ex) {
                fermerSilencieusement(canal, ex);
                throw new DataAccessException(
                        "Une autre instance de PAIE 237 ou une restauration est deja en cours sur cette base.", ex);
            } catch (IOException | RuntimeException ex) {
                fermerSilencieusement(canal, ex);
                throw ex;
            }
        }
    }

    private static void fermerSilencieusement(FileChannel canal, Throwable cause) {
        try {
            canal.close();
        } catch (IOException ex) {
            cause.addSuppressed(ex);
        }
    }

    @Override
    public void close() throws IOException {
        synchronized (REGISTRE) {
            if (ferme) {
                return;
            }
            ferme = true;
            partage.references--;
            if (partage.references > 0) {
                return;
            }
            PARTAGES.remove(fichier, partage);
            try {
                if (partage.verrou.isValid()) {
                    partage.verrou.release();
                }
            } finally {
                partage.canal.close();
            }
        }
    }

    private static final class Partage {
        private final FileChannel canal;
        private final FileLock verrou;
        private int references;

        private Partage(FileChannel canal, FileLock verrou) {
            this.canal = canal;
            this.verrou = verrou;
        }
    }
}

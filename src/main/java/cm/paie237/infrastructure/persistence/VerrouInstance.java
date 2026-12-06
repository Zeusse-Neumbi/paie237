package cm.paie237.infrastructure.persistence;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.jspecify.annotations.Nullable;

/**
 * Verrou exclusif inter-processus sur le fichier {@code <base>.lock}.
 *
 * <p>Le verrou est pris pour toute la duree de la restauration. Il complete le verrou
 * en memoire de {@link Database} : celui-ci serialise les operations d'une instance,
 * celui-ci empeche deux processus PAIE 237 de remplacer la base en meme temps.</p>
 */
final class VerrouInstance implements AutoCloseable {

    private static final String SUFFIXE = ".lock";

    private final FileChannel canal;
    private final FileLock verrou;

    private VerrouInstance(FileChannel canal, FileLock verrou) {
        this.canal = canal;
        this.verrou = verrou;
    }

    static Path fichier(Path base) {
        return Path.of(base + SUFFIXE);
    }

    static VerrouInstance acquerir(Path base) throws IOException {
        Path fichier = fichier(base);
        Path parent = fichier.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        FileChannel canal = FileChannel.open(fichier, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            @Nullable FileLock verrou = canal.tryLock();
            if (verrou == null) {
                throw new DataAccessException("Une autre instance de PAIE 237 utilise la base : restauration refusee.");
            }
            return new VerrouInstance(canal, verrou);
        } catch (OverlappingFileLockException ex) {
            fermerSilencieusement(canal, ex);
            throw new DataAccessException(
                    "Une autre instance de PAIE 237 ou une restauration est deja en cours sur cette base.", ex);
        } catch (IOException | RuntimeException ex) {
            fermerSilencieusement(canal, ex);
            throw ex;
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
        try {
            if (verrou.isValid()) {
                verrou.release();
            }
        } finally {
            canal.close();
        }
    }
}

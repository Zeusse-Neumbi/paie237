package cm.paie237.infrastructure.persistence;

import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.repository.GestionnaireSauvegarde;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteConfig;

/**
 * Adaptateur SQLite de sauvegarde et de restauration.
 *
 * <p>La sauvegarde utilise {@code VACUUM INTO} : SQLite ecrit une copie coherente et
 * compacte dans un fichier temporaire, verifiee avant son renommage atomique. Une
 * restauration valide le candidat, purge le journal WAL, remplace le fichier par
 * renommage atomique puis rejoue les migrations. La base d'origine est conservee a la
 * fois par une sauvegarde logique et par un renommage de secours, ce qui permet un
 * retour arriere si l'initialisation echoue.</p>
 */
public final class SauvegardeSqlite implements GestionnaireSauvegarde {

    private static final Logger LOG = LoggerFactory.getLogger(SauvegardeSqlite.class);
    private static final byte[] ENTETE_SQLITE = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
    private static final long TAILLE_MINIMALE = 512L;
    private static final String PREFIXE_SAUVEGARDE_SECURITE = "sauvegarde-avant-restauration-";
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final List<String> TABLES_OBLIGATOIRES = List.of(
            "entreprise",
            "utilisateur",
            "employe",
            "contrat",
            "periode_paie",
            "element_paie",
            "bulletin",
            "ligne_bulletin",
            "parametre_paie",
            "bareme_irpp",
            "journal_audit",
            "parametre_app");

    private final Database database;

    public SauvegardeSqlite(Database database) {
        this.database = database;
    }

    @Override
    public Path fichierBase() {
        return database.fichier();
    }

    @Override
    public void sauvegarder(Path destination) {
        Path cible = destination.toAbsolutePath().normalize();
        Path parent = cible.getParent();
        Path nom = cible.getFileName();
        if (parent == null || nom == null) {
            throw new DataAccessException("Destination de sauvegarde invalide : " + destination);
        }
        if (cible.equals(database.fichier()) || estFichierDeTravail(cible)) {
            throw new DataAccessException("La sauvegarde ne peut pas ecraser la base vive ou ses fichiers WAL.");
        }
        Path temporaire = parent.resolve("." + nom + ".tmp-" + UUID.randomUUID() + ".db");
        try {
            Files.createDirectories(parent);
            if (Files.exists(cible)) {
                throw new DataAccessException("Le fichier de sauvegarde existe deja : " + cible);
            }
            database.avecConnexion(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("VACUUM INTO ?")) {
                    statement.setString(1, temporaire.toString());
                    statement.execute();
                }
                return Boolean.TRUE;
            });
            verifier(temporaire);
            deplacerAtomiquement(temporaire, cible);
            LOG.info("Sauvegarde SQLite creee : {}", cible);
        } catch (IOException ex) {
            throw new DataAccessException("Creation de la sauvegarde impossible : " + cible, ex);
        } finally {
            supprimerSilencieusement(temporaire);
        }
    }

    @Override
    public int verifier(Path candidat) {
        Path fichier = candidat.toAbsolutePath().normalize();
        try {
            if (!Files.exists(fichier)) {
                throw new DataAccessException("Fichier de sauvegarde introuvable : " + fichier);
            }
            if (Files.isDirectory(fichier)) {
                throw new DataAccessException("La sauvegarde doit etre un fichier, pas un dossier : " + fichier);
            }
            if (!Files.isRegularFile(fichier)) {
                throw new DataAccessException("La sauvegarde doit etre un fichier regulier : " + fichier);
            }
            if (Files.size(fichier) < TAILLE_MINIMALE) {
                throw new DataAccessException("Fichier de sauvegarde vide ou tronque : " + fichier);
            }
            Path wal = Path.of(fichier + "-wal");
            if (Files.exists(wal) && Files.size(wal) > 0) {
                throw new DataAccessException("Sauvegarde incomplete : un fichier WAL non integre accompagne " + fichier
                        + ". Utilisez une sauvegarde creee par l'application.");
            }
            verifierEntete(fichier);
            return verifierBase(fichier);
        } catch (IOException ex) {
            throw new DataAccessException("Verification de la sauvegarde impossible : " + fichier, ex);
        }
    }

    @Override
    public ResultatRestauration restaurer(Path candidat, Path dossierSauvegardes) {
        Path source = Objects.requireNonNull(candidat, "Le fichier de sauvegarde est obligatoire.")
                .toAbsolutePath()
                .normalize();
        Path dossier = Objects.requireNonNull(
                        dossierSauvegardes, "Le dossier de sauvegarde de securite est obligatoire.")
                .toAbsolutePath()
                .normalize();
        return database.enExclusivite(() -> restaurerSousVerrou(source, dossier));
    }

    private ResultatRestauration restaurerSousVerrou(Path source, Path dossier) {
        Path base = database.fichier();
        Path parent = base.getParent();
        Path nom = base.getFileName();
        if (parent == null || nom == null) {
            throw new DataAccessException("Emplacement de la base vive invalide : " + base);
        }
        if (source.equals(base) || estFichierDeTravail(source) || memeFichier(source, base)) {
            throw new DataAccessException("La base vive ne peut pas etre restauree sur elle-meme.");
        }

        String identifiant = UUID.randomUUID().toString();
        Path copie = parent.resolve("." + nom + ".restauration-" + identifiant + ".tmp");
        Path ancienne = parent.resolve("." + nom + ".avant-restauration-" + identifiant + ".tmp");
        boolean ancienneDeplacee = false;
        try {
            int versionSource = verifier(source);
            verifierWalLibre();
            Files.copy(source, copie, StandardCopyOption.REPLACE_EXISTING);
            verifier(copie);
            Files.createDirectories(dossier);
            Path securite = dossier.resolve(PREFIXE_SAUVEGARDE_SECURITE
                    + LocalDateTime.now(ZoneOffset.UTC).format(HORODATAGE) + "-" + identifiant + ".db");
            sauvegarder(securite);

            Files.move(base, ancienne, StandardCopyOption.ATOMIC_MOVE);
            ancienneDeplacee = true;
            try {
                Files.move(copie, base, StandardCopyOption.ATOMIC_MOVE);
                database.initialiser();
                verifierBaseRestauree(base);
            } catch (IOException | RuntimeException ex) {
                restaurerAncienneBase(base, ancienne, ex);
                ancienneDeplacee = false;
                throw ex;
            }

            supprimerSilencieusement(ancienne);
            ancienneDeplacee = false;
            LOG.info(
                    "Base SQLite restauree depuis {} (version {}) ; sauvegarde de securite {}",
                    source,
                    versionSource,
                    securite);
            return new ResultatRestauration(securite, versionSource);
        } catch (IOException ex) {
            throw new DataAccessException("Restauration de la base impossible : " + source, ex);
        } finally {
            supprimerSilencieusement(copie);
            if (!ancienneDeplacee) {
                supprimerSilencieusement(ancienne);
            }
        }
    }

    private void verifierWalLibre() throws IOException {
        int busy = database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("PRAGMA wal_checkpoint(TRUNCATE)")) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        });
        if (busy != 0) {
            throw new DataAccessException(
                    "La base est utilisee par un autre processus : restauration refusee pour eviter une perte de donnees.");
        }
        supprimerFichiersTravail(database.fichier());
    }

    private static void verifierBaseRestauree(Path base) {
        int version = verifierBase(base);
        if (version != Database.VERSION_SCHEMA) {
            throw new DataAccessException("Version de schema inattendue apres restauration : " + version
                    + " au lieu de " + Database.VERSION_SCHEMA + ".");
        }
    }

    private void restaurerAncienneBase(Path base, Path ancienne, Exception cause) {
        try {
            supprimerFichiersBase(base);
            Files.move(ancienne, base, StandardCopyOption.ATOMIC_MOVE);
            database.initialiser();
            LOG.warn("Restauration annulee : la base d'origine a ete remise en place.");
        } catch (IOException | RuntimeException rollback) {
            cause.addSuppressed(rollback);
            throw new DataAccessException(
                    "Restauration echouee et base d'origine non remise en place. La sauvegarde de securite reste disponible.",
                    cause);
        }
    }

    /**
     * Supprime les fichiers annexes du journal. Un echec doit interrompre la
     * restauration : un WAL residuel applique a un autre fichier le corromprait.
     */
    private static void supprimerFichiersTravail(Path base) throws IOException {
        Files.deleteIfExists(Path.of(base + "-wal"));
        Files.deleteIfExists(Path.of(base + "-shm"));
        Files.deleteIfExists(Path.of(base + "-journal"));
    }

    private static void supprimerFichiersBase(Path base) throws IOException {
        Files.deleteIfExists(base);
        supprimerFichiersTravail(base);
    }

    private static int verifierBase(Path fichier) {
        SQLiteConfig configuration = new SQLiteConfig();
        configuration.setReadOnly(true);
        try (Connection connection =
                DriverManager.getConnection("jdbc:sqlite:" + fichier, configuration.toProperties())) {
            String integrite = lireIntegrite(connection);
            if (!"ok".equals(integrite)) {
                throw new DataAccessException("La base de sauvegarde est corrompue : " + integrite);
            }
            int version = lireVersion(connection);
            if (version < 1) {
                throw new DataAccessException("Le fichier n'est pas une base PAIE 237 : version de schema absente.");
            }
            if (version > Database.VERSION_SCHEMA) {
                throw new DataAccessException("Version de schema " + version + " plus recente que l'application ("
                        + Database.VERSION_SCHEMA + ") : mettez l'application a jour.");
            }
            verifierTables(connection);
            return version;
        } catch (SQLException ex) {
            throw new DataAccessException("Lecture de la sauvegarde impossible : " + fichier, ex);
        }
    }

    private static String lireIntegrite(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA integrity_check")) {
            if (!resultSet.next()) {
                return "aucun resultat";
            }
            String premier = resultSet.getString(1);
            while (resultSet.next()) {
                String suivant = resultSet.getString(1);
                if (!"ok".equals(suivant)) {
                    return suivant == null ? "illisible" : suivant;
                }
            }
            return premier == null ? "illisible" : premier;
        }
    }

    private static int lireVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA user_version")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        }
    }

    private static void verifierTables(Connection connection) throws SQLException {
        Set<String> tables = new HashSet<>();
        try (PreparedStatement statement =
                        connection.prepareStatement("SELECT name FROM sqlite_master WHERE type = 'table'");
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String nom = resultSet.getString(1);
                if (nom != null) {
                    tables.add(nom);
                }
            }
        }
        for (String table : TABLES_OBLIGATOIRES) {
            if (!tables.contains(table)) {
                throw new DataAccessException("Base PAIE 237 incomplete : table " + table + " absente.");
            }
        }
    }

    private static void verifierEntete(Path fichier) throws IOException {
        byte[] entete = new byte[ENTETE_SQLITE.length];
        try (InputStream flux = Files.newInputStream(fichier, StandardOpenOption.READ)) {
            int lus = flux.readNBytes(entete, 0, entete.length);
            if (lus < entete.length || !Arrays.equals(entete, ENTETE_SQLITE)) {
                throw new DataAccessException("Le fichier n'est pas une base SQLite : " + fichier);
            }
        }
    }

    private static void deplacerAtomiquement(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, destination);
        }
    }

    private static boolean memeFichier(Path premier, Path second) {
        try {
            return Files.exists(premier) && Files.exists(second) && Files.isSameFile(premier, second);
        } catch (IOException ex) {
            return false;
        }
    }

    private boolean estFichierDeTravail(Path chemin) {
        Path base = database.fichier();
        return chemin.equals(Path.of(base + "-wal")) || chemin.equals(Path.of(base + "-shm"));
    }

    private static void supprimerSilencieusement(Path... chemins) {
        for (Path chemin : chemins) {
            try {
                Files.deleteIfExists(chemin);
            } catch (IOException ex) {
                LOG.warn("Suppression impossible : {}", chemin, ex);
            }
        }
    }
}

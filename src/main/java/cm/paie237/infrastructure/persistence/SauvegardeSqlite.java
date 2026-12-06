package cm.paie237.infrastructure.persistence;

import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.repository.GestionnaireSauvegarde;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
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
 * restauration valide le candidat, ecrit une sauvegarde de securite, verifie le journal
 * WAL, remplace la base par un renommage atomique puis rejoue les migrations. Un
 * {@link VerrouInstance} inter-processus couvre toute la section critique.</p>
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
            "rubrique",
            "periode_paie",
            "element_paie",
            "bulletin",
            "ligne_bulletin",
            "parametre_paie",
            "bareme_irpp",
            "journal_audit",
            "parametre_app");
    private static final List<String> TRIGGERS_OBLIGATOIRES = List.of("trg_audit_no_update", "trg_audit_no_delete");
    private static final List<String> INDEX_OBLIGATOIRES = List.of("ux_contrat_actif");
    private static final List<String> VUES_OBLIGATOIRES = List.of("vue_etat_paie");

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
            refuserJournalNonVide(fichier);
            verifierEntete(fichier);
            return verifierBase(fichier);
        } catch (IOException ex) {
            throw new DataAccessException("Verification de la sauvegarde impossible : " + fichier, ex);
        }
    }

    @Override
    @SuppressWarnings("try")
    public ResultatRestauration restaurer(Path candidat, Path dossierSauvegardes) {
        Path source = Objects.requireNonNull(candidat, "Le fichier de sauvegarde est obligatoire.")
                .toAbsolutePath()
                .normalize();
        Path dossier = Objects.requireNonNull(
                        dossierSauvegardes, "Le dossier de sauvegarde de securite est obligatoire.")
                .toAbsolutePath()
                .normalize();
        return database.enExclusivite(() -> {
            Path base = database.fichier();
            try (VerrouInstance verrou = VerrouInstance.acquerir(base)) {
                return restaurerSousVerrou(source, dossier);
            } catch (IOException ex) {
                throw new DataAccessException("Restauration impossible : verrou inter-processus indisponible.", ex);
            }
        });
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
        try {
            int versionSource = verifier(source);
            refuserJournalNonVide(base);
            Files.copy(source, copie, StandardCopyOption.REPLACE_EXISTING);
            verifier(copie);
            Files.createDirectories(dossier);
            Path securite = dossier.resolve(PREFIXE_SAUVEGARDE_SECURITE
                    + LocalDateTime.now(ZoneOffset.UTC).format(HORODATAGE) + "-" + identifiant + ".db");
            sauvegarder(securite);
            preparerFichiersTravail(base);
            basculer(copie, base, base);
            try {
                database.initialiser();
                verifierBaseRestauree(base);
            } catch (RuntimeException ex) {
                remonterDepuisSauvegarde(base, securite, ex);
                throw ex;
            }
            RestaurationInterrompue.nettoyer(base);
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
        }
    }

    /**
     * Verifie que le journal WAL est vide, puis supprime les fichiers annexes. Cette
     * etape a lieu apres la sauvegarde de securite et juste avant la bascule : toute
     * connexion ouverte auparavant aurait pu recreer des fichiers WAL applicables au
     * fichier restaure.
     */
    private void preparerFichiersTravail(Path base) {
        try {
            refuserJournalNonVide(base);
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
            refuserJournalNonVide(base);
            RestaurationInterrompue.supprimerFichiersTravail(base);
        } catch (IOException ex) {
            throw new DataAccessException("Preparation des fichiers SQLite impossible : " + base, ex);
        }
    }

    /**
     * Remplace la base par {@code nouveau}. Le chemin nominal est un renommage atomique
     * unique ; si le systeme de fichiers ne le supporte pas, le protocole marqueur de
     * {@link RestaurationInterrompue} permet de restaurer {@code etatARestaurer} au
     * prochain demarrage.
     */
    private static void basculer(Path nouveau, Path base, Path etatARestaurer) throws IOException {
        try {
            Files.move(nouveau, base, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return;
        } catch (AtomicMoveNotSupportedException | FileAlreadyExistsException ex) {
            LOG.warn("ATOMIC_MOVE indisponible pour {} : bascule avec marqueur de recuperation.", base);
        }

        Path sauvegarde = RestaurationInterrompue.sauvegarde(base);
        Path marqueur = RestaurationInterrompue.marqueur(base);
        Files.copy(etatARestaurer, sauvegarde, StandardCopyOption.REPLACE_EXISTING);
        forcer(sauvegarde);
        ecrireMarqueur(marqueur);
        Files.move(nouveau, base, StandardCopyOption.REPLACE_EXISTING);
        Files.deleteIfExists(marqueur);
        RestaurationInterrompue.nettoyer(base);
    }

    private void remonterDepuisSauvegarde(Path base, Path securite, RuntimeException cause) {
        Path temporaire = Path.of(base + ".rollback-" + UUID.randomUUID() + ".tmp");
        try {
            Files.copy(securite, temporaire, StandardCopyOption.REPLACE_EXISTING);
            verifier(temporaire);
            RestaurationInterrompue.supprimerFichiersTravail(base);
            basculer(temporaire, base, securite);
            database.initialiser();
            RestaurationInterrompue.nettoyer(base);
            LOG.warn("Restauration annulee : la base d'origine a ete remise en place.");
        } catch (IOException | RuntimeException rollback) {
            cause.addSuppressed(rollback);
            throw new DataAccessException(
                    "Restauration echouee et base d'origine non remise en place. Sauvegarde de securite conservee : "
                            + securite,
                    cause);
        } finally {
            supprimerSilencieusement(temporaire);
        }
    }

    private static void ecrireMarqueur(Path marqueur) throws IOException {
        try (FileChannel canal = FileChannel.open(marqueur, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            canal.write(ByteBuffer.wrap("restauration SQLite en cours".getBytes(StandardCharsets.US_ASCII)));
            canal.force(true);
        }
    }

    private static void forcer(Path fichier) throws IOException {
        try (FileChannel canal = FileChannel.open(fichier, StandardOpenOption.WRITE)) {
            canal.force(true);
        }
    }

    private static void refuserJournalNonVide(Path base) throws IOException {
        Path journal = Path.of(base + "-journal");
        if (Files.exists(journal) && Files.size(journal) > 0) {
            throw new DataAccessException("Un journal SQLite non vide accompagne " + base + " : restauration refusee.");
        }
    }

    private static void verifierBaseRestauree(Path base) {
        int version = verifierBase(base);
        if (version != Database.VERSION_SCHEMA) {
            throw new DataAccessException("Version de schema inattendue apres restauration : " + version
                    + " au lieu de " + Database.VERSION_SCHEMA + ".");
        }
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
            verifierObjets(connection);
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

    private static void verifierObjets(Connection connection) throws SQLException {
        Set<String> objets = new HashSet<>();
        try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT type, name FROM sqlite_master WHERE type IN ('table', 'trigger', 'index', 'view')");
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String type = resultSet.getString(1);
                String nom = resultSet.getString(2);
                if (type != null && nom != null) {
                    objets.add(type + ":" + nom);
                }
            }
        }
        verifierObjets(objets, "table", TABLES_OBLIGATOIRES);
        verifierObjets(objets, "trigger", TRIGGERS_OBLIGATOIRES);
        verifierObjets(objets, "index", INDEX_OBLIGATOIRES);
        verifierObjets(objets, "view", VUES_OBLIGATOIRES);
    }

    private static void verifierObjets(Set<String> objets, String type, List<String> obligatoires) {
        for (String nom : obligatoires) {
            if (!objets.contains(type + ":" + nom)) {
                throw new DataAccessException("Base PAIE 237 incomplete : " + type + " " + nom + " absent.");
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

package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.ResultatRestauration;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie la sauvegarde, la verification et la restauration SQLite sur une base temporaire. */
class SauvegardeSqliteTest {

    private static final byte[] ENTETE_SQLITE = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path dossier;

    private Path base;
    private Database database;
    private SauvegardeSqlite sauvegarde;

    @BeforeEach
    void preparerLaBase() {
        base = dossier.resolve("paie.db");
        database = new Database(base);
        database.initialiser();
        sauvegarde = new SauvegardeSqlite(database);
    }

    @Test
    void creeUneSauvegardeCoherenteEtVerifiee() throws IOException {
        ajouterEmploye("E001");
        Path destination = dossier.resolve("exports/Mes sauvegardes/paie 2026-12-06.db");

        sauvegarde.sauvegarder(destination);

        assertThat(destination).isRegularFile();
        assertThat(Arrays.copyOf(Files.readAllBytes(destination), ENTETE_SQLITE.length))
                .isEqualTo(ENTETE_SQLITE);
        assertThat(sauvegarde.verifier(destination)).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(compter(destination, "employe")).isEqualTo(1);
        assertThat(sauvegarde.fichierBase()).isEqualTo(base.toAbsolutePath());
    }

    @Test
    void restaureLesDonneesEtConserveUneSauvegardeDeSecurite() {
        ajouterEmploye("E001");
        Path sauvegardeInitiale = dossier.resolve("sauvegardes/paie-2026-12-06.db");
        sauvegarde.sauvegarder(sauvegardeInitiale);
        ajouterEmploye("E002");
        assertThat(compter("employe")).isEqualTo(2);

        ResultatRestauration resultat = sauvegarde.restaurer(sauvegardeInitiale, dossier.resolve("sauvegardes"));

        assertThat(resultat.versionSource()).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        assertThat(sauvegarde.verifier(resultat.sauvegardeSecurite())).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(compter("employe")).isEqualTo(1);
        assertThat(matricules()).containsExactly("E001");
        assertThat(compter(resultat.sauvegardeSecurite(), "employe")).isEqualTo(2);
    }

    @Test
    void refuseUnFichierVide() throws IOException {
        Path vide = dossier.resolve("vide.db");
        Files.createFile(vide);

        assertThatThrownBy(() -> sauvegarde.verifier(vide))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("vide");
    }

    @Test
    void refuseUnDossierOuUnFichierAbsent() {
        assertThatThrownBy(() -> sauvegarde.verifier(dossier))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("dossier");
        assertThatThrownBy(() -> sauvegarde.verifier(dossier.resolve("absente.db")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void refuseUneBaseSqliteSansVersionDeSchema() throws SQLException {
        Path candidate = dossier.resolve("sans-version.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + candidate);
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE autre (id INTEGER PRIMARY KEY)");
        }

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("version de schema absente");
    }

    @Test
    void refuseUnFichierQuiNestPasSqlite() throws IOException {
        Path texte = dossier.resolve("notes.db");
        Files.writeString(texte, "ceci n'est pas une base SQLite ".repeat(32), StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.verifier(texte))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("SQLite");
    }

    @Test
    void refuseUneBaseSansTableRubrique() throws Exception {
        Path candidate = dossier.resolve("sans-rubrique.db");
        sauvegarde.sauvegarder(candidate);
        executerSql(candidate, "DROP TABLE rubrique");

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("rubrique");
    }

    @Test
    void refuseUneBaseSansTriggerAudit() throws Exception {
        Path candidate = dossier.resolve("sans-trigger.db");
        sauvegarde.sauvegarder(candidate);
        executerSql(candidate, "DROP TRIGGER trg_audit_no_update");

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("trg_audit_no_update");
    }

    @Test
    void refuseUneBaseSansColonneEssentielle() throws Exception {
        Path candidate = dossier.resolve("sans-colonne.db");
        sauvegarde.sauvegarder(candidate);
        executerSql(
                candidate,
                "DROP TABLE rubrique",
                "CREATE TABLE rubrique (id INTEGER PRIMARY KEY, libelle TEXT NOT NULL)");

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("colonne code");
    }

    @Test
    void refuseUnTriggerAuditSansDefinitionAttendue() throws Exception {
        Path candidate = dossier.resolve("trigger-faible.db");
        sauvegarde.sauvegarder(candidate);
        executerSql(
                candidate,
                "DROP TRIGGER trg_audit_no_delete",
                "CREATE TRIGGER trg_audit_no_delete BEFORE DELETE ON journal_audit BEGIN SELECT 1; END;");

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("trg_audit_no_delete");
    }

    @Test
    void refuseUnIndexContratNonUnique() throws Exception {
        Path candidate = dossier.resolve("index-faible.db");
        sauvegarde.sauvegarder(candidate);
        executerSql(candidate, "DROP INDEX ux_contrat_actif", "CREATE INDEX ux_contrat_actif ON contrat(employe_id)");

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ux_contrat_actif");
    }

    @Test
    void refuseUneSauvegardeAvecUnJournalNonVide() throws Exception {
        Path candidate = dossier.resolve("journal.db");
        sauvegarde.sauvegarder(candidate);
        Files.writeString(Path.of(candidate + "-journal"), "journal chaud", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("journal");
    }

    @Test
    void refuseUneRestaurationSiLaBaseViveALUnJournalNonVide() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/journal-live.db");
        sauvegarde.sauvegarder(candidate);
        Files.writeString(Path.of(base + "-journal"), "journal chaud", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.restaurer(candidate, dossier.resolve("sauvegardes")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("journal");
        Files.deleteIfExists(Path.of(base + "-journal"));
        assertThat(matricules()).containsExactly("E001");
    }

    @Test
    void restaureUneBaseDontLesFichiersWalSontPresents() throws Exception {
        ajouterEmploye("E001");
        Path sauvegardeInitiale = dossier.resolve("sauvegardes/wal.db");
        sauvegarde.sauvegarder(sauvegardeInitiale);
        creerWalAvecDonnees("E002");
        assertThat(Files.size(Path.of(base + "-wal"))).isPositive();
        assertThat(Path.of(base + "-shm")).exists();

        ResultatRestauration resultat = sauvegarde.restaurer(sauvegardeInitiale, dossier.resolve("sauvegardes"));

        Path walApres = Path.of(base + "-wal");
        if (Files.exists(walApres)) {
            assertThat(Files.size(walApres)).isZero();
        }
        assertThat(matricules()).containsExactly("E001");
        assertThat(compter(resultat.sauvegardeSecurite(), "employe")).isEqualTo(2);
    }

    @Test
    void uneDefaillanceInjecteeApresLaBasculeRemetLaBaseDOrigine() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/rollback.db");
        sauvegarde.sauvegarder(candidate);
        ajouterEmploye("E002");
        SauvegardeSqlite avecPanne = new SauvegardeSqlite(database, () -> {
            throw new DataAccessException("panne injectee apres bascule");
        });

        assertThatThrownBy(() -> avecPanne.restaurer(candidate, dossier.resolve("sauvegardes")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("panne injectee");

        assertThat(matricules()).containsExactly("E001", "E002");
        assertThat(compter("employe")).isEqualTo(2);
        try (Stream<Path> fichiers = Files.list(dossier.resolve("sauvegardes"))) {
            assertThat(fichiers.map(chemin -> chemin.getFileName().toString())
                            .filter(nom -> nom.startsWith("sauvegarde-avant-restauration-"))
                            .toList())
                    .hasSize(1);
        }
    }

    @Test
    void restaureUneSauvegardeSourceEnLectureSeule() throws Exception {
        Assumptions.assumeTrue(
                Files.getFileStore(dossier).supportsFileAttributeView("posix"),
                "Permissions POSIX requises pour rendre la sauvegarde source non inscriptible.");
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/lecture-seule.db");
        sauvegarde.sauvegarder(candidate);
        Files.setPosixFilePermissions(candidate, PosixFilePermissions.fromString("r--r--r--"));
        try {
            ResultatRestauration resultat = sauvegarde.restaurer(candidate, dossier.resolve("sauvegardes"));

            assertThat(matricules()).containsExactly("E001");
            assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        } finally {
            Files.setPosixFilePermissions(candidate, PosixFilePermissions.fromString("rw-r--r--"));
        }
    }

    @Test
    void restaureSansDeadlockAvecUnMarqueurResiduel() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/marqueur.db");
        sauvegarde.sauvegarder(candidate);
        ajouterEmploye("E002");
        Files.copy(candidate, RestaurationInterrompue.sauvegarde(base), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(RestaurationInterrompue.marqueur(base), "marqueur residuel", StandardCharsets.US_ASCII);

        ResultatRestauration resultat = sauvegarde.restaurer(candidate, dossier.resolve("sauvegardes"));

        assertThat(matricules()).containsExactly("E001");
        assertThat(RestaurationInterrompue.marqueur(base)).doesNotExist();
        assertThat(RestaurationInterrompue.sauvegarde(base)).doesNotExist();
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
    }

    @Test
    void unEchecDeNettoyageDesMarqueursEstFatalEtConserveLaBase() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/nettoyage.db");
        sauvegarde.sauvegarder(candidate);
        ajouterEmploye("E002");
        Path marqueur = RestaurationInterrompue.marqueur(base);
        Files.createDirectories(marqueur);
        Files.writeString(marqueur.resolve("obstacle"), "nettoyage impossible", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.restaurer(candidate, dossier.resolve("sauvegardes")))
                .isInstanceOf(DataAccessException.class);

        assertThat(matricules()).containsExactly("E001", "E002");
        assertThat(compter("employe")).isEqualTo(2);
    }

    @Test
    void reprendUneRestaurationInterrompueApresBascule() throws Exception {
        ajouterEmploye("E001");
        Path etatAvant = dossier.resolve("sauvegardes/avant.db");
        sauvegarde.sauvegarder(etatAvant);
        ajouterEmploye("E002");
        Files.copy(etatAvant, RestaurationInterrompue.sauvegarde(base), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(RestaurationInterrompue.marqueur(base), "restauration", StandardCharsets.US_ASCII);
        Files.writeString(Path.of(base + "-wal"), "wal obsolete", StandardCharsets.US_ASCII);
        Files.writeString(Path.of(base + "-shm"), "shm obsolete", StandardCharsets.US_ASCII);

        new Database(base).initialiser();

        assertThat(matricules()).containsExactly("E001");
        assertThat(RestaurationInterrompue.marqueur(base)).doesNotExist();
        assertThat(RestaurationInterrompue.sauvegarde(base)).doesNotExist();
        assertThat(Path.of(base + "-wal")).doesNotExist();
        assertThat(Path.of(base + "-shm")).doesNotExist();
    }

    @Test
    void refuseUneRestaurationQuandUnAutreProcessusDetientLeVerrou() throws Exception {
        ajouterEmploye("E001");
        Path sauvegardeInitiale = dossier.resolve("sauvegardes/verrou.db");
        sauvegarde.sauvegarder(sauvegardeInitiale);
        try (FileChannel canal =
                FileChannel.open(VerrouInstance.fichier(base), StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            FileLock verrou = Objects.requireNonNull(canal.tryLock(), "Verrou de test indisponible.");
            try {
                assertThatThrownBy(() -> sauvegarde.restaurer(sauvegardeInitiale, dossier.resolve("sauvegardes")))
                        .isInstanceOf(DataAccessException.class)
                        .hasMessageContaining("instance");
            } finally {
                verrou.release();
            }
        }

        assertThat(compter("employe")).isEqualTo(1);
        ResultatRestauration resultat = sauvegarde.restaurer(sauvegardeInitiale, dossier.resolve("sauvegardes"));
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
    }

    @Test
    void restaurePendantQuUneInstanceApplicativeTientLeVerrou() throws Exception {
        ajouterEmploye("E001");
        Path sauvegardeInitiale = dossier.resolve("sauvegardes/instance-app.db");
        sauvegarde.sauvegarder(sauvegardeInitiale);
        try (VerrouInstance verrou = VerrouInstance.acquerir(base)) {
            assertThat(verrou).isNotNull();
            ResultatRestauration resultat = sauvegarde.restaurer(sauvegardeInitiale, dossier.resolve("sauvegardes"));
            assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        }
        assertThat(compter("employe")).isEqualTo(1);
    }

    @Test
    void refuseUneSauvegardeAccompagneeDUnWalNonIntegre() throws IOException {
        Path candidate = dossier.resolve("wal.db");
        sauvegarde.sauvegarder(candidate);
        Files.writeString(Path.of(candidate + "-wal"), "donnees non integrees", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("WAL");
    }

    @Test
    void refuseUneVersionDeSchemaPlusRecente() throws IOException, SQLException {
        Path candidate = dossier.resolve("future.db");
        sauvegarde.sauvegarder(candidate);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + candidate);
                Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = 99");
        }

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("plus recente");
    }

    @Test
    void refuseUneBaseSansSchemaPaie() throws SQLException {
        Path candidate = dossier.resolve("autre-base.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + candidate);
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE autre (id INTEGER PRIMARY KEY)");
            statement.execute("PRAGMA user_version = 1");
        }

        assertThatThrownBy(() -> sauvegarde.verifier(candidate))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("incomplete");
    }

    @Test
    void refuseUnFichierCorrompu() throws IOException {
        Path corrompu = dossier.resolve("corrompu.db");
        byte[] contenu = new byte[4096];
        System.arraycopy(ENTETE_SQLITE, 0, contenu, 0, ENTETE_SQLITE.length);
        Arrays.fill(contenu, ENTETE_SQLITE.length, contenu.length, (byte) 0x5A);
        Files.write(corrompu, contenu);

        assertThatThrownBy(() -> sauvegarde.verifier(corrompu)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void refuseDEcraserUneSauvegardeExistante() throws IOException {
        Path destination = dossier.resolve("existante.db");
        Files.writeString(destination, "occupe", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.sauvegarder(destination))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("existe deja");
    }

    @Test
    void refuseLaBaseViveCommeDestination() {
        assertThatThrownBy(() -> sauvegarde.sauvegarder(base))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("base vive");
    }

    @Test
    void refuseLaBaseViveCommeSourceDeRestauration() {
        assertThatThrownBy(() -> sauvegarde.restaurer(base, dossier.resolve("securite")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("elle-meme");
    }

    @Test
    void unEchecDeRestaurationLaisseLaBaseIntacte() throws IOException {
        ajouterEmploye("E001");
        ajouterEmploye("E002");
        Path corrompu = dossier.resolve("mauvais.db");
        Files.writeString(corrompu, "pas une base SQLite", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> sauvegarde.restaurer(corrompu, dossier.resolve("securite")))
                .isInstanceOf(DataAccessException.class);

        assertThat(compter("employe")).isEqualTo(2);
        assertThat(matricules()).containsExactly("E001", "E002");
        assertThat(dossier.resolve("securite")).doesNotExist();
    }

    @Test
    void unEchecDeNettoyageApresUneBasculeNonAtomiqueRemetLaBaseDOrigine() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/nettoyage-non-atomique.db");
        sauvegarde.sauvegarder(candidate);
        ajouterEmploye("E002");
        SauvegardeSqlite avecPanne = new SauvegardeSqlite(database, () -> {}, true, base -> {
            throw new IOException("echec de nettoyage injecte");
        });

        assertThatThrownBy(() -> avecPanne.restaurer(candidate, dossier.resolve("sauvegardes")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Restauration de la base impossible")
                .hasRootCauseMessage("echec de nettoyage injecte");

        assertThat(matricules()).containsExactly("E001", "E002");
        assertThat(RestaurationInterrompue.marqueur(base)).doesNotExist();
        assertThat(RestaurationInterrompue.sauvegarde(base)).doesNotExist();
        try (Stream<Path> fichiers = Files.list(dossier.resolve("sauvegardes"))) {
            assertThat(fichiers.map(chemin -> chemin.getFileName().toString())
                            .filter(nom -> nom.startsWith("sauvegarde-avant-restauration-"))
                            .toList())
                    .hasSize(1);
        }
    }

    @Test
    void restaureAvecUneBasculeNonAtomiqueEtUnMarqueurResiduel() throws Exception {
        ajouterEmploye("E001");
        Path candidate = dossier.resolve("sauvegardes/non-atomique.db");
        sauvegarde.sauvegarder(candidate);
        ajouterEmploye("E002");
        Files.writeString(RestaurationInterrompue.marqueur(base), "marqueur stale", StandardCharsets.US_ASCII);
        SauvegardeSqlite nonAtomique =
                new SauvegardeSqlite(database, () -> {}, true, RestaurationInterrompue::nettoyer);

        ResultatRestauration resultat = nonAtomique.restaurer(candidate, dossier.resolve("sauvegardes"));

        assertThat(matricules()).containsExactly("E001");
        assertThat(RestaurationInterrompue.marqueur(base)).doesNotExist();
        assertThat(RestaurationInterrompue.sauvegarde(base)).doesNotExist();
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        assertThat(compter(resultat.sauvegardeSecurite(), "employe")).isEqualTo(2);
    }

    @Test
    void remplaceUnMarqueurResiduelAvantLaBasculeNonAtomique() throws Exception {
        Path marqueur = dossier.resolve("paie.db.restauration-en-cours");
        Files.writeString(marqueur, "contenu perime plus long que le marqueur attendu", StandardCharsets.US_ASCII);

        SauvegardeSqlite.ecrireMarqueur(marqueur);

        assertThat(Files.readString(marqueur, StandardCharsets.US_ASCII)).isEqualTo("restauration SQLite en cours");
    }

    @Test
    @SuppressWarnings("try")
    void refuseUnVerrouDetenuParUnAutreProcessus() throws Exception {
        Path baseVerrou = dossier.resolve("inter-processus/paie.db");
        Files.createDirectories(baseVerrou.getParent());
        Path pret = dossier.resolve("verrou-pret.txt");
        String java = ProcessHandle.current()
                .info()
                .command()
                .orElseGet(() ->
                        Path.of(System.getProperty("java.home"), "bin", "java").toString());
        String classpath = Objects.requireNonNull(
                System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                "Classpath de test introuvable.");
        Process processus = new ProcessBuilder(
                        java,
                        "-cp",
                        classpath,
                        VerrouInstanceProcessus.class.getName(),
                        baseVerrou.toString(),
                        pret.toString())
                .redirectErrorStream(true)
                .start();
        try {
            attendreLeVerrou(pret, processus);
            assertThatThrownBy(() -> {
                        try (VerrouInstance ignore = VerrouInstance.acquerir(baseVerrou)) {
                            // Une seconde acquisition dans un autre processus doit echouer.
                        }
                    })
                    .isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("autre instance");
        } finally {
            processus.getOutputStream().close();
            if (!processus.waitFor(10, TimeUnit.SECONDS)) {
                processus.destroyForcibly();
                processus.waitFor();
            }
        }
    }

    private static void attendreLeVerrou(Path pret, Process processus) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < limite) {
            if (Files.exists(pret)) {
                return;
            }
            if (!processus.isAlive()) {
                throw new AssertionError("Processus de verrou termine prematurement : " + sortie(processus));
            }
            Thread.sleep(50);
        }
        processus.destroyForcibly();
        processus.waitFor();
        throw new AssertionError("Processus de verrou non demarre : " + sortie(processus));
    }

    private static String sortie(Process processus) throws IOException {
        return new String(processus.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }

    private void creerWalAvecDonnees(String matricule) throws IOException, SQLException {
        Path staging = dossier.resolve("wal-staging");
        Files.createDirectories(staging);
        Path baseCopie = staging.resolve("paie.db");
        Path walCopie = staging.resolve("paie.db-wal");
        Path shmCopie = staging.resolve("paie.db-shm");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + base)) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode = WAL");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employe (matricule, nom, prenom, date_embauche) VALUES (?, ?, ?, ?)")) {
                statement.setString(1, matricule);
                statement.setString(2, "Nom " + matricule);
                statement.setString(3, "Prenom " + matricule);
                statement.setString(4, "2026-01-01");
                statement.executeUpdate();
            }
            Files.copy(base, baseCopie, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(Path.of(base + "-wal"), walCopie, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(Path.of(base + "-shm"), shmCopie, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.copy(baseCopie, base, StandardCopyOption.REPLACE_EXISTING);
        Files.copy(walCopie, Path.of(base + "-wal"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(shmCopie, Path.of(base + "-shm"), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void executerSql(Path fichier, String... instructions) throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + fichier);
                Statement statement = connection.createStatement()) {
            for (String instruction : instructions) {
                statement.execute(instruction);
            }
        }
    }

    private void ajouterEmploye(String matricule) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employe (matricule, nom, prenom, date_embauche) VALUES (?, ?, ?, ?)")) {
                statement.setString(1, matricule);
                statement.setString(2, "Nom " + matricule);
                statement.setString(3, "Prenom " + matricule);
                statement.setString(4, "2026-01-01");
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private int compter(String table) {
        return compter(base, table);
    }

    private static int compter(Path fichier, String table) {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + fichier);
                Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        } catch (SQLException ex) {
            throw new DataAccessException("Lecture de la base impossible.", ex);
        }
    }

    private java.util.List<String> matricules() {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("SELECT matricule FROM employe ORDER BY matricule")) {
                java.util.List<String> valeurs = new java.util.ArrayList<>();
                while (resultSet.next()) {
                    valeurs.add(resultSet.getString(1));
                }
                return valeurs;
            }
        });
    }
}

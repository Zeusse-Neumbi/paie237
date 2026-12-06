package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.ResultatRestauration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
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

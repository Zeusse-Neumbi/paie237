package cm.paie237.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie le mode smoke non interactif des paquets natifs. */
class ModeSmokeTest {

    @TempDir
    Path dossier;

    @Test
    void initialiseLaBaseEtVerifieLaVersionEtLesTablesDuNoyau() throws Exception {
        Path base = dossier.resolve("smoke.db");

        ModeSmoke.Resultat resultat = ModeSmoke.initialiserEtVerifier(base);

        assertThat(base).exists();
        assertThat(resultat.versionSchema()).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(resultat.tablesVerifiees()).isEqualTo(ModeSmoke.TABLES_CORE.size());
        assertThat(resultat.tailleOctets()).isPositive();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + base)) {
            assertThat(lireEntier(connection, "PRAGMA user_version")).isEqualTo(Database.VERSION_SCHEMA);
            assertThat(compterUtilisateurs(connection)).isZero();
            for (String table : ModeSmoke.TABLES_CORE) {
                assertThat(tableExiste(connection, table)).as("table %s", table).isTrue();
            }
        }
    }

    @Test
    void executeRetourneZeroEtNeCreeAucunCompte() {
        Path base = dossier.resolve("smoke-execution.db");

        assertThat(ModeSmoke.executer(base)).isZero();

        assertThat(base).exists();
        assertThat(new Database(base).avecConnexion(ModeSmokeTest::compterUtilisateurs))
                .isZero();
    }

    @Test
    void executeRetourneUnCodeNonNulSurUneBaseIllisible() throws Exception {
        Path base = dossier.resolve("smoke-invalide.db");
        Files.writeString(base, "ceci n'est pas une base SQLite");

        assertThat(ModeSmoke.executer(base)).isNotZero();
    }

    @Test
    void refuseUneVersionDeSchemaPlusRecente() {
        Path base = dossier.resolve("smoke-version-future.db");
        Database database = new Database(base);
        database.initialiser();
        database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA user_version = 99");
            }
            return Boolean.TRUE;
        });

        assertThatThrownBy(() -> ModeSmoke.initialiserEtVerifier(base))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("99");
    }

    @Test
    void refuseUneTableDuNoyauManquante() {
        Path base = dossier.resolve("smoke-table-manquante.db");
        Database database = new Database(base);
        database.initialiser();
        database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("DROP TABLE ligne_bulletin");
            }
            return Boolean.TRUE;
        });

        assertThatThrownBy(() -> ModeSmoke.initialiserEtVerifier(base))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ligne_bulletin");
    }

    @Test
    void reconnaitLArgumentEtLaVariableDEnvironnement() {
        assertThat(ModeSmoke.estDemande(null, new String[] {})).isFalse();
        assertThat(ModeSmoke.estDemande("false", new String[] {"--autre"})).isFalse();
        assertThat(ModeSmoke.estDemande("0", new String[] {})).isFalse();
        assertThat(ModeSmoke.estDemande("true", new String[] {})).isTrue();
        assertThat(ModeSmoke.estDemande("TRUE", new String[] {})).isTrue();
        assertThat(ModeSmoke.estDemande(null, new String[] {ModeSmoke.ARGUMENT}))
                .isTrue();
    }

    private static int lireEntier(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt(1);
        }
    }

    private static int compterUtilisateurs(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM utilisateur")) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt(1);
        }
    }

    private static boolean tableExiste(Connection connection, String table) throws SQLException {
        try (var statement =
                connection.prepareStatement("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }
}

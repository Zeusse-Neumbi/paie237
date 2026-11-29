package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie le versionnement du schema et la compatibilite des bases existantes. */
class DatabaseMigrationTest {

    @TempDir
    Path dossier;

    @Test
    void creeUneBaseNeuveEnVersionCourante() {
        Database database = new Database(dossier.resolve("neuve.db"));

        database.initialiser();

        assertThat(versionSchema(database)).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(compter(database, "employe")).isZero();
        assertThat(compter(database, "rubrique")).isEqualTo(10);
    }

    @Test
    void neRejouePasLeSchemaSurUneBaseExistante() {
        Database database = new Database(dossier.resolve("existante.db"));
        database.initialiser();
        executer(database, "INSERT INTO entreprise (nom) VALUES ('Test')");

        database.initialiser();

        assertThat(versionSchema(database)).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(compter(database, "entreprise")).isEqualTo(1);
        assertThat(compter(database, "rubrique")).isEqualTo(10);
    }

    @Test
    void marqueUneBaseExistanteSansVersion() {
        Database database = new Database(dossier.resolve("ancienne.db"));
        database.initialiser();
        executer(database, "INSERT INTO entreprise (nom) VALUES ('Ancienne')");
        executer(database, "PRAGMA user_version = 0");

        database.initialiser();

        assertThat(versionSchema(database)).isEqualTo(Database.VERSION_SCHEMA);
        assertThat(compter(database, "entreprise")).isEqualTo(1);
    }

    @Test
    void refuseUneVersionPlusRecente() {
        Database database = new Database(dossier.resolve("future.db"));
        database.initialiser();
        executer(database, "PRAGMA user_version = 99");

        assertThatThrownBy(database::initialiser)
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("plus recente");
    }

    private static int versionSchema(Database database) {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("PRAGMA user_version")) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }

    private static void executer(Database database, String sql) {
        database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
            return Boolean.TRUE;
        });
    }

    private static int compter(Database database, String table) {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }
}

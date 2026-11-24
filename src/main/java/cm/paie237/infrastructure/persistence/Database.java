package cm.paie237.infrastructure.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Connexion SQLite et initialisation du schema.
 *
 * <p>Les pragmas sont rejetes a chaque connexion car SQLite ne les conserve pas
 * globalement. Le mode WAL ameliore la concurrence en lecture ; {@code busy_timeout}
 * evite les echecs transitoires entre deux ecritures.</p>
 */
public final class Database {

    private static final Logger LOG = LoggerFactory.getLogger(Database.class);

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException("Pilote SQLite introuvable.", ex);
        }
    }

    private final Path fichier;
    private final String url;

    public Database(Path fichier) {
        this.fichier = fichier.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.fichier;
    }

    public Path fichier() {
        return fichier;
    }

    /** Cree le dossier et applique le schema si la table principale est absente. */
    public void initialiser() {
        try {
            Path parent = fichier.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Connection connection = ouvrir()) {
                if (!tableExiste(connection, "employe")) {
                    LOG.info("Application du schema SQLite version 1 dans {}", fichier);
                    SqlScript.executer(connection, SqlScript.lireRessource("/db/schema.sql"));
                }
            }
        } catch (IOException ex) {
            throw new DataAccessException("Creation du dossier de donnees impossible.", ex);
        } catch (SQLException ex) {
            throw new DataAccessException("Initialisation de la base SQLite impossible.", ex);
        }
    }

    public Connection ouvrir() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        configurer(connection);
        return connection;
    }

    public <T> T avecConnexion(SqlFunction<T> action) {
        try (Connection connection = ouvrir()) {
            return action.apply(connection);
        } catch (SQLException ex) {
            throw new DataAccessException("Erreur d'acces a la base SQLite.", ex);
        }
    }

    public <T> T enTransaction(SqlFunction<T> action) {
        try (Connection connection = ouvrir()) {
            connection.setAutoCommit(false);
            try {
                T resultat = action.apply(connection);
                connection.commit();
                return resultat;
            } catch (RuntimeException | SQLException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Erreur de transaction SQLite.", ex);
        }
    }

    public void fermer() {
        // Une connexion est ouverte par operation : aucune ressource persistante a liberer.
    }

    private static void configurer(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
        }
    }

    private static boolean tableExiste(Connection connection, String table) throws SQLException {
        String sql = "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }
}

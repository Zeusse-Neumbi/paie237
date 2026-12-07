package cm.paie237.infrastructure.persistence;

import cm.paie237.domain.repository.GestionnaireTransaction;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connexion SQLite et initialisation du schema.
 *
 * <p>Les pragmas sont rejetes a chaque connexion car SQLite ne les conserve pas
 * globalement. Le mode WAL ameliore la concurrence en lecture ; {@code busy_timeout}
 * evite les echecs transitoires entre deux ecritures.</p>
 */
public final class Database implements GestionnaireTransaction {

    /** Version courante du schema, portee par {@code PRAGMA user_version}. */
    public static final int VERSION_SCHEMA = 1;

    private static final String INDEX_MIGRATIONS = "/db/migration/index.txt";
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
    private final ReentrantReadWriteLock verrou = new ReentrantReadWriteLock();

    private static final ThreadLocal<@Nullable TransactionCourante> TRANSACTION_ACTIVE = new ThreadLocal<>();

    public Database(Path fichier) {
        this.fichier = fichier.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.fichier;
    }

    public Path fichier() {
        return fichier;
    }

    /**
     * Cree le dossier, applique le schema initial puis les migrations versionnees.
     *
     * <p>Une base creee avant le versionnement ({@code user_version = 0} mais table
     * {@code employe} presente) est marquee en version 1 sans rejouer le schema.</p>
     */
    public void initialiser() {
        enExclusivite(() -> {
            initialiserSousVerrou(true);
            return Boolean.TRUE;
        });
    }

    /**
     * Initialise sans executer la reprise de restauration. Reserve a l'adaptateur de
     * restauration, qui tient deja le verrou inter-processus et vient de nettoyer les
     * marqueurs sous ce verrou.
     */
    void initialiserSansReprise() {
        enExclusivite(() -> {
            initialiserSousVerrou(false);
            return Boolean.TRUE;
        });
    }

    private void initialiserSousVerrou(boolean reparer) {
        if (reparer) {
            RestaurationInterrompue.reparer(fichier);
        }
        try {
            Path parent = fichier.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Connection connection = ouvrir()) {
                int version = lireVersion(connection);
                if (version == 0) {
                    if (tableExiste(connection, "employe")) {
                        ecrireVersion(connection, VERSION_SCHEMA);
                        version = VERSION_SCHEMA;
                        LOG.info("Base existante marquee en version {} dans {}", version, fichier);
                    } else {
                        LOG.info("Application du schema SQLite version 1 dans {}", fichier);
                        SqlScript.executer(connection, SqlScript.lireRessource("/db/schema.sql"));
                        version = lireVersion(connection);
                    }
                }
                if (version > VERSION_SCHEMA) {
                    throw new DataAccessException("Version de schema " + version
                            + " plus recente que l'application (" + VERSION_SCHEMA
                            + ") : mettez l'application a jour.");
                }
                appliquerMigrations(connection, version);
            }
        } catch (IOException ex) {
            throw new DataAccessException("Creation du dossier de donnees impossible.", ex);
        } catch (SQLException ex) {
            throw new DataAccessException("Initialisation de la base SQLite impossible.", ex);
        }
    }

    private void appliquerMigrations(Connection connection, int version) throws SQLException {
        for (String migration : lireIndexMigrations()) {
            int cible = versionMigration(migration);
            if (cible <= version) {
                continue;
            }
            if (cible != version + 1) {
                throw new DataAccessException(
                        "Migration hors sequence : " + migration + " (version courante " + version + ").");
            }
            LOG.info("Application de la migration {} dans {}", migration, fichier);
            SqlScript.executer(connection, SqlScript.lireRessource("/db/migration/" + migration));
            version = cible;
            ecrireVersion(connection, version);
        }
    }

    private static List<String> lireIndexMigrations() {
        String index = SqlScript.lireRessource(INDEX_MIGRATIONS);
        return index.lines()
                .map(String::strip)
                .filter(ligne -> !ligne.isEmpty() && !ligne.startsWith("#"))
                .toList();
    }

    private static int versionMigration(String nom) {
        int separateur = nom.indexOf("__");
        if (!nom.startsWith("V") || separateur < 0 || !nom.endsWith(".sql")) {
            throw new DataAccessException("Nom de migration invalide : " + nom);
        }
        try {
            return Integer.parseInt(nom.substring(1, separateur));
        } catch (NumberFormatException ex) {
            throw new DataAccessException("Version de migration invalide : " + nom, ex);
        }
    }

    private static int lireVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA user_version")) {
            if (!resultSet.next()) {
                throw new DataAccessException("PRAGMA user_version illisible.");
            }
            return resultSet.getInt(1);
        }
    }

    private static void ecrireVersion(Connection connection, int version) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = " + version);
        }
    }

    private Connection ouvrir() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try {
            configurer(connection);
            return connection;
        } catch (SQLException | RuntimeException ex) {
            // La connexion n'a pas encore ete confiee a l'appelant : sans cette fermeture,
            // Windows garde le fichier verrouille et le nettoyage temporaire echoue
            // (SQLITE_NOTADB sur un fichier invalide).
            try {
                connection.close();
            } catch (SQLException fermeture) {
                ex.addSuppressed(fermeture);
            }
            throw ex;
        }
    }

    public <T> T avecConnexion(SqlFunction<T> action) {
        return sousVerrouPartage(() -> {
            TransactionCourante active = TRANSACTION_ACTIVE.get();
            if (active != null && active.database() == this) {
                return surConnexion(active.connection(), action);
            }
            try (Connection connection = ouvrir()) {
                return action.apply(connection);
            } catch (SQLException ex) {
                throw new DataAccessException("Erreur d'acces a la base SQLite.", ex);
            }
        });
    }

    public <T> T enTransaction(SqlFunction<T> action) {
        return sousVerrouPartage(() -> {
            TransactionCourante active = TRANSACTION_ACTIVE.get();
            if (active != null && active.database() == this) {
                return surConnexion(active.connection(), action);
            }
            try (Connection connection = ouvrir()) {
                connection.setAutoCommit(false);
                TransactionCourante precedente = TRANSACTION_ACTIVE.get();
                TRANSACTION_ACTIVE.set(new TransactionCourante(this, connection));
                try {
                    T resultat = action.apply(connection);
                    connection.commit();
                    return resultat;
                } catch (RuntimeException | SQLException ex) {
                    connection.rollback();
                    throw ex;
                } finally {
                    restaurerTransaction(precedente);
                    connection.setAutoCommit(true);
                }
            } catch (SQLException ex) {
                throw new DataAccessException("Erreur de transaction SQLite.", ex);
            }
        });
    }

    /**
     * Transaction avec verrou d'ecriture immediat ({@code BEGIN IMMEDIATE}) : les
     * operations concurrentes sont serialisees avant leur premiere lecture. Les appels
     * de repository effectues dans l'action rejoignent la meme connexion.
     */
    @Override
    public <T> T executer(Supplier<T> action) {
        return enTransactionImmediate(connection -> action.get());
    }

    public <T> T enTransactionImmediate(SqlFunction<T> action) {
        return sousVerrouPartage(() -> {
            TransactionCourante active = TRANSACTION_ACTIVE.get();
            if (active != null && active.database() == this) {
                return surConnexion(active.connection(), action);
            }
            try (Connection connection = ouvrir()) {
                executerInstruction(connection, "BEGIN IMMEDIATE");
                TransactionCourante precedente = TRANSACTION_ACTIVE.get();
                TRANSACTION_ACTIVE.set(new TransactionCourante(this, connection));
                try {
                    T resultat = action.apply(connection);
                    executerInstruction(connection, "COMMIT");
                    return resultat;
                } catch (RuntimeException | SQLException ex) {
                    try {
                        executerInstruction(connection, "ROLLBACK");
                    } catch (SQLException rollback) {
                        ex.addSuppressed(rollback);
                    }
                    throw ex;
                } finally {
                    restaurerTransaction(precedente);
                }
            } catch (SQLException ex) {
                throw new DataAccessException("Erreur de transaction SQLite.", ex);
            }
        });
    }

    /**
     * Execute une action en excluant toute autre operation sur cette base.
     *
     * <p>La restauration remplace le fichier SQLite : elle doit attendre la fin des
     * lectures et ecritures en cours, puis empecher toute nouvelle connexion pendant
     * la bascule. Le verrou est reentrant : l'action peut ouvrir des connexions via
     * {@link #avecConnexion(SqlFunction)}.</p>
     */
    public <T> T enExclusivite(Supplier<T> action) {
        Lock write = verrou.writeLock();
        write.lock();
        try {
            return action.get();
        } finally {
            write.unlock();
        }
    }

    private <T> T sousVerrouPartage(Supplier<T> action) {
        Lock read = verrou.readLock();
        read.lock();
        try {
            return action.get();
        } finally {
            read.unlock();
        }
    }

    private static void restaurerTransaction(@Nullable TransactionCourante precedente) {
        if (precedente == null) {
            TRANSACTION_ACTIVE.remove();
        } else {
            TRANSACTION_ACTIVE.set(precedente);
        }
    }

    private static <T> T surConnexion(Connection connection, SqlFunction<T> action) {
        try {
            return action.apply(connection);
        } catch (SQLException ex) {
            throw new DataAccessException("Erreur d'acces a la base SQLite.", ex);
        }
    }

    private static void executerInstruction(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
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

    private record TransactionCourante(Database database, Connection connection) {}
}

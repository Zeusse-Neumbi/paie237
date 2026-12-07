package cm.paie237.config;

import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Mode smoke non interactif des paquets natifs.
 *
 * <p>Le mode est active par l'argument {@code --smoke-test} ou par la variable
 * d'environnement {@code PAIE237_SMOKE=true}. Il initialise la base designee par
 * {@code PAIE237_DB}, verifie {@code PRAGMA user_version}, les tables du noyau et
 * l'integrite SQLite, puis rend la main sans demarrer JavaFX. Aucun compte n'est cree
 * et aucun mot de passe n'est lu ni journalise.</p>
 */
public final class ModeSmoke {

    /** Argument reconnu par le lanceur du paquet natif. */
    public static final String ARGUMENT = "--smoke-test";

    /** Variable d'environnement equivalente a l'argument. */
    public static final String VARIABLE_ENV = "PAIE237_SMOKE";

    /** Tables creees par le schema initial et attendues dans toute base de paie. */
    public static final List<String> TABLES_CORE = List.of(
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

    private static final Logger LOG = LoggerFactory.getLogger(ModeSmoke.class);

    private ModeSmoke() {}

    /** Indique si le lanceur doit executer le mode smoke au lieu de JavaFX. */
    public static boolean estDemande(String[] args) {
        return estDemande(System.getenv(VARIABLE_ENV), args);
    }

    static boolean estDemande(@Nullable String valeurEnvironnement, String[] args) {
        if (valeurEnvironnement != null && Boolean.parseBoolean(valeurEnvironnement)) {
            return true;
        }
        for (String argument : args) {
            if (ARGUMENT.equals(argument)) {
                return true;
            }
        }
        return false;
    }

    /** Execute le smoke sur {@link AppPaths#baseDeDonnees()} et retourne un code de sortie. */
    public static int executer() {
        return executer(AppPaths.baseDeDonnees());
    }

    /**
     * Execute le smoke sur une base explicite et retourne un code de sortie sans jamais
     * demarrer JavaFX.
     *
     * @param base fichier SQLite a initialiser puis verifier
     * @return {@code 0} si le schema est conforme, {@code 1} sinon
     */
    public static int executer(Path base) {
        try {
            Resultat resultat = initialiserEtVerifier(base);
            Path fichier = base.toAbsolutePath().normalize();
            LOG.info(
                    "SMOKE OK schema={} tables={} taille={} db={}",
                    resultat.versionSchema(),
                    resultat.tablesVerifiees(),
                    resultat.tailleOctets(),
                    fichier);
            return 0;
        } catch (RuntimeException ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            LOG.error("SMOKE ECHEC : {}", message, ex);
            return 1;
        }
    }

    /**
     * Initialise la base puis verifie le schema. Toute anomalie leve une
     * {@link DataAccessException} avec un message exploitable par le script de smoke.
     */
    public static Resultat initialiserEtVerifier(Path base) {
        Database database = new Database(base);
        database.initialiser();
        Resultat resultat = database.avecConnexion(ModeSmoke::verifierSchema);
        long taille;
        try {
            taille = Files.size(database.fichier());
        } catch (IOException ex) {
            throw new DataAccessException("Base SQLite illisible apres initialisation.", ex);
        }
        return new Resultat(resultat.versionSchema(), resultat.tablesVerifiees(), taille);
    }

    private static Resultat verifierSchema(Connection connection) throws SQLException {
        int version = lireVersion(connection);
        if (version != Database.VERSION_SCHEMA) {
            throw new DataAccessException(
                    "Version de schema " + version + " au lieu de " + Database.VERSION_SCHEMA + ".");
        }

        List<String> manquantes = new ArrayList<>();
        for (String table : TABLES_CORE) {
            if (!tableExiste(connection, table)) {
                manquantes.add(table);
            }
        }
        if (!manquantes.isEmpty()) {
            throw new DataAccessException("Tables du noyau absentes : " + String.join(", ", manquantes) + ".");
        }

        verifierIntegrite(connection);
        return new Resultat(version, TABLES_CORE.size(), 0L);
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

    private static boolean tableExiste(Connection connection, String table) throws SQLException {
        String sql = "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static void verifierIntegrite(Connection connection) throws SQLException {
        List<String> anomalies = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA integrity_check")) {
            while (resultSet.next()) {
                anomalies.add(resultSet.getString(1));
            }
        }
        if (anomalies.size() != 1 || !"ok".equalsIgnoreCase(anomalies.get(0))) {
            throw new DataAccessException("Integrite SQLite en echec : " + String.join("; ", anomalies) + ".");
        }
    }

    /** Resultat minimal du smoke, sans chemin ni donnee sensible. */
    public record Resultat(int versionSchema, int tablesVerifiees, long tailleOctets) {}
}

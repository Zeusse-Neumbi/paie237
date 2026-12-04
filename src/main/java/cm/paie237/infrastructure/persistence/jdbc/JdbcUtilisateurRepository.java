package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Adaptateur SQLite du port {@link UtilisateurRepository}. */
public final class JdbcUtilisateurRepository implements UtilisateurRepository {

    private static final String COLONNES = """
            id, login, mot_de_passe_hash, nom_complet, role, actif, tentatives,
            verrouille_jusqua, derniere_connexion
            """;

    private static final String DESACTIVER_SAUF_DERNIER_ADMIN = """
            UPDATE utilisateur SET actif = 0
            WHERE id = ? AND actif = 1
              AND (role <> 'ADMIN'
                   OR (SELECT COUNT(*) FROM utilisateur WHERE actif = 1 AND role = 'ADMIN') > 1)
            """;

    private static final String RETROGRADER_SAUF_DERNIER_ADMIN = """
            UPDATE utilisateur SET role = ?
            WHERE id = ? AND role = 'ADMIN' AND actif = 1
              AND (SELECT COUNT(*) FROM utilisateur WHERE actif = 1 AND role = 'ADMIN') > 1
            """;

    private static final String ENREGISTRER_TENTATIVE_ECHOUEE = """
            UPDATE utilisateur
            SET tentatives = CASE
                    WHEN verrouille_jusqua IS NOT NULL AND verrouille_jusqua <= ? THEN 1
                    ELSE tentatives + 1
                END,
                verrouille_jusqua = CASE
                    WHEN (CASE
                            WHEN verrouille_jusqua IS NOT NULL AND verrouille_jusqua <= ? THEN 1
                            ELSE tentatives + 1
                        END) >= ? THEN ?
                    ELSE NULL
                END
            WHERE id = ? AND actif = 1 AND mot_de_passe_hash = ?
              AND (verrouille_jusqua IS NULL OR verrouille_jusqua <= ?)
            """;

    private static final String ENREGISTRER_CONNEXION_REUSSIE = """
            UPDATE utilisateur SET tentatives = 0, verrouille_jusqua = NULL, derniere_connexion = ?
            WHERE id = ? AND actif = 1 AND mot_de_passe_hash = ?
              AND (verrouille_jusqua IS NULL OR verrouille_jusqua <= ?)
            """;

    private final Database database;

    public JdbcUtilisateurRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Utilisateur> findById(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM utilisateur WHERE id = ?")) {
                statement.setLong(1, id);
                return lire(statement);
            }
        });
    }

    @Override
    public Optional<Utilisateur> findByLogin(String login) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM utilisateur WHERE login = ?")) {
                statement.setString(1, login);
                return lire(statement);
            }
        });
    }

    @Override
    public List<Utilisateur> findAll() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM utilisateur ORDER BY login")) {
                List<Utilisateur> utilisateurs = new ArrayList<>();
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        utilisateurs.add(mapper(resultSet));
                    }
                }
                return utilisateurs;
            }
        });
    }

    @Override
    public Utilisateur save(Utilisateur utilisateur) {
        return database.avecConnexion(connection -> {
            if (utilisateur.id() == null) {
                String sql = """
                        INSERT INTO utilisateur (login, mot_de_passe_hash, nom_complet, role,
                            actif, tentatives, verrouille_jusqua, derniere_connexion)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    remplir(statement, utilisateur);
                    statement.executeUpdate();
                }
                return utilisateur.avecId(Jdbc.dernierId(connection));
            }

            String sql = """
                    UPDATE utilisateur SET login = ?, mot_de_passe_hash = ?, nom_complet = ?,
                        role = ?, actif = ?, tentatives = ?, verrouille_jusqua = ?,
                        derniere_connexion = ?
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                remplir(statement, utilisateur);
                statement.setLong(9, utilisateur.id());
                int lignes = statement.executeUpdate();
                if (lignes != 1) {
                    throw new DataAccessException(
                            "Aucun utilisateur mis a jour pour l'identifiant " + utilisateur.id() + ".");
                }
            }
            return utilisateur;
        });
    }

    @Override
    public void modifierIdentite(long id, String login, String nomComplet) {
        database.avecConnexion(connection -> {
            String sql = "UPDATE utilisateur SET login = ?, nom_complet = ? WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, login);
                statement.setString(2, nomComplet);
                statement.setLong(3, id);
                verifierUneLigne(statement.executeUpdate(), id);
            }
            return Boolean.TRUE;
        });
    }

    @Override
    public void changerRole(long id, Role nouveauRole) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE utilisateur SET role = ? WHERE id = ?")) {
                statement.setString(1, nouveauRole.name());
                statement.setLong(2, id);
                verifierUneLigne(statement.executeUpdate(), id);
            }
            return Boolean.TRUE;
        });
    }

    @Override
    public void changerActivation(long id, boolean actif) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE utilisateur SET actif = ? WHERE id = ?")) {
                statement.setInt(1, Jdbc.booleen(actif));
                statement.setLong(2, id);
                verifierUneLigne(statement.executeUpdate(), id);
            }
            return Boolean.TRUE;
        });
    }

    @Override
    public boolean desactiverSaufDernierAdministrateur(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(DESACTIVER_SAUF_DERNIER_ADMIN)) {
                statement.setLong(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean retrograderSaufDernierAdministrateur(long id, Role nouveauRole) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(RETROGRADER_SAUF_DERNIER_ADMIN)) {
                statement.setString(1, nouveauRole.name());
                statement.setLong(2, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public void reinitialiserMotDePasse(long id, String motDePasseHash) {
        database.avecConnexion(connection -> {
            String sql = """
                    UPDATE utilisateur SET mot_de_passe_hash = ?, tentatives = 0, verrouille_jusqua = NULL
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, motDePasseHash);
                statement.setLong(2, id);
                verifierUneLigne(statement.executeUpdate(), id);
            }
            return Boolean.TRUE;
        });
    }

    @Override
    public boolean enregistrerTentativeEchouee(
            long id, LocalDateTime maintenant, int maxTentatives, Duration dureeVerrouillage, String hashVerifie) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(ENREGISTRER_TENTATIVE_ECHOUEE)) {
                Jdbc.setDateHeure(statement, 1, maintenant);
                Jdbc.setDateHeure(statement, 2, maintenant);
                statement.setInt(3, maxTentatives);
                Jdbc.setDateHeure(statement, 4, maintenant.plus(dureeVerrouillage));
                statement.setLong(5, id);
                statement.setString(6, hashVerifie);
                Jdbc.setDateHeure(statement, 7, maintenant);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean enregistrerConnexionReussie(long id, LocalDateTime derniereConnexion, String hashVerifie) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(ENREGISTRER_CONNEXION_REUSSIE)) {
                Jdbc.setDateHeure(statement, 1, derniereConnexion);
                statement.setLong(2, id);
                statement.setString(3, hashVerifie);
                Jdbc.setDateHeure(statement, 4, derniereConnexion);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private static void verifierUneLigne(int lignes, long id) {
        if (lignes != 1) {
            throw new DataAccessException("Aucun utilisateur mis a jour pour l'identifiant " + id + ".");
        }
    }

    private static Optional<Utilisateur> lire(PreparedStatement statement) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return Optional.empty();
            }
            return Optional.of(mapper(resultSet));
        }
    }

    private static Utilisateur mapper(ResultSet resultSet) throws SQLException {
        return new Utilisateur(
                resultSet.getLong("id"),
                resultSet.getString("login"),
                resultSet.getString("mot_de_passe_hash"),
                resultSet.getString("nom_complet"),
                Role.valueOf(resultSet.getString("role")),
                resultSet.getInt("actif") == 1,
                resultSet.getInt("tentatives"),
                Jdbc.dateHeure(resultSet, "verrouille_jusqua"),
                Jdbc.dateHeure(resultSet, "derniere_connexion"));
    }

    private static void remplir(PreparedStatement statement, Utilisateur utilisateur) throws SQLException {
        statement.setString(1, utilisateur.login());
        statement.setString(2, utilisateur.motDePasseHash());
        statement.setString(3, utilisateur.nomComplet());
        statement.setString(4, utilisateur.role().name());
        statement.setInt(5, Jdbc.booleen(utilisateur.actif()));
        statement.setInt(6, utilisateur.tentatives());
        Jdbc.setDateHeure(statement, 7, utilisateur.verrouilleJusqua());
        Jdbc.setDateHeure(statement, 8, utilisateur.derniereConnexion());
    }
}

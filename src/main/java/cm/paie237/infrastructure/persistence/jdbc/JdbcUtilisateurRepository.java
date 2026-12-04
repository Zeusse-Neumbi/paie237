package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Adaptateur SQLite du port {@link UtilisateurRepository}. */
public final class JdbcUtilisateurRepository implements UtilisateurRepository {

    private static final String COLONNES = """
            id, login, mot_de_passe_hash, nom_complet, role, actif, tentatives,
            verrouille_jusqua, derniere_connexion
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

package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.infrastructure.persistence.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Adaptateur SQLite du port {@link EmployeRepository}. */
public final class JdbcEmployeRepository implements EmployeRepository {

    private static final String COLONNES = """
            id, matricule, nom, prenom, date_naissance, sexe, nombre_enfants, telephone, email,
            num_cnps, num_contribuable, date_embauche, statut, archive
            """;

    private final Database database;

    public JdbcEmployeRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Employe> findById(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM employe WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Employe> findByMatricule(String matricule) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM employe WHERE matricule = ?")) {
                statement.setString(1, matricule);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Employe> findAll() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM employe ORDER BY matricule")) {
                return lireListe(statement);
            }
        });
    }

    @Override
    public List<Employe> findActifs() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM employe "
                            + "WHERE archive = 0 AND statut = 'ACTIF' ORDER BY nom, prenom")) {
                return lireListe(statement);
            }
        });
    }

    @Override
    public List<Employe> rechercher(String terme) {
        String motif = "%" + terme.toLowerCase() + "%";
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM employe "
                            + "WHERE archive = 0 AND (LOWER(matricule) LIKE ? "
                            + "OR LOWER(nom) LIKE ? OR LOWER(prenom) LIKE ?) "
                            + "ORDER BY nom, prenom")) {
                statement.setString(1, motif);
                statement.setString(2, motif);
                statement.setString(3, motif);
                return lireListe(statement);
            }
        });
    }

    @Override
    public Employe save(Employe employe) {
        return database.avecConnexion(connection -> {
            if (employe.id() == null) {
                String sql = """
                        INSERT INTO employe (matricule, nom, prenom, date_naissance, sexe,
                            nombre_enfants, telephone, email, num_cnps, num_contribuable,
                            date_embauche, statut, archive)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    remplir(statement, employe, 1);
                    statement.executeUpdate();
                }
                return employe.avecId(Jdbc.dernierId(connection));
            }

            String sql = """
                    UPDATE employe SET matricule = ?, nom = ?, prenom = ?, date_naissance = ?,
                        sexe = ?, nombre_enfants = ?, telephone = ?, email = ?, num_cnps = ?,
                        num_contribuable = ?, date_embauche = ?, statut = ?, archive = ?,
                        updated_at = datetime('now')
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                remplir(statement, employe, 1);
                statement.setLong(14, employe.id());
                statement.executeUpdate();
            }
            return employe;
        });
    }

    @Override
    public void archiver(long id) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employe SET archive = 1, statut = 'SORTI', updated_at = datetime('now') "
                            + "WHERE id = ?")) {
                statement.setLong(1, id);
                return statement.executeUpdate();
            }
        });
    }

    private static List<Employe> lireListe(PreparedStatement statement) throws SQLException {
        List<Employe> employes = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                employes.add(mapper(resultSet));
            }
        }
        return employes;
    }

    private static Employe mapper(ResultSet resultSet) throws SQLException {
        String sexe = resultSet.getString("sexe");
        return new Employe(
                resultSet.getLong("id"),
                resultSet.getString("matricule"),
                resultSet.getString("nom"),
                resultSet.getString("prenom"),
                Jdbc.date(resultSet, "date_naissance"),
                sexe == null ? null : Sexe.valueOf(sexe),
                resultSet.getInt("nombre_enfants"),
                resultSet.getString("telephone"),
                resultSet.getString("email"),
                resultSet.getString("num_cnps"),
                resultSet.getString("num_contribuable"),
                Jdbc.date(resultSet, "date_embauche"),
                StatutEmploye.valueOf(resultSet.getString("statut")),
                resultSet.getInt("archive") == 1
        );
    }

    private static void remplir(PreparedStatement statement, Employe employe, int index)
            throws SQLException {
        statement.setString(index, employe.matricule());
        statement.setString(index + 1, employe.nom());
        statement.setString(index + 2, employe.prenom());
        Jdbc.setDate(statement, index + 3, employe.dateNaissance());
        statement.setString(index + 4, employe.sexe() == null ? null : employe.sexe().name());
        statement.setInt(index + 5, employe.nombreEnfants());
        statement.setString(index + 6, employe.telephone());
        statement.setString(index + 7, employe.email());
        statement.setString(index + 8, employe.numCnps());
        statement.setString(index + 9, employe.numContribuable());
        Jdbc.setDate(statement, index + 10, employe.dateEmbauche());
        statement.setString(index + 11, employe.statut().name());
        statement.setInt(index + 12, Jdbc.booleen(employe.archive()));
    }
}

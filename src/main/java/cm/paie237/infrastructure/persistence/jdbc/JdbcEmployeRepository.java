package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Adaptateur SQLite du port {@link EmployeRepository}. */
public final class JdbcEmployeRepository implements EmployeRepository {

    private static final String SELECT_PAR_ID = """
            SELECT id, matricule, nom, prenom, date_naissance, sexe, situation_familiale,
                   nombre_enfants, adresse, telephone, email, num_cnps, num_contribuable,
                   banque, num_compte, date_embauche, statut, archive
            FROM employe
            WHERE id = ?
            """;

    private static final String SELECT_PAR_MATRICULE = """
            SELECT id, matricule, nom, prenom, date_naissance, sexe, situation_familiale,
                   nombre_enfants, adresse, telephone, email, num_cnps, num_contribuable,
                   banque, num_compte, date_embauche, statut, archive
            FROM employe
            WHERE matricule = ?
            """;

    private static final String SELECT_TOUS = """
            SELECT id, matricule, nom, prenom, date_naissance, sexe, situation_familiale,
                   nombre_enfants, adresse, telephone, email, num_cnps, num_contribuable,
                   banque, num_compte, date_embauche, statut, archive
            FROM employe
            ORDER BY matricule
            """;

    private static final String SELECT_ACTIFS = """
            SELECT id, matricule, nom, prenom, date_naissance, sexe, situation_familiale,
                   nombre_enfants, adresse, telephone, email, num_cnps, num_contribuable,
                   banque, num_compte, date_embauche, statut, archive
            FROM employe
            WHERE archive = 0 AND statut = 'ACTIF'
            ORDER BY nom, prenom
            """;

    private static final String SELECT_RECHERCHE = """
            SELECT id, matricule, nom, prenom, date_naissance, sexe, situation_familiale,
                   nombre_enfants, adresse, telephone, email, num_cnps, num_contribuable,
                   banque, num_compte, date_embauche, statut, archive
            FROM employe
            WHERE archive = 0
              AND (LOWER(matricule) LIKE ? ESCAPE '!'
                   OR LOWER(nom) LIKE ? ESCAPE '!'
                   OR LOWER(prenom) LIKE ? ESCAPE '!')
            ORDER BY nom, prenom
            """;

    private static final String INSERT = """
            INSERT INTO employe (matricule, nom, prenom, date_naissance, sexe,
                situation_familiale, nombre_enfants, adresse, telephone, email, num_cnps,
                num_contribuable, banque, num_compte, date_embauche, statut, archive)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE = """
            UPDATE employe SET matricule = ?, nom = ?, prenom = ?, date_naissance = ?,
                sexe = ?, situation_familiale = ?, nombre_enfants = ?, adresse = ?,
                telephone = ?, email = ?, num_cnps = ?, num_contribuable = ?, banque = ?,
                num_compte = ?, date_embauche = ?, statut = ?, archive = ?,
                updated_at = datetime('now')
            WHERE id = ?
            """;

    private static final String ARCHIVER = """
            UPDATE employe SET archive = 1, statut = 'SORTI', updated_at = datetime('now')
            WHERE id = ?
            """;

    private final Database database;

    public JdbcEmployeRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Employe> findById(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT_PAR_ID)) {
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
            try (PreparedStatement statement = connection.prepareStatement(SELECT_PAR_MATRICULE)) {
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
            try (PreparedStatement statement = connection.prepareStatement(SELECT_TOUS)) {
                return lireListe(statement);
            }
        });
    }

    @Override
    public List<Employe> findActifs() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT_ACTIFS)) {
                return lireListe(statement);
            }
        });
    }

    @Override
    public List<Employe> rechercher(String terme) {
        String motif = motifRecherche(terme);
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT_RECHERCHE)) {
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
            Long id = employe.id();
            if (id == null) {
                try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
                    remplir(statement, employe);
                    statement.executeUpdate();
                }
                return employe.avecId(Jdbc.dernierId(connection));
            }

            try (PreparedStatement statement = connection.prepareStatement(UPDATE)) {
                remplir(statement, employe);
                statement.setLong(18, id);
                int lignes = statement.executeUpdate();
                if (lignes != 1) {
                    throw new DataAccessException("Aucun employe mis a jour pour l'identifiant " + id + ".");
                }
            }
            return employe;
        });
    }

    @Override
    public void archiver(long id) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(ARCHIVER)) {
                statement.setLong(1, id);
                int lignes = statement.executeUpdate();
                if (lignes != 1) {
                    throw new DataAccessException("Aucun employe archive pour l'identifiant " + id + ".");
                }
            }
            return Boolean.TRUE;
        });
    }

    private static String motifRecherche(String terme) {
        String normalise = terme.strip()
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + normalise + "%";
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
                resultSet.getString("situation_familiale"),
                resultSet.getInt("nombre_enfants"),
                resultSet.getString("adresse"),
                resultSet.getString("telephone"),
                resultSet.getString("email"),
                resultSet.getString("num_cnps"),
                resultSet.getString("num_contribuable"),
                resultSet.getString("banque"),
                resultSet.getString("num_compte"),
                Jdbc.dateObligatoire(resultSet, "date_embauche"),
                StatutEmploye.valueOf(resultSet.getString("statut")),
                resultSet.getInt("archive") == 1);
    }

    private static void remplir(PreparedStatement statement, Employe employe) throws SQLException {
        statement.setString(1, employe.matricule());
        statement.setString(2, employe.nom());
        statement.setString(3, employe.prenom());
        Jdbc.setDate(statement, 4, employe.dateNaissance());
        statement.setString(5, employe.sexe() == null ? null : employe.sexe().name());
        statement.setString(6, employe.situationFamiliale());
        statement.setInt(7, employe.nombreEnfants());
        statement.setString(8, employe.adresse());
        statement.setString(9, employe.telephone());
        statement.setString(10, employe.email());
        statement.setString(11, employe.numCnps());
        statement.setString(12, employe.numContribuable());
        statement.setString(13, employe.banque());
        statement.setString(14, employe.numCompte());
        Jdbc.setDate(statement, 15, employe.dateEmbauche());
        statement.setString(16, employe.statut().name());
        statement.setInt(17, Jdbc.booleen(employe.archive()));
    }
}

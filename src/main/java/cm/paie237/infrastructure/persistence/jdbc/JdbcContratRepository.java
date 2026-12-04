package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Adaptateur SQLite du port {@link ContratRepository}. */
public final class JdbcContratRepository implements ContratRepository {

    private static final String SQL_PAR_IDENTIFIANT = """
            SELECT id, employe_id, type, date_debut, date_fin, salaire_base,
                   poste, service, categorie, actif
            FROM contrat
            WHERE id = ?
            """;

    private static final String SQL_ACTIF = """
            SELECT id, employe_id, type, date_debut, date_fin, salaire_base,
                   poste, service, categorie, actif
            FROM contrat
            WHERE employe_id = ? AND actif = 1
            LIMIT 1
            """;

    private static final String SQL_EN_VIGUEUR = """
            SELECT id, employe_id, type, date_debut, date_fin, salaire_base,
                   poste, service, categorie, actif
            FROM contrat
            WHERE employe_id = ? AND date_debut <= ?
              AND (date_fin IS NULL OR date_fin >= ?)
            ORDER BY date_debut DESC, id DESC
            LIMIT 1
            """;

    private static final String SQL_HISTORIQUE = """
            SELECT id, employe_id, type, date_debut, date_fin, salaire_base,
                   poste, service, categorie, actif
            FROM contrat
            WHERE employe_id = ?
            ORDER BY date_debut DESC, id DESC
            """;

    private final Database database;

    public JdbcContratRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Contrat> findById(long contratId) {
        return database.avecConnexion(connection -> findById(connection, contratId));
    }

    @Override
    public Optional<Contrat> findActif(long employeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SQL_ACTIF)) {
                statement.setLong(1, employeId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Contrat> findEnVigueurPour(long employeId, LocalDate date) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SQL_EN_VIGUEUR)) {
                statement.setLong(1, employeId);
                statement.setString(2, date.toString());
                statement.setString(3, date.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Contrat> findByEmployeId(long employeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SQL_HISTORIQUE)) {
                statement.setLong(1, employeId);
                List<Contrat> contrats = new ArrayList<>();
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        contrats.add(mapper(resultSet));
                    }
                }
                return contrats;
            }
        });
    }

    @Override
    public Contrat save(Contrat contrat) {
        return database.enTransaction(connection -> {
            if (contrat.id() == null) {
                inserer(connection, contrat);
                return contrat.avecId(Jdbc.dernierId(connection));
            }

            long id = Objects.requireNonNull(contrat.id(), "Contrat sans identifiant");
            Contrat existant =
                    findById(connection, id).orElseThrow(() -> new DataAccessException("Contrat introuvable : " + id));
            if (!existant.actif()) {
                throw new RegleMetierException(
                        "Le contrat " + id + " est cloture : son historique n'est plus modifiable.");
            }
            if (!contrat.actif()) {
                throw new RegleMetierException("Utilisez cloturer pour fermer le contrat " + id + ".");
            }
            mettreAJour(connection, contrat, id);
            return contrat;
        });
    }

    @Override
    public Contrat cloturer(long contratId, LocalDate dateFin) {
        Objects.requireNonNull(dateFin, "La date de fin de contrat est obligatoire.");
        return database.enTransaction(connection -> {
            Contrat existant = findById(connection, contratId)
                    .orElseThrow(() -> new DataAccessException("Contrat introuvable : " + contratId));
            if (!existant.actif()) {
                throw new RegleMetierException("Le contrat " + contratId + " est deja cloture.");
            }
            if (dateFin.isBefore(existant.dateDebut())) {
                throw new RegleMetierException("La date de fin ne peut pas preceder la date de debut du contrat.");
            }

            String sql = """
                    UPDATE contrat SET actif = 0, date_fin = ?
                    WHERE id = ? AND actif = 1
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                Jdbc.setDate(statement, 1, dateFin);
                statement.setLong(2, contratId);
                if (statement.executeUpdate() != 1) {
                    throw new RegleMetierException("Le contrat " + contratId + " a ete cloture entre-temps.");
                }
            }
            return existant.cloturer(dateFin);
        });
    }

    private static Optional<Contrat> findById(Connection connection, long contratId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SQL_PAR_IDENTIFIANT)) {
            statement.setLong(1, contratId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
            }
        }
    }

    private static void inserer(Connection connection, Contrat contrat) throws SQLException {
        String sql = """
                INSERT INTO contrat (employe_id, type, date_debut, date_fin, salaire_base,
                    poste, service, categorie, actif)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            remplir(statement, contrat);
            statement.executeUpdate();
        }
    }

    private static void mettreAJour(Connection connection, Contrat contrat, long id) throws SQLException {
        String sql = """
                UPDATE contrat SET employe_id = ?, type = ?, date_debut = ?, date_fin = ?,
                    salaire_base = ?, poste = ?, service = ?, categorie = ?, actif = ?
                WHERE id = ? AND actif = 1
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            remplir(statement, contrat);
            statement.setLong(10, id);
            if (statement.executeUpdate() != 1) {
                throw new RegleMetierException(
                        "Le contrat " + id + " a ete cloture entre-temps : modification refusee.");
            }
        }
    }

    private static Contrat mapper(ResultSet resultSet) throws SQLException {
        return new Contrat(
                resultSet.getLong("id"),
                resultSet.getLong("employe_id"),
                TypeContrat.valueOf(resultSet.getString("type")),
                Jdbc.dateObligatoire(resultSet, "date_debut"),
                Jdbc.date(resultSet, "date_fin"),
                resultSet.getBigDecimal("salaire_base"),
                resultSet.getString("poste"),
                resultSet.getString("service"),
                resultSet.getString("categorie"),
                resultSet.getInt("actif") == 1);
    }

    private static void remplir(PreparedStatement statement, Contrat contrat) throws SQLException {
        statement.setLong(1, contrat.employeId());
        statement.setString(2, contrat.type().name());
        Jdbc.setDate(statement, 3, contrat.dateDebut());
        Jdbc.setDate(statement, 4, contrat.dateFin());
        statement.setBigDecimal(5, contrat.salaireBase());
        statement.setString(6, contrat.poste());
        statement.setString(7, contrat.service());
        statement.setString(8, contrat.categorie());
        statement.setInt(9, Jdbc.booleen(contrat.actif()));
    }
}

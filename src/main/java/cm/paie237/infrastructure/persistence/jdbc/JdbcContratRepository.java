package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Adaptateur SQLite du port {@link ContratRepository}. */
public final class JdbcContratRepository implements ContratRepository {

    private static final String COLONNES = """
            id, employe_id, type, date_debut, date_fin, salaire_base, poste, service, categorie, actif
            """;

    private final Database database;

    public JdbcContratRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Contrat> findActifPour(long employeId, LocalDate date) {
        return database.avecConnexion(connection -> {
            String sql = "SELECT " + COLONNES + " FROM contrat "
                    + "WHERE employe_id = ? AND actif = 1 AND date_debut <= ? "
                    + "AND (date_fin IS NULL OR date_fin >= ?) "
                    + "ORDER BY date_debut DESC LIMIT 1";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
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
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM contrat WHERE employe_id = ? ORDER BY date_debut DESC")) {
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
        return database.avecConnexion(connection -> {
            if (contrat.id() == null) {
                String sql = """
                        INSERT INTO contrat (employe_id, type, date_debut, date_fin, salaire_base,
                            poste, service, categorie, actif)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    remplir(statement, contrat);
                    statement.executeUpdate();
                }
                return contrat.avecId(Jdbc.dernierId(connection));
            }

            String sql = """
                    UPDATE contrat SET employe_id = ?, type = ?, date_debut = ?, date_fin = ?,
                        salaire_base = ?, poste = ?, service = ?, categorie = ?, actif = ?
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                remplir(statement, contrat);
                statement.setLong(10, contrat.id());
                statement.executeUpdate();
            }
            return contrat;
        });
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

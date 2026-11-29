package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Adaptateur SQLite du port {@link PeriodePaieRepository}. */
public final class JdbcPeriodePaieRepository implements PeriodePaieRepository {

    private static final String COLONNES = "id, annee, mois, date_debut, date_fin, statut";

    private final Database database;

    public JdbcPeriodePaieRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<PeriodePaie> findById(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM periode_paie WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<PeriodePaie> findByAnneeMois(int annee, int mois) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM periode_paie WHERE annee = ? AND mois = ?")) {
                statement.setInt(1, annee);
                statement.setInt(2, mois);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<PeriodePaie> findAll() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM periode_paie ORDER BY annee DESC, mois DESC")) {
                List<PeriodePaie> periodes = new ArrayList<>();
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        periodes.add(mapper(resultSet));
                    }
                }
                return periodes;
            }
        });
    }

    @Override
    public PeriodePaie save(PeriodePaie periode) {
        return database.avecConnexion(connection -> {
            if (periode.id() == null) {
                String sql = """
                        INSERT INTO periode_paie (annee, mois, date_debut, date_fin, statut)
                        VALUES (?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, periode.annee());
                    statement.setInt(2, periode.mois());
                    Jdbc.setDate(statement, 3, periode.dateDebut());
                    Jdbc.setDate(statement, 4, periode.dateFin());
                    statement.setString(5, periode.statut().name());
                    statement.executeUpdate();
                }
                return periode.avecId(Jdbc.dernierId(connection));
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE periode_paie SET annee = ?, mois = ?, date_debut = ?, date_fin = ?, "
                            + "statut = ? WHERE id = ?")) {
                statement.setInt(1, periode.annee());
                statement.setInt(2, periode.mois());
                Jdbc.setDate(statement, 3, periode.dateDebut());
                Jdbc.setDate(statement, 4, periode.dateFin());
                statement.setString(5, periode.statut().name());
                statement.setLong(6, periode.id());
                statement.executeUpdate();
            }
            return periode;
        });
    }

    @Override
    public PeriodePaie changerStatut(long id, StatutPeriode statut) {
        return database.avecConnexion(connection -> {
            String colonne = switch (statut) {
                case CALCULEE -> "date_calcul";
                case VALIDEE -> "date_validation";
                case CLOTUREE -> "date_cloture";
                case BROUILLON -> null;
            };
            String sql = colonne == null
                    ? "UPDATE periode_paie SET statut = ? WHERE id = ?"
                    : "UPDATE periode_paie SET statut = ?, " + colonne + " = datetime('now') WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, statut.name());
                statement.setLong(2, id);
                if (statement.executeUpdate() == 0) {
                    throw new SQLException("Periode de paie introuvable : " + id);
                }
            }
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM periode_paie WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next()) {
                        throw new SQLException("Periode de paie introuvable : " + id);
                    }
                    return mapper(resultSet);
                }
            }
        });
    }

    private static PeriodePaie mapper(ResultSet resultSet) throws SQLException {
        return new PeriodePaie(
                resultSet.getLong("id"),
                resultSet.getInt("annee"),
                resultSet.getInt("mois"),
                Jdbc.dateObligatoire(resultSet, "date_debut"),
                Jdbc.dateObligatoire(resultSet, "date_fin"),
                StatutPeriode.valueOf(resultSet.getString("statut")));
    }
}

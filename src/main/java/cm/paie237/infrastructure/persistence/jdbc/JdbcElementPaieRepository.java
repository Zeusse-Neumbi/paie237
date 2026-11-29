package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.TypeRubrique;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Adaptateur SQLite du port {@link ElementPaieRepository}. */
public final class JdbcElementPaieRepository implements ElementPaieRepository {

    private static final String SELECT = """
            SELECT ep.id, ep.employe_id, ep.periode_id, ep.ligne_no, ep.base, ep.quantite,
                   ep.taux, ep.montant,
                   r.id AS rubrique_id, r.code, r.libelle, r.type, r.imposable,
                   r.soumis_cnps, r.soumis_cfc, r.multiple, r.ordre, r.actif
            FROM element_paie ep
            JOIN rubrique r ON r.id = ep.rubrique_id
            """;

    private final Database database;

    public JdbcElementPaieRepository(Database database) {
        this.database = database;
    }

    @Override
    public List<ElementPaie> findByEmployeEtPeriode(long employeId, long periodeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    SELECT + " WHERE ep.employe_id = ? AND ep.periode_id = ? " + "ORDER BY r.ordre, ep.ligne_no")) {
                statement.setLong(1, employeId);
                statement.setLong(2, periodeId);
                return lireListe(statement);
            }
        });
    }

    @Override
    public List<ElementPaie> findByPeriode(long periodeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    SELECT + " WHERE ep.periode_id = ? ORDER BY ep.employe_id, r.ordre, ep.ligne_no")) {
                statement.setLong(1, periodeId);
                return lireListe(statement);
            }
        });
    }

    @Override
    public ElementPaie save(ElementPaie element) {
        return database.avecConnexion(connection -> {
            if (element.id() == null) {
                String sql = """
                        INSERT INTO element_paie (employe_id, periode_id, rubrique_id, ligne_no,
                            base, quantite, taux, montant)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, element.employeId());
                    statement.setLong(2, element.periodeId());
                    statement.setLong(
                            3, Objects.requireNonNull(element.rubrique().id(), "Rubrique sans identifiant"));
                    statement.setInt(4, element.ligneNo());
                    Jdbc.setBigDecimal(statement, 5, element.base());
                    Jdbc.setBigDecimal(statement, 6, element.quantite());
                    Jdbc.setBigDecimal(statement, 7, element.taux());
                    Jdbc.setBigDecimal(statement, 8, element.montant());
                    statement.executeUpdate();
                }
                return element.avecId(Jdbc.dernierId(connection));
            }

            String sql = """
                    UPDATE element_paie SET employe_id = ?, periode_id = ?, rubrique_id = ?,
                        ligne_no = ?, base = ?, quantite = ?, taux = ?, montant = ?
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, element.employeId());
                statement.setLong(2, element.periodeId());
                statement.setLong(3, Objects.requireNonNull(element.rubrique().id(), "Rubrique sans identifiant"));
                statement.setInt(4, element.ligneNo());
                Jdbc.setBigDecimal(statement, 5, element.base());
                Jdbc.setBigDecimal(statement, 6, element.quantite());
                Jdbc.setBigDecimal(statement, 7, element.taux());
                Jdbc.setBigDecimal(statement, 8, element.montant());
                statement.setLong(9, element.id());
                statement.executeUpdate();
            }
            return element;
        });
    }

    @Override
    public void supprimer(long id) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM element_paie WHERE id = ?")) {
                statement.setLong(1, id);
                return statement.executeUpdate();
            }
        });
    }

    private static List<ElementPaie> lireListe(PreparedStatement statement) throws SQLException {
        List<ElementPaie> elements = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                elements.add(mapper(resultSet));
            }
        }
        return elements;
    }

    private static ElementPaie mapper(ResultSet resultSet) throws SQLException {
        Rubrique rubrique = new Rubrique(
                resultSet.getLong("rubrique_id"),
                resultSet.getString("code"),
                resultSet.getString("libelle"),
                TypeRubrique.valueOf(resultSet.getString("type")),
                resultSet.getInt("imposable") == 1,
                resultSet.getInt("soumis_cnps") == 1,
                resultSet.getInt("soumis_cfc") == 1,
                resultSet.getInt("multiple") == 1,
                resultSet.getInt("ordre"),
                resultSet.getInt("actif") == 1);
        return new ElementPaie(
                resultSet.getLong("id"),
                resultSet.getLong("employe_id"),
                resultSet.getLong("periode_id"),
                rubrique,
                resultSet.getInt("ligne_no"),
                resultSet.getBigDecimal("base"),
                resultSet.getBigDecimal("quantite"),
                resultSet.getBigDecimal("taux"),
                resultSet.getBigDecimal("montant"));
    }
}

package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeRubrique;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Adaptateur SQLite du port {@link ElementPaieRepository}. */
public final class JdbcElementPaieRepository implements ElementPaieRepository {

    private static final String SELECT = """
            SELECT ep.id, ep.employe_id, ep.periode_id, ep.ligne_no, ep.base, ep.quantite,
                   ep.taux, ep.montant, ep.commentaire,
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
    public Optional<ElementPaie> findById(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT + " WHERE ep.id = ?")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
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
        return database.enTransaction(connection -> {
            if (element.id() == null) {
                exigerPeriodeModifiable(connection, element.periodeId());
                inserer(connection, element);
                return element.avecId(Jdbc.dernierId(connection));
            }

            long id = Objects.requireNonNull(element.id(), "Element de paie sans identifiant");
            long periodeSource = periodeDeLElement(connection, id);
            exigerPeriodeModifiable(connection, periodeSource);
            if (element.periodeId() != periodeSource) {
                exigerPeriodeModifiable(connection, element.periodeId());
            }
            mettreAJour(connection, element, id);
            return element;
        });
    }

    @Override
    public void supprimer(long id) {
        database.enTransaction(connection -> {
            long periodeId = periodeDeLElement(connection, id);
            exigerPeriodeModifiable(connection, periodeId);
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM element_paie WHERE id = ?")) {
                statement.setLong(1, id);
                if (statement.executeUpdate() == 0) {
                    throw new DataAccessException("Element de paie introuvable : " + id);
                }
            }
            return Boolean.TRUE;
        });
    }

    private static void inserer(Connection connection, ElementPaie element) throws SQLException {
        String sql = """
                INSERT INTO element_paie (employe_id, periode_id, rubrique_id, ligne_no,
                    base, quantite, taux, montant, commentaire)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            remplir(statement, element, 1);
            statement.executeUpdate();
        }
    }

    private static void mettreAJour(Connection connection, ElementPaie element, long id) throws SQLException {
        String sql = """
                UPDATE element_paie SET employe_id = ?, periode_id = ?, rubrique_id = ?,
                    ligne_no = ?, base = ?, quantite = ?, taux = ?, montant = ?, commentaire = ?
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            remplir(statement, element, 1);
            statement.setLong(10, id);
            if (statement.executeUpdate() == 0) {
                throw new DataAccessException("Element de paie introuvable : " + id);
            }
        }
    }

    private static void remplir(PreparedStatement statement, ElementPaie element, int index) throws SQLException {
        statement.setLong(index, element.employeId());
        statement.setLong(index + 1, element.periodeId());
        statement.setLong(index + 2, Objects.requireNonNull(element.rubrique().id(), "Rubrique sans identifiant"));
        statement.setInt(index + 3, element.ligneNo());
        Jdbc.setBigDecimal(statement, index + 4, element.base());
        Jdbc.setBigDecimal(statement, index + 5, element.quantite());
        Jdbc.setBigDecimal(statement, index + 6, element.taux());
        Jdbc.setBigDecimal(statement, index + 7, element.montant());
        String commentaire = element.commentaire();
        if (commentaire == null) {
            statement.setNull(index + 8, Types.VARCHAR);
        } else {
            statement.setString(index + 8, commentaire);
        }
    }

    private static long periodeDeLElement(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT periode_id FROM element_paie WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new DataAccessException("Element de paie introuvable : " + id);
                }
                return resultSet.getLong("periode_id");
            }
        }
    }

    private static void exigerPeriodeModifiable(Connection connection, long periodeId) throws SQLException {
        StatutPeriode statut = statutPeriode(connection, periodeId);
        if (!statut.accepteSaisie()) {
            throw new RegleMetierException("La periode de paie " + periodeId + " est " + statut.name()
                    + " : ses elements ne sont plus modifiables.");
        }
    }

    private static StatutPeriode statutPeriode(Connection connection, long periodeId) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT statut FROM periode_paie WHERE id = ?")) {
            statement.setLong(1, periodeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new DataAccessException("Periode de paie introuvable : " + periodeId);
                }
                String statut = resultSet.getString("statut");
                try {
                    return StatutPeriode.valueOf(statut);
                } catch (IllegalArgumentException ex) {
                    throw new DataAccessException("Statut de periode invalide : " + statut, ex);
                }
            }
        }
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
                resultSet.getBigDecimal("montant"),
                resultSet.getString("commentaire"));
    }
}

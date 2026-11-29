package cm.paie237.infrastructure.persistence.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Petites conversions JDBC communes aux adaptateurs SQLite. */
final class Jdbc {

    private Jdbc() {}

    static @Nullable LocalDate date(ResultSet resultSet, String colonne) throws SQLException {
        String valeur = resultSet.getString(colonne);
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return LocalDate.parse(valeur.substring(0, 10));
    }

    static @Nullable LocalDateTime dateHeure(ResultSet resultSet, String colonne) throws SQLException {
        String valeur = resultSet.getString(colonne);
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String normalisee = valeur.replace(' ', 'T');
        if (normalisee.length() == 10) {
            return LocalDate.parse(normalisee).atStartOfDay();
        }
        try {
            return LocalDateTime.parse(normalisee);
        } catch (DateTimeParseException ex) {
            return LocalDateTime.parse(normalisee.substring(0, 19));
        }
    }

    static LocalDate dateObligatoire(ResultSet resultSet, String colonne) throws SQLException {
        return Objects.requireNonNull(date(resultSet, colonne), "Colonne obligatoire absente : " + colonne);
    }

    static LocalDateTime dateHeureObligatoire(ResultSet resultSet, String colonne) throws SQLException {
        return Objects.requireNonNull(dateHeure(resultSet, colonne), "Colonne obligatoire absente : " + colonne);
    }

    static void setDate(PreparedStatement statement, int index, @Nullable LocalDate valeur) throws SQLException {
        statement.setString(index, valeur == null ? null : valeur.toString());
    }

    static void setDateHeure(PreparedStatement statement, int index, @Nullable LocalDateTime valeur)
            throws SQLException {
        statement.setString(index, valeur == null ? null : valeur.toString());
    }

    static void setBigDecimal(PreparedStatement statement, int index, @Nullable BigDecimal valeur) throws SQLException {
        if (valeur == null) {
            statement.setNull(index, Types.NUMERIC);
        } else {
            statement.setBigDecimal(index, valeur);
        }
    }

    static @Nullable Long longNullable(ResultSet resultSet, String colonne) throws SQLException {
        Object valeur = resultSet.getObject(colonne);
        return valeur == null ? null : ((Number) valeur).longValue();
    }

    static @Nullable Integer intNullable(ResultSet resultSet, String colonne) throws SQLException {
        Object valeur = resultSet.getObject(colonne);
        return valeur == null ? null : ((Number) valeur).intValue();
    }

    static int booleen(boolean valeur) {
        return valeur ? 1 : 0;
    }

    static long dernierId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT last_insert_rowid()")) {
            if (!resultSet.next()) {
                throw new SQLException("Identifiant genere introuvable.");
            }
            return resultSet.getLong(1);
        }
    }
}

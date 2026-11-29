package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.TypeRubrique;
import cm.paie237.domain.repository.RubriqueRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Adaptateur SQLite du port {@link RubriqueRepository}. */
public final class JdbcRubriqueRepository implements RubriqueRepository {

    private static final String COLONNES = """
            id, code, libelle, type, imposable, soumis_cnps, soumis_cfc, multiple, ordre, actif
            """;

    private final Database database;

    public JdbcRubriqueRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Rubrique> findByCode(String code) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT " + COLONNES + " FROM rubrique WHERE code = ?")) {
                statement.setString(1, code.toUpperCase(Locale.ROOT));
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Rubrique> findAllActives() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM rubrique WHERE actif = 1 ORDER BY ordre, code")) {
                List<Rubrique> rubriques = new ArrayList<>();
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        rubriques.add(mapper(resultSet));
                    }
                }
                return rubriques;
            }
        });
    }

    private static Rubrique mapper(ResultSet resultSet) throws SQLException {
        return new Rubrique(
                resultSet.getLong("id"),
                resultSet.getString("code"),
                resultSet.getString("libelle"),
                TypeRubrique.valueOf(resultSet.getString("type")),
                resultSet.getInt("imposable") == 1,
                resultSet.getInt("soumis_cnps") == 1,
                resultSet.getInt("soumis_cfc") == 1,
                resultSet.getInt("multiple") == 1,
                resultSet.getInt("ordre"),
                resultSet.getInt("actif") == 1);
    }
}

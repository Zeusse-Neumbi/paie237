package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.repository.EntrepriseRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Adaptateur SQLite du port {@link EntrepriseRepository}. */
public final class JdbcEntrepriseRepository implements EntrepriseRepository {

    private static final String SELECT = """
            SELECT id, nom, adresse, ville, telephone, email, num_contribuable, num_cnps
            FROM entreprise
            ORDER BY id
            LIMIT 1
            """;

    private final Database database;

    public JdbcEntrepriseRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Entreprise> charger() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT);
                    ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapper(resultSet)) : Optional.empty();
            }
        });
    }

    private static Entreprise mapper(ResultSet resultSet) throws SQLException {
        return new Entreprise(
                Jdbc.longNullable(resultSet, "id"),
                resultSet.getString("nom"),
                resultSet.getString("adresse"),
                resultSet.getString("ville"),
                resultSet.getString("telephone"),
                resultSet.getString("email"),
                resultSet.getString("num_contribuable"),
                resultSet.getString("num_cnps"));
    }
}

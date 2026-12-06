package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.repository.ParametreApplicationRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

/** Adaptateur SQLite du port {@link ParametreApplicationRepository}. */
public final class JdbcParametreApplicationRepository implements ParametreApplicationRepository {

    private final Database database;

    public JdbcParametreApplicationRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<String> lire(String cle) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT valeur FROM parametre_app WHERE cle = ?")) {
                statement.setString(1, cle);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.ofNullable(resultSet.getString(1)) : Optional.empty();
                }
            }
        });
    }
}

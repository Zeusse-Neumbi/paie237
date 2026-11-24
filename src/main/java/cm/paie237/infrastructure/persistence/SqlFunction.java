package cm.paie237.infrastructure.persistence;

import java.sql.Connection;
import java.sql.SQLException;

/** Action JDBC qui peut lever une {@link SQLException}. */
@FunctionalInterface
public interface SqlFunction<T> {

    T apply(Connection connection) throws SQLException;
}

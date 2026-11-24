package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.infrastructure.persistence.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Adaptateur SQLite du journal d'audit, en insertion seule. */
public final class JdbcJournalAuditRepository implements JournalAuditRepository {

    private final Database database;

    public JdbcJournalAuditRepository(Database database) {
        this.database = database;
    }

    @Override
    public void enregistrer(JournalAudit entree) {
        database.avecConnexion(connection -> {
            String sql = """
                    INSERT INTO journal_audit (utilisateur_id, action, entite, entite_id,
                        valeur_avant, valeur_apres, horodatage, machine, description)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                if (entree.utilisateurId() == null) {
                    statement.setNull(1, Types.BIGINT);
                } else {
                    statement.setLong(1, entree.utilisateurId());
                }
                statement.setString(2, entree.action());
                statement.setString(3, entree.entite());
                if (entree.entiteId() == null) {
                    statement.setNull(4, Types.BIGINT);
                } else {
                    statement.setLong(4, entree.entiteId());
                }
                statement.setString(5, entree.valeurAvant());
                statement.setString(6, entree.valeurApres());
                Jdbc.setDateHeure(statement, 7, entree.horodatage());
                statement.setString(8, entree.machine());
                statement.setString(9, entree.description());
                return statement.executeUpdate();
            }
        });
    }

    @Override
    public List<JournalAudit> findAll() {
        return database.avecConnexion(connection -> {
            String sql = """
                    SELECT id, utilisateur_id, action, entite, entite_id, valeur_avant,
                           valeur_apres, horodatage, machine, description
                    FROM journal_audit
                    ORDER BY horodatage DESC, id DESC
                    LIMIT 500
                    """;
            List<JournalAudit> entrees = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    entrees.add(new JournalAudit(
                            resultSet.getLong("id"),
                            Jdbc.longNullable(resultSet, "utilisateur_id"),
                            resultSet.getString("action"),
                            resultSet.getString("entite"),
                            Jdbc.longNullable(resultSet, "entite_id"),
                            resultSet.getString("valeur_avant"),
                            resultSet.getString("valeur_apres"),
                            Jdbc.dateHeure(resultSet, "horodatage"),
                            resultSet.getString("machine"),
                            resultSet.getString("description")
                    ));
                }
            }
            return entrees;
        });
    }
}

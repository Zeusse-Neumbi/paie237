package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Adaptateur SQLite du journal d'audit, en insertion seule.
 *
 * <p>La requete de consultation est statique : chaque critere optionnel est neutralise
 * par {@code ? IS NULL}, ce qui evite toute concatenation SQL. L'ordre
 * {@code horodatage DESC, id DESC} est deterministe et la pagination est bornee par
 * {@link FiltreJournalAudit}.</p>
 */
public final class JdbcJournalAuditRepository implements JournalAuditRepository {

    private static final String RECHERCHE = """
            SELECT j.id, j.utilisateur_id, j.action, j.entite, j.entite_id,
                   j.valeur_avant, j.valeur_apres, j.horodatage, j.machine, j.description
            FROM journal_audit j
            LEFT JOIN utilisateur u ON u.id = j.utilisateur_id
            WHERE (? IS NULL OR j.utilisateur_id = ?)
              AND (? IS NULL OR u.login = ?)
              AND (? IS NULL OR j.action = ?)
              AND (? IS NULL OR j.entite = ?)
              AND (? IS NULL OR j.entite_id = ?)
              AND (? IS NULL OR date(j.horodatage) >= date(?))
              AND (? IS NULL OR date(j.horodatage) <= date(?))
            ORDER BY j.horodatage DESC, j.id DESC
            LIMIT ? OFFSET ?
            """;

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
    public List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(RECHERCHE)) {
                lierFiltre(statement, filtre);
                List<JournalAudit> entrees = new ArrayList<>();
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        entrees.add(new JournalAudit(
                                resultSet.getLong("id"),
                                Jdbc.longNullable(resultSet, "utilisateur_id"),
                                resultSet.getString("action"),
                                resultSet.getString("entite"),
                                Jdbc.longNullable(resultSet, "entite_id"),
                                resultSet.getString("valeur_avant"),
                                resultSet.getString("valeur_apres"),
                                Jdbc.dateHeureObligatoire(resultSet, "horodatage"),
                                resultSet.getString("machine"),
                                resultSet.getString("description")));
                    }
                }
                return entrees;
            }
        });
    }

    private static void lierFiltre(PreparedStatement statement, FiltreJournalAudit filtre) throws SQLException {
        int index = 1;
        index = lierLong(statement, index, filtre.utilisateurId());
        index = lierLong(statement, index, filtre.utilisateurId());
        index = lierTexte(statement, index, filtre.login());
        index = lierTexte(statement, index, filtre.login());
        index = lierTexte(statement, index, filtre.action());
        index = lierTexte(statement, index, filtre.action());
        index = lierTexte(statement, index, filtre.entite());
        index = lierTexte(statement, index, filtre.entite());
        index = lierLong(statement, index, filtre.entiteId());
        index = lierLong(statement, index, filtre.entiteId());
        index = lierTexte(statement, index, debutInclus(filtre));
        index = lierTexte(statement, index, debutInclus(filtre));
        index = lierTexte(statement, index, finInclusive(filtre));
        index = lierTexte(statement, index, finInclusive(filtre));
        statement.setInt(index++, filtre.limite());
        statement.setInt(index, filtre.decalage());
    }

    private static int lierLong(PreparedStatement statement, int index, @Nullable Long valeur) throws SQLException {
        if (valeur == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, valeur);
        }
        return index + 1;
    }

    private static int lierTexte(PreparedStatement statement, int index, @Nullable String valeur) throws SQLException {
        statement.setString(index, valeur);
        return index + 1;
    }

    private static @Nullable String debutInclus(FiltreJournalAudit filtre) {
        return filtre.du() == null ? null : filtre.du().toString();
    }

    private static @Nullable String finInclusive(FiltreJournalAudit filtre) {
        return filtre.au() == null ? null : filtre.au().toString();
    }
}

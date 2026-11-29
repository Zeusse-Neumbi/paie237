package cm.paie237.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Jeu de demonstration pour le squelette : trois employes, leurs contrats, la periode
 * courante et une prime. Il n'est insere que si la table employe est vide.
 */
public final class DemoDataSeeder {

    private static final Logger LOG = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final Database database;

    public DemoDataSeeder(Database database) {
        this.database = database;
    }

    public void initialiser() {
        database.enTransaction(connection -> {
            if (compter(connection, "employe") > 0) {
                return Boolean.TRUE;
            }

            long premiere = insererEmploye(
                    connection,
                    "MAT-001",
                    "NGONO",
                    "Marie",
                    "F",
                    2,
                    "699 00 00 01",
                    "marie.ngono@paie237.cm",
                    "CNPS-001",
                    LocalDate.of(2024, 1, 15));
            long deuxieme = insererEmploye(
                    connection,
                    "MAT-002",
                    "MBALLA",
                    "Jean",
                    "M",
                    1,
                    "699 00 00 02",
                    "jean.mballa@paie237.cm",
                    "CNPS-002",
                    LocalDate.of(2023, 6, 1));
            long troisieme = insererEmploye(
                    connection,
                    "MAT-003",
                    "FOTSO",
                    "Alice",
                    "F",
                    0,
                    "699 00 00 03",
                    "alice.fotso@paie237.cm",
                    "CNPS-003",
                    LocalDate.of(2025, 3, 10));

            insererContrat(
                    connection,
                    premiere,
                    LocalDate.of(2024, 1, 15),
                    new BigDecimal("300000"),
                    "Comptable",
                    "Comptabilite");
            insererContrat(
                    connection,
                    deuxieme,
                    LocalDate.of(2023, 6, 1),
                    new BigDecimal("900000"),
                    "Directeur financier",
                    "Direction");
            insererContrat(
                    connection,
                    troisieme,
                    LocalDate.of(2025, 3, 10),
                    new BigDecimal("450000"),
                    "Gestionnaire de paie",
                    "Ressources humaines");

            long periode = assurerPeriodeCourante(connection);
            insererPrime(connection, premiere, periode);

            LOG.info("Jeu de demonstration insere : 3 employes, 3 contrats, periode courante.");
            return Boolean.TRUE;
        });
    }

    private static long insererEmploye(
            Connection connection,
            String matricule,
            String nom,
            String prenom,
            String sexe,
            int enfants,
            String telephone,
            String email,
            String numCnps,
            LocalDate embauche)
            throws SQLException {
        String sql = """
                INSERT INTO employe (matricule, nom, prenom, sexe, nombre_enfants, telephone,
                    email, num_cnps, date_embauche, statut, archive)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIF', 0)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, matricule);
            statement.setString(2, nom);
            statement.setString(3, prenom);
            statement.setString(4, sexe);
            statement.setInt(5, enfants);
            statement.setString(6, telephone);
            statement.setString(7, email);
            statement.setString(8, numCnps);
            statement.setString(9, embauche.toString());
            statement.executeUpdate();
        }
        return dernierId(connection);
    }

    private static void insererContrat(
            Connection connection,
            long employeId,
            LocalDate dateDebut,
            BigDecimal salaire,
            String poste,
            String service)
            throws SQLException {
        String sql = """
                INSERT INTO contrat (employe_id, type, date_debut, salaire_base, poste, service, actif)
                VALUES (?, 'CDI', ?, ?, ?, ?, 1)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, employeId);
            statement.setString(2, dateDebut.toString());
            statement.setBigDecimal(3, salaire);
            statement.setString(4, poste);
            statement.setString(5, service);
            statement.executeUpdate();
        }
    }

    private static long assurerPeriodeCourante(Connection connection) throws SQLException {
        YearMonth mois = YearMonth.now(ZoneId.systemDefault());
        try (PreparedStatement recherche =
                connection.prepareStatement("SELECT id FROM periode_paie WHERE annee = ? AND mois = ?")) {
            recherche.setInt(1, mois.getYear());
            recherche.setInt(2, mois.getMonthValue());
            try (ResultSet resultSet = recherche.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getLong(1);
                }
            }
        }

        String sql = """
                INSERT INTO periode_paie (annee, mois, date_debut, date_fin, statut)
                VALUES (?, ?, ?, ?, 'BROUILLON')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, mois.getYear());
            statement.setInt(2, mois.getMonthValue());
            statement.setString(3, mois.atDay(1).toString());
            statement.setString(4, mois.atEndOfMonth().toString());
            statement.executeUpdate();
        }
        return dernierId(connection);
    }

    private static void insererPrime(Connection connection, long employeId, long periodeId) throws SQLException {
        if (compter(connection, "element_paie") > 0) {
            return;
        }
        String sql = """
                INSERT INTO element_paie (employe_id, periode_id, rubrique_id, ligne_no,
                    base, quantite, taux, montant, commentaire)
                VALUES (?, ?, (SELECT id FROM rubrique WHERE code = 'PRIME'), 1, 0, 1, NULL, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, employeId);
            statement.setLong(2, periodeId);
            statement.setBigDecimal(3, new BigDecimal("25000"));
            statement.setString(4, "Prime de demonstration");
            statement.executeUpdate();
        }
    }

    private static int compter(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM " + table);
                ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private static long dernierId(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT last_insert_rowid()")) {
            if (!resultSet.next()) {
                throw new SQLException("Identifiant genere introuvable.");
            }
            return resultSet.getLong(1);
        }
    }
}

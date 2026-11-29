package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Adaptateur SQLite du port {@link BulletinRepository}. */
public final class JdbcBulletinRepository implements BulletinRepository {

    private static final String COLONNES = """
            id, employe_id, periode_id, numero, brut, cotisations_salarie, cfc_salarie, irpp,
            cac, autres_retenues, net, cotisations_patronales, cout_employeur, statut
            """;

    private final Database database;

    public JdbcBulletinRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Bulletin> findByEmployeEtPeriode(long employeId, long periodeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM bulletin WHERE employe_id = ? AND periode_id = ?")) {
                statement.setLong(1, employeId);
                statement.setLong(2, periodeId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next()) {
                        return Optional.empty();
                    }
                    Bulletin entete = mapper(resultSet);
                    return Optional.of(avecLignes(connection, entete));
                }
            }
        });
    }

    @Override
    public List<Bulletin> findByPeriode(long periodeId) {
        return database.avecConnexion(connection -> {
            List<Bulletin> bulletins = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT " + COLONNES + " FROM bulletin WHERE periode_id = ? ORDER BY numero")) {
                statement.setLong(1, periodeId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        bulletins.add(mapper(resultSet));
                    }
                }
            }
            List<Bulletin> complets = new ArrayList<>(bulletins.size());
            for (Bulletin bulletin : bulletins) {
                complets.add(avecLignes(connection, bulletin));
            }
            return complets;
        });
    }

    @Override
    public List<Bulletin> remplacerPourPeriode(long periodeId, List<Bulletin> bulletins) {
        return database.enTransaction(connection -> {
            try (PreparedStatement suppression =
                    connection.prepareStatement("DELETE FROM bulletin WHERE periode_id = ?")) {
                suppression.setLong(1, periodeId);
                suppression.executeUpdate();
            }

            List<Bulletin> enregistres = new ArrayList<>(bulletins.size());
            for (Bulletin bulletin : bulletins) {
                long id = insererEntete(connection, periodeId, bulletin);
                insererLignes(connection, id, bulletin.lignes());
                enregistres.add(bulletin.avecId(id));
            }
            return enregistres;
        });
    }

    @Override
    public boolean existePourPeriode(long periodeId) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT COUNT(*) FROM bulletin WHERE periode_id = ?")) {
                statement.setLong(1, periodeId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    resultSet.next();
                    return resultSet.getInt(1) > 0;
                }
            }
        });
    }

    private static long insererEntete(Connection connection, long periodeId, Bulletin bulletin) throws SQLException {
        String sql = """
                INSERT INTO bulletin (employe_id, periode_id, numero, brut, cotisations_salarie,
                    cfc_salarie, irpp, cac, autres_retenues, net, cotisations_patronales,
                    cout_employeur, statut)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bulletin.employeId());
            statement.setLong(2, periodeId);
            statement.setString(3, bulletin.numero());
            statement.setBigDecimal(4, bulletin.brut());
            statement.setBigDecimal(5, bulletin.cotisationsSalarie());
            statement.setBigDecimal(6, bulletin.cfcSalarie());
            statement.setBigDecimal(7, bulletin.irpp());
            statement.setBigDecimal(8, bulletin.cac());
            statement.setBigDecimal(9, bulletin.autresRetenues());
            statement.setBigDecimal(10, bulletin.net());
            statement.setBigDecimal(11, bulletin.cotisationsPatronales());
            statement.setBigDecimal(12, bulletin.coutEmployeur());
            statement.setString(13, bulletin.statut().name());
            statement.executeUpdate();
        }
        return Jdbc.dernierId(connection);
    }

    private static void insererLignes(Connection connection, long bulletinId, List<LigneBulletin> lignes)
            throws SQLException {
        String sql = """
                INSERT INTO ligne_bulletin (bulletin_id, code_rubrique, libelle, sens, base,
                    taux, montant, ordre)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (LigneBulletin ligne : lignes) {
                statement.setLong(1, bulletinId);
                statement.setString(2, ligne.codeRubrique());
                statement.setString(3, ligne.libelle());
                statement.setString(4, ligne.sens().name());
                Jdbc.setBigDecimal(statement, 5, ligne.base());
                Jdbc.setBigDecimal(statement, 6, ligne.taux());
                Jdbc.setBigDecimal(statement, 7, ligne.montant());
                statement.setInt(8, ligne.ordre());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static Bulletin avecLignes(Connection connection, Bulletin entete) throws SQLException {
        List<LigneBulletin> lignes = new ArrayList<>();
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT code_rubrique, libelle, sens, base, taux, montant, ordre "
                        + "FROM ligne_bulletin WHERE bulletin_id = ? ORDER BY ordre, code_rubrique")) {
            statement.setLong(1, Objects.requireNonNull(entete.id(), "Bulletin sans identifiant"));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    lignes.add(new LigneBulletin(
                            resultSet.getString("code_rubrique"),
                            resultSet.getString("libelle"),
                            SensLigne.valueOf(resultSet.getString("sens")),
                            resultSet.getBigDecimal("base"),
                            resultSet.getBigDecimal("taux"),
                            resultSet.getBigDecimal("montant"),
                            resultSet.getInt("ordre")));
                }
            }
        }
        return new Bulletin(
                entete.id(),
                entete.employeId(),
                entete.periodeId(),
                entete.numero(),
                entete.brut(),
                entete.cotisationsSalarie(),
                entete.cfcSalarie(),
                entete.irpp(),
                entete.cac(),
                entete.autresRetenues(),
                entete.net(),
                entete.cotisationsPatronales(),
                entete.coutEmployeur(),
                entete.statut(),
                lignes);
    }

    private static Bulletin mapper(ResultSet resultSet) throws SQLException {
        return new Bulletin(
                resultSet.getLong("id"),
                resultSet.getLong("employe_id"),
                resultSet.getLong("periode_id"),
                resultSet.getString("numero"),
                resultSet.getBigDecimal("brut"),
                resultSet.getBigDecimal("cotisations_salarie"),
                resultSet.getBigDecimal("cfc_salarie"),
                resultSet.getBigDecimal("irpp"),
                resultSet.getBigDecimal("cac"),
                resultSet.getBigDecimal("autres_retenues"),
                resultSet.getBigDecimal("net"),
                resultSet.getBigDecimal("cotisations_patronales"),
                resultSet.getBigDecimal("cout_employeur"),
                StatutBulletin.valueOf(resultSet.getString("statut")),
                List.of());
    }
}

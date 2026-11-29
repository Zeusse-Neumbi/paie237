package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.calculation.TrancheIRPP;
import cm.paie237.domain.repository.ReferentielRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Charge le referentiel versionne applicable a une date. En cas de referentiel
 * incomplet, les valeurs de reference du rapport sont utilisees et un avertissement est
 * journalise.
 */
public final class JdbcReferentielRepository implements ReferentielRepository {

    private static final Logger LOG = LoggerFactory.getLogger(JdbcReferentielRepository.class);

    private static final String[] CODES_REQUIS = {"CNPS_PENSION", "CNPS_PF", "CNPS_AT", "CFC", "FNE"};

    private final Database database;

    public JdbcReferentielRepository(Database database) {
        this.database = database;
    }

    @Override
    public ReferentielPaie charger(LocalDate date) {
        try {
            return database.avecConnexion(connection -> construire(connection, date));
        } catch (RuntimeException ex) {
            LOG.warn("Referentiel SQLite illisible, utilisation du referentiel de reference.", ex);
            return ReferentielPaie.reference2026();
        }
    }

    private static ReferentielPaie construire(java.sql.Connection connection, LocalDate date) throws SQLException {
        Map<String, Parametre> parametres = lireParametres(connection, date);
        for (String code : CODES_REQUIS) {
            if (!parametres.containsKey(code)) {
                LOG.warn("Parametre de paie absent : {}. Repli sur le referentiel 2026.", code);
                return ReferentielPaie.reference2026();
            }
        }

        Map<String, String> app = lireParametresApp(connection);
        List<TrancheIRPP> bareme = lireBareme(connection, date);
        if (bareme.isEmpty()) {
            LOG.warn("Bareme IRPP absent. Repli sur le referentiel 2026.");
            return ReferentielPaie.reference2026();
        }

        Parametre pension = Objects.requireNonNull(parametres.get("CNPS_PENSION"), "Parametre CNPS_PENSION absent");
        Parametre prestations = Objects.requireNonNull(parametres.get("CNPS_PF"), "Parametre CNPS_PF absent");
        Parametre accidents = Objects.requireNonNull(parametres.get("CNPS_AT"), "Parametre CNPS_AT absent");
        Parametre cfc = Objects.requireNonNull(parametres.get("CFC"), "Parametre CFC absent");
        Parametre fne = Objects.requireNonNull(parametres.get("FNE"), "Parametre FNE absent");

        return new ReferentielPaie(
                pension.tauxSalarie(),
                pension.tauxPatronal(),
                prestations.tauxPatronal(),
                accidents.tauxPatronal(),
                cfc.tauxSalarie(),
                cfc.tauxPatronal(),
                fne.tauxPatronal(),
                decimal(app, "TAUX_CAC", "0.10"),
                BigDecimal.valueOf(pension.plafond() == null ? 750000 : pension.plafond()),
                decimal(app, "ABATTEMENT_FRAIS_PROFESSIONNELS", "0.30"),
                decimal(app, "ABATTEMENT_ANNUEL_IRPP", "500000"),
                decimal(app, "SEUIL_EXONERATION_IRPP", "62000"),
                Integer.parseInt(app.getOrDefault("JOURS_OUVRABLES_MOIS", "20")),
                bareme);
    }

    private static Map<String, Parametre> lireParametres(java.sql.Connection connection, LocalDate date)
            throws SQLException {
        String sql = """
                SELECT code, taux_salarie, taux_patronal, plafond, date_debut
                FROM parametre_paie
                WHERE actif = 1 AND date_debut <= ?
                  AND (date_fin IS NULL OR date_fin >= ?)
                ORDER BY code, date_debut DESC
                """;
        Map<String, Parametre> parametres = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            statement.setString(2, date.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    parametres.putIfAbsent(
                            resultSet.getString("code"),
                            new Parametre(
                                    resultSet.getBigDecimal("taux_salarie"),
                                    resultSet.getBigDecimal("taux_patronal"),
                                    Jdbc.intNullable(resultSet, "plafond")));
                }
            }
        }
        return parametres;
    }

    private static Map<String, String> lireParametresApp(java.sql.Connection connection) throws SQLException {
        Map<String, String> parametres = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT cle, valeur FROM parametre_app")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    parametres.put(resultSet.getString("cle"), resultSet.getString("valeur"));
                }
            }
        }
        return parametres;
    }

    private static List<TrancheIRPP> lireBareme(java.sql.Connection connection, LocalDate date) throws SQLException {
        String sql = """
                SELECT borne_min, borne_max, taux
                FROM bareme_irpp
                WHERE date_debut <= ? AND (date_fin IS NULL OR date_fin >= ?)
                ORDER BY borne_min
                """;
        List<TrancheIRPP> tranches = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            statement.setString(2, date.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tranches.add(new TrancheIRPP(
                            resultSet.getBigDecimal("borne_min"),
                            resultSet.getBigDecimal("borne_max"),
                            resultSet.getBigDecimal("taux")));
                }
            }
        }
        return tranches;
    }

    private static BigDecimal decimal(Map<String, String> parametres, String cle, String defaut) {
        return new BigDecimal(parametres.getOrDefault(cle, defaut));
    }

    private record Parametre(
            BigDecimal tauxSalarie,
            BigDecimal tauxPatronal,
            @Nullable Integer plafond) {}
}

package cm.paie237.infrastructure.persistence.jdbc;

import cm.paie237.domain.calculation.AssiettePaie;
import cm.paie237.domain.calculation.ParametreApplicationReference;
import cm.paie237.domain.calculation.ParametrePaie;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.calculation.TrancheIRPP;
import cm.paie237.domain.calculation.VersionReferentiel;
import cm.paie237.domain.repository.ReferentielAdministrationRepository;
import cm.paie237.domain.repository.ReferentielRepository;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Charge le referentiel versionne applicable a une date et administre ses versions.
 *
 * <p>Le calcul recharge uniquement la version la plus recente applicable a la date.
 * L'administration liste toutes les versions, derive leur date de fin de la version
 * suivante et insere une nouvelle version complete sans modifier les lignes
 * existantes.</p>
 */
public final class JdbcReferentielRepository implements ReferentielRepository, ReferentielAdministrationRepository {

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

    @Override
    public List<VersionReferentiel> listerVersions() {
        return database.avecConnexion(connection -> {
            List<LocalDate> dates = lireDatesVersions(connection);
            List<ParametreApplicationReference> parametresApplication = lireParametresApplication(connection);
            List<VersionReferentiel> versions = new ArrayList<>();
            for (int index = 0; index < dates.size(); index++) {
                LocalDate dateDebut = dates.get(index);
                LocalDate dateFin =
                        index + 1 < dates.size() ? dates.get(index + 1).minusDays(1) : null;
                List<ParametrePaie> parametres = lireParametresVersion(connection, dateDebut);
                List<TrancheIRPP> bareme = lireBaremeVersion(connection, dateDebut);
                if (parametres.isEmpty() || bareme.isEmpty()) {
                    throw new DataAccessException("Version du referentiel incomplete a la date du " + dateDebut
                            + " : parametres ou bareme IRPP manquant.");
                }
                versions.add(new VersionReferentiel(dateDebut, dateFin, parametres, bareme, parametresApplication));
            }
            return versions;
        });
    }

    @Override
    public Optional<VersionReferentiel> trouverApplicable(LocalDate date) {
        return listerVersions().stream()
                .filter(version -> version.estApplicable(date))
                .findFirst();
    }

    @Override
    public VersionReferentiel creerVersion(VersionReferentiel version) {
        Objects.requireNonNull(version, "La version du referentiel est obligatoire.");
        return database.enTransaction(connection -> {
            insererParametres(connection, version);
            insererBareme(connection, version);
            return version;
        });
    }

    private static ReferentielPaie construire(Connection connection, LocalDate date) throws SQLException {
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

    private static Map<String, Parametre> lireParametres(Connection connection, LocalDate date) throws SQLException {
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

    private static Map<String, String> lireParametresApp(Connection connection) throws SQLException {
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

    private static List<TrancheIRPP> lireBareme(Connection connection, LocalDate date) throws SQLException {
        String sql = """
                SELECT borne_min, borne_max, taux
                FROM bareme_irpp
                WHERE date_debut = (
                    SELECT MAX(date_debut) FROM bareme_irpp
                    WHERE date_debut <= ? AND (date_fin IS NULL OR date_fin >= ?)
                )
                  AND (date_fin IS NULL OR date_fin >= ?)
                ORDER BY borne_min
                """;
        List<TrancheIRPP> tranches = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            statement.setString(2, date.toString());
            statement.setString(3, date.toString());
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

    private static List<LocalDate> lireDatesVersions(Connection connection) throws SQLException {
        String sql = """
                SELECT date_debut FROM parametre_paie WHERE actif = 1
                UNION
                SELECT date_debut FROM bareme_irpp
                ORDER BY date_debut
                """;
        List<LocalDate> dates = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                dates.add(LocalDate.parse(resultSet.getString("date_debut")));
            }
        }
        return dates;
    }

    private static List<ParametrePaie> lireParametresVersion(Connection connection, LocalDate date)
            throws SQLException {
        String sql = """
                SELECT code, libelle, assiette, taux_salarie, taux_patronal, plafond
                FROM parametre_paie
                WHERE date_debut = ? AND actif = 1
                ORDER BY id
                """;
        List<ParametrePaie> parametres = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Integer plafond = Jdbc.intNullable(resultSet, "plafond");
                    parametres.add(new ParametrePaie(
                            resultSet.getString("code"),
                            resultSet.getString("libelle"),
                            AssiettePaie.valueOf(resultSet.getString("assiette")),
                            resultSet.getBigDecimal("taux_salarie"),
                            resultSet.getBigDecimal("taux_patronal"),
                            plafond == null ? null : BigDecimal.valueOf(plafond)));
                }
            }
        }
        return parametres;
    }

    private static List<TrancheIRPP> lireBaremeVersion(Connection connection, LocalDate date) throws SQLException {
        String sql = """
                SELECT borne_min, borne_max, taux
                FROM bareme_irpp
                WHERE date_debut = ?
                ORDER BY borne_min
                """;
        List<TrancheIRPP> tranches = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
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

    private static List<ParametreApplicationReference> lireParametresApplication(Connection connection)
            throws SQLException {
        // Le marqueur de fixture de demonstration est interne et ne fait pas partie des
        // parametres de paie affiches a l'administrateur.
        String sql = "SELECT cle, valeur, description FROM parametre_app "
                + "WHERE cle <> 'DEMO_FIXTURE_VERSION' ORDER BY cle";
        List<ParametreApplicationReference> parametres = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                parametres.add(new ParametreApplicationReference(
                        resultSet.getString("cle"), resultSet.getString("valeur"), resultSet.getString("description")));
            }
        }
        return parametres;
    }

    private static void insererParametres(Connection connection, VersionReferentiel version) throws SQLException {
        String sql = """
                INSERT INTO parametre_paie (code, libelle, assiette, taux_salarie, taux_patronal,
                    plafond, date_debut, date_fin, actif)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (ParametrePaie parametre : version.parametres()) {
                statement.setString(1, parametre.code());
                statement.setString(2, parametre.libelle());
                statement.setString(3, parametre.assiette().name());
                statement.setBigDecimal(4, parametre.tauxSalarie());
                statement.setBigDecimal(5, parametre.tauxPatronal());
                if (parametre.plafond() == null) {
                    statement.setNull(6, Types.BIGINT);
                } else {
                    statement.setBigDecimal(6, parametre.plafond());
                }
                statement.setString(7, version.dateDebut().toString());
                statement.setNull(8, Types.VARCHAR);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insererBareme(Connection connection, VersionReferentiel version) throws SQLException {
        String sql = """
                INSERT INTO bareme_irpp (borne_min, borne_max, taux, date_debut, date_fin)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (TrancheIRPP tranche : version.baremeIrpp()) {
                statement.setBigDecimal(1, tranche.borneMin());
                if (tranche.borneMax() == null) {
                    statement.setNull(2, Types.BIGINT);
                } else {
                    statement.setBigDecimal(2, tranche.borneMax());
                }
                statement.setBigDecimal(3, tranche.taux());
                statement.setString(4, version.dateDebut().toString());
                statement.setNull(5, Types.VARCHAR);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static BigDecimal decimal(Map<String, String> parametres, String cle, String defaut) {
        return new BigDecimal(parametres.getOrDefault(cle, defaut));
    }

    private record Parametre(
            BigDecimal tauxSalarie,
            BigDecimal tauxPatronal,
            @Nullable Integer plafond) {}
}

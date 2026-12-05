package cm.paie237.infrastructure.persistence;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.PolitiqueMotDePasse;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Donnees de reference initiales : entreprise, parametres versionnes, bareme IRPP et
 * comptes initiaux optionnels.
 *
 * <p>Aucun mot de passe par defaut n'est embarque. Les comptes ne sont crees que si
 * {@code PAIE237_ADMIN_PASSWORD} et/ou {@code PAIE237_COMPTABLE_PASSWORD} sont fournis au
 * premier demarrage. Les valeurs doivent respecter {@link PolitiqueMotDePasse} et ne sont
 * jamais journalisees. Le seeder est idempotent et ne remplace jamais un compte
 * existant.</p>
 */
public final class DatabaseSeeder {

    public static final String VARIABLE_ADMIN = "PAIE237_ADMIN_PASSWORD";
    public static final String VARIABLE_COMPTABLE = "PAIE237_COMPTABLE_PASSWORD";
    private static final String ANCIEN_MOT_DE_PASSE_ADMIN = "Admin@237";
    private static final String ANCIEN_MOT_DE_PASSE_COMPTABLE = "Comptable@237";
    private static final String HASH_COMPTE_DESACTIVE = "COMPTE_DESACTIVE_MIGRATION";
    private static final String DATE_EFFET = "2026-01-01";
    private static final Logger LOG = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final Database database;
    private final MotDePasseHasher hasher;
    private final @Nullable String motDePasseAdmin;
    private final @Nullable String motDePasseComptable;

    /** Provisionne les comptes depuis l'environnement, sans valeur par defaut. */
    public DatabaseSeeder(Database database, MotDePasseHasher hasher) {
        this(database, hasher, System.getenv(VARIABLE_ADMIN), System.getenv(VARIABLE_COMPTABLE));
    }

    /**
     * Constructor explicite, reserve au bootstrap et aux tests.
     *
     * <p>Un mot de passe nul ou vide ne cree pas le compte correspondant. Les mots de
     * passe fournis ne sont jamais journalises.</p>
     */
    public DatabaseSeeder(
            Database database,
            MotDePasseHasher hasher,
            @Nullable String motDePasseAdmin,
            @Nullable String motDePasseComptable) {
        this.database = database;
        this.hasher = hasher;
        this.motDePasseAdmin = valider(motDePasseAdmin);
        this.motDePasseComptable = valider(motDePasseComptable);
    }

    private static @Nullable String valider(@Nullable String motDePasse) {
        if (motDePasse == null || motDePasse.isBlank()) {
            return null;
        }
        PolitiqueMotDePasse.verifier(motDePasse);
        return motDePasse;
    }

    public void initialiser() {
        database.enTransaction(connection -> {
            assurerEntreprise(connection);
            assurerParametresPaie(connection);
            assurerParametresApp(connection);
            assurerBaremeIrpp(connection);
            if (motDePasseAdmin != null) {
                assurerUtilisateur(connection, "admin", motDePasseAdmin, "Administrateur PAIE 237", Role.ADMIN);
            }
            if (motDePasseComptable != null) {
                assurerUtilisateur(connection, "comptable", motDePasseComptable, "Comptable PAIE 237", Role.COMPTABLE);
            }
            corrigerComptesParDefaut(connection);
            if (compter(connection, "utilisateur") == 0) {
                LOG.warn(
                        "Aucun compte initial cree. Definissez {} et/ou {} pour provisionner les comptes.",
                        VARIABLE_ADMIN,
                        VARIABLE_COMPTABLE);
            }
            return Boolean.TRUE;
        });
        LOG.info("Donnees de reference initialisees.");
    }

    private static void assurerEntreprise(Connection connection) throws SQLException {
        if (compter(connection, "entreprise") > 0) {
            return;
        }
        String sql = """
                INSERT INTO entreprise (nom, adresse, ville, telephone, email,
                    num_contribuable, num_cnps)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "PAIE 237 SARL");
            statement.setString(2, "Boulevard de la Liberte");
            statement.setString(3, "Douala");
            statement.setString(4, "+237 6 00 00 00 00");
            statement.setString(5, "contact@paie237.cm");
            statement.setString(6, "M0000000000000");
            statement.setString(7, "CNPS-ENT-001");
            statement.executeUpdate();
        }
    }

    private static void assurerParametresPaie(Connection connection) throws SQLException {
        if (compter(connection, "parametre_paie") > 0) {
            return;
        }
        String sql = """
                INSERT INTO parametre_paie (code, libelle, assiette, taux_salarie,
                    taux_patronal, plafond, date_debut)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            ajouterParametre(
                    statement,
                    "CNPS_PENSION",
                    "CNPS - pension",
                    "BRUT_PLAFONNE",
                    new BigDecimal("0.042"),
                    new BigDecimal("0.042"),
                    750000);
            ajouterParametre(
                    statement,
                    "CNPS_PF",
                    "CNPS - prestations familiales",
                    "BRUT_PLAFONNE",
                    BigDecimal.ZERO,
                    new BigDecimal("0.07"),
                    750000);
            ajouterParametre(
                    statement,
                    "CNPS_AT",
                    "CNPS - accidents du travail (groupe A)",
                    "BRUT",
                    BigDecimal.ZERO,
                    new BigDecimal("0.0175"),
                    null);
            ajouterParametre(
                    statement,
                    "CFC",
                    "Credit foncier",
                    "BRUT_ARRONDI_MILLIER",
                    new BigDecimal("0.01"),
                    new BigDecimal("0.015"),
                    null);
            ajouterParametre(
                    statement,
                    "FNE",
                    "Fonds national de l'emploi",
                    "BRUT",
                    BigDecimal.ZERO,
                    new BigDecimal("0.01"),
                    null);
        }
    }

    private static void ajouterParametre(
            PreparedStatement statement,
            String code,
            String libelle,
            String assiette,
            BigDecimal tauxSalarie,
            BigDecimal tauxPatronal,
            @Nullable Integer plafond)
            throws SQLException {
        statement.setString(1, code);
        statement.setString(2, libelle);
        statement.setString(3, assiette);
        statement.setBigDecimal(4, tauxSalarie);
        statement.setBigDecimal(5, tauxPatronal);
        if (plafond == null) {
            statement.setNull(6, Types.BIGINT);
        } else {
            statement.setInt(6, plafond);
        }
        statement.setString(7, DATE_EFFET);
        statement.addBatch();
        statement.executeBatch();
    }

    private static void assurerParametresApp(Connection connection) throws SQLException {
        if (compter(connection, "parametre_app") > 0) {
            return;
        }
        String sql = "INSERT INTO parametre_app (cle, valeur, description) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            ajouterParametreApp(statement, "TAUX_CAC", "0.10", "Centimes additionnels communaux (10 % de l'IRPP)");
            ajouterParametreApp(
                    statement,
                    "ABATTEMENT_FRAIS_PROFESSIONNELS",
                    "0.30",
                    "Abattement annuel pour frais professionnels");
            ajouterParametreApp(statement, "ABATTEMENT_ANNUEL_IRPP", "500000", "Abattement annuel avant bareme IRPP");
            ajouterParametreApp(
                    statement,
                    "SEUIL_EXONERATION_IRPP",
                    "62000",
                    "Salaire brut mensuel sous lequel l'IRPP n'est pas retenu");
            ajouterParametreApp(
                    statement,
                    "JOURS_OUVRABLES_MOIS",
                    "20",
                    "Jours ouvrables de reference pour le calcul des absences");
        }
    }

    private static void ajouterParametreApp(PreparedStatement statement, String cle, String valeur, String description)
            throws SQLException {
        statement.setString(1, cle);
        statement.setString(2, valeur);
        statement.setString(3, description);
        statement.addBatch();
        statement.executeBatch();
    }

    private static void assurerBaremeIrpp(Connection connection) throws SQLException {
        if (compter(connection, "bareme_irpp") > 0) {
            return;
        }
        String sql = """
                INSERT INTO bareme_irpp (borne_min, borne_max, taux, date_debut)
                VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            ajouterTranche(statement, 0, 2000000, "0.10");
            ajouterTranche(statement, 2000000, 3000000, "0.15");
            ajouterTranche(statement, 3000000, 5000000, "0.25");
            ajouterTranche(statement, 5000000, null, "0.35");
        }
    }

    private static void ajouterTranche(
            PreparedStatement statement, int borneMin, @Nullable Integer borneMax, String taux) throws SQLException {
        statement.setInt(1, borneMin);
        if (borneMax == null) {
            statement.setNull(2, Types.BIGINT);
        } else {
            statement.setInt(2, borneMax);
        }
        statement.setBigDecimal(3, new BigDecimal(taux));
        statement.setString(4, DATE_EFFET);
        statement.addBatch();
        statement.executeBatch();
    }

    private void assurerUtilisateur(
            Connection connection, String login, String motDePasse, String nomComplet, Role role) throws SQLException {
        try (PreparedStatement verification =
                connection.prepareStatement("SELECT 1 FROM utilisateur WHERE login = ?")) {
            verification.setString(1, login);
            try (ResultSet resultSet = verification.executeQuery()) {
                if (resultSet.next()) {
                    return;
                }
            }
        }

        String sql = """
                INSERT INTO utilisateur (login, mot_de_passe_hash, nom_complet, role, actif)
                VALUES (?, ?, ?, ?, 1)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, login);
            statement.setString(2, hasher.hacher(motDePasse));
            statement.setString(3, nomComplet);
            statement.setString(4, role.name());
            statement.executeUpdate();
        }
        LOG.warn("Compte initial cree : {}. Changez son mot de passe avant toute mise en production.", login);
    }

    /**
     * Detecte les anciens mots de passe de demonstration embarques avant #37. Si un
     * nouveau mot de passe a ete fourni pour le compte, il est applique ; sinon le compte
     * est desactive pour qu'aucun identifiant par defaut ne reste utilisable.
     */
    private void corrigerComptesParDefaut(Connection connection) throws SQLException {
        corrigerCompteParDefaut(connection, "admin", ANCIEN_MOT_DE_PASSE_ADMIN, motDePasseAdmin);
        corrigerCompteParDefaut(connection, "comptable", ANCIEN_MOT_DE_PASSE_COMPTABLE, motDePasseComptable);
    }

    private void corrigerCompteParDefaut(
            Connection connection, String login, String ancienMotDePasse, @Nullable String nouveauMotDePasse)
            throws SQLException {
        long id;
        String hash;
        String select = "SELECT id, mot_de_passe_hash FROM utilisateur WHERE login = ?";
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            statement.setString(1, login);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return;
                }
                id = resultSet.getLong("id");
                hash = resultSet.getString("mot_de_passe_hash");
            }
        }
        boolean ancienHash = hasher.verifier(ancienMotDePasse, hash);
        boolean dejaNeutralise = HASH_COMPTE_DESACTIVE.equals(hash);
        if (!ancienHash && !dejaNeutralise) {
            return;
        }

        if (nouveauMotDePasse != null) {
            String sql = """
                    UPDATE utilisateur SET mot_de_passe_hash = ?, tentatives = 0,
                        verrouille_jusqua = NULL, actif = 1
                    WHERE id = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, hasher.hacher(nouveauMotDePasse));
                statement.setLong(2, id);
                verifierUneLigne(statement.executeUpdate(), id);
            }
            journaliserCorrection(connection, id, "REINITIALISATION_COMPTE_PAR_DEFAUT", "REINITIALISE");
            LOG.warn("Le compte {} utilisait un mot de passe par defaut obsolete : mot de passe reinitialise.", login);
            return;
        }

        if (dejaNeutralise) {
            return;
        }

        String sql = """
                UPDATE utilisateur SET mot_de_passe_hash = ?, tentatives = 0,
                    verrouille_jusqua = NULL, actif = 0
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, HASH_COMPTE_DESACTIVE);
            statement.setLong(2, id);
            verifierUneLigne(statement.executeUpdate(), id);
        }
        journaliserCorrection(connection, id, "DESACTIVATION_COMPTE_PAR_DEFAUT", "DESACTIVE");
        LOG.warn("Le compte {} utilisait un mot de passe par defaut obsolete : compte desactive.", login);
    }

    private static void journaliserCorrection(Connection connection, long utilisateurId, String action, String apres)
            throws SQLException {
        String sql = """
                INSERT INTO journal_audit (utilisateur_id, action, entite, entite_id,
                    valeur_avant, valeur_apres, horodatage, machine, description)
                VALUES (?, ?, 'UTILISATEUR', ?, 'MOT_DE_PASSE_PAR_DEFAUT', ?, datetime('now'), 'bootstrap',
                    'Ancien mot de passe de demonstration neutralise.')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, utilisateurId);
            statement.setString(2, action);
            statement.setLong(3, utilisateurId);
            statement.setString(4, apres);
            statement.executeUpdate();
        }
    }

    private static void verifierUneLigne(int lignes, long id) {
        if (lignes != 1) {
            throw new DataAccessException("Aucun utilisateur mis a jour pour l'identifiant " + id + ".");
        }
    }

    private static int compter(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM " + table);
                ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}

package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.exception.MotDePasseInvalideException;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    @TempDir
    Path dossier;

    @Test
    void appliqueLeSchemaEtLesDonneesInitiales() {
        Database database = new Database(dossier.resolve("paie.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();
        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "contrat")).isEqualTo(52);
        assertThat(compter(database, "rubrique")).isEqualTo(10);
        assertThat(compter(database, "utilisateur")).isEqualTo(2);
        assertThat(compter(database, "entreprise")).isEqualTo(1);
        assertThat(compter(database, "parametre_paie")).isEqualTo(5);
        assertThat(compter(database, "parametre_app")).isEqualTo(6);
        assertThat(compter(database, "bareme_irpp")).isEqualTo(4);
        assertThat(compter(database, "element_paie")).isEqualTo(10);
        assertThat(compter(database, "periode_paie")).isEqualTo(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(compter(database, "bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
    }

    @Test
    void lesSeedersSontIdempotents() {
        Database database = new Database(dossier.resolve("idempotent.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();
        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();
        new DemoDataSeeder(database).initialiser();
        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "utilisateur")).isEqualTo(2);
        assertThat(compter(database, "employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "contrat")).isEqualTo(52);
        assertThat(compter(database, "periode_paie")).isEqualTo(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(compter(database, "bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
        assertThat(compter(database, "element_paie")).isEqualTo(10);
        assertThat(compter(database, "parametre_paie")).isEqualTo(5);
        assertThat(compter(database, "parametre_app")).isEqualTo(6);
    }

    @Test
    void neCreeAucunCompteSansMotDePasseExplicite() {
        Database database = new Database(dossier.resolve("sans-comptes.db"));
        database.initialiser();

        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), null, null).initialiser();

        assertThat(compter(database, "utilisateur")).isZero();
        assertThat(compter(database, "entreprise")).isEqualTo(1);
    }

    @Test
    void creeLesComptesAvecDesMotsDePasseExplicitesEtHaches() {
        Database database = new Database(dossier.resolve("comptes-explicites.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);

        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();

        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        var admin = utilisateurs.findByLogin("admin").orElseThrow();
        var comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        assertThat(hasher.verifier("Admin@237!2026", admin.motDePasseHash())).isTrue();
        assertThat(hasher.verifier("Comptable@237!2026", comptable.motDePasseHash()))
                .isTrue();
        assertThat(admin.motDePasseHash()).doesNotContain("Admin@237!2026");
    }

    @Test
    void refuseUnMotDePasseInitialHorsPolitique() {
        Database database = new Database(dossier.resolve("politique.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);

        assertThatThrownBy(() -> new DatabaseSeeder(database, hasher, "faible", null))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("12");
        assertThat(compter(database, "utilisateur")).isZero();
    }

    @Test
    void leJournalAuditEstImmuable() {
        Database database = new Database(dossier.resolve("audit.db"));
        database.initialiser();

        database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO journal_audit (action, entite) VALUES ('TEST', 'TEST')");
                assertThatThrownBy(() -> statement.executeUpdate(
                                "UPDATE journal_audit SET action = 'MODIFIE' WHERE action = 'TEST'"))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("immuable");
                assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM journal_audit WHERE action = 'TEST'"))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("immuable");
            }
            return Boolean.TRUE;
        });
    }

    @Test
    void chargeLeReferentielVersionneDepuisSqlite() {
        Database database = new Database(dossier.resolve("referentiel.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        ReferentielPaie referentiel = new JdbcReferentielRepository(database).charger(LocalDate.of(2026, 11, 30));

        assertThat(referentiel.tauxCnpsPensionSalarie()).isEqualByComparingTo("0.042");
        assertThat(referentiel.tauxPrestationsFamiliales()).isEqualByComparingTo("0.07");
        assertThat(referentiel.tauxCfcSalarie()).isEqualByComparingTo("0.01");
        assertThat(referentiel.plafondCnpsMensuel()).isEqualByComparingTo("750000");
        assertThat(referentiel.baremeIrpp()).hasSize(4);
    }

    @Test
    void leDecoupageConserveLesTriggersEntiers() {
        List<String> instructions = SqlScript.decouper(SqlScript.lireRessource("/db/schema.sql"));

        assertThat(instructions)
                .anyMatch(instruction -> instruction.startsWith("CREATE TRIGGER trg_audit_no_update")
                        && instruction.strip().endsWith("END;"));
        assertThat(instructions).anyMatch(instruction -> instruction.startsWith("PRAGMA user_version"));
    }

    private static int compter(Database database, String table) {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }
}

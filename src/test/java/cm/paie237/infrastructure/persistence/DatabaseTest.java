package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.exception.MotDePasseInvalideException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
    void desactiveLesAnciensComptesDeDemonstrationSansNouveauMotDePasse() {
        Database database = new Database(dossier.resolve("anciens-comptes.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        utilisateurs.save(new Utilisateur(
                null, "admin", hasher.hacher("Admin@237"), "Ancien admin", Role.ADMIN, true, 0, null, null));
        utilisateurs.save(new Utilisateur(
                null,
                "comptable",
                hasher.hacher("Comptable@237"),
                "Ancien comptable",
                Role.COMPTABLE,
                true,
                0,
                null,
                null));

        new DatabaseSeeder(database, hasher, null, null).initialiser();
        new DatabaseSeeder(database, hasher, null, null).initialiser();

        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        assertThat(admin.actif()).isFalse();
        assertThat(comptable.actif()).isFalse();
        assertThat(hasher.verifier("Admin@237", admin.motDePasseHash())).isFalse();
        assertThat(hasher.verifier("Comptable@237", comptable.motDePasseHash())).isFalse();
        assertThat(new JdbcJournalAuditRepository(database)
                        .rechercher(FiltreJournalAudit.tous()).stream()
                                .map(entree -> entree.action())
                                .filter(action -> action.equals("DESACTIVATION_COMPTE_PAR_DEFAUT"))
                                .toList())
                .hasSize(2);
    }

    @Test
    void reinitialiseUnAncienCompteDeDemonstrationInactifAvecLeNouveauMotDePasse() {
        Database database = new Database(dossier.resolve("ancien-admin-reset.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        utilisateurs.save(new Utilisateur(
                null, "admin", hasher.hacher("Admin@237"), "Ancien admin", Role.ADMIN, false, 0, null, null));

        new DatabaseSeeder(database, hasher, "Nouveau@237!2026", null).initialiser();
        new DatabaseSeeder(database, hasher, "Nouveau@237!2026", null).initialiser();

        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        assertThat(admin.actif()).isTrue();
        assertThat(hasher.verifier("Admin@237", admin.motDePasseHash())).isFalse();
        assertThat(hasher.verifier("Nouveau@237!2026", admin.motDePasseHash())).isTrue();
        assertThat(new JdbcJournalAuditRepository(database)
                        .rechercher(FiltreJournalAudit.tous()).stream()
                                .map(entree -> entree.action())
                                .filter(action -> action.equals("REINITIALISATION_COMPTE_PAR_DEFAUT"))
                                .toList())
                .hasSize(1);
    }

    @Test
    void reactiveLeCompteNeutraliseQuandLeMotDePasseEstFourniPlusTard() {
        Database database = new Database(dossier.resolve("ancien-admin-reactive.db"));
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        utilisateurs.save(new Utilisateur(
                null, "admin", hasher.hacher("Admin@237"), "Ancien admin", Role.ADMIN, true, 0, null, null));

        new DatabaseSeeder(database, hasher, null, null).initialiser();
        assertThat(utilisateurs.findByLogin("admin").orElseThrow().actif()).isFalse();

        new DatabaseSeeder(database, hasher, "Nouveau@237!2026", null).initialiser();
        new DatabaseSeeder(database, hasher, "Nouveau@237!2026", null).initialiser();

        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        assertThat(admin.actif()).isTrue();
        assertThat(hasher.verifier("Nouveau@237!2026", admin.motDePasseHash())).isTrue();
        assertThat(hasher.verifier("Admin@237", admin.motDePasseHash())).isFalse();
        assertThat(new JdbcJournalAuditRepository(database)
                        .rechercher(FiltreJournalAudit.tous()).stream()
                                .map(entree -> entree.action())
                                .filter(action -> action.equals("REINITIALISATION_COMPTE_PAR_DEFAUT"))
                                .toList())
                .hasSize(1);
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
    void leVerrouExclusifBloqueLesAutresOperationsEtSeLibere() throws Exception {
        Database database = new Database(dossier.resolve("verrou.db"));
        database.initialiser();
        ExecutorService executeur = Executors.newFixedThreadPool(2);
        CountDownLatch exclusif = new CountDownLatch(1);
        CountDownLatch liberer = new CountDownLatch(1);
        Future<?> blocage = executeur.submit(() -> database.enExclusivite(() -> {
            exclusif.countDown();
            try {
                if (!liberer.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Verrou exclusif non libere.");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return Boolean.TRUE;
        }));
        try {
            assertThat(exclusif.await(5, TimeUnit.SECONDS)).isTrue();
            CountDownLatch lectureDemarree = new CountDownLatch(1);
            Future<Integer> lecture = executeur.submit(() -> {
                lectureDemarree.countDown();
                return database.avecConnexion(connection -> 1);
            });

            assertThat(lectureDemarree.await(5, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> lecture.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            liberer.countDown();
            assertThat(lecture.get(5, TimeUnit.SECONDS)).isEqualTo(1);
            blocage.get(5, TimeUnit.SECONDS);
        } finally {
            liberer.countDown();
            executeur.shutdownNow();
        }
    }

    @Test
    void initialiserEstReentrantSousVerrouExclusif() {
        Database database = new Database(dossier.resolve("reentrant.db"));
        database.initialiser();

        database.enExclusivite(() -> {
            database.initialiser();
            return Boolean.TRUE;
        });

        assertThat(compter(database, "employe")).isZero();
    }

    @Test
    void fermeLaConnexionEtLibereLeFichierQuandLaConfigurationEchoue() throws Exception {
        Path fichier = dossier.resolve("base-invalide.db");
        Files.writeString(fichier, "ceci n'est pas une base SQLite");
        Database database = new Database(fichier);

        assertThatThrownBy(database::initialiser)
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("SQLITE_NOTADB");

        // POSIX autorise la suppression d'un fichier encore ouvert ; Windows la refuse.
        // Sur windows-latest, ce test echoue si la connexion n'est pas fermee.
        assertThatCode(() -> Files.delete(fichier)).doesNotThrowAnyException();
        assertThat(fichier).doesNotExist();

        // Une ouverture valide ulterieure sur le meme chemin doit toujours fonctionner.
        database.initialiser();
        assertThat(fichier).exists();
        assertThat(compter(database, "utilisateur")).isZero();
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

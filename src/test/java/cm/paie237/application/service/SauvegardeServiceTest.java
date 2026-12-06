package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.SauvegardeSqlite;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration du cas d'usage de sauvegarde et de restauration. */
class SauvegardeServiceTest {

    @TempDir
    Path dossier;

    private Path base;
    private Database database;
    private JdbcUtilisateurRepository utilisateurRepository;
    private JdbcJournalAuditRepository auditRepository;
    private SauvegardeService service;
    private Session sessionAdmin;
    private Session sessionComptable;

    @BeforeEach
    void preparer() {
        base = dossier.resolve("paie.db");
        database = new Database(base);
        database.initialiser();
        BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();
        utilisateurRepository = new JdbcUtilisateurRepository(database);
        auditRepository = new JdbcJournalAuditRepository(database);
        AuditService auditService = new AuditService(auditRepository);
        SessionService sessionService = new SessionService(utilisateurRepository, auditService);
        service = new SauvegardeService(
                new SauvegardeSqlite(database), utilisateurRepository, auditService, sessionService);
        sessionAdmin = new Session(utilisateurRepository.findByLogin("admin").orElseThrow(), Instant.now());
        sessionComptable =
                new Session(utilisateurRepository.findByLogin("comptable").orElseThrow(), Instant.now());
    }

    @Test
    void sauvegardePuisRestaureAvecAuditEtSauvegardeDeSecurite() throws IOException {
        ajouterEmploye("E001");
        Path destination = dossier.resolve("exports/ma sauvegarde.db");
        Files.createDirectories(destination.getParent());

        Path creee = service.sauvegarder(sessionAdmin, destination);

        assertThat(creee).isEqualTo(destination.toAbsolutePath());
        assertThat(creee).isRegularFile();
        assertThat(actions()).containsExactly(SauvegardeService.ACTION_SAUVEGARDE);
        assertAucunSecretDansLeJournal();

        ajouterEmploye("E002");
        assertThat(matricules()).containsExactly("E001", "E002");

        ResultatRestauration resultat = service.restaurer(sessionAdmin, creee);

        assertThat(matricules()).containsExactly("E001");
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        assertThat(compter(resultat.sauvegardeSecurite(), "employe")).isEqualTo(2);
        assertThat(actions()).containsExactly(SauvegardeService.ACTION_RESTAURATION);
        assertThat(derniereDescription())
                .contains(creee.toString(), resultat.sauvegardeSecurite().toString());
        assertAucunSecretDansLeJournal();
    }

    @Test
    void restaureUneBaseSansLeCompteActeurSansViolerLaCleAudit() {
        Path autreBase = dossier.resolve("autre-installation.db");
        Database autre = new Database(autreBase);
        autre.initialiser();
        Path sauvegardeAutre = dossier.resolve("autre-installation-sauvegarde.db");
        new SauvegardeSqlite(autre).sauvegarder(sauvegardeAutre);

        ResultatRestauration resultat = service.restaurer(sessionAdmin, sauvegardeAutre);

        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        List<JournalAudit> entrees = auditRepository.rechercher(FiltreJournalAudit.tous());
        assertThat(entrees).hasSize(1);
        assertThat(entrees.getFirst().action()).isEqualTo(SauvegardeService.ACTION_RESTAURATION);
        assertThat(entrees.getFirst().utilisateurId()).isNull();
    }

    @Test
    void neReattribuePasLaRestaurationAUnAutreCompteDeMemeIdentifiant() {
        Path autreBase = dossier.resolve("autre-compte.db");
        Database autre = new Database(autreBase);
        autre.initialiser();
        autre.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO utilisateur (login, mot_de_passe_hash, nom_complet, role) VALUES (?, ?, ?, ?)")) {
                statement.setString(1, "intrus");
                statement.setString(2, "hash-de-test");
                statement.setString(3, "Compte intrus");
                statement.setString(4, "ADMIN");
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
        Path sauvegardeAutre = dossier.resolve("autre-compte-sauvegarde.db");
        new SauvegardeSqlite(autre).sauvegarder(sauvegardeAutre);

        service.restaurer(sessionAdmin, sauvegardeAutre);

        List<JournalAudit> entrees = auditRepository.rechercher(FiltreJournalAudit.tous());
        assertThat(entrees).hasSize(1);
        assertThat(entrees.getFirst().action()).isEqualTo(SauvegardeService.ACTION_RESTAURATION);
        assertThat(entrees.getFirst().utilisateurId()).isNull();
    }

    @Test
    void neReattribuePasLaRestaurationQuandLeHashAChange() {
        assertThat(sessionAdmin.utilisateur().id()).isEqualTo(1L);
        Path autreBase = dossier.resolve("autre-hash.db");
        Database autre = new Database(autreBase);
        autre.initialiser();
        autre.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO utilisateur (id, login, mot_de_passe_hash, nom_complet, role, actif) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                statement.setLong(1, 1L);
                statement.setString(2, "admin");
                statement.setString(3, "hash-different");
                statement.setString(4, "Administrateur PAIE 237");
                statement.setString(5, "ADMIN");
                statement.setInt(6, 1);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
        Path sauvegardeAutre = dossier.resolve("autre-hash-sauvegarde.db");
        new SauvegardeSqlite(autre).sauvegarder(sauvegardeAutre);

        service.restaurer(sessionAdmin, sauvegardeAutre);

        List<JournalAudit> entrees = auditRepository.rechercher(FiltreJournalAudit.tous());
        assertThat(entrees).hasSize(1);
        assertThat(entrees.getFirst().action()).isEqualTo(SauvegardeService.ACTION_RESTAURATION);
        assertThat(entrees.getFirst().utilisateurId()).isNull();
    }

    @Test
    void refuseUnComptablePourRestaurer() {
        ajouterEmploye("E001");
        Path sauvegardeAdmin = dossier.resolve("sauvegarde-admin.db");
        service.sauvegarder(sessionAdmin, sauvegardeAdmin);

        assertThatThrownBy(() -> service.restaurer(sessionComptable, sauvegardeAdmin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");

        assertThat(matricules()).containsExactly("E001");
        assertThat(actions()).contains(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(actions()).doesNotContain(SauvegardeService.ACTION_RESTAURATION);
    }

    @Test
    void refuseUnComptableEtAuditeLeRefus() {
        Path destination = dossier.resolve("exports/refusee.db");

        assertThatThrownBy(() -> service.sauvegarder(sessionComptable, destination))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");

        assertThat(destination).doesNotExist();
        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(actions()).doesNotContain(SauvegardeService.ACTION_SAUVEGARDE);
    }

    @Test
    void refuseUneSessionAbsenteEtAuditeLeRefus() {
        assertThatThrownBy(() -> service.sauvegarder(null, dossier.resolve("exports/absente.db")))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");
        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
    }

    @Test
    void refuseLesCheminsDeSauvegardeInvalidesEtLesAudite() {
        assertThatThrownBy(() -> service.sauvegarder(sessionAdmin, dossier))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("dossier");
        assertThatThrownBy(() -> service.sauvegarder(sessionAdmin, base))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("base active");
        assertThatThrownBy(() -> service.sauvegarder(sessionAdmin, dossier.resolve("absent/sauvegarde.db")))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("dossier");
        assertThatThrownBy(() -> service.sauvegarder(sessionAdmin, Path.of(base + "-wal")))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("travail SQLite");

        assertThat(actions()).containsOnly(SauvegardeService.ACTION_SAUVEGARDE_ECHEC);
        assertThat(actions()).hasSize(4);
    }

    @Test
    void refuseUnFichierExistantCommeDestination() throws IOException {
        Path destination = dossier.resolve("exports/existante.db");
        Files.createDirectories(destination.getParent());
        Files.writeString(destination, "occupe", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.sauvegarder(sessionAdmin, destination))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("existe deja");

        assertThat(actions()).containsExactly(SauvegardeService.ACTION_SAUVEGARDE_ECHEC);
    }

    @Test
    void refuseLesSourcesDeRestaurationInvalidesEtLesAudite() {
        assertThatThrownBy(() -> service.restaurer(sessionAdmin, dossier))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("dossier");
        assertThatThrownBy(() -> service.restaurer(sessionAdmin, dossier.resolve("absente.db")))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("introuvable");
        assertThatThrownBy(() -> service.restaurer(sessionAdmin, base))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("elle-meme");
        assertThatThrownBy(() -> service.restaurer(sessionAdmin, Path.of(base + "-shm")))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("travail SQLite");

        assertThat(actions()).containsOnly(SauvegardeService.ACTION_RESTAURATION_ECHEC);
        assertThat(actions()).hasSize(4);
    }

    @Test
    void uneRestaurationRefuseeConserveLaBaseEtEcritUnEchecAudite() throws IOException {
        ajouterEmploye("E001");
        ajouterEmploye("E002");
        Path invalide = dossier.resolve("invalide.db");
        Files.write(invalide, new byte[1024]);

        assertThatThrownBy(() -> service.restaurer(sessionAdmin, invalide)).isInstanceOf(RuntimeException.class);

        assertThat(matricules()).containsExactly("E001", "E002");
        assertThat(actions()).containsExactly(SauvegardeService.ACTION_RESTAURATION_ECHEC);
        assertThat(derniereDescription()).contains(invalide.toString());
        assertAucunSecretDansLeJournal();
    }

    private void ajouterEmploye(String matricule) {
        database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employe (matricule, nom, prenom, date_embauche) VALUES (?, ?, ?, ?)")) {
                statement.setString(1, matricule);
                statement.setString(2, "Nom " + matricule);
                statement.setString(3, "Prenom " + matricule);
                statement.setString(4, "2026-01-01");
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private List<String> matricules() {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("SELECT matricule FROM employe ORDER BY matricule")) {
                List<String> valeurs = new ArrayList<>();
                while (resultSet.next()) {
                    valeurs.add(String.valueOf(resultSet.getString(1)));
                }
                return valeurs;
            }
        });
    }

    private static int compter(Path fichier, String table) {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + fichier);
                Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        } catch (SQLException ex) {
            throw new IllegalStateException("Lecture de la sauvegarde impossible.", ex);
        }
    }

    private List<String> actions() {
        return auditRepository.rechercher(FiltreJournalAudit.tous()).stream()
                .map(JournalAudit::action)
                .toList();
    }

    private String derniereDescription() {
        List<JournalAudit> entrees = auditRepository.rechercher(FiltreJournalAudit.tous());
        assertThat(entrees).isNotEmpty();
        return String.valueOf(entrees.getFirst().description());
    }

    private void assertAucunSecretDansLeJournal() {
        for (JournalAudit entree : auditRepository.rechercher(FiltreJournalAudit.tous())) {
            assertThat(String.valueOf(entree.description()))
                    .doesNotContain("Admin@237!2026", "Comptable@237!2026", "$2");
            assertThat(String.valueOf(entree.valeurAvant()))
                    .doesNotContain("Admin@237!2026", "Comptable@237!2026", "$2");
            assertThat(String.valueOf(entree.valeurApres()))
                    .doesNotContain("Admin@237!2026", "Comptable@237!2026", "$2");
        }
    }
}

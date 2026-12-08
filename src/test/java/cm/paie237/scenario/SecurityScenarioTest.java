package cm.paie237.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.JournalAuditDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.NouvelUtilisateurDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.application.dto.UtilisateurDto;
import cm.paie237.application.service.AuditService;
import cm.paie237.application.service.AuthentificationService;
import cm.paie237.application.service.ConsultationAuditService;
import cm.paie237.application.service.ContratService;
import cm.paie237.application.service.EmployeService;
import cm.paie237.application.service.PaieService;
import cm.paie237.application.service.PeriodePaieService;
import cm.paie237.application.service.SauvegardeService;
import cm.paie237.application.service.SessionService;
import cm.paie237.application.service.UtilisateurService;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.exception.MotDePasseInvalideException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.SauvegardeSqlite;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

/**
 * Scenario de bout en bout des roles, des sessions et du journal d'audit.
 *
 * <p>Le test utilise une base SQLite temporaire reelle et les services applicatifs
 * assembles comme dans {@code AppConfig}. Aucun repository n'est simule : les refus de
 * role, d'expiration, de desactivation, de retrogradation et de reinitialisation sont
 * produits par {@link SessionService} sur l'etat effectif de la base.</p>
 *
 * <p>Il couvre la matrice ADMIN / COMPTABLE / sans session / expiree / retrogradee /
 * desactivee sur la gestion des comptes, le calcul, la validation et la cloture des
 * periodes, les mutations employe et contrat, la consultation de l'audit et la
 * sauvegarde/restauration. Chaque succes sensible et chaque refus d'autorisation doit
 * produire exactement une entree d'audit, sans mot de passe ni hash.</p>
 */
class SecurityScenarioTest {

    private static final String MOT_DE_PASSE_ADMIN = "Admin@237!2026";
    private static final String MOT_DE_PASSE_COMPTABLE = "Comptable@237!2026";
    private static final String MOT_DE_PASSE_CIBLE = "Cible@237!2026";
    private static final String MOT_DE_PASSE_NOUVEAU = "Nouveau@237!2026";
    private static final String MOT_DE_PASSE_FAIBLE = "Faible1!";
    private static final LocalDate EMBAUCHE = LocalDate.of(2026, 1, 5);
    private static final LocalDate DEBUT_NOUVEAU_CONTRAT = LocalDate.of(2026, 2, 1);

    @TempDir
    Path dossier;

    private Database database;
    private BcryptMotDePasseHasher hasher;
    private JdbcUtilisateurRepository utilisateurs;
    private JdbcJournalAuditRepository journal;
    private AuditService auditService;
    private AuthentificationService authentification;
    private UtilisateurService utilisateurService;
    private EmployeService employeService;
    private ContratService contratService;
    private PeriodePaieService periodePaieService;
    private PaieService paieService;
    private ConsultationAuditService consultationAuditService;
    private SauvegardeService sauvegardeService;
    private JdbcEmployeRepository employeRepository;
    private JdbcContratRepository contratRepository;
    private JdbcPeriodePaieRepository periodeRepository;
    private Session sessionAdmin;
    private Session sessionComptable;
    private long adminId;
    private long comptableId;

    @BeforeEach
    void preparerLaBase() {
        database = new Database(dossier.resolve("securite.db"));
        database.initialiser();
        hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, MOT_DE_PASSE_ADMIN, MOT_DE_PASSE_COMPTABLE).initialiser();

        utilisateurs = new JdbcUtilisateurRepository(database);
        journal = new JdbcJournalAuditRepository(database);
        auditService = new AuditService(journal);
        SessionService sessionService = new SessionService(utilisateurs, auditService);
        authentification = new AuthentificationService(utilisateurs, hasher, auditService, database);
        utilisateurService = new UtilisateurService(utilisateurs, hasher, auditService, database, sessionService);
        employeRepository = new JdbcEmployeRepository(database);
        contratRepository = new JdbcContratRepository(database);
        employeService =
                new EmployeService(employeRepository, contratRepository, auditService, sessionService, database);
        contratService =
                new ContratService(contratRepository, employeRepository, auditService, sessionService, database);
        periodeRepository = new JdbcPeriodePaieRepository(database);
        periodePaieService = new PeriodePaieService(periodeRepository, auditService, sessionService, database);
        paieService = new PaieService(
                periodeRepository,
                periodePaieService,
                employeRepository,
                contratRepository,
                new JdbcElementPaieRepository(database),
                new JdbcBulletinRepository(database),
                new JdbcReferentielRepository(database),
                new MoteurPaieStandard(),
                database);
        consultationAuditService = new ConsultationAuditService(journal, utilisateurs, sessionService);
        sauvegardeService =
                new SauvegardeService(new SauvegardeSqlite(database), utilisateurs, auditService, sessionService);

        sessionAdmin = authentification.connecter("admin", MOT_DE_PASSE_ADMIN);
        sessionComptable = authentification.connecter("comptable", MOT_DE_PASSE_COMPTABLE);
        adminId = Objects.requireNonNull(sessionAdmin.utilisateurId(), "Identifiant admin manquant.");
        comptableId = Objects.requireNonNull(sessionComptable.utilisateurId(), "Identifiant comptable manquant.");
    }

    @AfterEach
    void fermer() {
        database.fermer();
    }

    @Test
    void appliqueLaMatriceDesRolesSurLesOperationsSensibles() {
        // 1. Gestion des comptes : administrateur autorise, une entree par mutation.
        int avant = tailleJournal();
        UtilisateurDto cible = utilisateurService.creer(
                new NouvelUtilisateurDto("cible", "Cible Securite", MOT_DE_PASSE_CIBLE, Role.COMPTABLE), sessionAdmin);
        long cibleId = Objects.requireNonNull(cible.id(), "Identifiant cible manquant.");
        verifierAudit(avant, "CREATION_UTILISATEUR", "UTILISATEUR", cibleId, adminId, null, "cible (COMPTABLE)");

        avant = tailleJournal();
        utilisateurService.modifier(cibleId, "cible.m", "Cible Modifiee", sessionAdmin);
        verifierAudit(
                avant,
                "MODIFICATION_UTILISATEUR",
                "UTILISATEUR",
                cibleId,
                adminId,
                "cible / Cible Securite",
                "cible.m / Cible Modifiee");

        avant = tailleJournal();
        utilisateurService.changerRole(cibleId, Role.ADMIN, sessionAdmin);
        verifierAudit(avant, "CHANGEMENT_ROLE", "UTILISATEUR", cibleId, adminId, "COMPTABLE", "ADMIN");

        avant = tailleJournal();
        utilisateurService.desactiver(cibleId, sessionAdmin);
        verifierAudit(avant, "DESACTIVATION_UTILISATEUR", "UTILISATEUR", cibleId, adminId, "ACTIF", "INACTIF");

        avant = tailleJournal();
        utilisateurService.activer(cibleId, sessionAdmin);
        verifierAudit(avant, "ACTIVATION_UTILISATEUR", "UTILISATEUR", cibleId, adminId, "INACTIF", "ACTIF");

        avant = tailleJournal();
        utilisateurService.reinitialiserMotDePasse(cibleId, MOT_DE_PASSE_NOUVEAU, sessionAdmin);
        JournalAudit reinitialisation =
                verifierAudit(avant, "REINITIALISATION_MOT_DE_PASSE", "UTILISATEUR", cibleId, adminId, null, null);
        assertThat(reinitialisation.description()).contains("cible.m");

        // 2. Un comptable n'accede ni aux comptes, ni a l'audit, ni a la sauvegarde.
        verifierRefus(
                () -> utilisateurService.lister(sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        verifierRefus(
                () -> utilisateurService.creer(
                        new NouvelUtilisateurDto("interdit", "Interdit", MOT_DE_PASSE_NOUVEAU, Role.ADMIN),
                        sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(utilisateurs.findByLogin("interdit")).isEmpty();
        verifierRefus(
                () -> consultationAuditService.consulter(FiltreJournalAudit.tous(), sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        Path sauvegardeInterdite = dossier.resolve("securite-interdite.db");
        verifierRefus(
                () -> sauvegardeService.sauvegarder(sessionComptable, sauvegardeInterdite),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(sauvegardeInterdite).doesNotExist();

        // 3. Employe et contrat : les deux profils authentifies peuvent muter.
        avant = tailleJournal();
        EmployeDto employe = employeService.creer(nouvelEmploye("MAT-SEC-001"), sessionComptable);
        long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe manquant.");
        verifierAudit(avant, "CREATION_EMPLOYE", "EMPLOYE", employeId, comptableId, null, "MAT-SEC-001");

        avant = tailleJournal();
        employeService.modifier(employeId, modifierEmploye("MAT-SEC-002"), sessionComptable);
        verifierAudit(
                avant,
                "MODIFICATION_EMPLOYE",
                "EMPLOYE",
                employeId,
                comptableId,
                "MAT-SEC-001 / MBALLA Jeanne",
                "MAT-SEC-002 / MBALLA Jeanne");

        avant = tailleJournal();
        var nouveauContrat = contratService.changer(
                employeId,
                new NouveauContratDto(
                        TypeContrat.CDI,
                        DEBUT_NOUVEAU_CONTRAT,
                        null,
                        new BigDecimal("400000"),
                        "Comptable",
                        "Comptabilite",
                        "Cadre"),
                sessionComptable);
        long contratId = Objects.requireNonNull(nouveauContrat.id(), "Identifiant contrat manquant.");
        verifierAudit(
                avant,
                "CHANGEMENT_CONTRAT",
                "CONTRAT",
                contratId,
                comptableId,
                "CDI du 05/01/2026 au 31/01/2026 · 300000 FCFA",
                "CDI du 01/02/2026 au sans terme · 400000 FCFA");

        // 4. Archivage employe : reserve a l'administrateur.
        verifierRefus(
                () -> employeService.archiver(employeId, sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(employeService.trouver(employeId, sessionAdmin).archive()).isFalse();

        // 5. Calcul ouvert au comptable, validation et cloture reservees a l'administrateur.
        long periodeId = creerPeriode(2026, 1);
        avant = tailleJournal();
        ResultatCalculDto calcul = paieService.calculerPeriode(periodeId, sessionComptable);
        verifierAudit(
                avant, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", periodeId, comptableId, "BROUILLON", "CALCULEE");
        assertThat(calcul.bulletins()).singleElement().satisfies(bulletin -> {
            assertThat(bulletin.matricule()).isEqualTo("MAT-SEC-002");
            assertThat(bulletin.brut()).isEqualByComparingTo("300000");
            assertThat(bulletin.net()).isEqualByComparingTo("267269");
            assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("346350");
        });

        verifierRefus(
                () -> periodePaieService.changerStatut(periodeId, StatutPeriode.VALIDEE, sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.CALCULEE);

        avant = tailleJournal();
        periodePaieService.changerStatut(periodeId, StatutPeriode.VALIDEE, sessionAdmin);
        verifierAudit(avant, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", periodeId, adminId, "CALCULEE", "VALIDEE");

        verifierRefus(
                () -> periodePaieService.changerStatut(periodeId, StatutPeriode.CLOTUREE, sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.VALIDEE);

        avant = tailleJournal();
        periodePaieService.changerStatut(periodeId, StatutPeriode.CLOTUREE, sessionAdmin);
        verifierAudit(avant, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", periodeId, adminId, "VALIDEE", "CLOTUREE");

        // 6. Consultation du journal : administrateur uniquement, sans secret dans le DTO.
        List<JournalAuditDto> entrees = consultationAuditService.consulter(FiltreJournalAudit.tous(), sessionAdmin);
        assertThat(entrees).isNotEmpty();
        assertThat(entrees)
                .allSatisfy(entree -> assertThat(entree.toString())
                        .doesNotContain(MOT_DE_PASSE_ADMIN, MOT_DE_PASSE_COMPTABLE, MOT_DE_PASSE_CIBLE, "$2"));
        assertThat(Arrays.stream(JournalAuditDto.class.getRecordComponents())
                        .map(RecordComponent::getName)
                        .toList())
                .doesNotContain("motDePasse", "motDePasseHash", "hash", "secret");
        assertThat(Arrays.stream(UtilisateurDto.class.getRecordComponents())
                        .map(RecordComponent::getName)
                        .toList())
                .doesNotContain("motDePasse", "motDePasseHash", "hash", "secret");

        verifierAucunSecret(toutesLesEntrees());
    }

    @Test
    void refuseLesSessionsExpireesRetrogradesEtDesactivees() {
        // Session expiree : refusee avant toute lecture, y compris pour un administrateur.
        Session expiree = new Session(utilisateur("admin"), Instant.now().minus(Duration.ofHours(9)));
        verifierRefus(
                () -> utilisateurService.lister(expiree), SessionService.ACTION_SESSION_EXPIREE, "expire", adminId);
        verifierRefus(
                () -> consultationAuditService.consulter(FiltreJournalAudit.tous(), expiree),
                SessionService.ACTION_SESSION_EXPIREE,
                "expire",
                adminId);
        verifierRefus(
                () -> sauvegardeService.sauvegarder(expiree, dossier.resolve("expiree.db")),
                SessionService.ACTION_SESSION_EXPIREE,
                "expire",
                adminId);
        verifierRefus(() -> employeService.lister(expiree), SessionService.ACTION_SESSION_EXPIREE, "expire", adminId);

        // Session d'administrateur retrograde en base : le role de la session ne suffit plus.
        UtilisateurDto adminDeux = utilisateurService.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", MOT_DE_PASSE_CIBLE, Role.ADMIN), sessionAdmin);
        long adminDeuxId = Objects.requireNonNull(adminDeux.id(), "Identifiant admin2 manquant.");
        Session sessionAdminDeux = authentification.connecter("admin2", MOT_DE_PASSE_CIBLE);
        utilisateurs.changerRole(adminDeuxId, Role.COMPTABLE);
        verifierRefus(
                () -> utilisateurService.lister(sessionAdminDeux),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                adminDeuxId);
        verifierRefus(
                () -> employeService.lister(sessionAdminDeux),
                SessionService.ACTION_SESSION_REFUSEE,
                "plus valide",
                adminDeuxId);

        // Session d'un comptable promu en base : le changement de role l'invalide aussi.
        UtilisateurDto comptableDeux = utilisateurService.creer(
                new NouvelUtilisateurDto("comptable2", "Comptable Deux", MOT_DE_PASSE_CIBLE, Role.COMPTABLE),
                sessionAdmin);
        long comptableDeuxId = Objects.requireNonNull(comptableDeux.id(), "Identifiant comptable2 manquant.");
        Session sessionComptableDeux = authentification.connecter("comptable2", MOT_DE_PASSE_CIBLE);
        utilisateurs.changerRole(comptableDeuxId, Role.ADMIN);
        verifierRefus(
                () -> employeService.lister(sessionComptableDeux),
                SessionService.ACTION_SESSION_REFUSEE,
                "plus valide",
                comptableDeuxId);

        // Session d'un compte desactive en base.
        utilisateurs.changerActivation(comptableId, false);
        verifierRefus(
                () -> employeService.lister(sessionComptable),
                SessionService.ACTION_SESSION_REFUSEE,
                "desactive",
                comptableId);
        verifierRefus(
                () -> sauvegardeService.sauvegarder(sessionComptable, dossier.resolve("desactivee.db")),
                SessionService.ACTION_SESSION_REFUSEE,
                "desactive",
                comptableId);
        utilisateurs.changerActivation(comptableId, true);

        // Session invalidée par une reinitialisation de mot de passe.
        utilisateurService.creer(
                new NouvelUtilisateurDto("cible", "Cible Session", MOT_DE_PASSE_CIBLE, Role.COMPTABLE), sessionAdmin);
        Session sessionCible = authentification.connecter("cible", MOT_DE_PASSE_CIBLE);
        long cibleId = Objects.requireNonNull(sessionCible.utilisateurId(), "Identifiant cible manquant.");
        utilisateurService.reinitialiserMotDePasse(cibleId, MOT_DE_PASSE_NOUVEAU, sessionAdmin);
        verifierRefus(
                () -> employeService.lister(sessionCible),
                SessionService.ACTION_SESSION_REFUSEE,
                "plus valide",
                cibleId);

        // Session absente et compte inconnu.
        verifierRefus(
                () -> consultationAuditService.consulter(FiltreJournalAudit.tous(), null),
                SessionService.ACTION_SESSION_REFUSEE,
                "connecte",
                null);
        verifierRefus(() -> utilisateurService.lister(null), SessionService.ACTION_SESSION_REFUSEE, "connecte", null);
        verifierRefus(
                () -> sauvegardeService.sauvegarder(null, dossier.resolve("absente.db")),
                SessionService.ACTION_SESSION_REFUSEE,
                "connecte",
                null);
        verifierRefus(
                () -> periodePaieService.trouver(9999L, null), SessionService.ACTION_SESSION_REFUSEE, "connecte", null);

        Utilisateur fantome = new Utilisateur(999L, "fantome", "hash", "Fantome", Role.ADMIN, true, 0, null, null);
        verifierRefus(
                () -> utilisateurService.lister(new Session(fantome, Instant.now())),
                SessionService.ACTION_SESSION_REFUSEE,
                "plus valide",
                null);

        verifierAucunSecret(toutesLesEntrees());
    }

    @Test
    void revoqueLaSessionPendantLeCalculSansAltererLaPaie() {
        EmployeDto employe = employeService.creer(nouvelEmploye("MAT-CALCUL-001"), sessionAdmin);
        assertThat(employe.id()).isNotNull();
        long periodeId = creerPeriode(2026, 1);

        AtomicBoolean revoque = new AtomicBoolean();
        GestionnaireTransaction transactions = new GestionnaireTransaction() {
            @Override
            public <T> T executer(Supplier<T> action) {
                if (revoque.compareAndSet(false, true)) {
                    utilisateurs.changerRole(adminId, Role.COMPTABLE);
                }
                return database.executer(action);
            }
        };
        PaieService paieAvecRevocation = new PaieService(
                periodeRepository,
                periodePaieService,
                employeRepository,
                contratRepository,
                new JdbcElementPaieRepository(database),
                new JdbcBulletinRepository(database),
                new JdbcReferentielRepository(database),
                new MoteurPaieStandard(),
                transactions);

        int avant = tailleJournal();
        assertThatThrownBy(() -> paieAvecRevocation.calculerPeriode(periodeId, sessionAdmin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");

        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.BROUILLON);
        List<JournalAudit> apres = toutesLesEntrees();
        assertThat(apres).hasSize(avant + 1);
        JournalAudit refus = apres.getFirst();
        assertThat(refus.action()).isEqualTo(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(refus.utilisateurId()).isEqualTo(adminId);
        assertThat(refus.description()).contains("Role modifie");
        assertThat(apres).extracting(JournalAudit::action).doesNotContain("CHANGEMENT_STATUT_PERIODE");
        assertThat(new JdbcBulletinRepository(database).findByPeriode(periodeId))
                .isEmpty();
        assertThat(employeRepository.findAll()).hasSize(1);
        verifierAucunSecret(apres);
    }

    @Test
    void protegeLeDernierAdministrateurEtLeJournalEstImmuable() {
        // Seul administrateur actif : ni desactivation ni retrogradation.
        assertThatThrownBy(() -> utilisateurService.desactiver(adminId, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("dernier administrateur");
        assertThatThrownBy(() -> utilisateurService.changerRole(adminId, Role.COMPTABLE, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("dernier administrateur");
        Utilisateur admin = utilisateur("admin");
        assertThat(admin.actif()).isTrue();
        assertThat(admin.role()).isEqualTo(Role.ADMIN);
        assertThat(actions()).doesNotContain("DESACTIVATION_UTILISATEUR", "CHANGEMENT_ROLE");

        // Avec deux administrateurs, l'auto-retrogradation est possible et revoque la session.
        UtilisateurDto adminDeux = utilisateurService.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", MOT_DE_PASSE_CIBLE, Role.ADMIN), sessionAdmin);
        long adminDeuxId = Objects.requireNonNull(adminDeux.id(), "Identifiant admin2 manquant.");
        Session sessionAdminDeux = authentification.connecter("admin2", MOT_DE_PASSE_CIBLE);
        int avant = tailleJournal();
        utilisateurService.changerRole(adminDeuxId, Role.COMPTABLE, sessionAdminDeux);
        verifierAudit(avant, "CHANGEMENT_ROLE", "UTILISATEUR", adminDeuxId, adminDeuxId, "ADMIN", "COMPTABLE");
        verifierRefus(
                () -> utilisateurService.lister(sessionAdminDeux),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                adminDeuxId);

        // Journal en insertion seule : UPDATE et DELETE rejetes par les declencheurs SQLite.
        JournalAudit entree = toutesLesEntrees().getFirst();
        long entreeId = Objects.requireNonNull(entree.id(), "Identifiant d'audit manquant.");
        int tailleAvant = tailleJournal();
        database.avecConnexion(connection -> {
            try (PreparedStatement update =
                    connection.prepareStatement("UPDATE journal_audit SET action = ? WHERE id = ?")) {
                update.setString(1, "ALTERE");
                update.setLong(2, entreeId);
                assertThatThrownBy(update::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("immuable");
            }
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM journal_audit WHERE id = ?")) {
                delete.setLong(1, entreeId);
                assertThatThrownBy(delete::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("immuable");
            }
            return Boolean.TRUE;
        });
        assertThat(tailleJournal()).isEqualTo(tailleAvant);
        assertThat(toutesLesEntrees()).extracting(JournalAudit::action).doesNotContain("ALTERE");
        verifierAucunSecret(toutesLesEntrees());
    }

    @Test
    void restreintLaSauvegardeEtLaRestaurationALAdministrateur() throws IOException {
        employeService.creer(nouvelEmploye("MAT-SAUVEGARDE-A"), sessionAdmin);
        Path destination = dossier.resolve("sauvegardes/admin.db");
        Files.createDirectories(destination.getParent());

        verifierRefus(
                () -> sauvegardeService.sauvegarder(sessionComptable, destination),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(destination).doesNotExist();

        int avant = tailleJournal();
        Path creee = sauvegardeService.sauvegarder(sessionAdmin, destination);
        verifierAudit(avant, SauvegardeService.ACTION_SAUVEGARDE, SauvegardeService.ENTITE, null, adminId, null, null);
        assertThat(creee).isRegularFile();

        employeService.creer(nouvelEmploye("MAT-SAUVEGARDE-B"), sessionAdmin);
        verifierRefus(
                () -> sauvegardeService.restaurer(sessionComptable, creee),
                SessionService.ACTION_SESSION_REFUSEE,
                "administrateur",
                comptableId);
        assertThat(employeService.rechercher("MAT-SAUVEGARDE-B", sessionAdmin)).hasSize(1);

        var resultat = sauvegardeService.restaurer(sessionAdmin, creee);
        JournalAudit restauration = toutesLesEntrees().getFirst();
        assertThat(restauration.action()).isEqualTo(SauvegardeService.ACTION_RESTAURATION);
        assertThat(restauration.entite()).isEqualTo(SauvegardeService.ENTITE);
        assertThat(restauration.utilisateurId()).isEqualTo(adminId);
        assertThat(actions())
                .filteredOn(action -> action.equals(SauvegardeService.ACTION_RESTAURATION))
                .hasSize(1);
        assertThat(resultat.sauvegardeSecurite()).isRegularFile();
        assertThat(employeService.lister(sessionAdmin))
                .extracting(EmployeDto::matricule)
                .containsExactly("MAT-SAUVEGARDE-A");
        verifierAucunSecret(toutesLesEntrees());
    }

    @Test
    void migreLesComptesParDefautEtAppliqueLaPolitiqueDeMotDePasse() {
        // Politique appliquee a la creation : aucun compte ni audit pour un mot de passe faible.
        int avant = tailleJournal();
        assertThatThrownBy(() -> utilisateurService.creer(
                        new NouvelUtilisateurDto("faible", "Compte Faible", MOT_DE_PASSE_FAIBLE, Role.COMPTABLE),
                        sessionAdmin))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("12");
        assertThat(utilisateurs.findByLogin("faible")).isEmpty();
        assertThat(tailleJournal()).isEqualTo(avant);
        assertThat(actions()).doesNotContain("CREATION_UTILISATEUR");

        // Politique appliquee a la reinitialisation : l'ancien mot de passe reste valide.
        UtilisateurDto cible = utilisateurService.creer(
                new NouvelUtilisateurDto("cible", "Cible Mot De Passe", MOT_DE_PASSE_CIBLE, Role.COMPTABLE),
                sessionAdmin);
        long cibleId = Objects.requireNonNull(cible.id(), "Identifiant cible manquant.");
        Session sessionCible = authentification.connecter("cible", MOT_DE_PASSE_CIBLE);
        avant = tailleJournal();
        assertThatThrownBy(() -> utilisateurService.reinitialiserMotDePasse(cibleId, MOT_DE_PASSE_FAIBLE, sessionAdmin))
                .isInstanceOf(MotDePasseInvalideException.class);
        assertThat(tailleJournal()).isEqualTo(avant);
        assertThat(actions()).doesNotContain("REINITIALISATION_MOT_DE_PASSE");
        assertThat(hasher.verifier("Cible@237!2026", utilisateur("cible").motDePasseHash()))
                .isTrue();

        avant = tailleJournal();
        utilisateurService.reinitialiserMotDePasse(cibleId, MOT_DE_PASSE_NOUVEAU, sessionAdmin);
        verifierAudit(avant, "REINITIALISATION_MOT_DE_PASSE", "UTILISATEUR", cibleId, adminId, null, null);
        assertThatThrownBy(() -> authentification.connecter("cible", MOT_DE_PASSE_CIBLE))
                .isInstanceOf(AuthentificationException.class);
        assertThat(authentification.connecter("cible", MOT_DE_PASSE_NOUVEAU).utilisateurId())
                .isEqualTo(cibleId);
        verifierRefus(
                () -> employeService.lister(sessionCible),
                SessionService.ACTION_SESSION_REFUSEE,
                "plus valide",
                cibleId);

        // Comptes par defaut herites : neutralises sans nouveau mot de passe...
        Path legacyPath = dossier.resolve("securite-legacy.db");
        Database legacy = new Database(legacyPath);
        legacy.initialiser();
        BcryptMotDePasseHasher hasherLegacy = new BcryptMotDePasseHasher(4);
        JdbcUtilisateurRepository utilisateursLegacy = new JdbcUtilisateurRepository(legacy);
        utilisateursLegacy.save(new Utilisateur(
                null, "admin", hasherLegacy.hacher("Admin@237"), "Ancien admin", Role.ADMIN, true, 0, null, null));
        utilisateursLegacy.save(new Utilisateur(
                null,
                "comptable",
                hasherLegacy.hacher("Comptable@237"),
                "Ancien comptable",
                Role.COMPTABLE,
                true,
                0,
                null,
                null));
        JdbcJournalAuditRepository journalLegacy = new JdbcJournalAuditRepository(legacy);
        try {
            new DatabaseSeeder(legacy, hasherLegacy, null, null).initialiser();

            Utilisateur ancienAdmin = utilisateursLegacy.findByLogin("admin").orElseThrow();
            assertThat(ancienAdmin.actif()).isFalse();
            assertThat(hasherLegacy.verifier("Admin@237", ancienAdmin.motDePasseHash()))
                    .isFalse();
            AuthentificationService authentificationLegacy = new AuthentificationService(
                    utilisateursLegacy, hasherLegacy, new AuditService(journalLegacy), legacy);
            assertThatThrownBy(() -> authentificationLegacy.connecter("admin", "Admin@237"))
                    .isInstanceOf(AuthentificationException.class)
                    .hasMessageContaining("Identifiants invalides");
            assertThat(actions(journalLegacy)).contains("DESACTIVATION_COMPTE_PAR_DEFAUT", "CONNEXION_REFUSEE");
            assertAucunSecret(journalLegacy, "Admin@237", "Comptable@237");

            // ... puis reactive et reinitialise au redemarrage avec un mot de passe explicite.
            new DatabaseSeeder(legacy, hasherLegacy, "Recupere@237!2026", null).initialiser();
            Utilisateur adminRecupere = utilisateursLegacy.findByLogin("admin").orElseThrow();
            assertThat(adminRecupere.actif()).isTrue();
            assertThat(hasherLegacy.verifier("Admin@237", adminRecupere.motDePasseHash()))
                    .isFalse();
            assertThat(hasherLegacy.verifier("Recupere@237!2026", adminRecupere.motDePasseHash()))
                    .isTrue();
            assertThat(authentificationLegacy
                            .connecter("admin", "Recupere@237!2026")
                            .role())
                    .isEqualTo(Role.ADMIN);
            assertThat(actions(journalLegacy)).contains("REINITIALISATION_COMPTE_PAR_DEFAUT");
            assertThat(utilisateursLegacy.findByLogin("comptable").orElseThrow().actif())
                    .isFalse();
            assertAucunSecret(journalLegacy, "Admin@237", "Comptable@237", "Recupere@237!2026");
        } finally {
            legacy.fermer();
        }
    }

    @Test
    void neJournaliseAucunSecretDansLesLogs() throws IOException {
        Logger applicatif = (Logger) LoggerFactory.getLogger("cm.paie237");
        Level niveauPrecedent = applicatif.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        applicatif.addAppender(appender);
        applicatif.setLevel(Level.TRACE);
        try {
            utilisateurService.creer(
                    new NouvelUtilisateurDto("journal", "Compte Journal", MOT_DE_PASSE_NOUVEAU, Role.COMPTABLE),
                    sessionAdmin);
            Path destination = dossier.resolve("sauvegardes/logs.db");
            Files.createDirectories(destination.getParent());
            sauvegardeService.sauvegarder(sessionAdmin, destination);
            assertThatThrownBy(() -> authentification.connecter("admin", MOT_DE_PASSE_FAIBLE))
                    .isInstanceOf(AuthentificationException.class);
        } finally {
            applicatif.setLevel(niveauPrecedent);
            applicatif.detachAppender(appender);
            appender.stop();
        }

        List<String> messages =
                appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertThat(messages).isNotEmpty();
        assertThat(messages)
                .allSatisfy(message -> assertThat(message)
                        .doesNotContain(
                                MOT_DE_PASSE_ADMIN,
                                MOT_DE_PASSE_COMPTABLE,
                                MOT_DE_PASSE_CIBLE,
                                MOT_DE_PASSE_NOUVEAU,
                                MOT_DE_PASSE_FAIBLE,
                                "$2a$",
                                "$2b$",
                                "$2y$"));
    }

    private Utilisateur utilisateur(String login) {
        return utilisateurs.findByLogin(login).orElseThrow();
    }

    private long creerPeriode(int annee, int mois) {
        YearMonth moisPaie = YearMonth.of(annee, mois);
        PeriodePaie periode = periodeRepository.save(new PeriodePaie(
                null, annee, mois, moisPaie.atDay(1), moisPaie.atEndOfMonth(), StatutPeriode.BROUILLON));
        return Objects.requireNonNull(periode.id(), "Identifiant periode manquant.");
    }

    private StatutPeriode statutPeriode(long periodeId) {
        return periodeRepository.findById(periodeId).orElseThrow().statut();
    }

    private List<JournalAudit> toutesLesEntrees() {
        return journal.rechercher(
                new FiltreJournalAudit(null, null, null, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0));
    }

    private int tailleJournal() {
        return toutesLesEntrees().size();
    }

    private List<String> actions() {
        return actions(journal);
    }

    private static List<String> actions(JdbcJournalAuditRepository repository) {
        return repository
                .rechercher(new FiltreJournalAudit(
                        null, null, null, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0))
                .stream()
                .map(JournalAudit::action)
                .toList();
    }

    private void verifierRefus(
            Runnable operation, String actionAttendue, String message, @Nullable Long acteurAttendu) {
        int avant = tailleJournal();
        assertThatThrownBy(operation::run)
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining(message);
        List<JournalAudit> apres = toutesLesEntrees();
        assertThat(apres).as("Un refus doit produire exactement une entree").hasSize(avant + 1);
        JournalAudit refus = apres.getFirst();
        assertThat(refus.action()).isEqualTo(actionAttendue);
        assertThat(refus.entite()).isEqualTo("UTILISATEUR");
        assertThat(refus.utilisateurId()).isEqualTo(acteurAttendu);
    }

    private JournalAudit verifierAudit(
            int tailleAvant,
            String action,
            String entite,
            @Nullable Long entiteId,
            long acteurId,
            @Nullable String valeurAvant,
            @Nullable String valeurApres) {
        List<JournalAudit> apres = toutesLesEntrees();
        assertThat(apres)
                .as("Une operation sensible doit produire exactement une entree")
                .hasSize(tailleAvant + 1);
        JournalAudit entree = apres.getFirst();
        assertThat(entree.action()).isEqualTo(action);
        assertThat(entree.entite()).isEqualTo(entite);
        assertThat(entree.entiteId()).isEqualTo(entiteId);
        assertThat(entree.utilisateurId()).isEqualTo(acteurId);
        assertThat(entree.valeurAvant()).isEqualTo(valeurAvant);
        assertThat(entree.valeurApres()).isEqualTo(valeurApres);
        return entree;
    }

    private void verifierAucunSecret(List<JournalAudit> entrees) {
        List<String> textes = entrees.stream()
                .flatMap(entree ->
                        Stream.of(entree.valeurAvant(), entree.valeurApres(), entree.description(), entree.machine()))
                .filter(Objects::nonNull)
                .toList();
        assertThat(textes)
                .allSatisfy(texte -> assertThat(texte)
                        .doesNotContain(
                                MOT_DE_PASSE_ADMIN,
                                MOT_DE_PASSE_COMPTABLE,
                                MOT_DE_PASSE_CIBLE,
                                MOT_DE_PASSE_NOUVEAU,
                                MOT_DE_PASSE_FAIBLE,
                                "$2a$",
                                "$2b$",
                                "$2y$"));
        List<String> hashes =
                utilisateurs.findAll().stream().map(Utilisateur::motDePasseHash).toList();
        assertThat(textes)
                .allSatisfy(texte -> hashes.forEach(hash -> assertThat(texte).doesNotContain(hash)));
    }

    private static void assertAucunSecret(JdbcJournalAuditRepository repository, String... secrets) {
        List<String> textes = repository
                .rechercher(new FiltreJournalAudit(
                        null, null, null, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0))
                .stream()
                .flatMap(entree ->
                        Stream.of(entree.valeurAvant(), entree.valeurApres(), entree.description(), entree.machine()))
                .filter(Objects::nonNull)
                .toList();
        assertThat(textes)
                .allSatisfy(texte -> assertThat(texte).doesNotContain(secrets).doesNotContain("$2a$", "$2b$", "$2y$"));
    }

    private static NouvelEmployeDto nouvelEmploye(String matricule) {
        return new NouvelEmployeDto(
                matricule,
                "MBALLA",
                "Jeanne",
                LocalDate.of(1991, 3, 18),
                Sexe.F,
                null,
                0,
                "Bonapriso, Douala",
                "699 00 11 22",
                "jeanne.mballa@paie237.cm",
                "CNPS-SEC-001",
                "MSEC00000001",
                "Afriland First Bank",
                "00123456789",
                EMBAUCHE,
                TypeContrat.CDI,
                null,
                new BigDecimal("300000"),
                "Comptable",
                "Comptabilite");
    }

    private static cm.paie237.application.dto.ModifierEmployeDto modifierEmploye(String matricule) {
        return new cm.paie237.application.dto.ModifierEmployeDto(
                matricule,
                "MBALLA",
                "Jeanne",
                LocalDate.of(1991, 3, 18),
                Sexe.F,
                null,
                0,
                "Bonapriso, Douala",
                "699 00 11 22",
                "jeanne.mballa@paie237.cm",
                "CNPS-SEC-001",
                "MSEC00000001",
                "Afriland First Bank",
                "00123456789");
    }
}

package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.NouvelUtilisateurDto;
import cm.paie237.application.dto.UtilisateurDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.MotDePasseInvalideException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration de l'administration des comptes sur une base SQLite temporaire. */
class UtilisateurServiceTest {

    @TempDir
    Path dossier;

    private BcryptMotDePasseHasher hasher;
    private Database database;
    private JdbcUtilisateurRepository repository;
    private JdbcJournalAuditRepository auditRepository;
    private AuditService auditService;
    private SessionService sessionService;
    private UtilisateurService service;
    private AuthentificationService authentification;
    private Session sessionAdmin;
    private long adminId;

    @BeforeEach
    void preparerLaBase() {
        database = new Database(dossier.resolve("utilisateurs.db"));
        database.initialiser();
        hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();
        repository = new JdbcUtilisateurRepository(database);
        auditRepository = new JdbcJournalAuditRepository(database);
        auditService = new AuditService(auditRepository);
        sessionService = new SessionService(repository, auditService);
        service = new UtilisateurService(repository, hasher, auditService, database, sessionService);
        authentification = new AuthentificationService(repository, hasher, auditService, database);

        Utilisateur admin = repository.findByLogin("admin").orElseThrow();
        adminId = Objects.requireNonNull(admin.id(), "Identifiant administrateur manquant.");
        sessionAdmin = new Session(admin, Instant.now());
    }

    @Test
    void creeListeEtTrouveUnUtilisateurSansExposerLeMotDePasse() {
        UtilisateurDto cree = service.creer(
                new NouvelUtilisateurDto("  alice  ", "  Alice Fotso  ", "Secret@237!2026", Role.COMPTABLE),
                sessionAdmin);
        long id = identifiant(cree);

        assertThat(cree.login()).isEqualTo("alice");
        assertThat(cree.nomComplet()).isEqualTo("Alice Fotso");
        assertThat(cree.role()).isEqualTo(Role.COMPTABLE);
        assertThat(cree.actif()).isTrue();
        assertThat(cree.estAdministrateur()).isFalse();
        assertThat(service.lister(sessionAdmin))
                .extracting(UtilisateurDto::login)
                .containsExactly("admin", "alice", "comptable");
        assertThat(service.trouver(id, sessionAdmin)).isEqualTo(cree);

        Utilisateur enBase = repository.findById(id).orElseThrow();
        assertThat(enBase.motDePasseHash()).isNotEqualTo("Secret@237!2026");
        assertThat(hasher.verifier("Secret@237!2026", enBase.motDePasseHash())).isTrue();
        assertThat(enBase.toString()).doesNotContain("Secret@237!2026").doesNotContain(enBase.motDePasseHash());
        assertThat(cree.toString()).doesNotContain("Secret@237!2026");
        assertThat(java.util.Arrays.stream(UtilisateurDto.class.getRecordComponents())
                        .map(component -> component.getName())
                        .toList())
                .doesNotContain("motDePasse", "motDePasseHash");
        assertThat(new NouvelUtilisateurDto("alice", "Alice", "Secret@237!2026", Role.COMPTABLE).toString())
                .doesNotContain("Secret@237!2026")
                .contains("motDePasse=***");

        assertThat(actions()).contains("CREATION_UTILISATEUR");
        assertAucunSecretDansLeJournal("Secret@237!2026");
    }

    @Test
    void refuseLesLoginsEnDoublonEtLesChampsObligatoiresVides() {
        NouvelUtilisateurDto valide =
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE);
        service.creer(valide, sessionAdmin);

        assertThatThrownBy(() -> service.creer(valide, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("alice");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("  ", "Alice", "Secret@237!2026", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("login");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("bob", "  ", "Secret@237!2026", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("nom complet");
        assertThatThrownBy(
                        () -> service.creer(new NouvelUtilisateurDto("bob", "Bob", " ", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("mot de passe");
        assertThatThrownBy(() -> service.creer(valide, null)).isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void appliqueLaPolitiqueDeMotDePasseALaCreationEtALaReinitialisation() {
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("alice", "Alice", "Faible1!", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("12");
        assertThat(repository.findByLogin("alice")).isEmpty();
        assertThat(actions()).doesNotContain("CREATION_UTILISATEUR");

        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(id, "Faible1!", sessionAdmin))
                .isInstanceOf(MotDePasseInvalideException.class)
                .hasMessageContaining("12");
        assertThat(hasher.verifier(
                        "Secret@237!2026", repository.findById(id).orElseThrow().motDePasseHash()))
                .isTrue();
        assertThat(actions()).doesNotContain("REINITIALISATION_MOT_DE_PASSE");
    }

    @Test
    void refuseUneSessionExpireeSurUneOperationAdministrateur() {
        Session expiree = new Session(
                repository.findById(adminId).orElseThrow(),
                Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));

        assertThatThrownBy(() -> service.lister(expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(actions()).contains(SessionService.ACTION_SESSION_EXPIREE);
    }

    @Test
    void modifieLIdentiteEtRefuseUnLoginDejaUtilise() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));

        UtilisateurDto modifie = service.modifier(id, "alice.m", "Alice Mballa", sessionAdmin);

        assertThat(modifie.login()).isEqualTo("alice.m");
        assertThat(modifie.nomComplet()).isEqualTo("Alice Mballa");
        assertThat(repository.findByLogin("alice")).isEmpty();
        assertThat(repository.findByLogin("alice.m")).isPresent();
        assertThatThrownBy(() -> service.modifier(id, "admin", "Alice Mballa", sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("admin");
        assertThat(actions()).contains("MODIFICATION_UTILISATEUR");
    }

    @Test
    void changeLeRoleEtJournaliseLeChangement() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));

        UtilisateurDto promu = service.changerRole(id, Role.ADMIN, sessionAdmin);

        assertThat(promu.role()).isEqualTo(Role.ADMIN);
        assertThat(repository.findById(id).orElseThrow().role()).isEqualTo(Role.ADMIN);
        JournalAudit entree = journal().stream()
                .filter(audit -> audit.action().equals("CHANGEMENT_ROLE"))
                .findFirst()
                .orElseThrow();
        assertThat(entree.valeurAvant()).isEqualTo("COMPTABLE");
        assertThat(entree.valeurApres()).isEqualTo("ADMIN");
    }

    @Test
    void desactiveUnCompteEtBloqueSaConnexionPuisLeReactiver() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));

        assertThat(service.desactiver(id, sessionAdmin).actif()).isFalse();
        assertThatThrownBy(() -> authentification.connecter("alice", "Secret@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");

        assertThat(service.activer(id, sessionAdmin).actif()).isTrue();
        assertThat(authentification.connecter("alice", "Secret@237!2026").nomComplet())
                .isEqualTo("Alice Fotso");
        assertThat(actions()).contains("DESACTIVATION_UTILISATEUR", "ACTIVATION_UTILISATEUR");
    }

    @Test
    void reinitialiseLeMotDePasseEtLeveLeVerrouillage() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        for (int tentative = 1; tentative <= AuthentificationService.MAX_TENTATIVES; tentative++) {
            assertThatThrownBy(() -> authentification.connecter("alice", "mauvais"))
                    .isInstanceOf(AuthentificationException.class);
        }
        assertThat(repository.findById(id).orElseThrow().verrouilleJusqua()).isNotNull();

        service.reinitialiserMotDePasse(id, "Nouveau@237!2026", sessionAdmin);

        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.tentatives()).isZero();
        assertThat(apres.verrouilleJusqua()).isNull();
        assertThat(hasher.verifier("Nouveau@237!2026", apres.motDePasseHash())).isTrue();
        assertThatThrownBy(() -> authentification.connecter("alice", "Secret@237!2026"))
                .isInstanceOf(AuthentificationException.class);
        assertThat(authentification.connecter("alice", "Nouveau@237!2026").nomComplet())
                .isEqualTo("Alice Fotso");
        assertThat(actions()).contains("REINITIALISATION_MOT_DE_PASSE");
        assertAucunSecretDansLeJournal("Secret@237!2026", "Nouveau@237!2026");
    }

    @Test
    void refuseToutesLesOperationsAUnComptableSansEscaladeDeRole() {
        Utilisateur comptable = repository.findByLogin("comptable").orElseThrow();
        long comptableId = Objects.requireNonNull(comptable.id(), "Identifiant comptable manquant.");
        Session sessionComptable = new Session(comptable, Instant.now());
        NouvelUtilisateurDto dto = new NouvelUtilisateurDto("intrus", "Intrus", "Secret@237!2026", Role.ADMIN);

        assertThatThrownBy(() -> service.creer(dto, sessionComptable)).isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.lister(sessionComptable)).isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.trouver(comptableId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.modifier(comptableId, "comptable2", "Comptable", sessionComptable))
                .isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.changerRole(comptableId, Role.ADMIN, sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThatThrownBy(() -> service.activer(comptableId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.desactiver(adminId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(comptableId, "Nouveau@237!2026", sessionComptable))
                .isInstanceOf(AccesRefuseException.class);

        assertThat(repository.findById(comptableId).orElseThrow().role()).isEqualTo(Role.COMPTABLE);
        assertThat(repository.findById(adminId).orElseThrow().actif()).isTrue();
        assertThat(actions())
                .doesNotContain(
                        "CREATION_UTILISATEUR",
                        "MODIFICATION_UTILISATEUR",
                        "CHANGEMENT_ROLE",
                        "ACTIVATION_UTILISATEUR",
                        "DESACTIVATION_UTILISATEUR",
                        "REINITIALISATION_MOT_DE_PASSE");
    }

    @Test
    void refuseUneSessionDontLeCompteANePlusLeRoleAdministrateur() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237!2026", Role.ADMIN), sessionAdmin));
        Session sessionAdmin2 = new Session(repository.findById(id).orElseThrow(), Instant.now());

        service.changerRole(id, Role.COMPTABLE, sessionAdmin);

        assertThat(repository.findById(id).orElseThrow().role()).isEqualTo(Role.COMPTABLE);
        assertThatThrownBy(() -> service.lister(sessionAdmin2))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("intrus", "Intrus", "Secret@237!2026", Role.COMPTABLE), sessionAdmin2))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void protegeLeDernierAdministrateurActif() {
        assertThatThrownBy(() -> service.desactiver(adminId, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("dernier administrateur actif");
        assertThatThrownBy(() -> service.changerRole(adminId, Role.COMPTABLE, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("dernier administrateur actif");
        assertThat(repository.findById(adminId).orElseThrow().actif()).isTrue();
        assertThat(repository.findById(adminId).orElseThrow().role()).isEqualTo(Role.ADMIN);

        service.creer(new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237!2026", Role.ADMIN), sessionAdmin);
        assertThat(service.desactiver(adminId, sessionAdmin).actif()).isFalse();
    }

    @Test
    void journaliseExactementUneEntreeParOperation() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        assertThat(journal()).hasSize(1);

        service.modifier(id, "alice.m", "Alice Mballa", sessionAdmin);
        assertThat(journal()).hasSize(2);

        service.changerRole(id, Role.ADMIN, sessionAdmin);
        assertThat(journal()).hasSize(3);

        service.desactiver(id, sessionAdmin);
        assertThat(journal()).hasSize(4);

        service.activer(id, sessionAdmin);
        assertThat(journal()).hasSize(5);

        service.reinitialiserMotDePasse(id, "Nouveau@237!2026", sessionAdmin);
        assertThat(journal()).hasSize(6);
        assertThat(actions())
                .containsExactlyInAnyOrder(
                        "CREATION_UTILISATEUR",
                        "MODIFICATION_UTILISATEUR",
                        "CHANGEMENT_ROLE",
                        "DESACTIVATION_UTILISATEUR",
                        "ACTIVATION_UTILISATEUR",
                        "REINITIALISATION_MOT_DE_PASSE");
    }

    @Test
    void annuleLaMutationSiLAuditEchoue() {
        JournalAuditRepository auditDefaillant = new JournalAuditRepository() {
            @Override
            public void enregistrer(JournalAudit entree) {
                throw new IllegalStateException("audit indisponible");
            }

            @Override
            public List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
                return List.of();
            }
        };
        UtilisateurService serviceSansAudit =
                new UtilisateurService(repository, hasher, new AuditService(auditDefaillant), database, sessionService);

        assertThatThrownBy(() -> serviceSansAudit.creer(
                        new NouvelUtilisateurDto("rollback", "Rollback", "Secret@237!2026", Role.COMPTABLE),
                        sessionAdmin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("audit indisponible");
        assertThat(repository.findByLogin("rollback")).isEmpty();

        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        assertThatThrownBy(() -> serviceSansAudit.changerRole(id, Role.ADMIN, sessionAdmin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("audit indisponible");
        assertThat(repository.findById(id).orElseThrow().role()).isEqualTo(Role.COMPTABLE);

        String hashAvant = repository.findById(id).orElseThrow().motDePasseHash();
        assertThatThrownBy(() -> serviceSansAudit.reinitialiserMotDePasse(id, "Nouveau@237!2026", sessionAdmin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("audit indisponible");
        assertThat(repository.findById(id).orElseThrow().motDePasseHash()).isEqualTo(hashAvant);
    }

    @Test
    void uneSessionDesactiveeNePeutPlusAdministrer() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237!2026", Role.ADMIN), sessionAdmin));
        Session sessionAdmin2 = new Session(repository.findById(id).orElseThrow(), Instant.now());

        service.desactiver(id, sessionAdmin);

        assertThatThrownBy(() -> service.lister(sessionAdmin2))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("desactive");
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(adminId, "Nouveau@237!2026", sessionAdmin2))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void reinitialisationConcurrenteNeRestaurePasUnAncienRole() throws Exception {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        HasherBloquant hasherBloquant = new HasherBloquant();
        UtilisateurService serviceReset =
                new UtilisateurService(repository, hasherBloquant, auditService, database, sessionService);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<?> reset =
                    executeur.submit(() -> serviceReset.reinitialiserMotDePasse(id, "Nouveau@237!2026", sessionAdmin));
            assertThat(hasherBloquant.attendreLeHachage()).isTrue();

            service.changerRole(id, Role.ADMIN, sessionAdmin);
            hasherBloquant.libererLeHachage();
            reset.get(10, TimeUnit.SECONDS);

            Utilisateur apres = repository.findById(id).orElseThrow();
            assertThat(apres.role()).isEqualTo(Role.ADMIN);
            assertThat(apres.actif()).isTrue();
            assertThat(hasher.verifier("Nouveau@237!2026", apres.motDePasseHash()))
                    .isTrue();
        } finally {
            hasherBloquant.libererLeHachage();
            executeur.shutdownNow();
        }
    }

    @Test
    void desactivationsConcurrentesNeSupprimentPasTousLesAdministrateurs() throws Exception {
        long admin2Id = identifiant(service.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237!2026", Role.ADMIN), sessionAdmin));
        Session sessionAdmin2 = new Session(repository.findById(admin2Id).orElseThrow(), Instant.now());
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(2);
        try {
            Future<?> premier = executeur.submit(() -> {
                attendre(depart);
                return service.desactiver(admin2Id, sessionAdmin);
            });
            Future<?> second = executeur.submit(() -> {
                attendre(depart);
                return service.desactiver(adminId, sessionAdmin2);
            });
            depart.countDown();

            List<Throwable> echecs = new ArrayList<>();
            for (Future<?> future : List.of(premier, second)) {
                try {
                    future.get(10, TimeUnit.SECONDS);
                } catch (ExecutionException ex) {
                    echecs.add(ex.getCause());
                }
            }

            assertThat(compterAdministrateursActifs()).isEqualTo(1);
            assertThat(echecs).hasSize(1);
            assertThat(echecs.get(0)).isInstanceOfAny(AccesRefuseException.class, RegleMetierException.class);
        } finally {
            executeur.shutdownNow();
        }
    }

    @Test
    void retrogradationsConcurrentesNeSupprimentPasTousLesAdministrateurs() throws Exception {
        long admin2Id = identifiant(service.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237!2026", Role.ADMIN), sessionAdmin));
        Session sessionAdmin2 = new Session(repository.findById(admin2Id).orElseThrow(), Instant.now());
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(2);
        try {
            Future<?> premier = executeur.submit(() -> {
                attendre(depart);
                return service.changerRole(admin2Id, Role.COMPTABLE, sessionAdmin);
            });
            Future<?> second = executeur.submit(() -> {
                attendre(depart);
                return service.changerRole(adminId, Role.COMPTABLE, sessionAdmin2);
            });
            depart.countDown();

            List<Throwable> echecs = new ArrayList<>();
            for (Future<?> future : List.of(premier, second)) {
                try {
                    future.get(10, TimeUnit.SECONDS);
                } catch (ExecutionException ex) {
                    echecs.add(ex.getCause());
                }
            }

            assertThat(compterAdministrateursActifs()).isEqualTo(1);
            assertThat(echecs).hasSize(1);
            assertThat(echecs.get(0)).isInstanceOfAny(AccesRefuseException.class, RegleMetierException.class);
        } finally {
            executeur.shutdownNow();
        }
    }

    @Test
    void uneConnexionEnCoursNeReactiverPasUnCompteDesactive() throws Exception {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237!2026", Role.COMPTABLE), sessionAdmin));
        HasherVerificationBloquante hasherBloquant = new HasherVerificationBloquante();
        AuthentificationService authentificationBloquee =
                new AuthentificationService(repository, hasherBloquant, auditService, database);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<?> connexion = executeur.submit(() -> authentificationBloquee.connecter("alice", "Secret@237!2026"));
            assertThat(hasherBloquant.attendreLaVerification()).isTrue();

            service.desactiver(id, sessionAdmin);
            hasherBloquant.libererLaVerification();

            assertThatThrownBy(() -> connexion.get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(AuthentificationException.class);
            assertThat(repository.findById(id).orElseThrow().actif()).isFalse();
        } finally {
            hasherBloquant.libererLaVerification();
            executeur.shutdownNow();
        }
    }

    @Test
    void refuseLesUtilisateursInconnus() {
        assertThatThrownBy(() -> service.trouver(999L, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
        assertThatThrownBy(() -> service.modifier(999L, "inconnu", "Inconnu", sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
        assertThatThrownBy(() -> service.changerRole(999L, Role.COMPTABLE, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
        assertThatThrownBy(() -> service.activer(999L, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
        assertThatThrownBy(() -> service.desactiver(999L, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(999L, "Nouveau@237!2026", sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
    }

    private long compterAdministrateursActifs() {
        return repository.findAll().stream()
                .filter(utilisateur -> utilisateur.actif() && utilisateur.role().estAdministrateur())
                .count();
    }

    private static void attendre(CountDownLatch verrou) {
        try {
            if (!verrou.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Delai d'attente depasse.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Attente interrompue.", ex);
        }
    }

    private long identifiant(UtilisateurDto utilisateur) {
        return Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur manquant.");
    }

    private List<JournalAudit> journal() {
        return auditRepository.rechercher(FiltreJournalAudit.tous());
    }

    private List<String> actions() {
        return journal().stream().map(JournalAudit::action).toList();
    }

    private void assertAucunSecretDansLeJournal(String... secrets) {
        for (JournalAudit entree : journal()) {
            for (String secret : secrets) {
                assertThat(String.valueOf(entree.description())).doesNotContain(secret);
                assertThat(String.valueOf(entree.valeurAvant())).doesNotContain(secret);
                assertThat(String.valueOf(entree.valeurApres())).doesNotContain(secret);
            }
            assertThat(String.valueOf(entree.description())).doesNotContain("$2");
            assertThat(String.valueOf(entree.valeurAvant())).doesNotContain("$2");
            assertThat(String.valueOf(entree.valeurApres())).doesNotContain("$2");
        }
    }

    private static final class HasherBloquant implements MotDePasseHasher {

        private final MotDePasseHasher delegate = new BcryptMotDePasseHasher(4);
        private final CountDownLatch hachageDemarre = new CountDownLatch(1);
        private final CountDownLatch hachageAutorise = new CountDownLatch(1);

        @Override
        public String hacher(String motDePasseEnClair) {
            hachageDemarre.countDown();
            attendre(hachageAutorise);
            return delegate.hacher(motDePasseEnClair);
        }

        @Override
        public boolean verifier(String motDePasseEnClair, String hash) {
            return delegate.verifier(motDePasseEnClair, hash);
        }

        boolean attendreLeHachage() throws InterruptedException {
            return hachageDemarre.await(5, TimeUnit.SECONDS);
        }

        void libererLeHachage() {
            hachageAutorise.countDown();
        }
    }

    private static final class HasherVerificationBloquante implements MotDePasseHasher {

        private final MotDePasseHasher delegate = new BcryptMotDePasseHasher(4);
        private final CountDownLatch verificationDemarree = new CountDownLatch(1);
        private final CountDownLatch verificationAutorisee = new CountDownLatch(1);

        @Override
        public String hacher(String motDePasseEnClair) {
            return delegate.hacher(motDePasseEnClair);
        }

        @Override
        public boolean verifier(String motDePasseEnClair, String hash) {
            verificationDemarree.countDown();
            attendre(verificationAutorisee);
            return delegate.verifier(motDePasseEnClair, hash);
        }

        boolean attendreLaVerification() throws InterruptedException {
            return verificationDemarree.await(5, TimeUnit.SECONDS);
        }

        void libererLaVerification() {
            verificationAutorisee.countDown();
        }
    }
}

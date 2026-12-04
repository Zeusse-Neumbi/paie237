package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.NouvelUtilisateurDto;
import cm.paie237.application.dto.UtilisateurDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration de l'administration des comptes sur une base SQLite temporaire. */
class UtilisateurServiceTest {

    @TempDir
    Path dossier;

    private BcryptMotDePasseHasher hasher;
    private JdbcUtilisateurRepository repository;
    private JdbcJournalAuditRepository auditRepository;
    private UtilisateurService service;
    private AuthentificationService authentification;
    private Session sessionAdmin;
    private long adminId;

    @BeforeEach
    void preparerLaBase() {
        Database database = new Database(dossier.resolve("utilisateurs.db"));
        database.initialiser();
        hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher).initialiser();
        repository = new JdbcUtilisateurRepository(database);
        auditRepository = new JdbcJournalAuditRepository(database);
        AuditService auditService = new AuditService(auditRepository);
        service = new UtilisateurService(repository, hasher, auditService);
        authentification = new AuthentificationService(repository, hasher, auditService);

        Utilisateur admin = repository.findByLogin("admin").orElseThrow();
        adminId = Objects.requireNonNull(admin.id(), "Identifiant administrateur manquant.");
        sessionAdmin = new Session(admin, Instant.now());
    }

    @Test
    void creeListeEtTrouveUnUtilisateurSansExposerLeMotDePasse() {
        UtilisateurDto cree = service.creer(
                new NouvelUtilisateurDto("  alice  ", "  Alice Fotso  ", "Secret@237", Role.COMPTABLE), sessionAdmin);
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
        assertThat(enBase.motDePasseHash()).isNotEqualTo("Secret@237");
        assertThat(hasher.verifier("Secret@237", enBase.motDePasseHash())).isTrue();
        assertThat(enBase.toString()).doesNotContain("Secret@237").doesNotContain(enBase.motDePasseHash());
        assertThat(cree.toString()).doesNotContain("Secret@237");
        assertThat(java.util.Arrays.stream(UtilisateurDto.class.getRecordComponents())
                        .map(component -> component.getName())
                        .toList())
                .doesNotContain("motDePasse", "motDePasseHash");
        assertThat(new NouvelUtilisateurDto("alice", "Alice", "Secret@237", Role.COMPTABLE).toString())
                .doesNotContain("Secret@237")
                .contains("motDePasse=***");

        assertThat(actions()).contains("CREATION_UTILISATEUR");
        assertAucunSecretDansLeJournal("Secret@237");
    }

    @Test
    void refuseLesLoginsEnDoublonEtLesChampsObligatoiresVides() {
        NouvelUtilisateurDto valide = new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237", Role.COMPTABLE);
        service.creer(valide, sessionAdmin);

        assertThatThrownBy(() -> service.creer(valide, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("alice");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("  ", "Alice", "Secret@237", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("login");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("bob", "  ", "Secret@237", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("nom complet");
        assertThatThrownBy(
                        () -> service.creer(new NouvelUtilisateurDto("bob", "Bob", " ", Role.COMPTABLE), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("mot de passe");
        assertThatThrownBy(() -> service.creer(valide, null)).isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void modifieLIdentiteEtRefuseUnLoginDejaUtilise() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237", Role.COMPTABLE), sessionAdmin));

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
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237", Role.COMPTABLE), sessionAdmin));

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
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237", Role.COMPTABLE), sessionAdmin));

        assertThat(service.desactiver(id, sessionAdmin).actif()).isFalse();
        assertThatThrownBy(() -> authentification.connecter("alice", "Secret@237"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");

        assertThat(service.activer(id, sessionAdmin).actif()).isTrue();
        assertThat(authentification.connecter("alice", "Secret@237").nomComplet())
                .isEqualTo("Alice Fotso");
        assertThat(actions()).contains("DESACTIVATION_UTILISATEUR", "ACTIVATION_UTILISATEUR");
    }

    @Test
    void reinitialiseLeMotDePasseEtLeveLeVerrouillage() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("alice", "Alice Fotso", "Secret@237", Role.COMPTABLE), sessionAdmin));
        for (int tentative = 1; tentative <= AuthentificationService.MAX_TENTATIVES; tentative++) {
            assertThatThrownBy(() -> authentification.connecter("alice", "mauvais"))
                    .isInstanceOf(AuthentificationException.class);
        }
        assertThat(repository.findById(id).orElseThrow().verrouilleJusqua()).isNotNull();

        service.reinitialiserMotDePasse(id, "Nouveau@237", sessionAdmin);

        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.tentatives()).isZero();
        assertThat(apres.verrouilleJusqua()).isNull();
        assertThat(hasher.verifier("Nouveau@237", apres.motDePasseHash())).isTrue();
        assertThatThrownBy(() -> authentification.connecter("alice", "Secret@237"))
                .isInstanceOf(AuthentificationException.class);
        assertThat(authentification.connecter("alice", "Nouveau@237").nomComplet())
                .isEqualTo("Alice Fotso");
        assertThat(actions()).contains("REINITIALISATION_MOT_DE_PASSE");
        assertAucunSecretDansLeJournal("Secret@237", "Nouveau@237");
    }

    @Test
    void refuseToutesLesOperationsAUnComptableSansEscaladeDeRole() {
        Utilisateur comptable = repository.findByLogin("comptable").orElseThrow();
        long comptableId = Objects.requireNonNull(comptable.id(), "Identifiant comptable manquant.");
        Session sessionComptable = new Session(comptable, Instant.now());
        NouvelUtilisateurDto dto = new NouvelUtilisateurDto("intrus", "Intrus", "Secret@237", Role.ADMIN);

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
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(comptableId, "Nouveau@237", sessionComptable))
                .isInstanceOf(AccesRefuseException.class);

        assertThat(repository.findById(comptableId).orElseThrow().role()).isEqualTo(Role.COMPTABLE);
        assertThat(repository.findById(adminId).orElseThrow().actif()).isTrue();
        assertThat(actions()).isEmpty();
    }

    @Test
    void refuseUneSessionDontLeCompteANePlusLeRoleAdministrateur() {
        long id = identifiant(service.creer(
                new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237", Role.ADMIN), sessionAdmin));
        Session sessionAdmin2 = new Session(repository.findById(id).orElseThrow(), Instant.now());

        service.changerRole(id, Role.COMPTABLE, sessionAdmin);

        assertThat(repository.findById(id).orElseThrow().role()).isEqualTo(Role.COMPTABLE);
        assertThatThrownBy(() -> service.lister(sessionAdmin2))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThatThrownBy(() -> service.creer(
                        new NouvelUtilisateurDto("intrus", "Intrus", "Secret@237", Role.COMPTABLE), sessionAdmin2))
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

        service.creer(new NouvelUtilisateurDto("admin2", "Admin Deux", "Secret@237", Role.ADMIN), sessionAdmin);
        assertThat(service.desactiver(adminId, sessionAdmin).actif()).isFalse();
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
        assertThatThrownBy(() -> service.reinitialiserMotDePasse(999L, "Nouveau@237", sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessage("Utilisateur introuvable.");
    }

    private long identifiant(UtilisateurDto utilisateur) {
        return Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur manquant.");
    }

    private List<JournalAudit> journal() {
        return auditRepository.findAll();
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
}

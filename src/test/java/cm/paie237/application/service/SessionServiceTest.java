package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.FiltreJournalAudit;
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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionServiceTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-04T10:00:00Z");

    @TempDir
    Path dossier;

    private BcryptMotDePasseHasher hasher;
    private Database database;
    private JdbcUtilisateurRepository repository;
    private JdbcJournalAuditRepository auditRepository;
    private SessionService service;
    private long adminId;

    @BeforeEach
    void preparer() {
        database = new Database(dossier.resolve("sessions.db"));
        database.initialiser();
        hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, "Admin@237!2026", "Comptable@237!2026").initialiser();
        repository = new JdbcUtilisateurRepository(database);
        auditRepository = new JdbcJournalAuditRepository(database);
        AuditService auditService = new AuditService(auditRepository);
        service = new SessionService(repository, auditService, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        adminId = Objects.requireNonNull(
                repository.findByLogin("admin").orElseThrow().id(), "Identifiant admin");
    }

    @Test
    void accepteUneSessionActiveEtUnAdministrateurCourant() {
        Session session = sessionAdmin();

        Utilisateur acteur = service.revaliderAdministrateur(session);

        assertThat(acteur.id()).isEqualTo(adminId);
        assertThat(acteur.role()).isEqualTo(Role.ADMIN);
        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous())).isEmpty();
    }

    @Test
    void refuseUneSessionExpiree() {
        Session expiree = new Session(
                utilisateurAdmin(), MAINTENANT.minus(Session.DUREE_VIE).minusSeconds(1));

        assertThatThrownBy(() -> service.revalider(expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_EXPIREE);
        assertAucunSecretDansLeJournal();
    }

    @Test
    void refuseUnCompteDesactive() {
        repository.changerActivation(adminId, false);

        assertThatThrownBy(() -> service.revaliderAdministrateur(sessionAdmin()))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("desactive");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
    }

    @Test
    void refuseUnCompteRetrograde() {
        repository.changerRole(adminId, Role.COMPTABLE);

        assertThatThrownBy(() -> service.revaliderAdministrateur(sessionAdmin()))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
    }

    @Test
    void refuseUneSessionDontLeMotDePasseAEteReinitialise() {
        Session avant = sessionAdmin();

        repository.reinitialiserMotDePasse(adminId, hasher.hacher("Nouveau@237!2026"));

        assertThatThrownBy(() -> service.revalider(avant))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
    }

    @Test
    void refuseUneSessionSansCompte() {
        Utilisateur fantome = new Utilisateur(999L, "fantome", "hash", "Fantome", Role.ADMIN, true, 0, null, null);
        Session session = new Session(fantome, MAINTENANT);

        assertThatThrownBy(() -> service.revalider(session))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
    }

    @Test
    void refuseUneSessionAbsenteEtAuditeLeRefus() {
        assertThatThrownBy(() -> service.revalider(null))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous()))
                .singleElement()
                .satisfies(entree -> assertThat(entree.utilisateurId()).isNull());
        assertAucunSecretDansLeJournal();
    }

    @Test
    void refuseUneSessionSansIdentifiantUtilisateurEtAuditeLeRefus() {
        Utilisateur sansId =
                new Utilisateur(null, "sans-id", "hash", "Sans Identifiant", Role.ADMIN, true, 0, null, null);
        Session session = new Session(sansId, MAINTENANT);

        assertThatThrownBy(() -> service.revalider(session))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");

        assertThat(actions()).containsExactly(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous()))
                .singleElement()
                .satisfies(entree -> assertThat(entree.utilisateurId()).isNull());
        assertAucunSecretDansLeJournal();
    }

    private Session sessionAdmin() {
        return new Session(utilisateurAdmin(), MAINTENANT.minusSeconds(60));
    }

    private Utilisateur utilisateurAdmin() {
        return repository.findById(adminId).orElseThrow();
    }

    private List<String> actions() {
        return auditRepository.rechercher(FiltreJournalAudit.tous()).stream()
                .map(JournalAudit::action)
                .toList();
    }

    private void assertAucunSecretDansLeJournal() {
        for (JournalAudit entree : auditRepository.rechercher(FiltreJournalAudit.tous())) {
            assertThat(String.valueOf(entree.description())).doesNotContain("Admin@237!2026", "$2");
            assertThat(String.valueOf(entree.valeurAvant())).doesNotContain("Admin@237!2026", "$2");
            assertThat(String.valueOf(entree.valeurApres())).doesNotContain("Admin@237!2026", "$2");
        }
    }
}

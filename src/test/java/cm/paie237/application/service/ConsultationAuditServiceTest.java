package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.JournalAuditDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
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
import java.lang.reflect.RecordComponent;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration de la consultation du journal d'audit, reservee aux administrateurs. */
class ConsultationAuditServiceTest {

    private static final LocalDateTime LE_4_A_9H = LocalDateTime.of(2026, 12, 4, 9, 0);
    private static final LocalDateTime LE_4_A_10H = LocalDateTime.of(2026, 12, 4, 10, 0);

    @TempDir
    Path dossier;

    private JdbcJournalAuditRepository journal;
    private JdbcUtilisateurRepository utilisateurs;
    private ConsultationAuditService service;
    private Session sessionAdmin;
    private Session sessionComptable;
    private long adminId;
    private long comptableId;

    @BeforeEach
    void preparerLaBase() {
        Database database = new Database(dossier.resolve("consultation-audit.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();
        journal = new JdbcJournalAuditRepository(database);
        utilisateurs = new JdbcUtilisateurRepository(database);
        SessionService sessionService = new SessionService(utilisateurs, new AuditService(journal));
        service = new ConsultationAuditService(journal, utilisateurs, sessionService);

        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        adminId = Objects.requireNonNull(admin.id(), "Identifiant admin manquant.");
        comptableId = Objects.requireNonNull(comptable.id(), "Identifiant comptable manquant.");
        sessionAdmin = new Session(admin, Instant.now());
        sessionComptable = new Session(comptable, Instant.now());
    }

    @Test
    void unAdministrateurConsulteLesDetailsEtLeLoginDeLAuteur() {
        enregistrer(adminId, "CREATION_UTILISATEUR", "UTILISATEUR", 5L, LE_4_A_9H, "avant", "apres", "Creation.");
        enregistrer(comptableId, "CONNEXION", "UTILISATEUR", comptableId, LE_4_A_10H, null, null, "Connexion.");

        List<JournalAuditDto> entrees = service.consulter(FiltreJournalAudit.tous(), sessionAdmin);

        assertThat(entrees).hasSize(2);
        JournalAuditDto connexion = entrees.getFirst();
        assertThat(connexion.utilisateurId()).isEqualTo(comptableId);
        assertThat(connexion.utilisateurLogin()).isEqualTo("comptable");
        assertThat(connexion.action()).isEqualTo("CONNEXION");
        assertThat(connexion.entite()).isEqualTo("UTILISATEUR");
        assertThat(connexion.horodatage()).isEqualTo(LE_4_A_10H);

        JournalAuditDto creation = entrees.getLast();
        assertThat(creation.utilisateurLogin()).isEqualTo("admin");
        assertThat(creation.entiteId()).isEqualTo(5L);
        assertThat(creation.valeurAvant()).isEqualTo("avant");
        assertThat(creation.valeurApres()).isEqualTo("apres");
        assertThat(creation.machine()).isEqualTo("poste-test");
        assertThat(creation.description()).isEqualTo("Creation.");
    }

    @Test
    void appliqueLesFiltresCombinEsEtRetourneVideSansCorrespondance() {
        enregistrer(adminId, "CREATION_UTILISATEUR", "UTILISATEUR", 5L, LE_4_A_9H, null, null, "Creation.");
        enregistrer(comptableId, "CONNEXION", "UTILISATEUR", comptableId, LE_4_A_10H, null, null, "Connexion.");
        LocalDate le4 = LocalDate.of(2026, 12, 4);

        List<JournalAuditDto> filtrees = service.consulter(
                new FiltreJournalAudit(null, "admin", "CREATION_UTILISATEUR", "UTILISATEUR", 5L, le4, le4, 10, 0),
                sessionAdmin);

        assertThat(filtrees).singleElement().satisfies(entree -> {
            assertThat(entree.utilisateurLogin()).isEqualTo("admin");
            assertThat(entree.action()).isEqualTo("CREATION_UTILISATEUR");
        });
        assertThat(service.consulter(
                        new FiltreJournalAudit(null, "inconnu", null, null, null, null, null, 10, 0), sessionAdmin))
                .isEmpty();
        assertThat(service.consulter(
                        new FiltreJournalAudit(null, null, null, null, null, null, null, 10, 10), sessionAdmin))
                .isEmpty();
    }

    @Test
    void exposeUnLoginNulPourUneEntreeSansUtilisateur() {
        enregistrer(null, "SYSTEME", "APPLICATION", null, LE_4_A_9H, null, null, "Demarrage.");

        List<JournalAuditDto> entrees = service.consulter(
                new FiltreJournalAudit(null, null, "SYSTEME", null, null, null, null, 10, 0), sessionAdmin);

        assertThat(entrees).singleElement().satisfies(entree -> {
            assertThat(entree.utilisateurId()).isNull();
            assertThat(entree.utilisateurLogin()).isNull();
        });
    }

    @Test
    void refuseUnComptableEtUneSessionAbsente() {
        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), null))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");
    }

    @Test
    void refuseUneSessionSansIdentifiantOuDontLeCompteEstInconnu() {
        Utilisateur sansId = new Utilisateur(null, "fantome", "hash", "Fantome", Role.ADMIN, true, 0, null, null);
        Utilisateur inconnu = new Utilisateur(999L, "inconnu", "hash", "Inconnu", Role.ADMIN, true, 0, null, null);

        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), new Session(sansId, Instant.now())))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");
        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), new Session(inconnu, Instant.now())))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");
    }

    @Test
    void revalideEnBaseUnCompteDesactive() {
        utilisateurs.changerActivation(adminId, false);

        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), sessionAdmin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("desactive");
    }

    @Test
    void revalideEnBaseUnCompteRetrograde() {
        utilisateurs.changerRole(adminId, Role.COMPTABLE);

        assertThatThrownBy(() -> service.consulter(FiltreJournalAudit.tous(), sessionAdmin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
    }

    @Test
    void refuseUnFiltreAbsent() {
        assertThatThrownBy(() -> service.consulter(null, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("filtre");
    }

    @Test
    void leDtoNeTransporteAucunChampSensible() {
        assertThat(Arrays.stream(JournalAuditDto.class.getRecordComponents())
                        .map(RecordComponent::getName)
                        .toList())
                .doesNotContain("motDePasse", "motDePasseHash", "hash", "secret");
    }

    private void enregistrer(
            @Nullable Long utilisateurId,
            String action,
            String entite,
            @Nullable Long entiteId,
            LocalDateTime horodatage,
            @Nullable String avant,
            @Nullable String apres,
            String description) {
        journal.enregistrer(new JournalAudit(
                null, utilisateurId, action, entite, entiteId, avant, apres, horodatage, "poste-test", description));
    }
}

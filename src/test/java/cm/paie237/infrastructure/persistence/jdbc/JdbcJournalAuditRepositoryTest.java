package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.infrastructure.persistence.Database;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration SQLite des filtres et de la pagination du journal d'audit. */
class JdbcJournalAuditRepositoryTest {

    private static final LocalDateTime LE_3_A_23H59 = LocalDateTime.of(2026, 12, 3, 23, 59, 59);
    private static final LocalDateTime LE_4_A_MINUIT = LocalDateTime.of(2026, 12, 4, 0, 0);
    private static final LocalDateTime LE_4_A_MIDI = LocalDateTime.of(2026, 12, 4, 12, 0);
    private static final LocalDateTime LE_4_A_23H59 = LocalDateTime.of(2026, 12, 4, 23, 59, 59, 999_999_999);
    private static final LocalDateTime LE_5_A_MINUIT = LocalDateTime.of(2026, 12, 5, 0, 0);

    @TempDir
    Path dossier;

    private JdbcJournalAuditRepository repository;
    private JdbcUtilisateurRepository utilisateurs;
    private long adminId;
    private long comptableId;

    @BeforeEach
    void preparerLaBase() {
        Database database = new Database(dossier.resolve("audit.db"));
        database.initialiser();
        repository = new JdbcJournalAuditRepository(database);
        utilisateurs = new JdbcUtilisateurRepository(database);
        adminId = identifiant(utilisateurs.save(
                new Utilisateur(null, "admin", "hash-admin", "Admin", Role.ADMIN, true, 0, null, null)));
        comptableId = identifiant(utilisateurs.save(new Utilisateur(
                null, "comptable", "hash-comptable", "Comptable", Role.COMPTABLE, true, 0, null, null)));
    }

    @Test
    void filtreParUtilisateurEtParLogin() {
        enregistrer(adminId, "CREATION_UTILISATEUR", "UTILISATEUR", 2L, LE_4_A_MINUIT, "creation");
        enregistrer(comptableId, "CONNEXION", "UTILISATEUR", comptableId, LE_4_A_MIDI, "connexion");
        enregistrer(null, "SYSTEME", "APPLICATION", null, LE_4_A_23H59, "systeme");

        assertThat(rechercher(new FiltreJournalAudit(adminId, null, null, null, null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("creation");
        assertThat(rechercher(new FiltreJournalAudit(null, "comptable", null, null, null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("connexion");
        assertThat(rechercher(new FiltreJournalAudit(null, "inconnu", null, null, null, null, null, 10, 0)))
                .isEmpty();
        assertThat(rechercher(new FiltreJournalAudit(adminId, "comptable", null, null, null, null, null, 10, 0)))
                .isEmpty();
    }

    @Test
    void filtreParActionEtParEntite() {
        enregistrer(adminId, "CONNEXION", "UTILISATEUR", adminId, LE_4_A_MINUIT, "connexion");
        enregistrer(adminId, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", 7L, LE_4_A_MIDI, "validation");
        enregistrer(comptableId, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", 8L, LE_4_A_23H59, "calcul");

        assertThat(rechercher(new FiltreJournalAudit(null, null, "CONNEXION", null, null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("connexion");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, "PERIODE_PAIE", null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("calcul", "validation");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, "PERIODE_PAIE", 7L, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("validation");
        assertThat(rechercher(new FiltreJournalAudit(
                        null, null, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("calcul", "validation");
        assertThat(rechercher(new FiltreJournalAudit(null, null, "INCONNUE", null, null, null, null, 10, 0)))
                .isEmpty();
    }

    @Test
    void lesBornesDeDatesSontIncluses() {
        enregistrer(adminId, "AVANT", "TEST", null, LE_3_A_23H59, "veille");
        enregistrer(adminId, "DEBUT", "TEST", null, LE_4_A_MINUIT, "debut");
        enregistrer(adminId, "MILIEU", "TEST", null, LE_4_A_MIDI, "milieu");
        enregistrer(adminId, "FIN", "TEST", null, LE_4_A_23H59, "fin");
        enregistrer(adminId, "APRES", "TEST", null, LE_5_A_MINUIT, "lendemain");
        LocalDate le4 = LocalDate.of(2026, 12, 4);

        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, le4, le4, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("fin", "milieu", "debut");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, le4, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("lendemain", "fin", "milieu", "debut");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, null, le4, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("fin", "milieu", "debut", "veille");
        assertThat(rechercher(
                        new FiltreJournalAudit(null, null, null, null, null, le4.plusDays(1), le4.plusDays(1), 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("lendemain");
    }

    @Test
    void trieDuPlusRecentAuPlusAncienEtPagine() {
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MINUIT, "un");
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MINUIT.plusHours(1), "deux");
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MINUIT.plusHours(2), "trois");
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MINUIT.plusHours(3), "quatre");
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MINUIT.plusHours(4), "cinq");

        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("cinq", "quatre", "trois", "deux", "un");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, null, null, 2, 1)))
                .extracting(JournalAudit::description)
                .containsExactly("quatre", "trois");
        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, null, null, 2, 10)))
                .isEmpty();
    }

    @Test
    void departageParIdentifiantQuandLesHorodatagesSontIdentiques() {
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MIDI, "premier");
        enregistrer(adminId, "TEST", "TEST", null, LE_4_A_MIDI, "second");

        assertThat(rechercher(new FiltreJournalAudit(null, null, null, null, null, null, null, 10, 0)))
                .extracting(JournalAudit::description)
                .containsExactly("second", "premier");
    }

    @Test
    void conserveLesChampsNullables() {
        enregistrer(null, "SYSTEME", "APPLICATION", null, LE_4_A_MIDI, null);

        List<JournalAudit> entrees =
                rechercher(new FiltreJournalAudit(null, null, "SYSTEME", null, null, null, null, 10, 0));

        assertThat(entrees).singleElement().satisfies(entree -> {
            assertThat(entree.id()).isNotNull();
            assertThat(entree.utilisateurId()).isNull();
            assertThat(entree.entiteId()).isNull();
            assertThat(entree.valeurAvant()).isNull();
            assertThat(entree.valeurApres()).isNull();
            assertThat(entree.machine()).isNull();
            assertThat(entree.description()).isNull();
        });
    }

    @Test
    void lePortNeProposeNiMiseAJourNiSuppression() {
        assertThat(Arrays.stream(JournalAuditRepository.class.getDeclaredMethods())
                        .map(Method::getName))
                .containsExactlyInAnyOrder("enregistrer", "rechercher");
    }

    private void enregistrer(
            @Nullable Long utilisateurId,
            String action,
            String entite,
            @Nullable Long entiteId,
            LocalDateTime horodatage,
            @Nullable String description) {
        repository.enregistrer(new JournalAudit(
                null, utilisateurId, action, entite, entiteId, null, null, horodatage, null, description));
    }

    private List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
        return repository.rechercher(filtre);
    }

    private static long identifiant(Utilisateur utilisateur) {
        return Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur manquant.");
    }
}

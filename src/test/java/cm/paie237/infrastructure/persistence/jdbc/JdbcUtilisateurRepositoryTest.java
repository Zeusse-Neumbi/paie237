package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration SQLite du port {@link cm.paie237.domain.repository.UtilisateurRepository}. */
class JdbcUtilisateurRepositoryTest {

    private static final LocalDateTime VERROU = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime CONNEXION = LocalDateTime.of(2026, 11, 30, 18, 30);

    @TempDir
    Path dossier;

    private JdbcUtilisateurRepository repository;

    @BeforeEach
    void preparerLaBase() {
        Database database = new Database(dossier.resolve("utilisateurs.db"));
        database.initialiser();
        repository = new JdbcUtilisateurRepository(database);
    }

    @Test
    void enregistreLitMetAJourEtListeTousLesChamps() {
        Utilisateur complet = new Utilisateur(
                null, "  zoe  ", "hash-zoe", "  Zoe Martin  ", Role.COMPTABLE, true, 2, VERROU, CONNEXION);

        Utilisateur cree = repository.save(complet);
        long id = Objects.requireNonNull(cree.id(), "Identifiant utilisateur manquant.");

        assertThat(cree.login()).isEqualTo("zoe");
        assertThat(cree.nomComplet()).isEqualTo("Zoe Martin");
        assertThat(repository.findById(id)).contains(cree);
        assertThat(repository.findByLogin("zoe")).contains(cree);

        Utilisateur modifie =
                new Utilisateur(id, "zoe.m", "hash-zoe-2", "Zoe M.", Role.ADMIN, false, 0, null, CONNEXION);

        assertThat(repository.save(modifie)).isEqualTo(modifie);
        assertThat(repository.findById(id)).contains(modifie);

        repository.save(new Utilisateur(null, "adam", "hash-adam", "Adam", Role.ADMIN, true, 0, null, null));

        assertThat(repository.findAll()).extracting(Utilisateur::login).containsExactly("adam", "zoe.m");
        assertThat(cree.toString())
                .doesNotContain("hash-zoe")
                .contains("login=zoe")
                .contains("role=COMPTABLE");
    }

    @Test
    void refuseUnLoginDuplique() {
        repository.save(new Utilisateur(null, "admin", "hash-1", "Admin", Role.ADMIN, true, 0, null, null));

        assertThatThrownBy(() -> repository.save(
                        new Utilisateur(null, "admin", "hash-2", "Autre admin", Role.ADMIN, true, 0, null, null)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("SQLite");
    }

    @Test
    void refuseDeMettreAJourUnIdentifiantInconnu() {
        Utilisateur inconnu = new Utilisateur(999L, "fantome", "hash", "Fantome", Role.ADMIN, true, 0, null, null);

        assertThatThrownBy(() -> repository.save(inconnu))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("999");
    }

    @Test
    void reinitialiseUniquementLesColonnesDeMotDePasse() {
        Utilisateur cree = repository.save(new Utilisateur(
                null, "alice", "ancien-hash", "Alice Fotso", Role.COMPTABLE, true, 3, VERROU, CONNEXION));
        long id = Objects.requireNonNull(cree.id(), "Identifiant utilisateur manquant.");

        repository.reinitialiserMotDePasse(id, "nouveau-hash");

        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.motDePasseHash()).isEqualTo("nouveau-hash");
        assertThat(apres.tentatives()).isZero();
        assertThat(apres.verrouilleJusqua()).isNull();
        assertThat(apres.login()).isEqualTo("alice");
        assertThat(apres.nomComplet()).isEqualTo("Alice Fotso");
        assertThat(apres.role()).isEqualTo(Role.COMPTABLE);
        assertThat(apres.actif()).isTrue();
    }

    @Test
    void protegeLeDernierAdministrateurEnBase() {
        Utilisateur premier =
                repository.save(new Utilisateur(null, "admin1", "hash-1", "Admin Un", Role.ADMIN, true, 0, null, null));
        long premierId = Objects.requireNonNull(premier.id(), "Identifiant administrateur manquant.");

        assertThat(repository.desactiverSaufDernierAdministrateur(premierId)).isFalse();
        assertThat(repository.retrograderSaufDernierAdministrateur(premierId, Role.COMPTABLE))
                .isFalse();
        assertThat(repository.findById(premierId).orElseThrow().actif()).isTrue();
        assertThat(repository.findById(premierId).orElseThrow().role()).isEqualTo(Role.ADMIN);

        Utilisateur second = repository.save(
                new Utilisateur(null, "admin2", "hash-2", "Admin Deux", Role.ADMIN, true, 0, null, null));
        long secondId = Objects.requireNonNull(second.id(), "Identifiant administrateur manquant.");

        assertThat(repository.desactiverSaufDernierAdministrateur(premierId)).isTrue();
        assertThat(repository.retrograderSaufDernierAdministrateur(secondId, Role.COMPTABLE))
                .isFalse();

        repository.save(new Utilisateur(null, "admin3", "hash-3", "Admin Trois", Role.ADMIN, true, 0, null, null));

        assertThat(repository.retrograderSaufDernierAdministrateur(secondId, Role.COMPTABLE))
                .isTrue();
        assertThat(repository.findById(secondId).orElseThrow().role()).isEqualTo(Role.COMPTABLE);
    }

    @Test
    void desactivationConditionnelleConcurrenteConserveUnAdministrateur() throws Exception {
        long premierId = identifiant(repository.save(
                new Utilisateur(null, "admin1", "hash-1", "Admin Un", Role.ADMIN, true, 0, null, null)));
        long secondId = identifiant(repository.save(
                new Utilisateur(null, "admin2", "hash-2", "Admin Deux", Role.ADMIN, true, 0, null, null)));
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> premier = executeur.submit(() -> {
                depart.await();
                return repository.desactiverSaufDernierAdministrateur(premierId);
            });
            Future<Boolean> second = executeur.submit(() -> {
                depart.await();
                return repository.desactiverSaufDernierAdministrateur(secondId);
            });
            depart.countDown();

            assertThat(List.of(premier.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(compterAdministrateursActifs()).isEqualTo(1);
        } finally {
            executeur.shutdownNow();
        }
    }

    @Test
    void retrogradationConditionnelleConcurrenteConserveUnAdministrateur() throws Exception {
        long premierId = identifiant(repository.save(
                new Utilisateur(null, "admin1", "hash-1", "Admin Un", Role.ADMIN, true, 0, null, null)));
        long secondId = identifiant(repository.save(
                new Utilisateur(null, "admin2", "hash-2", "Admin Deux", Role.ADMIN, true, 0, null, null)));
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> premier = executeur.submit(() -> {
                depart.await();
                return repository.retrograderSaufDernierAdministrateur(premierId, Role.COMPTABLE);
            });
            Future<Boolean> second = executeur.submit(() -> {
                depart.await();
                return repository.retrograderSaufDernierAdministrateur(secondId, Role.COMPTABLE);
            });
            depart.countDown();

            assertThat(List.of(premier.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(compterAdministrateursActifs()).isEqualTo(1);
        } finally {
            executeur.shutdownNow();
        }
    }

    @Test
    void retrouveUnIdentifiantOuUnLoginAbsentSansErreur() {
        assertThat(repository.findById(404L)).isEmpty();
        assertThat(repository.findByLogin("absent")).isEmpty();
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    void incrementeAtomiquementLesEchecsEtVerrouilleAuSeuil() {
        Utilisateur cree =
                repository.save(new Utilisateur(null, "alice", "hash", "Alice", Role.COMPTABLE, true, 0, null, null));
        long id = identifiant(cree);
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 4, 9, 0);

        for (int tentative = 1; tentative <= 4; tentative++) {
            assertThat(repository.enregistrerTentativeEchouee(id, maintenant, 5, Duration.ofMinutes(15), "hash"))
                    .isTrue();
            assertThat(repository.findById(id).orElseThrow().tentatives()).isEqualTo(tentative);
            assertThat(repository.findById(id).orElseThrow().verrouilleJusqua()).isNull();
        }

        assertThat(repository.enregistrerTentativeEchouee(id, maintenant, 5, Duration.ofMinutes(15), "hash"))
                .isTrue();
        Utilisateur verrouille = repository.findById(id).orElseThrow();
        assertThat(verrouille.tentatives()).isEqualTo(5);
        assertThat(verrouille.verrouilleJusqua()).isEqualTo(maintenant.plusMinutes(15));

        assertThat(repository.enregistrerTentativeEchouee(
                        id, maintenant.plusMinutes(1), 5, Duration.ofMinutes(15), "hash"))
                .isFalse();
        assertThat(repository.findById(id).orElseThrow().tentatives()).isEqualTo(5);
    }

    @Test
    void ignoreUnEchecCalculeAvantUneReinitialisation() {
        Utilisateur cree = repository.save(
                new Utilisateur(null, "alice", "ancien-hash", "Alice", Role.COMPTABLE, true, 0, null, null));
        long id = identifiant(cree);
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 4, 9, 0);

        repository.reinitialiserMotDePasse(id, "nouveau-hash");

        assertThat(repository.enregistrerTentativeEchouee(id, maintenant, 5, Duration.ofMinutes(15), "ancien-hash"))
                .isFalse();
        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.tentatives()).isZero();
        assertThat(apres.verrouilleJusqua()).isNull();
    }

    @Test
    void reinitialiseUnVerrouillageExpireALaPremiereNouvelleTentative() {
        Utilisateur cree =
                repository.save(new Utilisateur(null, "alice", "hash", "Alice", Role.COMPTABLE, true, 0, null, null));
        long id = identifiant(cree);
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 4, 9, 0);
        for (int tentative = 0; tentative < 5; tentative++) {
            repository.enregistrerTentativeEchouee(id, maintenant, 5, Duration.ofMinutes(15), "hash");
        }

        assertThat(repository.enregistrerTentativeEchouee(
                        id, maintenant.plusMinutes(16), 5, Duration.ofMinutes(15), "hash"))
                .isTrue();
        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.tentatives()).isEqualTo(1);
        assertThat(apres.verrouilleJusqua()).isNull();
    }

    @Test
    void refuseUneConnexionReussieAvecUnHashObsoleteOuUnCompteInactif() {
        Utilisateur cree =
                repository.save(new Utilisateur(null, "alice", "hash", "Alice", Role.COMPTABLE, true, 0, null, null));
        long id = identifiant(cree);
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 4, 9, 0);

        assertThat(repository.enregistrerConnexionReussie(id, maintenant, "autre-hash"))
                .isFalse();
        assertThat(repository.enregistrerConnexionReussie(id, maintenant, "hash"))
                .isTrue();
        assertThat(repository.findById(id).orElseThrow().derniereConnexion()).isEqualTo(maintenant);

        repository.changerActivation(id, false);
        assertThat(repository.enregistrerConnexionReussie(id, maintenant.plusMinutes(1), "hash"))
                .isFalse();
    }

    private long compterAdministrateursActifs() {
        return repository.findAll().stream()
                .filter(utilisateur -> utilisateur.actif() && utilisateur.role().estAdministrateur())
                .count();
    }

    private static long identifiant(Utilisateur utilisateur) {
        return Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur manquant.");
    }
}

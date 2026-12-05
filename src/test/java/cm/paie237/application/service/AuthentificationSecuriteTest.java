package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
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

/** Tests d'integration des courses critiques autour de la connexion. */
class AuthentificationSecuriteTest {

    private static final String ADMIN = "Admin@237!2026";
    private static final String UTILISATEUR = "Secret@237!2026";
    private static final String NOUVEAU = "Nouveau@237!2026";

    @TempDir
    Path dossier;

    private BcryptMotDePasseHasher hasher;
    private Database database;
    private JdbcUtilisateurRepository repository;
    private JdbcJournalAuditRepository auditRepository;
    private AuditService auditService;
    private AuthentificationService authentification;

    @BeforeEach
    void preparer() {
        database = new Database(dossier.resolve("connexions.db"));
        database.initialiser();
        hasher = new BcryptMotDePasseHasher(4);
        new DatabaseSeeder(database, hasher, ADMIN, "Comptable@237!2026").initialiser();
        repository = new JdbcUtilisateurRepository(database);
        auditRepository = new JdbcJournalAuditRepository(database);
        auditService = new AuditService(auditRepository);
        authentification = new AuthentificationService(repository, hasher, auditService, database);
    }

    @Test
    void auditeUnEchecDeConnexionSansSecret() {
        assertThatThrownBy(() -> authentification.connecter("admin", "Mauvais@237!2026"))
                .isInstanceOf(AuthentificationException.class);

        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous()))
                .singleElement()
                .satisfies(entree -> {
                    assertThat(entree.action()).isEqualTo("ECHEC_CONNEXION");
                    assertThat(entree.utilisateurId()).isNotNull();
                    assertThat(String.valueOf(entree.description())).doesNotContain("Mauvais@237!2026", ADMIN, "$2");
                });
    }

    @Test
    void auditeUnLoginVideSansDivulguerSAExistence() {
        assertThatThrownBy(() -> authentification.connecter("  ", "Mauvais@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");

        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous()))
                .singleElement()
                .satisfies(entree -> {
                    assertThat(entree.action()).isEqualTo("ECHEC_CONNEXION");
                    assertThat(entree.utilisateurId()).isNull();
                    assertThat(entree.description()).isEqualTo("Tentative de connexion invalide.");
                });
    }

    @Test
    void auditeUnLoginInconnuSansDivulguerSonExistence() {
        assertThatThrownBy(() -> authentification.connecter("inconnu", "Mauvais@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");

        assertThat(auditRepository.rechercher(FiltreJournalAudit.tous()))
                .singleElement()
                .satisfies(entree -> {
                    assertThat(entree.action()).isEqualTo("ECHEC_CONNEXION");
                    assertThat(entree.utilisateurId()).isNull();
                    assertThat(entree.description())
                            .isEqualTo("Tentative de connexion invalide.")
                            .doesNotContain("inconnu", "Mauvais@237!2026", "$2");
                });
    }

    @Test
    void desEchecsConcurrentsVerrouillentLeCompteSansDepasserLeSeuil() throws Exception {
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(6);
        List<Future<Boolean>> resultats = new ArrayList<>();
        try {
            for (int tentative = 0; tentative < 6; tentative++) {
                resultats.add(executeur.submit(() -> {
                    attendre(depart);
                    try {
                        authentification.connecter("admin", "Mauvais@237!2026");
                        return false;
                    } catch (AuthentificationException ex) {
                        return true;
                    }
                }));
            }
            depart.countDown();

            for (Future<Boolean> resultat : resultats) {
                assertThat(resultat.get(15, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            executeur.shutdownNow();
        }

        Utilisateur verrouille = repository.findByLogin("admin").orElseThrow();
        assertThat(verrouille.tentatives()).isEqualTo(AuthentificationService.MAX_TENTATIVES);
        assertThat(verrouille.verrouilleJusqua()).isNotNull();
        assertThat(verrouille.estVerrouille(LocalDateTime.now(ZoneId.systemDefault())))
                .isTrue();
        assertThatThrownBy(() -> authentification.connecter("admin", ADMIN))
                .isInstanceOf(AuthentificationException.class)
                .hasMessageContaining("verrouille");
        assertAucunSecretDansLeJournal();
    }

    @Test
    void unEchecAnterieurAUnResetNeReverrouillePasLeCompte() throws Exception {
        long id = creerUtilisateur("alice", Role.COMPTABLE, UTILISATEUR);
        HasherVerificationBloquante bloqueur = new HasherVerificationBloquante(hasher);
        AuthentificationService authBloquee = new AuthentificationService(repository, bloqueur, auditService, database);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> connexion = executeur.submit(() -> {
                try {
                    authBloquee.connecter("alice", "Mauvais@237!2026");
                    return false;
                } catch (AuthentificationException ex) {
                    return true;
                }
            });
            assertThat(bloqueur.attendreLaVerification()).isTrue();

            repository.reinitialiserMotDePasse(id, hasher.hacher(NOUVEAU));
            bloqueur.libererLaVerification();

            assertThat(connexion.get(15, TimeUnit.SECONDS)).isTrue();
        } finally {
            bloqueur.libererLaVerification();
            executeur.shutdownNow();
        }

        Utilisateur apres = repository.findById(id).orElseThrow();
        assertThat(apres.tentatives()).isZero();
        assertThat(apres.verrouilleJusqua()).isNull();
        assertThat(hasher.verifier(NOUVEAU, apres.motDePasseHash())).isTrue();
        assertThat(authentification.connecter("alice", NOUVEAU).nomComplet()).isEqualTo("Alice");
    }

    @Test
    void uneConnexionEnCoursAvecLAncienHashEchoueApresUnReset() throws Exception {
        long id = creerUtilisateur("alice", Role.COMPTABLE, UTILISATEUR);
        HasherVerificationBloquante bloqueur = new HasherVerificationBloquante(hasher);
        AuthentificationService authBloquee = new AuthentificationService(repository, bloqueur, auditService, database);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> connexion = executeur.submit(() -> {
                try {
                    authBloquee.connecter("alice", UTILISATEUR);
                    return false;
                } catch (AuthentificationException ex) {
                    return true;
                }
            });
            assertThat(bloqueur.attendreLaVerification()).isTrue();

            repository.reinitialiserMotDePasse(id, hasher.hacher(NOUVEAU));
            bloqueur.libererLaVerification();

            assertThat(connexion.get(15, TimeUnit.SECONDS)).isTrue();
        } finally {
            bloqueur.libererLaVerification();
            executeur.shutdownNow();
        }

        assertThat(hasher.verifier(
                        NOUVEAU, repository.findById(id).orElseThrow().motDePasseHash()))
                .isTrue();
    }

    @Test
    void uneConnexionEnCoursNeReactivePasUnCompteDesactive() throws Exception {
        long id = creerUtilisateur("alice", Role.COMPTABLE, UTILISATEUR);
        HasherVerificationBloquante bloqueur = new HasherVerificationBloquante(hasher);
        AuthentificationService authBloquee = new AuthentificationService(repository, bloqueur, auditService, database);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> connexion = executeur.submit(() -> {
                try {
                    authBloquee.connecter("alice", UTILISATEUR);
                    return false;
                } catch (AuthentificationException ex) {
                    return true;
                }
            });
            assertThat(bloqueur.attendreLaVerification()).isTrue();

            repository.changerActivation(id, false);
            bloqueur.libererLaVerification();

            assertThat(connexion.get(15, TimeUnit.SECONDS)).isTrue();
        } finally {
            bloqueur.libererLaVerification();
            executeur.shutdownNow();
        }

        assertThat(repository.findById(id).orElseThrow().actif()).isFalse();
    }

    @Test
    void uneConnexionEnCoursConstruitLaSessionAvecLeRoleCourant() throws Exception {
        long id = creerUtilisateur("alice", Role.COMPTABLE, UTILISATEUR);
        HasherVerificationBloquante bloqueur = new HasherVerificationBloquante(hasher);
        AuthentificationService authBloquee = new AuthentificationService(repository, bloqueur, auditService, database);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            Future<Session> connexion = executeur.submit(() -> authBloquee.connecter("alice", UTILISATEUR));
            assertThat(bloqueur.attendreLaVerification()).isTrue();

            repository.changerRole(id, Role.ADMIN);
            bloqueur.libererLaVerification();

            Session session = connexion.get(15, TimeUnit.SECONDS);
            assertThat(session.role()).isEqualTo(Role.ADMIN);
            assertThat(session.nomComplet()).isEqualTo("Alice");
        } finally {
            bloqueur.libererLaVerification();
            executeur.shutdownNow();
        }
    }

    private long creerUtilisateur(String login, Role role, String motDePasse) {
        Utilisateur cree = repository.save(new Utilisateur(
                null,
                login,
                hasher.hacher(motDePasse),
                login.equals("alice") ? "Alice" : login,
                role,
                true,
                0,
                null,
                null));
        return Objects.requireNonNull(cree.id(), "Identifiant utilisateur manquant.");
    }

    private void assertAucunSecretDansLeJournal() {
        for (JournalAudit entree : auditRepository.rechercher(FiltreJournalAudit.tous())) {
            assertThat(String.valueOf(entree.description())).doesNotContain(ADMIN, "Mauvais@237!2026", "$2");
            assertThat(String.valueOf(entree.valeurAvant())).doesNotContain("$2");
            assertThat(String.valueOf(entree.valeurApres())).doesNotContain("$2");
        }
    }

    private static void attendre(CountDownLatch verrou) {
        try {
            if (!verrou.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Delai d'attente depasse.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Attente interrompue.", ex);
        }
    }

    private static final class HasherVerificationBloquante implements MotDePasseHasher {

        private final MotDePasseHasher delegate;
        private final CountDownLatch verificationDemarree = new CountDownLatch(1);
        private final CountDownLatch verificationAutorisee = new CountDownLatch(1);

        private HasherVerificationBloquante(MotDePasseHasher delegate) {
            this.delegate = delegate;
        }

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

        private boolean attendreLaVerification() throws InterruptedException {
            return verificationDemarree.await(10, TimeUnit.SECONDS);
        }

        private void libererLaVerification() {
            verificationAutorisee.countDown();
        }
    }
}

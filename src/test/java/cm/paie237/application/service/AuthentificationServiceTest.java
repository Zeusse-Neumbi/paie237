package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AuthentificationServiceTest {

    private final BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
    private final Clock horloge = Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneOffset.UTC);
    private final JournalAuditRepository auditRepository = mock(JournalAuditRepository.class);
    private final EnMemoire utilisateurs = new EnMemoire();
    private final GestionnaireTransaction transactions = new GestionnaireTransaction() {
        @Override
        public <T> T executer(Supplier<T> action) {
            return action.get();
        }
    };
    private final AuthentificationService service = new AuthentificationService(
            utilisateurs, hasher, new AuditService(auditRepository, horloge), transactions, horloge);

    @Test
    void connecteAvecUnMotDePasseValide() {
        utilisateurs.enregistrer(utilisateur(true, 0, null));

        Session session = service.connecter("admin", "Secret@237!2026");

        assertThat(session.role()).isEqualTo(Role.ADMIN);
        assertThat(session.ouverteLe()).isEqualTo(Instant.parse("2026-11-24T10:00:00Z"));
        assertThat(session.expireLe()).isEqualTo(session.ouverteLe().plus(Session.DUREE_VIE));
        assertThat(session.estExpiree(session.expireLe().minusNanos(1))).isFalse();
        assertThat(session.estExpiree(session.expireLe())).isTrue();
        assertThat(utilisateurs.courant().derniereConnexion()).isNotNull();
    }

    @Test
    void verrouilleApresCinqEchecs() {
        utilisateurs.enregistrer(utilisateur(true, 0, null));

        for (int tentative = 1; tentative <= 4; tentative++) {
            assertThatThrownBy(() -> service.connecter("admin", "mauvais"))
                    .isInstanceOf(AuthentificationException.class)
                    .hasMessage("Identifiants invalides.");
        }
        assertThat(utilisateurs.courant().tentatives()).isEqualTo(4);

        assertThatThrownBy(() -> service.connecter("admin", "mauvais"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");

        assertThat(utilisateurs.courant().verrouilleJusqua()).isNotNull();
        assertThatThrownBy(() -> service.connecter("admin", "Secret@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessageContaining("verrouille");
    }

    @Test
    void refuseUnCompteInactif() {
        utilisateurs.enregistrer(utilisateur(false, 0, null));

        assertThatThrownBy(() -> service.connecter("admin", "Secret@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");
    }

    @Test
    void refuseUnLoginInconnu() {
        assertThatThrownBy(() -> service.connecter("inconnu", "Secret@237!2026"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");
    }

    private Utilisateur utilisateur(boolean actif, int tentatives, @Nullable LocalDateTime verrou) {
        return new Utilisateur(
                1L,
                "admin",
                hasher.hacher("Secret@237!2026"),
                "Administrateur",
                Role.ADMIN,
                actif,
                tentatives,
                verrou,
                null);
    }

    private static final class EnMemoire implements UtilisateurRepository {
        private final Map<Long, Utilisateur> utilisateurs = new HashMap<>();
        private long prochainId = 1;

        void enregistrer(Utilisateur utilisateur) {
            long id = Objects.requireNonNull(utilisateur.id(), "Identifiant utilisateur");
            utilisateurs.put(id, utilisateur);
            prochainId = Math.max(prochainId, id + 1);
        }

        Utilisateur courant() {
            return utilisateurs.values().iterator().next();
        }

        @Override
        public Optional<Utilisateur> findById(long id) {
            return Optional.ofNullable(utilisateurs.get(id));
        }

        @Override
        public Optional<Utilisateur> findByLogin(String login) {
            return utilisateurs.values().stream()
                    .filter(utilisateur -> utilisateur.login().equals(login))
                    .findFirst();
        }

        @Override
        public List<Utilisateur> findAll() {
            return utilisateurs.values().stream()
                    .sorted(Comparator.comparing(Utilisateur::login))
                    .toList();
        }

        @Override
        public Utilisateur save(Utilisateur utilisateur) {
            Utilisateur enregistre = utilisateur.id() == null ? utilisateur.avecId(prochainId++) : utilisateur;
            utilisateurs.put(enregistre.id(), enregistre);
            return enregistre;
        }

        @Override
        public void modifierIdentite(long id, String login, String nomComplet) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public void changerRole(long id, Role nouveauRole) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public void changerActivation(long id, boolean actif) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public boolean desactiverSaufDernierAdministrateur(long id) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public boolean retrograderSaufDernierAdministrateur(long id, Role nouveauRole) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public void reinitialiserMotDePasse(long id, String motDePasseHash) {
            throw new UnsupportedOperationException("Non utilise par ce test.");
        }

        @Override
        public boolean enregistrerTentativeEchouee(
                long id, LocalDateTime maintenant, int maxTentatives, Duration dureeVerrouillage, String hashVerifie) {
            Utilisateur utilisateur = utilisateurs.get(id);
            if (utilisateur == null
                    || !utilisateur.actif()
                    || !utilisateur.motDePasseHash().equals(hashVerifie)
                    || (utilisateur.verrouilleJusqua() != null
                            && utilisateur.verrouilleJusqua().isAfter(maintenant))) {
                return false;
            }
            int tentatives = utilisateur.verrouilleJusqua() == null ? utilisateur.tentatives() + 1 : 1;
            LocalDateTime verrouillage = tentatives >= maxTentatives ? maintenant.plus(dureeVerrouillage) : null;
            utilisateurs.put(
                    id,
                    new Utilisateur(
                            utilisateur.id(),
                            utilisateur.login(),
                            utilisateur.motDePasseHash(),
                            utilisateur.nomComplet(),
                            utilisateur.role(),
                            utilisateur.actif(),
                            tentatives,
                            verrouillage,
                            utilisateur.derniereConnexion()));
            return true;
        }

        @Override
        public boolean enregistrerConnexionReussie(long id, LocalDateTime derniereConnexion, String hashVerifie) {
            Utilisateur utilisateur = utilisateurs.get(id);
            if (utilisateur == null
                    || !utilisateur.actif()
                    || !utilisateur.motDePasseHash().equals(hashVerifie)
                    || (utilisateur.verrouilleJusqua() != null
                            && utilisateur.verrouilleJusqua().isAfter(derniereConnexion))) {
                return false;
            }
            utilisateurs.put(
                    id,
                    new Utilisateur(
                            utilisateur.id(),
                            utilisateur.login(),
                            utilisateur.motDePasseHash(),
                            utilisateur.nomComplet(),
                            utilisateur.role(),
                            utilisateur.actif(),
                            0,
                            null,
                            derniereConnexion));
            return true;
        }
    }
}

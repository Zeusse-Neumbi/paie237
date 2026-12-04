package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AuthentificationServiceTest {

    private final BcryptMotDePasseHasher hasher = new BcryptMotDePasseHasher(4);
    private final Clock horloge = Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneOffset.UTC);
    private final JournalAuditRepository auditRepository = mock(JournalAuditRepository.class);
    private final EnMemoire utilisateurs = new EnMemoire();
    private final AuthentificationService service =
            new AuthentificationService(utilisateurs, hasher, new AuditService(auditRepository, horloge), horloge);

    @Test
    void connecteAvecUnMotDePasseValide() {
        utilisateurs.enregistrer(utilisateur(true, 0, null));

        Session session = service.connecter("admin", "Secret@237");

        assertThat(session.role()).isEqualTo(Role.ADMIN);
        assertThat(session.ouverteLe()).isEqualTo(Instant.parse("2026-11-24T10:00:00Z"));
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
        assertThatThrownBy(() -> service.connecter("admin", "Secret@237"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessageContaining("verrouille");
    }

    @Test
    void refuseUnCompteInactif() {
        utilisateurs.enregistrer(utilisateur(false, 0, null));

        assertThatThrownBy(() -> service.connecter("admin", "Secret@237"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");
    }

    @Test
    void refuseUnLoginInconnu() {
        assertThatThrownBy(() -> service.connecter("inconnu", "Secret@237"))
                .isInstanceOf(AuthentificationException.class)
                .hasMessage("Identifiants invalides.");
    }

    private Utilisateur utilisateur(boolean actif, int tentatives, @Nullable LocalDateTime verrou) {
        return new Utilisateur(
                1L,
                "admin",
                hasher.hacher("Secret@237"),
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
    }
}

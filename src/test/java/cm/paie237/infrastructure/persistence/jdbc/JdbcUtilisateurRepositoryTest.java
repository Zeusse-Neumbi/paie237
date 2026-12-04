package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;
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
    void retrouveUnIdentifiantOuUnLoginAbsentSansErreur() {
        assertThat(repository.findById(404L)).isEmpty();
        assertThat(repository.findByLogin("absent")).isEmpty();
        assertThat(repository.findAll()).isEmpty();
    }
}

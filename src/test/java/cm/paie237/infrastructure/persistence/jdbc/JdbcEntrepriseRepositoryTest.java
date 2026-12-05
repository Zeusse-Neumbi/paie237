package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.Entreprise;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration SQLite du port {@link cm.paie237.domain.repository.EntrepriseRepository}. */
class JdbcEntrepriseRepositoryTest {

    @TempDir
    Path dossier;

    @Test
    void chargeLEntrepriseInitiale() {
        Database database = new Database(dossier.resolve("entreprise.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        Optional<Entreprise> entreprise = new JdbcEntrepriseRepository(database).charger();

        assertThat(entreprise).hasValueSatisfying(valeur -> {
            assertThat(valeur.nom()).isEqualTo("PAIE 237 SARL");
            assertThat(valeur.ville()).isEqualTo("Douala");
            assertThat(valeur.numCnps()).isEqualTo("CNPS-ENT-001");
        });
    }

    @Test
    void retourneVideQuandAucuneEntrepriseNEstConfiguree() {
        Database database = new Database(dossier.resolve("vide.db"));
        database.initialiser();

        assertThat(new JdbcEntrepriseRepository(database).charger()).isEmpty();
    }
}

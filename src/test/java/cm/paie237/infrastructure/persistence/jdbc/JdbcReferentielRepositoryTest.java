package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.calculation.ParametrePaie;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.calculation.TrancheIRPP;
import cm.paie237.domain.calculation.VersionReferentiel;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.ReferentielNonCouvertException;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test de l'adaptateur SQLite des versions du referentiel. */
class JdbcReferentielRepositoryTest {

    private static final LocalDate DATE_INITIALE = LocalDate.of(2026, 1, 1);
    private static final LocalDate DATE_NOUVELLE = LocalDate.of(2026, 12, 8);

    @TempDir
    Path dossier;

    private Database database;
    private JdbcReferentielRepository repository;

    @BeforeEach
    void initialiser() {
        database = new Database(dossier.resolve("referentiel.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), null, null).initialiser();
        repository = new JdbcReferentielRepository(database);
    }

    @Test
    void listeLaVersionInitialeEtSesParametresVersionnes() {
        List<VersionReferentiel> versions = repository.listerVersions();

        assertThat(versions).singleElement().satisfies(version -> {
            assertThat(version.dateDebut()).isEqualTo(DATE_INITIALE);
            assertThat(version.dateFin()).isNull();
            assertThat(version.parametres()).hasSize(5);
            assertThat(version.parametres())
                    .extracting(ParametrePaie::code)
                    .containsExactly("CNPS_PENSION", "CNPS_PF", "CNPS_AT", "CFC", "FNE");
            assertThat(version.baremeIrpp()).hasSize(4);
            assertThat(version.parametresApplication()).hasSize(5);
            assertThat(version.parametresApplication())
                    .extracting(parametre -> parametre.cle())
                    .doesNotContain("DEMO_FIXTURE_VERSION");
            assertThat(version.parametres())
                    .filteredOn(parametre -> "CNPS_PENSION".equals(parametre.code()))
                    .singleElement()
                    .satisfies(parametre -> {
                        assertThat(parametre.plafond()).isEqualByComparingTo("750000");
                        assertThat(parametre.utilisePlafond()).isTrue();
                    });
            assertThat(version.parametres())
                    .filteredOn(parametre -> "CNPS_PF".equals(parametre.code()))
                    .singleElement()
                    .satisfies(parametre -> {
                        assertThat(parametre.plafond()).isNull();
                        assertThat(parametre.utilisePlafond()).isFalse();
                    });
        });
        assertThat(repository.trouverApplicable(DATE_INITIALE)).isPresent();
        assertThat(repository.trouverApplicable(DATE_INITIALE.minusDays(1))).isEmpty();
    }

    @Test
    void creeUneVersionSansModifierLaPrecedenteEtChargeLaBonneVersionALaDate() {
        VersionReferentiel source = repository.listerVersions().getFirst();
        List<ParametrePaie> parametres = source.parametres().stream()
                .map(parametre -> "CNPS_PENSION".equals(parametre.code())
                        ? new ParametrePaie(
                                parametre.code(),
                                parametre.libelle(),
                                parametre.assiette(),
                                new BigDecimal("0.1234"),
                                parametre.tauxPatronal(),
                                parametre.plafond())
                        : parametre)
                .toList();
        List<TrancheIRPP> bareme = new ArrayList<>(source.baremeIrpp());
        TrancheIRPP premiere = bareme.getFirst();
        bareme.set(0, new TrancheIRPP(premiere.borneMin(), premiere.borneMax(), new BigDecimal("0.1111")));
        VersionReferentiel nouvelle =
                new VersionReferentiel(DATE_NOUVELLE, null, parametres, bareme, source.parametresApplication());

        repository.creerVersion(nouvelle);

        List<VersionReferentiel> versions = repository.listerVersions();
        assertThat(versions).hasSize(2);
        assertThat(versions.getFirst().dateDebut()).isEqualTo(DATE_INITIALE);
        assertThat(versions.getFirst().dateFin()).isEqualTo(DATE_NOUVELLE.minusDays(1));
        assertThat(versions.getFirst().parametres())
                .filteredOn(parametre -> "CNPS_PENSION".equals(parametre.code()))
                .singleElement()
                .extracting(ParametrePaie::tauxSalarie)
                .isEqualTo(new BigDecimal("0.042"));
        assertThat(versions.getLast().dateDebut()).isEqualTo(DATE_NOUVELLE);
        assertThat(versions.getLast().dateFin()).isNull();

        assertThat(repository.trouverApplicable(DATE_NOUVELLE.minusDays(1)))
                .get()
                .extracting(VersionReferentiel::dateDebut)
                .isEqualTo(DATE_INITIALE);
        assertThat(repository.trouverApplicable(DATE_NOUVELLE))
                .get()
                .extracting(VersionReferentiel::dateDebut)
                .isEqualTo(DATE_NOUVELLE);

        ReferentielPaie avant = repository.charger(DATE_NOUVELLE.minusDays(1));
        ReferentielPaie apres = repository.charger(DATE_NOUVELLE);
        assertThat(avant.tauxCnpsPensionSalarie()).isEqualByComparingTo("0.042");
        assertThat(apres.tauxCnpsPensionSalarie()).isEqualByComparingTo("0.1234");
        assertThat(apres.baremeIrpp()).hasSize(4);
        assertThat(apres.baremeIrpp().getFirst().taux()).isEqualByComparingTo("0.1111");

        assertThat(compter("parametre_paie")).isEqualTo(10);
        assertThat(compter("bareme_irpp")).isEqualTo(8);
    }

    @Test
    void refuseDeListerUneVersionIncomplete() {
        executer("""
                INSERT INTO parametre_paie (code, libelle, assiette, taux_salarie,
                    taux_patronal, plafond, date_debut, date_fin, actif)
                VALUES ('ORPHELIN', 'Parametre orphelin', 'BRUT', 0, 0, NULL, '2027-01-01', NULL, 1)
                """);

        assertThatThrownBy(repository::listerVersions)
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("incomplete");
    }

    @Test
    void neRemplitPasLesParametresApplicatifsAvecLeMarqueurDeDemonstration() {
        executer("""
                INSERT INTO parametre_app (cle, valeur, description)
                VALUES ('DEMO_FIXTURE_VERSION', '2026.11', 'Fixture de demonstration')
                """);

        List<VersionReferentiel> versions = repository.listerVersions();

        assertThat(versions).isNotEmpty().allSatisfy(version -> {
            assertThat(version.parametresApplication()).hasSize(5);
            assertThat(version.parametresApplication())
                    .extracting(parametre -> parametre.cle())
                    .doesNotContain("DEMO_FIXTURE_VERSION");
        });
        assertThat(compter("parametre_app")).isEqualTo(6);
    }

    @Test
    void refuseUnTrouDeDateEtNeRepliePasSurLeReferentielDeReference() {
        VersionReferentiel source = repository.listerVersions().getFirst();
        repository.creerVersion(new VersionReferentiel(
                DATE_NOUVELLE, null, source.parametres(), source.baremeIrpp(), source.parametresApplication()));
        executer("UPDATE parametre_paie SET date_fin = '2026-10-07' WHERE date_debut = '2026-01-01'");
        executer("UPDATE bareme_irpp SET date_fin = '2026-10-07' WHERE date_debut = '2026-01-01'");

        assertThatThrownBy(repository::listerVersions)
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("intervalle non couvert");
        assertThatThrownBy(() -> repository.charger(LocalDate.of(2026, 11, 1)))
                .isInstanceOf(ReferentielNonCouvertException.class)
                .hasMessageContaining("ne couvre");
        assertThat(repository.charger(DATE_INITIALE).tauxCnpsPensionSalarie()).isEqualByComparingTo("0.042");
        assertThat(repository.charger(DATE_NOUVELLE).tauxCnpsPensionSalarie()).isEqualByComparingTo("0.042");
    }

    private int compter(String table) {
        return database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }

    private void executer(String sql) {
        database.avecConnexion(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
            return Objects.requireNonNull(Boolean.TRUE);
        });
    }
}

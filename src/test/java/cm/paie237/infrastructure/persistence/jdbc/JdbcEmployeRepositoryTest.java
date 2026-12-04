package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration SQLite du port {@link cm.paie237.domain.repository.EmployeRepository}. */
class JdbcEmployeRepositoryTest {

    private static final LocalDate NAISSANCE = LocalDate.of(1990, 5, 12);
    private static final LocalDate EMBAUCHE = LocalDate.of(2024, 1, 15);

    @TempDir
    Path dossier;

    private JdbcEmployeRepository repository;

    @BeforeEach
    void preparerLaBase() {
        Database database = new Database(dossier.resolve("employes.db"));
        database.initialiser();
        repository = new JdbcEmployeRepository(database);
    }

    @Test
    void enregistreLitEtMetAJourTousLesChamps() {
        Employe complet = new Employe(
                null,
                "MAT-100",
                "NGONO",
                "Marie",
                NAISSANCE,
                Sexe.F,
                "Mariee",
                2,
                "Bastos, Yaounde",
                "699 00 00 00",
                "marie.ngono@paie237.cm",
                "CNPS-100",
                "M123456789",
                "Afriland First Bank",
                "00123456789",
                EMBAUCHE,
                StatutEmploye.ACTIF,
                false);

        Employe cree = repository.save(complet);
        long id = identifiant(cree);

        assertThat(cree.id()).isEqualTo(id);
        assertThat(repository.findById(id)).contains(cree);
        assertThat(repository.findByMatricule("MAT-100")).contains(cree);

        Employe modifie = new Employe(
                id,
                "MAT-100",
                "NGONO",
                "Marie-Claire",
                NAISSANCE,
                Sexe.F,
                "Divorcee",
                3,
                "Odza, Yaounde",
                "677 00 00 00",
                "marie.claire@paie237.cm",
                "CNPS-100",
                "M987654321",
                "Ecobank",
                "00987654321",
                EMBAUCHE,
                StatutEmploye.SUSPENDU,
                false);

        assertThat(repository.save(modifie)).isEqualTo(modifie);
        assertThat(repository.findById(id)).contains(modifie);
        assertThat(repository.findAll()).containsExactly(modifie);
    }

    @Test
    @SuppressWarnings("NullAway")
    void conserveLesChampsNullables() {
        Employe minimal = new Employe(
                null, "MAT-200", "MBALLA", "Jean", null, null, null, 0, null, null, null, null, null, null, null,
                EMBAUCHE, null, false);

        long id = identifiant(repository.save(minimal));
        Employe lu = repository.findById(id).orElseThrow();

        assertThat(lu.dateNaissance()).isNull();
        assertThat(lu.sexe()).isNull();
        assertThat(lu.situationFamiliale()).isNull();
        assertThat(lu.nombreEnfants()).isZero();
        assertThat(lu.adresse()).isNull();
        assertThat(lu.telephone()).isNull();
        assertThat(lu.email()).isNull();
        assertThat(lu.numCnps()).isNull();
        assertThat(lu.numContribuable()).isNull();
        assertThat(lu.banque()).isNull();
        assertThat(lu.numCompte()).isNull();
        assertThat(lu.statut()).isEqualTo(StatutEmploye.ACTIF);
        assertThat(lu.archive()).isFalse();
    }

    @Test
    void rechercheSansTenirCompteDeLaCasse() {
        repository.save(employe("MAT-100", "NGONO", "Marie"));
        repository.save(employe("MAT-200", "MBALLA", "Jean"));

        assertThat(repository.rechercher("ngono"))
                .extracting(Employe::matricule)
                .containsExactly("MAT-100");
        assertThat(repository.rechercher("MARIE"))
                .extracting(Employe::matricule)
                .containsExactly("MAT-100");
        assertThat(repository.rechercher("mat-2"))
                .extracting(Employe::matricule)
                .containsExactly("MAT-200");
    }

    @Test
    void rechercheEstProtegeeContreLesInjectionsEtLesJokers() {
        repository.save(employe("MAT-100", "NGONO", "Marie"));

        assertThat(repository.rechercher("' OR 1=1 --")).isEmpty();
        assertThat(repository.rechercher("%")).isEmpty();
        assertThat(repository.rechercher("_")).isEmpty();
    }

    @Test
    void archivageExclutDesActifsMaisConserveLHistorique() {
        Employe aArchiver = repository.save(employe("MAT-100", "NGONO", "Marie"));
        repository.save(employe("MAT-200", "MBALLA", "Jean"));
        long id = identifiant(aArchiver);

        repository.archiver(id);

        assertThat(repository.findActifs()).extracting(Employe::matricule).containsExactly("MAT-200");
        assertThat(repository.rechercher("NGONO")).isEmpty();
        assertThat(repository.findAll()).extracting(Employe::matricule).containsExactly("MAT-100", "MAT-200");

        Employe archive = repository.findById(id).orElseThrow();
        assertThat(archive.archive()).isTrue();
        assertThat(archive.statut()).isEqualTo(StatutEmploye.SORTI);
        assertThat(archive.estActif()).isFalse();
        assertThat(repository.findByMatricule("MAT-100")).contains(archive);
    }

    @Test
    void refuseDeMettreAJourOuDArchiverUnIdentifiantInconnu() {
        Employe inconnu = employe("MAT-999", "INCONNU", "Test").avecId(999L);

        assertThatThrownBy(() -> repository.save(inconnu))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("999");
        assertThatThrownBy(() -> repository.archiver(999L))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("999");
        assertThat(repository.findById(999L)).isEmpty();
    }

    @Test
    void retrouveUnMatriculeEtUnIdentifiantAbsentsSansErreur() {
        assertThat(repository.findByMatricule("MAT-404")).isEmpty();
        assertThat(repository.findById(404L)).isEmpty();
    }

    private static Employe employe(String matricule, String nom, String prenom) {
        return new Employe(
                null,
                matricule,
                nom,
                prenom,
                NAISSANCE,
                Sexe.F,
                "Celibataire",
                1,
                "Yaounde",
                "699 00 00 00",
                "employe@paie237.cm",
                "CNPS-TEST",
                "M000000000",
                "Banque Test",
                "00000000000",
                EMBAUCHE,
                StatutEmploye.ACTIF,
                false);
    }

    private static long identifiant(Employe employe) {
        return Objects.requireNonNull(employe.id(), "Identifiant employe manquant.");
    }
}

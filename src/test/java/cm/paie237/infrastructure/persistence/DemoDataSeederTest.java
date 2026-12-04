package cm.paie237.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.calculation.BulletinCalcule;
import cm.paie237.domain.calculation.ContextePaie;
import cm.paie237.domain.calculation.LigneCalculee;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie la composition, la coherence et l'idempotence de la fixture de demonstration. */
class DemoDataSeederTest {

    @TempDir
    Path dossier;

    @Test
    void creeQuaranteDeuxEmployesSixPeriodesEtLesBulletinsDuMoteur() {
        Database database = preparer("fixture.db");
        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "SELECT COUNT(*) FROM employe WHERE statut = 'ACTIF' AND archive = 0"))
                .isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
        assertThat(compter(database, "SELECT COUNT(*) FROM employe WHERE statut = 'SUSPENDU'"))
                .isEqualTo(3);
        assertThat(compter(database, "SELECT COUNT(*) FROM employe WHERE archive = 1"))
                .isZero();
        assertThat(compter(database, "SELECT COUNT(*) FROM contrat WHERE actif = 1"))
                .isEqualTo(DemoDataSeeder.NOMBRE_CONTRATS_ACTIFS);
        assertThat(compter(database, "SELECT COUNT(*) FROM contrat WHERE actif = 0"))
                .isEqualTo(10);
        assertThat(compter(database, "SELECT COUNT(*) FROM periode_paie")).isEqualTo(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(compter(database, "SELECT COUNT(*) FROM element_paie")).isEqualTo(10);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin WHERE brut <= 0 OR net <= 0"))
                .isZero();

        List<PeriodePaie> periodes = new JdbcPeriodePaieRepository(database).findAll();
        assertThat(periodes).hasSize(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(periodes)
                .extracting(periode -> YearMonth.of(periode.annee(), periode.mois()))
                .containsExactlyInAnyOrder(
                        YearMonth.of(2026, 6),
                        YearMonth.of(2026, 7),
                        YearMonth.of(2026, 8),
                        YearMonth.of(2026, 9),
                        YearMonth.of(2026, 10),
                        YearMonth.of(2026, 11));
        assertThat(periodes)
                .filteredOn(periode -> periode.mois() <= 8)
                .allMatch(periode -> periode.statut() == StatutPeriode.CLOTUREE);
        assertThat(periodes)
                .filteredOn(periode -> periode.mois() >= 9 && periode.mois() <= 10)
                .allMatch(periode -> periode.statut() == StatutPeriode.VALIDEE);
        assertThat(periodes)
                .filteredOn(periode -> periode.mois() == 11)
                .allMatch(periode -> periode.statut() == StatutPeriode.CALCULEE);

        JdbcBulletinRepository bulletins = new JdbcBulletinRepository(database);
        for (PeriodePaie periode : periodes) {
            long periodeId = Objects.requireNonNull(periode.id(), "Periode sans identifiant");
            List<Bulletin> bulletinsPeriode = bulletins.findByPeriode(periodeId);
            assertThat(bulletinsPeriode).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(bulletinsPeriode).allSatisfy(bulletin -> {
                assertThat(bulletin.net()).isPositive();
                assertThat(bulletin.coutEmployeur()).isGreaterThan(bulletin.net());
                assertThat(bulletin.lignes()).isNotEmpty();
            });
        }
    }

    @Test
    void fournitLesDonneesDAlertesAttendues() {
        Database database = preparer("alertes.db");
        new DemoDataSeeder(database).initialiser();

        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        JdbcContratRepository contrats = new JdbcContratRepository(database);

        Employe sousSmig = employes.findByMatricule("MAT-0007").orElseThrow();
        Contrat contratSousSmig = contrats.findActif(Objects.requireNonNull(sousSmig.id(), "Identifiant employe"))
                .orElseThrow();
        assertThat(contratSousSmig.salaireBase()).isEqualByComparingTo("35000");

        assertThat(employes.findByMatricule("MAT-0010").orElseThrow().numCnps()).isNull();
        assertThat(employes.findByMatricule("MAT-0017").orElseThrow().banque()).isNull();

        long cddActifsBientotTermines = employes.findAll().stream()
                .filter(Employe::estActif)
                .map(employe -> contrats.findActif(Objects.requireNonNull(employe.id(), "Identifiant employe")))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(contrat -> contrat.type() == TypeContrat.CDD)
                .filter(contrat -> contrat.dateFin() != null)
                .filter(contrat -> !Objects.requireNonNull(contrat.dateFin()).isBefore(DemoDataSeeder.DATE_REFERENCE))
                .filter(contrat ->
                        !Objects.requireNonNull(contrat.dateFin()).isAfter(DemoDataSeeder.DATE_REFERENCE.plusDays(30)))
                .count();
        assertThat(cddActifsBientotTermines)
                .as("Au moins un CDD actif se termine dans les 30 jours suivant la date de reference")
                .isPositive();

        long employesAvecContratActif = employes.findAll().stream()
                .filter(employe -> contrats.findActif(Objects.requireNonNull(employe.id(), "Identifiant employe"))
                        .isPresent())
                .count();
        assertThat(employesAvecContratActif).isEqualTo(DemoDataSeeder.NOMBRE_CONTRATS_ACTIFS);
    }

    @Test
    void contientLesDouzeNomsDeLaMaquette() {
        Database database = preparer("noms.db");
        new DemoDataSeeder(database).initialiser();

        assertThat(new JdbcEmployeRepository(database).findAll())
                .extracting(Employe::nomComplet)
                .contains(
                        "NKOU Paul",
                        "ABENA Alice",
                        "TCHOUMI Brice",
                        "MBALLA Carole",
                        "FOTSO Daniel",
                        "NGO Estelle",
                        "MBARGA Jean",
                        "ATANGANA Sylvie",
                        "KAMGA Andre",
                        "EWONDO Beatrice",
                        "ETOA Christian",
                        "MVONDO Diane");
    }

    @Test
    void estIdempotentEtNeDupliquePasLesBulletins() {
        Database database = preparer("idempotent.db");
        DemoDataSeeder seeder = new DemoDataSeeder(database);
        seeder.initialiser();

        List<Long> identifiantsBulletins = identifiantsBulletins(database);
        BigDecimal netNovembre = totalNet(database, 2026, 11);

        seeder.initialiser();
        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "SELECT COUNT(*) FROM contrat")).isEqualTo(52);
        assertThat(compter(database, "SELECT COUNT(*) FROM periode_paie")).isEqualTo(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(compter(database, "SELECT COUNT(*) FROM element_paie")).isEqualTo(10);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
        assertThat(identifiantsBulletins(database)).containsExactlyElementsOf(identifiantsBulletins);
        assertThat(totalNet(database, 2026, 11)).isEqualByComparingTo(netNovembre);
        assertThat(compter(database, "SELECT COUNT(*) FROM parametre_app WHERE cle = 'DEMO_FIXTURE_VERSION'"))
                .isEqualTo(1);
    }

    @Test
    void metAJourUneFixtureDemoMarqueeParUneAncienneVersion() {
        Database database = preparer("maj-version.db");
        DemoDataSeeder seeder = new DemoDataSeeder(database);
        seeder.initialiser();
        modifierMarqueur(database, "2025.01");

        seeder.initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
        assertThat(lireMarqueur(database)).isEqualTo(DemoDataSeeder.VERSION_FIXTURE);
    }

    @Test
    void neReinitialisePasUneBaseDemoQuiContientUnEmployeReel() {
        Database database = preparer("demo-extra.db");
        DemoDataSeeder seeder = new DemoDataSeeder(database);
        seeder.initialiser();

        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        Employe reel = employes.save(employe("REEL-999", "DUPONT", "Jeanne"));
        new JdbcContratRepository(database)
                .save(new Contrat(
                        null,
                        Objects.requireNonNull(reel.id(), "Identifiant employe"),
                        TypeContrat.CDI,
                        LocalDate.of(2024, 1, 15),
                        null,
                        new BigDecimal("400000"),
                        "Comptable",
                        "Comptabilite",
                        null,
                        true));
        modifierMarqueur(database, "2025.01");
        int bulletinsAvant = compter(database, "SELECT COUNT(*) FROM bulletin");

        seeder.initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(43);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isEqualTo(bulletinsAvant);
        assertThat(employes.findByMatricule("REEL-999")).isPresent();
        assertThat(lireMarqueur(database)).isEqualTo("2025.01");
    }

    @Test
    void remplaceUneAncienneFixtureDeTroisEmployes() {
        Database database = preparer("legacy.db");
        insererAncienneFixture(database);
        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(3);

        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES);
        assertThat(compter(database, "SELECT COUNT(*) FROM employe WHERE matricule = 'MAT-001'"))
                .isZero();
        assertThat(new JdbcEmployeRepository(database).findByMatricule("MAT-0001"))
                .isPresent();
        assertThat(compter(database, "SELECT COUNT(*) FROM periode_paie")).isEqualTo(DemoDataSeeder.NOMBRE_PERIODES);
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isEqualTo(DemoDataSeeder.NOMBRE_BULLETINS);
    }

    @Test
    void neModifiePasUneBaseSansMarqueurDeDemonstration() {
        Database database = preparer("reelle.db");
        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        Employe employe = employes.save(employe("REEL-001", "DUPONT", "Jean"));
        new JdbcContratRepository(database)
                .save(new Contrat(
                        null,
                        Objects.requireNonNull(employe.id(), "Identifiant employe"),
                        TypeContrat.CDI,
                        LocalDate.of(2024, 1, 15),
                        null,
                        new BigDecimal("400000"),
                        "Comptable",
                        "Comptabilite",
                        null,
                        true));

        new DemoDataSeeder(database).initialiser();

        assertThat(compter(database, "SELECT COUNT(*) FROM employe")).isEqualTo(1);
        assertThat(compter(database, "SELECT COUNT(*) FROM periode_paie")).isZero();
        assertThat(compter(database, "SELECT COUNT(*) FROM bulletin")).isZero();
        assertThat(compter(database, "SELECT COUNT(*) FROM parametre_app WHERE cle = 'DEMO_FIXTURE_VERSION'"))
                .isZero();
        assertThat(employes.findByMatricule("REEL-001")).isPresent();
    }

    @Test
    void recalculeTroisBulletinsAvecLeMoteurSansTotalEnDur() {
        Database database = preparer("recalcul.db");
        new DemoDataSeeder(database).initialiser();

        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        JdbcContratRepository contrats = new JdbcContratRepository(database);
        JdbcElementPaieRepository elements = new JdbcElementPaieRepository(database);
        JdbcBulletinRepository bulletins = new JdbcBulletinRepository(database);
        JdbcPeriodePaieRepository periodes = new JdbcPeriodePaieRepository(database);
        PeriodePaie novembre = periodes.findByAnneeMois(2026, 11).orElseThrow();
        long periodeId = Objects.requireNonNull(novembre.id(), "Periode sans identifiant");
        ReferentielPaie referentiel = new JdbcReferentielRepository(database).charger(novembre.dateFin());
        MoteurPaieStandard moteur = new MoteurPaieStandard();

        for (String matricule : List.of("MAT-0042", "MAT-0007", "MAT-0010")) {
            Employe employe = employes.findByMatricule(matricule).orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe");
            Contrat contrat =
                    contrats.findEnVigueurPour(employeId, novembre.dateFin()).orElseThrow();
            List<ElementPaie> elementsNovembre = elements.findByEmployeEtPeriode(employeId, periodeId);
            BulletinCalcule recalcule =
                    moteur.calculer(new ContextePaie(employe, contrat, novembre, elementsNovembre, referentiel));
            Bulletin enregistre =
                    bulletins.findByEmployeEtPeriode(employeId, periodeId).orElseThrow();

            assertThat(enregistre.brut()).isEqualByComparingTo(recalcule.brut());
            assertThat(enregistre.cotisationsSalarie()).isEqualByComparingTo(recalcule.cotisationsSalarie());
            assertThat(enregistre.cfcSalarie()).isEqualByComparingTo(recalcule.cfcSalarie());
            assertThat(enregistre.irpp()).isEqualByComparingTo(recalcule.irpp());
            assertThat(enregistre.cac()).isEqualByComparingTo(recalcule.cac());
            assertThat(enregistre.autresRetenues())
                    .isEqualByComparingTo(recalcule.autresRetenues().add(recalcule.avances()));
            assertThat(enregistre.net()).isEqualByComparingTo(recalcule.netAPayer());
            assertThat(enregistre.cotisationsPatronales()).isEqualByComparingTo(recalcule.cotisationsPatronales());
            assertThat(enregistre.coutEmployeur()).isEqualByComparingTo(recalcule.coutEmployeur());
            assertThat(enregistre.net()).isPositive();

            List<LigneCalculee> lignesCalculees = recalcule.lignes().stream()
                    .filter(ligne -> ligne.sens() != SensLigne.INFORMATION)
                    .toList();
            assertThat(enregistre.lignes()).hasSameSizeAs(lignesCalculees);
            for (int index = 0; index < lignesCalculees.size(); index++) {
                LigneCalculee calculee = lignesCalculees.get(index);
                LigneBulletin figee = enregistre.lignes().get(index);
                assertThat(figee.codeRubrique()).isEqualTo(calculee.code());
                assertThat(figee.montant()).isEqualByComparingTo(calculee.montant());
                BigDecimal baseAttendue = calculee.base() == null ? BigDecimal.ZERO : calculee.base();
                assertThat(figee.base()).isEqualByComparingTo(baseAttendue);
                @Nullable BigDecimal tauxAttendu = calculee.taux();
                if (tauxAttendu == null) {
                    assertThat(figee.taux()).isNull();
                } else {
                    assertThat(figee.taux()).isEqualByComparingTo(tauxAttendu);
                }
                assertThat(figee.sens()).isEqualTo(calculee.sens());
                assertThat(figee.ordre()).isEqualTo(calculee.ordre());
            }
        }
    }

    private Database preparer(String nomFichier) {
        Database database = new Database(dossier.resolve(nomFichier));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4)).initialiser();
        return database;
    }

    private static void insererAncienneFixture(Database database) {
        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        JdbcContratRepository contrats = new JdbcContratRepository(database);
        long premier = Objects.requireNonNull(
                employes.save(employe("MAT-001", "NGONO", "Marie")).id(), "Identifiant employe");
        long deuxieme = Objects.requireNonNull(
                employes.save(employe("MAT-002", "MBALLA", "Jean")).id(), "Identifiant employe");
        long troisieme = Objects.requireNonNull(
                employes.save(employe("MAT-003", "FOTSO", "Alice")).id(), "Identifiant employe");
        contrats.save(contrat(premier, "300000"));
        contrats.save(contrat(deuxieme, "900000"));
        contrats.save(contrat(troisieme, "450000"));
        new JdbcPeriodePaieRepository(database)
                .save(new PeriodePaie(
                        null,
                        2026,
                        11,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30),
                        StatutPeriode.BROUILLON));
    }

    private static Employe employe(String matricule, String nom, String prenom) {
        return new Employe(
                null,
                matricule,
                nom,
                prenom,
                null,
                null,
                null,
                0,
                null,
                null,
                null,
                "CNPS-" + matricule,
                null,
                null,
                null,
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false);
    }

    private static Contrat contrat(long employeId, String salaire) {
        return new Contrat(
                null,
                employeId,
                TypeContrat.CDI,
                LocalDate.of(2024, 1, 15),
                null,
                new BigDecimal(salaire),
                "Comptable",
                "Comptabilite",
                null,
                true);
    }

    private static int compter(Database database, String requete) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(requete);
                    ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }

    private static String lireMarqueur(Database database) {
        return database.avecConnexion(connection -> {
            String sql = """
                    SELECT COALESCE(
                        (SELECT valeur FROM parametre_app WHERE cle = 'DEMO_FIXTURE_VERSION'), '')
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql);
                    ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getString(1);
            }
        });
    }

    private static void modifierMarqueur(Database database, String valeur) {
        database.enTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE parametre_app SET valeur = ? WHERE cle = 'DEMO_FIXTURE_VERSION'")) {
                statement.setString(1, valeur);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private static List<Long> identifiantsBulletins(Database database) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM bulletin ORDER BY id");
                    ResultSet resultSet = statement.executeQuery()) {
                List<Long> identifiants = new ArrayList<>();
                while (resultSet.next()) {
                    identifiants.add(resultSet.getLong(1));
                }
                return identifiants;
            }
        });
    }

    private static BigDecimal totalNet(Database database, int annee, int mois) {
        return database.avecConnexion(connection -> {
            String sql = """
                    SELECT COALESCE(SUM(b.net), 0)
                    FROM bulletin b
                    JOIN periode_paie p ON p.id = b.periode_id
                    WHERE p.annee = ? AND p.mois = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, annee);
                statement.setInt(2, mois);
                try (ResultSet resultSet = statement.executeQuery()) {
                    resultSet.next();
                    return resultSet.getBigDecimal(1);
                }
            }
        });
    }
}

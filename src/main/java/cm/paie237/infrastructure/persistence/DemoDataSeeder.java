package cm.paie237.infrastructure.persistence;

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
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.ReferentielRepository;
import cm.paie237.domain.repository.RubriqueRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcRubriqueRepository;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fixture de demonstration deterministe : 42 employes, 42 contrats actifs, six periodes
 * de juin a novembre 2026 et les bulletins calcules par {@link MoteurPaieStandard}.
 *
 * <p>Le seeder ne code aucun net ni aucun cout : chaque bulletin est produit par le
 * moteur avec le referentiel charge a la date de fin de la periode. La date de reference
 * est figee au 30 novembre 2026 pour que la fixture et les tests ne dependent pas de
 * l'horloge systeme.</p>
 *
 * <p>L'idempotence repose sur le marqueur {@code DEMO_FIXTURE_VERSION} de
 * {@code parametre_app}. Une base deja marquee n'est jamais dupliquee. Une ancienne
 * fixture de trois employes (matricules et noms historiques) est reinitialisee. Toute
 * base qui contient un employe hors fixture, marquee ou non, n'est jamais modifiee :
 * les donnees reelles ne sont pas supprimees par une montee de version de la demo.</p>
 */
public final class DemoDataSeeder {

    /** Nombre d'employes de la fixture. */
    public static final int NOMBRE_EMPLOYES = 42;

    /** Nombre de contrats actifs : un contrat courant par employe. */
    public static final int NOMBRE_CONTRATS_ACTIFS = 42;

    /** Nombre d'employes payes chaque mois (les trois suspendus sont exclus). */
    public static final int NOMBRE_EMPLOYES_ACTIFS = 39;

    /** Nombre de periodes mensuelles de la fixture. */
    public static final int NOMBRE_PERIODES = 6;

    /** Nombre total de bulletins calcules : 39 employes actifs x 6 mois. */
    public static final int NOMBRE_BULLETINS = NOMBRE_EMPLOYES_ACTIFS * NOMBRE_PERIODES;

    /** Date de reference de la fixture, independante de l'horloge systeme. */
    public static final LocalDate DATE_REFERENCE = LocalDate.of(2026, 11, 30);

    /** Premier mois de la fixture. */
    public static final YearMonth PREMIERE_PERIODE = YearMonth.of(2026, 6);

    /** Version du contrat de fixture, stockee dans {@code parametre_app}. */
    static final String VERSION_FIXTURE = "2026.11";

    private static final String CLE_VERSION = "DEMO_FIXTURE_VERSION";
    private static final String VERSION_EN_COURS = "EN_COURS:" + VERSION_FIXTURE;
    private static final Logger LOG = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final Set<String> SUSPENDUS = Set.of("MAT-0031", "MAT-0036", "MAT-0029");
    private static final Set<String> SANS_CNPS = Set.of("MAT-0010");
    private static final Set<String> SANS_BANQUE = Set.of("MAT-0017");
    private static final List<String> BANQUES =
            List.of("Afriland First Bank", "BICEC", "SGC", "Ecobank", "UBA", "CCA Bank", "Standard Chartered");
    private static final List<String> ADRESSES =
            List.of("Bonapriso", "Bonanjo", "Akwa", "Deido", "Makepe", "Bonamoussadi", "Logpom", "Ndokoti", "Bepanda");

    private static final List<Profil> PROFILS = List.of(
            profil("MAT-0042", "NKOU", "Paul", Sexe.M, "Atelier", "Chef d'atelier", "2021-03-15", 450000),
            profil(
                    "MAT-0017",
                    "ABENA",
                    "Alice",
                    Sexe.F,
                    "Administration",
                    "Responsable administrative",
                    "2016-09-01",
                    620000),
            profil("MAT-0031", "TCHOUMI", "Brice", Sexe.M, "Logistique", "Magasinier", "2024-02-12", 380000),
            profil("MAT-0004", "MBALLA", "Carole", Sexe.F, "Comptabilite", "Comptable", "2019-06-03", 520000),
            profil("MAT-0005", "FOTSO", "Daniel", Sexe.M, "Direction", "Directeur financier", "2015-01-19", 600000),
            profil(
                    "MAT-0006",
                    "NGO",
                    "Estelle",
                    Sexe.F,
                    "Ressources humaines",
                    "Chargee de paie",
                    "2023-04-10",
                    320000),
            profil("MAT-0007", "MBARGA", "Jean", Sexe.M, "Atelier", "Agent d'entretien", "2025-11-03", 35000),
            profil("MAT-0008", "ATANGANA", "Sylvie", Sexe.F, "Commercial", "Commerciale", "2022-07-18", 290000),
            profil(
                    "MAT-0009",
                    "KAMGA",
                    "Andre",
                    Sexe.M,
                    "Informatique",
                    "Administrateur systemes",
                    "2020-10-05",
                    480000),
            profil(
                    "MAT-0010",
                    "EWONDO",
                    "Beatrice",
                    Sexe.F,
                    "Comptabilite",
                    "Assistante comptable",
                    "2018-03-12",
                    450000),
            profil("MAT-0011", "ETOA", "Christian", Sexe.M, "Production", "Operateur", "2019-11-25", 400000),
            profil(
                    "MAT-0012",
                    "MVONDO",
                    "Diane",
                    Sexe.F,
                    "Ressources humaines",
                    "Responsable RH",
                    "2017-05-22",
                    550000),
            profil("MAT-0001", "NDZANA", "Alain", Sexe.M, "Atelier", "Menuisier", "2021-08-16", 300000),
            profil("MAT-0002", "ONANA", "Chantal", Sexe.F, "Administration", "Secretaire", "2023-01-09", 280000),
            profil("MAT-0003", "NJOYA", "Didier", Sexe.M, "Logistique", "Chauffeur", "2022-11-14", 320000),
            profil("MAT-0013", "TCHOUA", "Emilienne", Sexe.F, "Production", "Couturiere", "2020-02-24", 310000),
            profil("MAT-0014", "ESSOMBA", "Franck", Sexe.M, "Commercial", "Commercial", "2024-05-06", 360000),
            profil(
                    "MAT-0015",
                    "NGO BIYOG",
                    "Ghislaine",
                    Sexe.F,
                    "Maintenance",
                    "Agent de maintenance",
                    "2018-09-17",
                    420000),
            profil("MAT-0016", "MVONDO", "Herve", Sexe.M, "Informatique", "Developpeur", "2021-12-01", 390000),
            profil(
                    "MAT-0018",
                    "TCHOUMI",
                    "Irene",
                    Sexe.F,
                    "Administration",
                    "Assistante de direction",
                    "2023-08-28",
                    270000),
            profil("MAT-0019", "NDJOCK", "Jacques", Sexe.M, "Atelier", "Ebeniste", "2019-04-15", 340000),
            profil(
                    "MAT-0020",
                    "NGO NLEND",
                    "Laetitia",
                    Sexe.F,
                    "Commercial",
                    "Chargee de clientele",
                    "2024-09-02",
                    300000),
            profil("MAT-0021", "ETOUNDI", "Marcel", Sexe.M, "Production", "Chef d'equipe", "2017-10-09", 500000),
            profil(
                    "MAT-0022",
                    "ATEBA",
                    "Nadine",
                    Sexe.F,
                    "Comptabilite",
                    "Comptable fournisseurs",
                    "2023-02-20",
                    310000),
            profil(
                    "MAT-0023",
                    "BESSALA",
                    "Olivier",
                    Sexe.M,
                    "Logistique",
                    "Responsable logistique",
                    "2016-06-13",
                    450000),
            profil(
                    "MAT-0024",
                    "NGO BASSONG",
                    "Patricia",
                    Sexe.F,
                    "Ressources humaines",
                    "Gestionnaire de formation",
                    "2020-07-27",
                    410000),
            profil("MAT-0025", "MBIDA", "Quentin", Sexe.M, "Atelier", "Apprenti", "2025-09-01", 260000),
            profil(
                    "MAT-0026",
                    "NGO MEYE",
                    "Rachel",
                    Sexe.F,
                    "Administration",
                    "Chargee de dossier",
                    "2021-05-11",
                    330000),
            profil("MAT-0027", "EYENGA", "Samuel", Sexe.M, "Production", "Operateur", "2018-12-03", 380000),
            profil("MAT-0028", "NANA", "Thierry", Sexe.M, "Commercial", "Representant", "2022-03-21", 370000),
            profil("MAT-0029", "KENGNE", "Ursule", Sexe.F, "Comptabilite", "Aide-comptable", "2024-01-08", 290000),
            profil("MAT-0030", "NGUEMA", "Victor", Sexe.M, "Informatique", "Technicien support", "2020-11-30", 460000),
            profil("MAT-0032", "MANGA", "Winnie", Sexe.F, "Administration", "Stagiaire", "2026-02-02", 300000),
            profil("MAT-0033", "NDOUMBE", "Xavier", Sexe.M, "Maintenance", "Electricien", "2019-07-22", 340000),
            profil(
                    "MAT-0034",
                    "TCHANA",
                    "Yvette",
                    Sexe.F,
                    "Ressources humaines",
                    "Assistante RH",
                    "2022-09-05",
                    320000),
            profil("MAT-0035", "MBA", "Zacharie", Sexe.M, "Atelier", "Stagiaire", "2026-03-02", 280000),
            profil("MAT-0036", "NGO BIKOU", "Arlette", Sexe.F, "Comptabilite", "Comptable", "2018-04-16", 360000),
            profil("MAT-0037", "TCHOUAMO", "Boris", Sexe.M, "Logistique", "Magasinier", "2021-01-25", 400000),
            profil("MAT-0038", "MBALLA", "Clarisse", Sexe.F, "Commercial", "Commerciale", "2023-06-19", 330000),
            profil("MAT-0039", "NGO MBACK", "Delphine", Sexe.F, "Administration", "Accueil", "2024-04-08", 310000),
            profil("MAT-0040", "NGUIMBOUS", "Emmanuel", Sexe.M, "Production", "Operateur", "2017-08-14", 440000),
            profil("MAT-0041", "EBODE", "Florence", Sexe.F, "Restauration", "Cuisiniere", "2020-05-04", 350000));

    /** Matricules de la fixture courante et de l'ancienne fixture de trois employes. */
    private static final Set<String> MATRICULES_DEMO = matriculesDemo();

    private static final Map<String, Augmentation> AUGMENTATIONS = Map.ofEntries(
            Map.entry("MAT-0015", new Augmentation(LocalDate.of(2026, 6, 1), 380000)),
            Map.entry("MAT-0016", new Augmentation(LocalDate.of(2026, 7, 1), 330000)),
            Map.entry("MAT-0027", new Augmentation(LocalDate.of(2026, 8, 1), 340000)),
            Map.entry("MAT-0042", new Augmentation(LocalDate.of(2026, 9, 1), 400000)),
            Map.entry("MAT-0017", new Augmentation(LocalDate.of(2026, 9, 1), 570000)),
            Map.entry("MAT-0005", new Augmentation(LocalDate.of(2026, 9, 1), 550000)),
            Map.entry("MAT-0004", new Augmentation(LocalDate.of(2026, 10, 1), 480000)),
            Map.entry("MAT-0009", new Augmentation(LocalDate.of(2026, 10, 1), 430000)),
            Map.entry("MAT-0021", new Augmentation(LocalDate.of(2026, 11, 1), 450000)),
            Map.entry("MAT-0030", new Augmentation(LocalDate.of(2026, 11, 1), 410000)));

    private static final Map<String, TypeContrat> TYPES_CONTRAT = Map.ofEntries(
            Map.entry("MAT-0031", TypeContrat.CDD),
            Map.entry("MAT-0014", TypeContrat.CDD),
            Map.entry("MAT-0002", TypeContrat.CDD),
            Map.entry("MAT-0003", TypeContrat.CDD),
            Map.entry("MAT-0022", TypeContrat.CDD),
            Map.entry("MAT-0025", TypeContrat.CDD),
            Map.entry("MAT-0032", TypeContrat.STAGE),
            Map.entry("MAT-0035", TypeContrat.STAGE));

    private static final Map<String, LocalDate> FINS_CONTRAT = Map.ofEntries(
            Map.entry("MAT-0031", LocalDate.of(2026, 12, 13)),
            Map.entry("MAT-0014", LocalDate.of(2026, 12, 22)),
            Map.entry("MAT-0002", LocalDate.of(2027, 3, 31)),
            Map.entry("MAT-0003", LocalDate.of(2027, 6, 30)),
            Map.entry("MAT-0022", LocalDate.of(2027, 1, 15)),
            Map.entry("MAT-0025", LocalDate.of(2027, 2, 28)),
            Map.entry("MAT-0032", LocalDate.of(2027, 1, 31)),
            Map.entry("MAT-0035", LocalDate.of(2026, 12, 20)));

    private static final List<SaisieVariable> VARIABLES_NOVEMBRE = List.of(
            saisie("MAT-0042", "PRIME", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("50000")),
            saisie("MAT-0017", "PRIME", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("40000")),
            saisie(
                    "MAT-0011",
                    "HEURE_SUP",
                    BigDecimal.ZERO,
                    new BigDecimal("8"),
                    new BigDecimal("1800"),
                    new BigDecimal("14400")),
            saisie("MAT-0004", "ABSENCE", BigDecimal.ZERO, new BigDecimal("2"), null, BigDecimal.ZERO),
            saisie("MAT-0005", "AVANCE", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("75000")),
            saisie("MAT-0006", "PRIME", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("30000")),
            saisie(
                    "MAT-0006",
                    "HEURE_SUP",
                    BigDecimal.ZERO,
                    new BigDecimal("10"),
                    new BigDecimal("1500"),
                    new BigDecimal("15000")),
            saisie("MAT-0007", "ABSENCE", BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ZERO),
            saisie("MAT-0010", "PRIME", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("60000")),
            saisie("MAT-0010", "AVANCE", BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("50000")));

    private final Database database;
    private final LocalDate dateReference;
    private final MoteurPaieStandard moteurPaie;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final PeriodePaieRepository periodeRepository;
    private final ElementPaieRepository elementRepository;
    private final BulletinRepository bulletinRepository;
    private final RubriqueRepository rubriqueRepository;
    private final ReferentielRepository referentielRepository;

    /** Cree le seeder avec la date de reference figee de la fixture. */
    public DemoDataSeeder(Database database) {
        this(database, DATE_REFERENCE);
    }

    DemoDataSeeder(Database database, LocalDate dateReference) {
        this.database = Objects.requireNonNull(database, "La base de donnees est obligatoire.");
        this.dateReference = Objects.requireNonNull(dateReference, "La date de reference est obligatoire.");
        LocalDate derniereFin = PREMIERE_PERIODE.plusMonths(NOMBRE_PERIODES - 1).atEndOfMonth();
        if (derniereFin.isAfter(this.dateReference)) {
            throw new IllegalArgumentException("La date de reference doit couvrir la derniere periode de la fixture.");
        }
        this.moteurPaie = new MoteurPaieStandard();
        this.employeRepository = new JdbcEmployeRepository(database);
        this.contratRepository = new JdbcContratRepository(database);
        this.periodeRepository = new JdbcPeriodePaieRepository(database);
        this.elementRepository = new JdbcElementPaieRepository(database);
        this.bulletinRepository = new JdbcBulletinRepository(database);
        this.rubriqueRepository = new JdbcRubriqueRepository(database);
        this.referentielRepository = new JdbcReferentielRepository(database);
    }

    /** Insere la fixture si necessaire, sans jamais dupliquer une base deja marquee. */
    public void initialiser() {
        Optional<String> version = lireVersionFixture();
        if (version.filter(VERSION_FIXTURE::equals).isPresent()) {
            LOG.info("Fixture de demonstration {} deja presente : aucune duplication.", VERSION_FIXTURE);
            return;
        }
        if (version.isPresent()) {
            if (!neContientQueDesEmployesDemo()) {
                LOG.warn(
                        "Fixture de demonstration {} obsolete, mais la base contient des employes hors fixture : "
                                + "aucune reinitialisation.",
                        version.get());
                return;
            }
            LOG.info("Fixture de demonstration {} obsolete : reinitialisation avant mise a jour.", version.get());
            reinitialiserDonneesDemo();
        } else if (compterEmployes() == 0) {
            LOG.info("Base vide : insertion de la fixture de demonstration.");
        } else if (estAncienneFixtureDemo()) {
            LOG.info("Ancienne fixture de trois employes detectee : reinitialisation.");
            reinitialiserDonneesDemo();
        } else {
            LOG.warn("Base non vide sans marqueur de demonstration : aucune fixture inseree.");
            return;
        }

        ecrireMarqueur(VERSION_EN_COURS);
        try {
            semer();
            ecrireMarqueur(VERSION_FIXTURE);
            LOG.info(
                    "Fixture de demonstration {} inseree : {} employes, {} contrats actifs, {} periodes, {} bulletins.",
                    VERSION_FIXTURE,
                    NOMBRE_EMPLOYES,
                    NOMBRE_CONTRATS_ACTIFS,
                    NOMBRE_PERIODES,
                    NOMBRE_BULLETINS);
        } catch (RuntimeException ex) {
            LOG.error("Insertion de la fixture interrompue : elle sera reinitialisee au prochain demarrage.", ex);
            throw ex;
        }
    }

    private void semer() {
        List<PeriodePaie> periodes = creerPeriodes();
        Map<String, Employe> employes = creerEmployes();
        creerContrats(employes);
        creerVariablesNovembre(employes, periodes.get(NOMBRE_PERIODES - 1));
        for (int index = 0; index < periodes.size(); index++) {
            PeriodePaie periode = periodes.get(index);
            calculerEtFiger(periode);
            finaliserPeriode(periode, index);
        }
    }

    private List<PeriodePaie> creerPeriodes() {
        List<PeriodePaie> periodes = new ArrayList<>(NOMBRE_PERIODES);
        for (int index = 0; index < NOMBRE_PERIODES; index++) {
            YearMonth mois = PREMIERE_PERIODE.plusMonths(index);
            periodes.add(periodeRepository.save(new PeriodePaie(
                    null,
                    mois.getYear(),
                    mois.getMonthValue(),
                    mois.atDay(1),
                    mois.atEndOfMonth(),
                    StatutPeriode.BROUILLON)));
        }
        return periodes;
    }

    private Map<String, Employe> creerEmployes() {
        Map<String, Employe> employes = new LinkedHashMap<>();
        int index = 0;
        for (Profil profil : PROFILS) {
            String banque = SANS_BANQUE.contains(profil.matricule()) ? null : BANQUES.get(index % BANQUES.size());
            String numeroCompte = banque == null ? null : String.format(Locale.ROOT, "237-%05d", 10000 + index * 137);
            Employe employe = new Employe(
                    null,
                    profil.matricule(),
                    profil.nom(),
                    profil.prenom(),
                    dateNaissance(index),
                    profil.sexe(),
                    situationFamiliale(index),
                    index % 4,
                    ADRESSES.get(index % ADRESSES.size()) + ", Douala",
                    String.format(
                            Locale.ROOT,
                            "+237 6 %02d %02d %02d %02d",
                            50 + index % 50,
                            10 + index % 90,
                            20 + index % 80,
                            30 + index % 70),
                    email(profil),
                    SANS_CNPS.contains(profil.matricule())
                            ? null
                            : String.format(Locale.ROOT, "CNPS-237-%04d", index + 1),
                    String.format(Locale.ROOT, "M%010d", 1234567890L + index * 7919L),
                    banque,
                    numeroCompte,
                    profil.embauche(),
                    SUSPENDUS.contains(profil.matricule()) ? StatutEmploye.SUSPENDU : StatutEmploye.ACTIF,
                    false);
            employes.put(profil.matricule(), employeRepository.save(employe));
            index++;
        }
        return employes;
    }

    private void creerContrats(Map<String, Employe> employes) {
        for (Profil profil : PROFILS) {
            Employe employe = Objects.requireNonNull(
                    employes.get(profil.matricule()), "Employe absent de la fixture : " + profil.matricule());
            long employeId = Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + profil.matricule());
            @Nullable Augmentation augmentation = AUGMENTATIONS.get(profil.matricule());
            if (augmentation != null) {
                contratRepository.save(new Contrat(
                        null,
                        employeId,
                        TypeContrat.CDI,
                        profil.embauche(),
                        augmentation.dateEffet().minusDays(1),
                        BigDecimal.valueOf(augmentation.ancienSalaire()),
                        profil.poste(),
                        profil.service(),
                        null,
                        false));
            }
            LocalDate debut = augmentation == null ? profil.embauche() : augmentation.dateEffet();
            TypeContrat type = TYPES_CONTRAT.getOrDefault(profil.matricule(), TypeContrat.CDI);
            contratRepository.save(new Contrat(
                    null,
                    employeId,
                    type,
                    debut,
                    FINS_CONTRAT.get(profil.matricule()),
                    BigDecimal.valueOf(profil.salaire()),
                    profil.poste(),
                    profil.service(),
                    null,
                    true));
        }
    }

    private void creerVariablesNovembre(Map<String, Employe> employes, PeriodePaie novembre) {
        long periodeId = Objects.requireNonNull(novembre.id(), "Periode de novembre sans identifiant.");
        for (SaisieVariable saisie : VARIABLES_NOVEMBRE) {
            Employe employe = Objects.requireNonNull(
                    employes.get(saisie.matricule()), "Employe absent de la fixture : " + saisie.matricule());
            Rubrique rubrique = rubriqueRepository
                    .findByCode(saisie.codeRubrique())
                    .orElseThrow(() -> new IllegalStateException("Rubrique absente : " + saisie.codeRubrique()));
            elementRepository.save(new ElementPaie(
                    null,
                    Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + saisie.matricule()),
                    periodeId,
                    rubrique,
                    1,
                    saisie.base(),
                    saisie.quantite(),
                    saisie.taux(),
                    saisie.montant()));
        }
    }

    private void calculerEtFiger(PeriodePaie periode) {
        long periodeId = Objects.requireNonNull(periode.id(), "Periode sans identifiant.");
        ReferentielPaie referentiel = referentielRepository.charger(periode.dateFin());
        List<Bulletin> bulletins = new ArrayList<>(NOMBRE_EMPLOYES_ACTIFS);
        for (Employe employe : employeRepository.findActifs()) {
            long employeId = Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + employe.matricule());
            Optional<Contrat> contrat = contratRepository.findEnVigueurPour(employeId, periode.dateFin());
            if (contrat.isEmpty()) {
                LOG.warn(
                        "Aucun contrat en vigueur pour {} en {} : employe ignore.",
                        employe.matricule(),
                        periode.libelle());
                continue;
            }
            List<ElementPaie> elements = elementRepository.findByEmployeEtPeriode(employeId, periodeId);
            BulletinCalcule calcule =
                    moteurPaie.calculer(new ContextePaie(employe, contrat.get(), periode, elements, referentiel));
            bulletins.add(versBulletin(employe, periode, calcule));
        }
        bulletinRepository.remplacerPourPeriode(periodeId, bulletins);
    }

    private void finaliserPeriode(PeriodePaie periode, int index) {
        long periodeId = Objects.requireNonNull(periode.id(), "Periode sans identifiant.");
        periodeRepository.changerStatut(periodeId, StatutPeriode.CALCULEE, null);
        if (index < NOMBRE_PERIODES - 1) {
            periodeRepository.changerStatut(periodeId, StatutPeriode.VALIDEE, null);
        }
        if (index < NOMBRE_PERIODES - 3) {
            periodeRepository.changerStatut(periodeId, StatutPeriode.CLOTUREE, null);
        }
    }

    private static Bulletin versBulletin(Employe employe, PeriodePaie periode, BulletinCalcule calcule) {
        List<LigneBulletin> lignes = calcule.lignes().stream()
                .filter(ligne -> ligne.sens() != SensLigne.INFORMATION)
                .map(DemoDataSeeder::versLigne)
                .toList();
        BigDecimal autresRetenues = calcule.autresRetenues().add(calcule.avances());
        return new Bulletin(
                null,
                Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + employe.matricule()),
                Objects.requireNonNull(periode.id(), "Periode sans identifiant."),
                String.format(Locale.ROOT, "PAIE-%04d%02d-%s", periode.annee(), periode.mois(), employe.matricule()),
                calcule.brut(),
                calcule.cotisationsSalarie(),
                calcule.cfcSalarie(),
                calcule.irpp(),
                calcule.cac(),
                autresRetenues,
                calcule.netAPayer(),
                calcule.cotisationsPatronales(),
                calcule.coutEmployeur(),
                StatutBulletin.CALCULE,
                lignes);
    }

    private static LigneBulletin versLigne(LigneCalculee ligne) {
        return new LigneBulletin(
                ligne.code(),
                ligne.libelle(),
                ligne.sens(),
                ligne.base() == null ? BigDecimal.ZERO : ligne.base(),
                ligne.taux(),
                ligne.montant(),
                ligne.ordre());
    }

    private Optional<String> lireVersionFixture() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT valeur FROM parametre_app WHERE cle = ?")) {
                statement.setString(1, CLE_VERSION);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
                }
            }
        });
    }

    private int compterEmployes() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM employe");
                    ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        });
    }

    private boolean neContientQueDesEmployesDemo() {
        return lireMatricules().stream().allMatch(MATRICULES_DEMO::contains);
    }

    private List<String> lireMatricules() {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT matricule FROM employe");
                    ResultSet resultSet = statement.executeQuery()) {
                List<String> matricules = new ArrayList<>();
                while (resultSet.next()) {
                    matricules.add(resultSet.getString(1));
                }
                return matricules;
            }
        });
    }

    private boolean estAncienneFixtureDemo() {
        if (compterEmployes() != 3) {
            return false;
        }
        String sql = """
                SELECT COUNT(*) FROM employe
                WHERE (matricule = 'MAT-001' AND nom = 'NGONO')
                   OR (matricule = 'MAT-002' AND nom = 'MBALLA')
                   OR (matricule = 'MAT-003' AND nom = 'FOTSO')
                """;
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql);
                    ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) == 3;
            }
        });
    }

    private void reinitialiserDonneesDemo() {
        database.enTransaction(connection -> {
            executer(connection, "DELETE FROM bulletin");
            executer(connection, "DELETE FROM element_paie");
            executer(connection, "DELETE FROM contrat");
            executer(connection, "DELETE FROM employe");
            executer(connection, "DELETE FROM periode_paie");
            return Boolean.TRUE;
        });
    }

    private void ecrireMarqueur(String valeur) {
        database.enTransaction(connection -> {
            String sql = """
                    INSERT INTO parametre_app (cle, valeur, description)
                    VALUES (?, ?, ?)
                    ON CONFLICT(cle) DO UPDATE SET valeur = excluded.valeur, description = excluded.description
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, CLE_VERSION);
                statement.setString(2, valeur);
                statement.setString(3, "Version de la fixture de demonstration geree par DemoDataSeeder");
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private static void executer(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    private static Profil profil(
            String matricule,
            String nom,
            String prenom,
            Sexe sexe,
            String service,
            String poste,
            String embauche,
            long salaire) {
        return new Profil(matricule, nom, prenom, sexe, service, poste, LocalDate.parse(embauche), salaire);
    }

    private static Set<String> matriculesDemo() {
        Set<String> matricules = new HashSet<>();
        PROFILS.forEach(profil -> matricules.add(profil.matricule()));
        matricules.add("MAT-001");
        matricules.add("MAT-002");
        matricules.add("MAT-003");
        return Set.copyOf(matricules);
    }

    private static SaisieVariable saisie(
            String matricule,
            String codeRubrique,
            BigDecimal base,
            BigDecimal quantite,
            @Nullable BigDecimal taux,
            BigDecimal montant) {
        return new SaisieVariable(matricule, codeRubrique, base, quantite, taux, montant);
    }

    private static LocalDate dateNaissance(int index) {
        return LocalDate.of(1975 + (index * 7) % 26, 1 + (index * 5) % 12, 1 + (index * 11) % 27);
    }

    private static String situationFamiliale(int index) {
        return switch (index % 4) {
            case 0 -> "Celibataire";
            case 1 -> "Marie";
            case 2 -> "Concubinage";
            default -> "Divorce";
        };
    }

    private static String email(Profil profil) {
        String prenom = profil.prenom().toLowerCase(Locale.ROOT);
        String nom = profil.nom().toLowerCase(Locale.ROOT).replace(" ", "");
        return prenom + "." + nom + "@ateliers-wouri.cm";
    }

    private record Profil(
            String matricule,
            String nom,
            String prenom,
            Sexe sexe,
            String service,
            String poste,
            LocalDate embauche,
            long salaire) {}

    private record Augmentation(LocalDate dateEffet, long ancienSalaire) {}

    private record SaisieVariable(
            String matricule,
            String codeRubrique,
            BigDecimal base,
            BigDecimal quantite,
            @Nullable BigDecimal taux,
            BigDecimal montant) {}
}

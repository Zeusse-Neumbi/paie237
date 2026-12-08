package cm.paie237.config;

import cm.paie237.application.service.ApercuDocumentService;
import cm.paie237.application.service.AuditService;
import cm.paie237.application.service.AuthentificationService;
import cm.paie237.application.service.BulletinDocumentService;
import cm.paie237.application.service.ConsultationAuditService;
import cm.paie237.application.service.ContratService;
import cm.paie237.application.service.ControlePaieService;
import cm.paie237.application.service.ElementPaieService;
import cm.paie237.application.service.EmployeService;
import cm.paie237.application.service.EntrepriseService;
import cm.paie237.application.service.EtatPaieDocumentService;
import cm.paie237.application.service.EtatPaieService;
import cm.paie237.application.service.PaieService;
import cm.paie237.application.service.ParametreApplicationService;
import cm.paie237.application.service.PeriodePaieService;
import cm.paie237.application.service.ReferentielPaieService;
import cm.paie237.application.service.SauvegardeService;
import cm.paie237.application.service.SessionService;
import cm.paie237.application.service.TableauBordService;
import cm.paie237.application.service.UtilisateurService;
import cm.paie237.domain.calculation.MoteurPaie;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.document.GenerateurBulletinPdf;
import cm.paie237.domain.document.GenerateurEtatPaieExcel;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.EntrepriseRepository;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.ParametreApplicationRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.RubriqueRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.MotDePasseHasher;
import cm.paie237.infrastructure.document.GenerateurBulletinPdfBox;
import cm.paie237.infrastructure.document.GenerateurEtatPaieExcelPoi;
import cm.paie237.infrastructure.document.LecteurApercuDocumentLocal;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.SauvegardeSqlite;
import cm.paie237.infrastructure.persistence.VerrouInstance;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEntrepriseRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcParametreApplicationRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcRubriqueRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.io.IOException;
import java.nio.file.Path;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Racine de composition : assemble la base SQLite, les adaptateurs et les services.
 * Aucun controleur JavaFX n'instancie directement une implementation d'infrastructure.
 */
public final class AppConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);

    private final Database database;
    private final VerrouInstance verrouInstance;
    private final AuthentificationService authentificationService;
    private final EmployeService employeService;
    private final ContratService contratService;
    private final ElementPaieService elementPaieService;
    private final PeriodePaieService periodePaieService;
    private final PaieService paieService;
    private final ControlePaieService controlePaieService;
    private final EtatPaieService etatPaieService;
    private final TableauBordService tableauBordService;
    private final EntrepriseService entrepriseService;
    private final ParametreApplicationService parametreApplicationService;
    private final ReferentielPaieService referentielPaieService;
    private final UtilisateurService utilisateurService;
    private final ConsultationAuditService consultationAuditService;
    private final BulletinDocumentService bulletinDocumentService;
    private final EtatPaieDocumentService etatPaieDocumentService;
    private final ApercuDocumentService apercuDocumentService;
    private final SauvegardeService sauvegardeService;
    private final AuditService auditService;

    private AppConfig(Database database, MotDePasseHasher hasher, VerrouInstance verrouInstance) {
        this.database = database;
        this.verrouInstance = verrouInstance;

        UtilisateurRepository utilisateurRepository = new JdbcUtilisateurRepository(database);
        EmployeRepository employeRepository = new JdbcEmployeRepository(database);
        ContratRepository contratRepository = new JdbcContratRepository(database);
        PeriodePaieRepository periodeRepository = new JdbcPeriodePaieRepository(database);
        ElementPaieRepository elementRepository = new JdbcElementPaieRepository(database);
        RubriqueRepository rubriqueRepository = new JdbcRubriqueRepository(database);
        BulletinRepository bulletinRepository = new JdbcBulletinRepository(database);
        JdbcReferentielRepository referentielRepository = new JdbcReferentielRepository(database);
        EntrepriseRepository entrepriseRepository = new JdbcEntrepriseRepository(database);
        JournalAuditRepository auditRepository = new JdbcJournalAuditRepository(database);
        ParametreApplicationRepository parametreApplicationRepository =
                new JdbcParametreApplicationRepository(database);

        this.auditService = new AuditService(auditRepository);
        SessionService sessionService = new SessionService(utilisateurRepository, auditService);
        this.authentificationService =
                new AuthentificationService(utilisateurRepository, hasher, auditService, database);
        this.employeService =
                new EmployeService(employeRepository, contratRepository, auditService, sessionService, database);
        this.contratService =
                new ContratService(contratRepository, employeRepository, auditService, sessionService, database);
        this.periodePaieService = new PeriodePaieService(periodeRepository, auditService, sessionService, database);
        this.elementPaieService = new ElementPaieService(
                elementRepository,
                rubriqueRepository,
                employeService,
                periodePaieService,
                auditService,
                sessionService,
                database);
        this.utilisateurService =
                new UtilisateurService(utilisateurRepository, hasher, auditService, database, sessionService);
        this.consultationAuditService =
                new ConsultationAuditService(auditRepository, utilisateurRepository, sessionService);
        MoteurPaie moteurPaie = new MoteurPaieStandard();
        this.paieService = new PaieService(
                periodeRepository,
                periodePaieService,
                employeRepository,
                contratRepository,
                elementRepository,
                bulletinRepository,
                referentielRepository,
                moteurPaie,
                database);
        this.controlePaieService = new ControlePaieService(
                periodeRepository,
                employeRepository,
                contratRepository,
                elementRepository,
                referentielRepository,
                parametreApplicationRepository,
                sessionService);
        this.etatPaieService = new EtatPaieService(
                periodeRepository,
                bulletinRepository,
                employeRepository,
                contratRepository,
                elementRepository,
                sessionService,
                periodePaieService,
                controlePaieService,
                auditRepository,
                utilisateurRepository);
        this.tableauBordService = new TableauBordService(
                employeRepository, contratRepository, bulletinRepository, periodeRepository, sessionService);
        this.entrepriseService = new EntrepriseService(entrepriseRepository);
        this.parametreApplicationService = new ParametreApplicationService(parametreApplicationRepository);
        this.referentielPaieService =
                new ReferentielPaieService(referentielRepository, auditService, sessionService, database);
        GenerateurBulletinPdf generateurBulletinPdf = new GenerateurBulletinPdfBox();
        this.bulletinDocumentService = new BulletinDocumentService(
                bulletinRepository,
                employeRepository,
                periodeRepository,
                entrepriseRepository,
                generateurBulletinPdf,
                auditService,
                sessionService);
        GenerateurEtatPaieExcel generateurEtatPaieExcel = new GenerateurEtatPaieExcelPoi();
        this.etatPaieDocumentService = new EtatPaieDocumentService(
                periodeRepository,
                bulletinRepository,
                employeRepository,
                entrepriseRepository,
                generateurEtatPaieExcel,
                auditService,
                sessionService);
        this.apercuDocumentService = new ApercuDocumentService(new LecteurApercuDocumentLocal(), sessionService);
        this.sauvegardeService = new SauvegardeService(
                new SauvegardeSqlite(database), utilisateurRepository, auditService, sessionService);
    }

    public static AppConfig creer() {
        return creer(AppPaths.baseDeDonnees(), demoActive());
    }

    public static AppConfig creer(Path baseDeDonnees, boolean demo) {
        return creer(baseDeDonnees, demo, null, null, false);
    }

    /**
     * Variante explicite pour le bootstrap et les tests : les mots de passe fournis ne
     * sont jamais journalises et doivent respecter la politique applicative.
     */
    public static AppConfig creer(
            Path baseDeDonnees, boolean demo, @Nullable String motDePasseAdmin, @Nullable String motDePasseComptable) {
        return creer(baseDeDonnees, demo, motDePasseAdmin, motDePasseComptable, true);
    }

    private static AppConfig creer(
            Path baseDeDonnees,
            boolean demo,
            @Nullable String motDePasseAdmin,
            @Nullable String motDePasseComptable,
            boolean explicite) {
        Path fichier = baseDeDonnees.toAbsolutePath().normalize();
        VerrouInstance verrou;
        try {
            verrou = VerrouInstance.acquerir(fichier);
        } catch (IOException ex) {
            throw new DataAccessException("Verrou d'instance indisponible pour la base " + fichier + ".", ex);
        }
        try {
            Database database = new Database(fichier);
            database.initialiser();
            MotDePasseHasher hasher = new BcryptMotDePasseHasher(BcryptMotDePasseHasher.COUT_PAR_DEFAUT);
            DatabaseSeeder seeder = explicite
                    ? new DatabaseSeeder(database, hasher, motDePasseAdmin, motDePasseComptable)
                    : new DatabaseSeeder(database, hasher);
            seeder.initialiser();
            if (demo) {
                new DemoDataSeeder(database).initialiser();
            }
            LOG.info("Base de donnees prete : {}", database.fichier());
            return new AppConfig(database, hasher, verrou);
        } catch (RuntimeException ex) {
            try {
                verrou.close();
            } catch (IOException close) {
                ex.addSuppressed(close);
            }
            throw ex;
        }
    }

    /**
     * Le jeu de demonstration est opt-in : il n'est active que si
     * {@code PAIE237_DEMO} vaut explicitement {@code true}. Une base de production
     * n'est donc jamais alimentee en donnees fictives par defaut.
     *
     * @return {@code true} uniquement si la variable d'environnement demande la demo
     */
    public static boolean demoActive() {
        return demoActivee(System.getenv("PAIE237_DEMO"));
    }

    static boolean demoActivee(@Nullable String valeur) {
        return valeur != null && Boolean.parseBoolean(valeur);
    }

    public AuthentificationService authentificationService() {
        return authentificationService;
    }

    public EmployeService employeService() {
        return employeService;
    }

    public ContratService contratService() {
        return contratService;
    }

    public ElementPaieService elementPaieService() {
        return elementPaieService;
    }

    public PeriodePaieService periodePaieService() {
        return periodePaieService;
    }

    public PaieService paieService() {
        return paieService;
    }

    public ControlePaieService controlePaieService() {
        return controlePaieService;
    }

    public EtatPaieService etatPaieService() {
        return etatPaieService;
    }

    public TableauBordService tableauBordService() {
        return tableauBordService;
    }

    public EntrepriseService entrepriseService() {
        return entrepriseService;
    }

    public ParametreApplicationService parametreApplicationService() {
        return parametreApplicationService;
    }

    public ReferentielPaieService referentielPaieService() {
        return referentielPaieService;
    }

    public UtilisateurService utilisateurService() {
        return utilisateurService;
    }

    public ConsultationAuditService consultationAuditService() {
        return consultationAuditService;
    }

    public BulletinDocumentService bulletinDocumentService() {
        return bulletinDocumentService;
    }

    public EtatPaieDocumentService etatPaieDocumentService() {
        return etatPaieDocumentService;
    }

    public ApercuDocumentService apercuDocumentService() {
        return apercuDocumentService;
    }

    public SauvegardeService sauvegardeService() {
        return sauvegardeService;
    }

    public AuditService auditService() {
        return auditService;
    }

    public Database database() {
        return database;
    }

    public void fermer() {
        database.fermer();
        try {
            verrouInstance.close();
        } catch (IOException ex) {
            LOG.warn("Fermeture du verrou d'instance impossible.", ex);
        }
    }
}

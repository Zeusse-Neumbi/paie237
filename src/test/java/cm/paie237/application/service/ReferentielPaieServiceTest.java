package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.NouvelleVersionReferentielDto;
import cm.paie237.application.dto.ParametrePaieSaisieDto;
import cm.paie237.application.dto.TrancheIRPPSaisieDto;
import cm.paie237.application.dto.VersionReferentielDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test du cas d'usage d'administration du referentiel versionne. */
class ReferentielPaieServiceTest {

    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";
    private static final LocalDate DATE_INITIALE = LocalDate.of(2026, 1, 1);
    private static final LocalDate DATE_NOUVELLE = LocalDate.of(2026, 12, 8);
    private static final LocalDate DATE_FUTURE = LocalDate.of(2027, 1, 1);
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path dossier;

    private AppConfig config;
    private Database database;
    private JdbcReferentielRepository repository;
    private JdbcJournalAuditRepository journal;
    private ReferentielPaieService service;
    private Session admin;
    private Session comptable;
    private Session expiree;

    @BeforeEach
    void initialiser() {
        config = AppConfig.creer(dossier.resolve("referentiel.db"), true, ADMIN, COMPTABLE);
        database = config.database();
        journal = new JdbcJournalAuditRepository(database);
        AuditService audit = new AuditService(journal, HORLOGE);
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        SessionService sessionService = new SessionService(utilisateurs, audit);
        repository = new JdbcReferentielRepository(database);
        service = new ReferentielPaieService(repository, audit, sessionService, database, HORLOGE);

        Utilisateur adminUtilisateur = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptableUtilisateur = utilisateurs.findByLogin("comptable").orElseThrow();
        admin = new Session(adminUtilisateur, Instant.now());
        comptable = new Session(comptableUtilisateur, Instant.now());
        expiree = new Session(
                adminUtilisateur, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));
    }

    @AfterEach
    void fermer() {
        config.fermer();
    }

    @Test
    void listeLaVersionInitialeEtTrouveLaVersionApplicableALaDate() {
        List<VersionReferentielDto> versions = service.lister(admin);

        assertThat(versions).singleElement().satisfies(version -> {
            assertThat(version.dateDebut()).isEqualTo(DATE_INITIALE);
            assertThat(version.dateFin()).isNull();
            assertThat(version.applicable()).isTrue();
            assertThat(version.future()).isFalse();
            assertThat(version.estHistorique()).isFalse();
            assertThat(version.parametres()).hasSize(5);
            assertThat(version.baremeIrpp()).hasSize(4);
            assertThat(version.parametresApplication()).hasSize(5);
        });
        assertThat(service.lister(comptable)).hasSameSizeAs(versions);
        assertThat(service.trouverApplicable(LocalDate.of(2026, 11, 30), admin).dateDebut())
                .isEqualTo(DATE_INITIALE);
        assertThatThrownBy(() -> service.trouverApplicable(DATE_INITIALE.minusDays(1), admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Aucune version");
    }

    @Test
    void creeUneNouvelleVersionSansToucherLHistoriqueEtAuditeUneSeuleFois() {
        VersionReferentielDto source = service.lister(admin).getFirst();
        NouvelleVersionReferentielDto saisie =
                dto(source, DATE_NOUVELLE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null);

        VersionReferentielDto creee = service.creerVersion(saisie, admin);

        assertThat(creee.dateDebut()).isEqualTo(DATE_NOUVELLE);
        assertThat(creee.dateFin()).isNull();
        assertThat(creee.applicable()).isTrue();
        assertThat(creee.parametres())
                .filteredOn(parametre -> "CNPS_PENSION".equals(parametre.code()))
                .singleElement()
                .extracting(parametre -> parametre.tauxSalarie())
                .isEqualTo(new BigDecimal("0.1234"));
        assertThat(creee.baremeIrpp().getFirst().taux()).isEqualTo(new BigDecimal("0.1111"));

        List<VersionReferentielDto> versions = service.lister(admin);
        assertThat(versions).extracting(VersionReferentielDto::dateDebut).containsExactly(DATE_NOUVELLE, DATE_INITIALE);
        assertThat(versions.getLast().dateFin()).isEqualTo(DATE_NOUVELLE.minusDays(1));
        assertThat(versions.getLast().parametres())
                .filteredOn(parametre -> "CNPS_PENSION".equals(parametre.code()))
                .singleElement()
                .extracting(parametre -> parametre.tauxSalarie())
                .isEqualTo(new BigDecimal("0.042"));

        ReferentielPaie avant = repository.charger(DATE_NOUVELLE.minusDays(1));
        ReferentielPaie apres = repository.charger(DATE_NOUVELLE);
        assertThat(avant.tauxCnpsPensionSalarie()).isEqualByComparingTo("0.042");
        assertThat(apres.tauxCnpsPensionSalarie()).isEqualByComparingTo("0.1234");
        assertThat(apres.baremeIrpp()).hasSize(4);

        assertThat(creations()).singleElement().satisfies(entree -> {
            assertThat(entree.entite()).isEqualTo(ReferentielPaieService.ENTITE);
            assertThat(entree.valeurAvant()).contains("01/01/2026");
            assertThat(entree.valeurApres()).contains("08/12/2026", "5 parametres", "4 tranches");
            assertThat(entree.description()).contains("bulletins figes restent inchanges");
        });
    }

    @Test
    void refuseUneDateAnterieureOuNonPosterieureALaDerniereVersion() {
        VersionReferentielDto source = service.lister(admin).getFirst();
        NouvelleVersionReferentielDto valide =
                dto(source, DATE_NOUVELLE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null);

        assertThatThrownBy(() -> service.creerVersion(
                        dto(
                                source,
                                DATE_NOUVELLE.minusDays(1),
                                new BigDecimal("0.1234"),
                                new BigDecimal("0.1111"),
                                null),
                        admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("anterieure");
        assertThat(service.lister(admin)).hasSize(1);
        assertThat(creations()).isEmpty();

        service.creerVersion(valide, admin);
        int auditsApresCreation = creations().size();
        assertThatThrownBy(() -> service.creerVersion(valide, admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("suivre");
        assertThat(service.lister(admin)).hasSize(2);
        assertThat(creations()).hasSize(auditsApresCreation);
    }

    @Test
    void refuseLesParametresEtBaremesIncoherentsSansPersisterNiAuditer() {
        VersionReferentielDto source = service.lister(admin).getFirst();
        NouvelleVersionReferentielDto valide =
                dto(source, DATE_NOUVELLE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null);
        List<ParametrePaieSaisieDto> parametres =
                new ArrayList<>(Objects.requireNonNull(valide.parametres(), "parametres"));
        List<TrancheIRPPSaisieDto> tranches = new ArrayList<>(Objects.requireNonNull(valide.baremeIrpp(), "bareme"));

        assertInvalide(new NouvelleVersionReferentielDto(null, parametres, tranches), "date d'effet");
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, List.of(), tranches), "au moins un parametre");
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, null, tranches), "au moins un parametre");

        List<ParametrePaieSaisieDto> codesManquants = new ArrayList<>(parametres);
        codesManquants.removeFirst();
        assertInvalide(
                new NouvelleVersionReferentielDto(DATE_NOUVELLE, codesManquants, tranches), "reprendre exactement");

        List<ParametrePaieSaisieDto> doublon = new ArrayList<>(parametres);
        doublon.add(parametres.getFirst());
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, doublon, tranches), "present deux fois");

        assertInvalide(
                new NouvelleVersionReferentielDto(
                        DATE_NOUVELLE, remplacerTaux(parametres, 0, new BigDecimal("-0.01")), tranches),
                "compris entre 0 et 1");
        assertInvalide(
                new NouvelleVersionReferentielDto(
                        DATE_NOUVELLE, remplacerTaux(parametres, 0, new BigDecimal("1.01")), tranches),
                "compris entre 0 et 1");
        assertInvalide(
                new NouvelleVersionReferentielDto(
                        DATE_NOUVELLE, remplacerPlafond(parametres, 0, BigDecimal.ZERO), tranches),
                "strictement positif");
        assertInvalide(
                new NouvelleVersionReferentielDto(DATE_NOUVELLE, remplacerPlafond(parametres, 0, null), tranches),
                "plafond de CNPS_PENSION est obligatoire");
        assertInvalide(
                new NouvelleVersionReferentielDto(
                        DATE_NOUVELLE, remplacerPlafond(parametres, 1, new BigDecimal("750000")), tranches),
                "n'est pas utilise");

        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, List.of()), "au moins une tranche");
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, null), "au moins une tranche");

        List<TrancheIRPPSaisieDto> premiereNonNulle = new ArrayList<>(tranches);
        premiereNonNulle.set(
                0, new TrancheIRPPSaisieDto(BigDecimal.ONE, new BigDecimal("2000000"), new BigDecimal("0.10")));
        assertInvalide(
                new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, premiereNonNulle), "commencer a zero");

        List<TrancheIRPPSaisieDto> trou = new ArrayList<>(tranches);
        trou.set(
                1,
                new TrancheIRPPSaisieDto(new BigDecimal("2000001"), new BigDecimal("3000000"), new BigDecimal("0.15")));
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, trou), "contigues");

        List<TrancheIRPPSaisieDto> derniereFermee = new ArrayList<>(tranches);
        derniereFermee.set(
                derniereFermee.size() - 1,
                new TrancheIRPPSaisieDto(new BigDecimal("5000000"), new BigDecimal("9000000"), new BigDecimal("0.35")));
        assertInvalide(
                new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, derniereFermee), "derniere tranche");

        List<TrancheIRPPSaisieDto> borneNonEntiere = new ArrayList<>(tranches);
        borneNonEntiere.set(
                0, new TrancheIRPPSaisieDto(new BigDecimal("0.5"), new BigDecimal("2000000"), new BigDecimal("0.10")));
        assertInvalide(new NouvelleVersionReferentielDto(DATE_NOUVELLE, parametres, borneNonEntiere), "montant entier");

        assertThat(service.lister(admin)).hasSize(1);
        assertThat(creations()).isEmpty();
    }

    @Test
    void refuseLaCreationParUnComptableEtAuditeLeRefusUneSeuleFois() {
        VersionReferentielDto source = service.lister(admin).getFirst();
        NouvelleVersionReferentielDto saisie =
                dto(source, DATE_NOUVELLE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null);

        assertThatThrownBy(() -> service.creerVersion(saisie, comptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");

        assertThat(service.lister(admin)).hasSize(1);
        assertThat(creations()).isEmpty();
        assertThat(refus()).singleElement().satisfies(entree -> {
            assertThat(entree.action()).isEqualTo(SessionService.ACTION_SESSION_REFUSEE);
            assertThat(entree.description()).contains("Role insuffisant");
        });
    }

    @Test
    void refuseUneSessionExpireeSansPersister() {
        assertThatThrownBy(() -> service.lister(expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThat(refus())
                .singleElement()
                .satisfies(entree -> assertThat(entree.action()).isEqualTo(SessionService.ACTION_SESSION_EXPIREE));
        assertThat(service.lister(admin)).hasSize(1);
    }

    @Test
    void conserveLesBulletinsFigesQuandUneVersionFutureEstCreee() {
        PeriodePaie periode = new JdbcPeriodePaieRepository(database)
                .findByAnneeMois(2026, 11)
                .orElseThrow();
        long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
        config.paieService().calculerPeriode(periodeId, admin);
        EtatPaieDto avant = config.paieService().etatPeriode(periodeId, admin);

        VersionReferentielDto source = service.lister(admin).getFirst();
        VersionReferentielDto creee = service.creerVersion(
                dto(source, DATE_FUTURE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null), admin);
        assertThat(creee.dateDebut()).isEqualTo(DATE_FUTURE);
        assertThat(creee.future()).isTrue();
        assertThat(creee.applicable()).isFalse();

        List<VersionReferentielDto> versions = service.lister(admin);
        assertThat(versions.getFirst().dateDebut()).isEqualTo(DATE_FUTURE);
        assertThat(versions.getFirst().future()).isTrue();
        assertThat(versions.getLast().applicable()).isTrue();
        assertThat(versions.getLast().dateFin()).isEqualTo(DATE_FUTURE.minusDays(1));

        EtatPaieDto apres =
                config.paieService().calculerPeriode(periodeId, admin).etat();
        assertThat(apres).isEqualTo(avant);
        assertThat(repository.charger(periode.dateFin()).tauxCnpsPensionSalarie())
                .isEqualByComparingTo("0.042");
        assertThat(repository.charger(LocalDate.now(HORLOGE)).tauxCnpsPensionSalarie())
                .isEqualByComparingTo("0.042");
        assertThat(repository.charger(DATE_FUTURE.minusDays(1)).tauxCnpsPensionSalarie())
                .isEqualByComparingTo("0.042");
        assertThat(repository.charger(DATE_FUTURE).tauxCnpsPensionSalarie()).isEqualByComparingTo("0.1234");
    }

    @Test
    void annuleLaVersionSiLAuditEchoueDansLaMemeTransaction() {
        AuditService auditDefaillant = new AuditService(new JournalAuditRepository() {
            @Override
            public void enregistrer(JournalAudit entree) {
                throw new IllegalStateException("Audit indisponible.");
            }

            @Override
            public List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
                return List.of();
            }
        });
        ReferentielPaieService serviceDefaillant = new ReferentielPaieService(
                repository,
                auditDefaillant,
                new SessionService(new JdbcUtilisateurRepository(database), auditDefaillant),
                database,
                HORLOGE);
        VersionReferentielDto source = service.lister(admin).getFirst();
        NouvelleVersionReferentielDto saisie =
                dto(source, DATE_NOUVELLE, new BigDecimal("0.1234"), new BigDecimal("0.1111"), null);

        assertThatThrownBy(() -> serviceDefaillant.creerVersion(saisie, admin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Audit indisponible");

        assertThat(service.lister(admin)).hasSize(1);
        assertThat(creations()).isEmpty();
    }

    private void assertInvalide(NouvelleVersionReferentielDto saisie, String message) {
        assertThatThrownBy(() -> service.creerVersion(saisie, admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining(message);
    }

    private List<JournalAudit> creations() {
        return journal.rechercher(FiltreJournalAudit.tous()).stream()
                .filter(entree -> ReferentielPaieService.ACTION_CREATION_VERSION.equals(entree.action()))
                .toList();
    }

    private List<JournalAudit> refus() {
        return journal.rechercher(FiltreJournalAudit.tous()).stream()
                .filter(entree -> SessionService.ACTION_SESSION_REFUSEE.equals(entree.action())
                        || SessionService.ACTION_SESSION_EXPIREE.equals(entree.action()))
                .toList();
    }

    private static NouvelleVersionReferentielDto dto(
            VersionReferentielDto source,
            LocalDate date,
            BigDecimal tauxPension,
            BigDecimal tauxIrpp,
            @Nullable BigDecimal plafondPension) {
        List<ParametrePaieSaisieDto> parametres = source.parametres().stream()
                .map(parametre -> new ParametrePaieSaisieDto(
                        parametre.code(),
                        parametre.libelle(),
                        parametre.assiette(),
                        "CNPS_PENSION".equals(parametre.code()) ? tauxPension : parametre.tauxSalarie(),
                        parametre.tauxPatronal(),
                        "CNPS_PENSION".equals(parametre.code())
                                ? (plafondPension == null ? parametre.plafond() : plafondPension)
                                : parametre.plafond()))
                .toList();
        List<TrancheIRPPSaisieDto> tranches = new ArrayList<>();
        for (int index = 0; index < source.baremeIrpp().size(); index++) {
            var tranche = source.baremeIrpp().get(index);
            tranches.add(new TrancheIRPPSaisieDto(
                    tranche.borneMin(), tranche.borneMax(), index == 0 ? tauxIrpp : tranche.taux()));
        }
        return new NouvelleVersionReferentielDto(date, parametres, tranches);
    }

    private static List<ParametrePaieSaisieDto> remplacerTaux(
            List<ParametrePaieSaisieDto> source, int index, BigDecimal tauxSalarie) {
        List<ParametrePaieSaisieDto> resultat = new ArrayList<>(source);
        ParametrePaieSaisieDto actuel = resultat.get(index);
        resultat.set(
                index,
                new ParametrePaieSaisieDto(
                        actuel.code(),
                        actuel.libelle(),
                        actuel.assiette(),
                        tauxSalarie,
                        actuel.tauxPatronal(),
                        actuel.plafond()));
        return resultat;
    }

    private static List<ParametrePaieSaisieDto> remplacerPlafond(
            List<ParametrePaieSaisieDto> source, int index, @Nullable BigDecimal plafond) {
        List<ParametrePaieSaisieDto> resultat = new ArrayList<>(source);
        ParametrePaieSaisieDto actuel = resultat.get(index);
        resultat.set(
                index,
                new ParametrePaieSaisieDto(
                        actuel.code(),
                        actuel.libelle(),
                        actuel.assiette(),
                        actuel.tauxSalarie(),
                        actuel.tauxPatronal(),
                        plafond));
        return resultat;
    }
}

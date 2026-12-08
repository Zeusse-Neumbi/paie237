package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RubriqueDto;
import cm.paie237.application.dto.SaisieElementPaieDto;
import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.CommentaireElement;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcRubriqueRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ElementPaieServiceTest {

    @TempDir
    Path dossier;

    private Database database;
    private JdbcElementPaieRepository elements;
    private JdbcEmployeRepository employesRepository;
    private JdbcPeriodePaieRepository periodes;
    private JdbcJournalAuditRepository journal;
    private ElementPaieService service;
    private EmployeService employeService;
    private SessionService sessionService;
    private Session sessionAdmin;
    private Session sessionComptable;
    private Session sessionExpiree;
    private long periodeId;
    private long employeId;

    @BeforeEach
    void initialiser() {
        database = new Database(dossier.resolve("elements-service.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        AuditService auditService = new AuditService(new JdbcJournalAuditRepository(database));
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        sessionService = new SessionService(utilisateurs, auditService);
        employesRepository = new JdbcEmployeRepository(database);
        JdbcContratRepository contrats = new JdbcContratRepository(database);
        elements = new JdbcElementPaieRepository(database);
        periodes = new JdbcPeriodePaieRepository(database);
        journal = new JdbcJournalAuditRepository(database);
        JdbcRubriqueRepository rubriques = new JdbcRubriqueRepository(database);
        employeService = new EmployeService(employesRepository, contrats, auditService, sessionService, database);
        PeriodePaieService periodePaieService =
                new PeriodePaieService(periodes, auditService, sessionService, database);
        service = new ElementPaieService(
                elements, rubriques, employeService, periodePaieService, auditService, sessionService, database);

        var admin = utilisateurs.findByLogin("admin").orElseThrow();
        var comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        sessionAdmin = new Session(admin, Instant.now());
        sessionComptable = new Session(comptable, Instant.now());
        sessionExpiree =
                new Session(admin, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));

        PeriodePaie periode = periodes.save(new PeriodePaie(
                null, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON));
        periodeId = Objects.requireNonNull(periode.id(), "Periode de test sans identifiant.");

        Employe employe = employesRepository.save(new Employe(
                null,
                "MAT-777",
                "NGONO",
                "Alice",
                null,
                null,
                null,
                0,
                null,
                "699 00 00 00",
                null,
                "CNPS-777",
                null,
                null,
                null,
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false));
        employeId = Objects.requireNonNull(employe.id(), "Employe de test sans identifiant.");
    }

    @Test
    void creeMetAJourSupprimeEtCalculeLesTotaux() {
        ElementPaieDto prime = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("50000")),
                sessionComptable);
        assertThat(prime.ligneNo()).isEqualTo(1);
        assertThat(prime.montant()).isEqualByComparingTo("50000");
        assertThat(prime.rubrique().code()).isEqualTo("PRIME");
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(1);

        service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "HEURE_SUP", new BigDecimal("14400")),
                sessionComptable);
        service.creer(
                SaisieElementPaieDto.quantite(null, employeId, periodeId, "ABSENCE", new BigDecimal("2")),
                sessionComptable);
        service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "AVANCE", new BigDecimal("30000")),
                sessionComptable);
        ElementPaieDto indemnite = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "INDEMNITE", new BigDecimal("20000")),
                sessionComptable);

        TotauxElementsDto totaux = service.totaux(periodeId, sessionAdmin);
        assertThat(totaux.nombreEmployesAvecSaisie()).isEqualTo(1);
        assertThat(totaux.nombreElements()).isEqualTo(5);
        assertThat(totaux.primes()).isEqualByComparingTo("70000");
        assertThat(totaux.heuresSupplementaires()).isEqualByComparingTo("14400");
        assertThat(totaux.absencesJours()).isEqualByComparingTo("2");
        assertThat(totaux.avances()).isEqualByComparingTo("30000");

        ElementPaieDto modifiee = service.modifier(
                prime.id(),
                SaisieElementPaieDto.montant(prime.id(), employeId, periodeId, "PRIME", new BigDecimal("60000")),
                sessionComptable);
        assertThat(modifiee.ligneNo()).isEqualTo(1);
        assertThat(modifiee.montant()).isEqualByComparingTo("60000");
        assertThat(audit(ElementPaieService.ACTION_MODIFICATION)).hasSize(1);

        service.supprimer(indemnite.id(), sessionComptable);

        assertThat(service.lister(periodeId, sessionAdmin))
                .extracting(ElementPaieDto::rubrique)
                .extracting(RubriqueDto::code)
                .containsExactlyInAnyOrder("PRIME", "HEURE_SUP", "ABSENCE", "AVANCE");
        totaux = service.totaux(periodeId, sessionAdmin);
        assertThat(totaux.nombreElements()).isEqualTo(4);
        assertThat(totaux.primes()).isEqualByComparingTo("60000");
        assertThat(audit(ElementPaieService.ACTION_SUPPRESSION)).hasSize(1);
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(5);
    }

    @Test
    void rejetteUnDoublonNonMultipleAvantInsertion() {
        service.creer(
                SaisieElementPaieDto.quantite(null, employeId, periodeId, "ABSENCE", new BigDecimal("1")),
                sessionComptable);

        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.quantite(null, employeId, periodeId, "ABSENCE", new BigDecimal("2")),
                        sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("non multiple");

        assertThat(elements.findByEmployeEtPeriode(employeId, periodeId)).hasSize(1);
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(1);
    }

    @Test
    void numeroteLesLignesDeManiereDeterministe() {
        ElementPaieDto premier = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("10000")),
                sessionComptable);
        ElementPaieDto deuxieme = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("20000")),
                sessionComptable);
        ElementPaieDto troisieme = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("30000")),
                sessionComptable);

        assertThat(first(premier)).isEqualTo(1);
        assertThat(first(deuxieme)).isEqualTo(2);
        assertThat(first(troisieme)).isEqualTo(3);

        service.supprimer(deuxieme.id(), sessionComptable);

        ElementPaieDto quatrieme = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("40000")),
                sessionComptable);
        assertThat(first(quatrieme)).isEqualTo(4);
    }

    @Test
    void refuseUnEmployeUnePeriodeOuUnRattachementInvalides() {
        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, 9999L, periodeId, "PRIME", BigDecimal.TEN),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Employe introuvable");

        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, employeId, 9999L, "PRIME", BigDecimal.TEN),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Periode de paie introuvable");

        assertThatThrownBy(() -> service.creer(
                        new SaisieElementPaieDto(
                                12L,
                                employeId,
                                periodeId,
                                "PRIME",
                                BigDecimal.ZERO,
                                BigDecimal.ONE,
                                null,
                                BigDecimal.TEN),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("identifiant");

        ElementPaieDto existant = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.TEN), sessionComptable);
        long existantId = existant.id();

        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId, 9999L, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Employe");

        PeriodePaie autre = periodes.save(new PeriodePaie(
                null, 2026, 12, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), StatutPeriode.BROUILLON));
        long autrePeriodeId = Objects.requireNonNull(autre.id());
        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId, employeId, autrePeriodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("periode");

        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId, employeId, periodeId, "AVANCE", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("rubrique");

        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("identifiant");
        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId + 1, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("identifiant");

        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("-1")),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("positif");
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLesEcrituresSurUnePeriodeFigee(StatutPeriode statut) {
        ElementPaieDto existant = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.TEN), sessionComptable);
        long existantId = existant.id();
        figer(statut);

        int auditAvant = audit(ElementPaieService.ACTION_CREATION).size()
                + audit(ElementPaieService.ACTION_MODIFICATION).size()
                + audit(ElementPaieService.ACTION_SUPPRESSION).size();

        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "AVANCE", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("modifiables");
        assertThatThrownBy(() -> service.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("modifiables");
        assertThatThrownBy(() -> service.supprimer(existantId, sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("modifiables");

        assertThat(elements.findById(existantId)).isPresent();
        assertThat(elements.findByEmployeEtPeriode(employeId, periodeId)).hasSize(1);
        assertThat(audit(ElementPaieService.ACTION_CREATION).size()
                        + audit(ElementPaieService.ACTION_MODIFICATION).size()
                        + audit(ElementPaieService.ACTION_SUPPRESSION).size())
                .isEqualTo(auditAvant);
        assertThat(service.periode(periodeId, sessionComptable).statut()).isEqualTo(statut);
    }

    @Test
    void refuseUneSessionExpireeSurLesLecturesEtLesMutations() {
        assertThatThrownBy(() -> service.rubriques(sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.periode(periodeId, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.lister(periodeId, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.totaux(periodeId, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.enregistrer(List.of(), List.of(), sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
    }

    @Test
    void annuleLaMutationSiLAuditEchoue() {
        ElementPaieService serviceSansAudit = new ElementPaieService(
                elements,
                new JdbcRubriqueRepository(database),
                new EmployeService(
                        new JdbcEmployeRepository(database),
                        new JdbcContratRepository(database),
                        new AuditService(new JdbcJournalAuditRepository(database)),
                        sessionService,
                        database),
                new PeriodePaieService(periodes, new AuditService(journal), sessionService, database),
                new AuditService(new JournalAuditEnEchec()),
                sessionService,
                database);

        assertThatThrownBy(() -> serviceSansAudit.creer(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Audit indisponible");
        assertThat(elements.findByEmployeEtPeriode(employeId, periodeId)).isEmpty();

        ElementPaieDto existant = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.TEN), sessionComptable);
        long existantId = existant.id();

        assertThatThrownBy(() -> serviceSansAudit.modifier(
                        existantId,
                        SaisieElementPaieDto.montant(existantId, employeId, periodeId, "PRIME", BigDecimal.ONE),
                        sessionComptable))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Audit indisponible");
        assertThat(elements.findById(existantId))
                .hasValueSatisfying(element -> assertThat(element.montant()).isEqualByComparingTo("10"));

        assertThatThrownBy(() -> serviceSansAudit.supprimer(existantId, sessionComptable))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Audit indisponible");
        assertThat(elements.findById(existantId)).isPresent();
    }

    @Test
    void enregistreUnLotAtomiqueEtAuditeChaqueMutation() {
        ElementPaieDto avance = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "AVANCE", new BigDecimal("10000")),
                sessionComptable);
        long avanceId = avance.id();

        assertThatThrownBy(() -> service.enregistrer(
                        List.of(
                                SaisieElementPaieDto.montant(
                                        null, employeId, periodeId, "PRIME", new BigDecimal("50000")),
                                SaisieElementPaieDto.quantite(null, employeId, periodeId, "ABSENCE", BigDecimal.ONE),
                                SaisieElementPaieDto.quantite(
                                        null, employeId, periodeId, "ABSENCE", new BigDecimal("2"))),
                        List.of(),
                        sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("non multiple");

        assertThat(elements.findByEmployeEtPeriode(employeId, periodeId)).hasSize(1);
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(1);

        List<ElementPaieDto> resultats = service.enregistrer(
                List.of(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("50000")),
                        SaisieElementPaieDto.montant(
                                avanceId, employeId, periodeId, "AVANCE", new BigDecimal("25000"))),
                List.of(),
                sessionComptable);

        assertThat(resultats).hasSize(2);
        assertThat(elements.findByEmployeEtPeriode(employeId, periodeId)).hasSize(2);
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(2);
        assertThat(audit(ElementPaieService.ACTION_MODIFICATION)).hasSize(1);
        assertThat(service.totaux(periodeId, sessionAdmin).avances()).isEqualByComparingTo("25000");
    }

    @Test
    void refuseUneLigneModifieeEtSupprimeeDansLeMemeLot() {
        ElementPaieDto existant = service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.TEN), sessionComptable);
        long existantId = existant.id();

        assertThatThrownBy(() -> service.enregistrer(
                        List.of(SaisieElementPaieDto.montant(
                                existantId, employeId, periodeId, "PRIME", BigDecimal.ONE)),
                        List.of(existantId),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("meme enregistrement");

        assertThat(elements.findById(existantId)).isPresent();
    }

    @Test
    void refuseUneSaisieSurUneFicheArchivee() {
        employeService.archiver(employeId, sessionAdmin);

        assertThatThrownBy(() -> service.creer(
                        SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", BigDecimal.TEN),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("archivee");
    }

    @Test
    void calculeLesTotauxSurLePerimetreCalculableDuMoteur() {
        service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "PRIME", new BigDecimal("50000")),
                sessionComptable);

        long suspenduId = creerEmploye("MAT-778", StatutEmploye.SUSPENDU);
        service.creer(
                SaisieElementPaieDto.montant(null, suspenduId, periodeId, "PRIME", new BigDecimal("30000")),
                sessionComptable);

        long archiveId = creerEmploye("MAT-779", StatutEmploye.ACTIF);
        service.creer(
                SaisieElementPaieDto.montant(null, archiveId, periodeId, "PRIME", new BigDecimal("40000")),
                sessionComptable);
        employeService.archiver(archiveId, sessionAdmin);

        service.creer(
                SaisieElementPaieDto.montant(null, employeId, periodeId, "INDEMNITE", new BigDecimal("20000")),
                sessionComptable);
        desactiverRubrique("INDEMNITE");

        assertThat(employeService.rechercher(null, StatutEmploye.ACTIF, null, sessionAdmin))
                .extracting(EmployeDto::id)
                .containsExactly(employeId);
        assertThat(service.lister(periodeId, sessionAdmin))
                .extracting(ElementPaieDto::employeId)
                .containsExactlyInAnyOrder(employeId, suspenduId, archiveId, employeId);

        TotauxElementsDto totaux = service.totaux(periodeId, sessionAdmin);

        assertThat(totaux.nombreEmployesAvecSaisie()).isEqualTo(1);
        assertThat(totaux.nombreElements()).isEqualTo(1);
        assertThat(totaux.primes()).isEqualByComparingTo("50000");
    }

    @Test
    void listeLesRubriquesActivesEtRelitLEtatFraisDeLaPeriode() {
        assertThat(service.rubriques(sessionComptable))
                .extracting(RubriqueDto::code)
                .contains("PRIME", "HEURE_SUP", "ABSENCE", "AVANCE", "SALAIRE_BASE");
        assertThat(service.periode(periodeId, sessionComptable).statut()).isEqualTo(StatutPeriode.BROUILLON);

        figer(StatutPeriode.CALCULEE);

        PeriodePaieDto frais = service.periode(periodeId, sessionComptable);
        assertThat(frais.statut()).isEqualTo(StatutPeriode.CALCULEE);
        assertThat(frais.libelle()).isEqualTo("novembre 2026");
    }

    @Test
    void persisteNormaliseEtRelitLeCommentaire() {
        ElementPaieDto cree =
                service.creer(saisie(null, "PRIME", "50000", "  Prime exceptionnelle  "), sessionComptable);

        assertThat(cree.commentaire()).isEqualTo("Prime exceptionnelle");
        assertThat(service.lister(periodeId, sessionAdmin))
                .singleElement()
                .satisfies(element -> assertThat(element.commentaire()).isEqualTo("Prime exceptionnelle"));

        ElementPaieDto modifie = service.modifier(
                cree.id(), saisie(cree.id(), "PRIME", "50000", "Commentaire mis à jour"), sessionComptable);
        assertThat(modifie.commentaire()).isEqualTo("Commentaire mis à jour");

        ElementPaieDto vide = service.modifierCommentaire(cree.id(), "   ", sessionComptable);
        assertThat(vide.commentaire()).isNull();
        assertThat(elements.findById(cree.id()))
                .hasValueSatisfying(element -> assertThat(element.commentaire()).isNull());

        ElementPaieDto remis = service.modifierCommentaire(cree.id(), "  Note  ", sessionComptable);
        assertThat(remis.commentaire()).isEqualTo("Note");
        assertThat(service.lister(periodeId, sessionAdmin))
                .singleElement()
                .satisfies(element -> assertThat(element.commentaire()).isEqualTo("Note"));
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(1);
        assertThat(audit(ElementPaieService.ACTION_MODIFICATION)).hasSize(3);
    }

    @Test
    void refuseUnCommentaireTropLongSansEcrire() {
        assertThatThrownBy(() -> service.creer(
                        saisie(null, "PRIME", "50000", "a".repeat(CommentaireElement.LONGUEUR_MAX + 1)),
                        sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining(String.valueOf(CommentaireElement.LONGUEUR_MAX));
        assertThat(elements.findByPeriode(periodeId)).isEmpty();
        assertThat(audit(ElementPaieService.ACTION_CREATION)).isEmpty();

        ElementPaieDto existant = service.creer(saisie(null, "PRIME", "50000", "Note"), sessionComptable);
        assertThatThrownBy(() -> service.modifierCommentaire(
                        existant.id(), "a".repeat(CommentaireElement.LONGUEUR_MAX + 1), sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining(String.valueOf(CommentaireElement.LONGUEUR_MAX));
        assertThat(elements.findById(existant.id()))
                .hasValueSatisfying(element -> assertThat(element.commentaire()).isEqualTo("Note"));
        assertThat(audit(ElementPaieService.ACTION_MODIFICATION)).isEmpty();
    }

    @Test
    void conserveUnCommentaireHistoriqueTropLongSansLePerdreALaMiseAJour() {
        ElementPaieDto cree = service.creer(saisie(null, "PRIME", "50000", "Note"), sessionComptable);
        long id = cree.id();
        String historique = "a".repeat(CommentaireElement.LONGUEUR_MAX + 1);
        database.enTransaction(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE element_paie SET commentaire = ? WHERE id = ?")) {
                statement.setString(1, historique);
                statement.setLong(2, id);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });

        assertThat(service.lister(periodeId, sessionAdmin))
                .singleElement()
                .satisfies(element -> assertThat(element.commentaire()).isEqualTo(historique));

        ElementPaieDto modifie = service.modifier(id, saisie(id, "PRIME", "60000", historique), sessionComptable);

        assertThat(modifie.montant()).isEqualByComparingTo("60000");
        assertThat(elements.findById(id)).hasValueSatisfying(element -> {
            assertThat(element.commentaire()).isEqualTo(historique);
            assertThat(element.montant()).isEqualByComparingTo("60000");
        });

        assertThatThrownBy(() -> service.modifierCommentaire(
                        id, "b".repeat(CommentaireElement.LONGUEUR_MAX + 1), sessionComptable))
                .isInstanceOf(DonneesInvalidesException.class);
        assertThat(elements.findById(id))
                .hasValueSatisfying(element -> assertThat(element.commentaire()).isEqualTo(historique));

        assertThat(service.modifierCommentaire(id, null, sessionComptable).commentaire())
                .isNull();
        assertThat(elements.findById(id))
                .hasValueSatisfying(element -> assertThat(element.commentaire()).isNull());
    }

    @Test
    void auditeUneSeuleFoisParMutationSansRecopierLeCommentaire() {
        String commentaireInitial = "secret-token-creation";
        ElementPaieDto cree = service.creer(saisie(null, "PRIME", "50000", commentaireInitial), sessionComptable);

        assertThat(audit(ElementPaieService.ACTION_CREATION)).singleElement().satisfies(entree -> {
            assertThat(entree.valeurAvant()).isNull();
            assertThat(entree.valeurApres()).contains("PRIME").doesNotContain(commentaireInitial);
            assertThat(entree.description()).doesNotContain(commentaireInitial);
        });

        String commentaireModifie = "secret-token-modification";
        service.modifierCommentaire(cree.id(), commentaireModifie, sessionComptable);

        assertThat(audit(ElementPaieService.ACTION_MODIFICATION))
                .singleElement()
                .satisfies(entree -> {
                    assertThat(entree.valeurAvant()).doesNotContain(commentaireModifie);
                    assertThat(entree.valeurApres()).doesNotContain(commentaireModifie);
                    assertThat(entree.description()).doesNotContain(commentaireModifie);
                    assertThat(entree.description()).contains("commentaire");
                });
        assertThat(audit(ElementPaieService.ACTION_CREATION)).hasSize(1);
    }

    @Test
    void relitLeCommentaireMaisRefuseSonEditionSurUnePeriodeFigee() {
        ElementPaieDto cree = service.creer(saisie(null, "PRIME", "50000", "Note figée"), sessionComptable);
        figer(StatutPeriode.CALCULEE);

        assertThat(service.lister(periodeId, sessionAdmin))
                .singleElement()
                .satisfies(element -> assertThat(element.commentaire()).isEqualTo("Note figée"));

        assertThatThrownBy(() -> service.modifierCommentaire(cree.id(), "Nouveau", sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("modifiables");
        assertThat(elements.findById(cree.id()))
                .hasValueSatisfying(element -> assertThat(element.commentaire()).isEqualTo("Note figée"));
        assertThat(audit(ElementPaieService.ACTION_MODIFICATION)).isEmpty();
    }

    private SaisieElementPaieDto saisie(
            @Nullable Long elementId, String codeRubrique, String montant, @Nullable String commentaire) {
        return new SaisieElementPaieDto(
                elementId,
                employeId,
                periodeId,
                codeRubrique,
                BigDecimal.ZERO,
                BigDecimal.ONE,
                null,
                new BigDecimal(montant),
                commentaire);
    }

    private long creerEmploye(String matricule, StatutEmploye statut) {
        Employe employe = employesRepository.save(new Employe(
                null,
                matricule,
                "TEST",
                "Employe",
                null,
                null,
                null,
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LocalDate.of(2024, 1, 15),
                statut,
                false));
        return Objects.requireNonNull(employe.id(), "Employe de test sans identifiant.");
    }

    private void desactiverRubrique(String code) {
        database.enTransaction(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE rubrique SET actif = 0 WHERE code = ?")) {
                statement.setString(1, code);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private void figer(StatutPeriode cible) {
        if (cible == StatutPeriode.CALCULEE) {
            periodes.changerStatut(periodeId, StatutPeriode.CALCULEE, null);
        } else if (cible == StatutPeriode.VALIDEE) {
            periodes.changerStatut(periodeId, StatutPeriode.CALCULEE, null);
            periodes.changerStatut(periodeId, StatutPeriode.VALIDEE, null);
        } else if (cible == StatutPeriode.CLOTUREE) {
            periodes.changerStatut(periodeId, StatutPeriode.CALCULEE, null);
            periodes.changerStatut(periodeId, StatutPeriode.VALIDEE, null);
            periodes.changerStatut(periodeId, StatutPeriode.CLOTUREE, null);
        }
    }

    private List<JournalAudit> audit(String action) {
        return journal.rechercher(new FiltreJournalAudit(
                null, null, action, "ELEMENT_PAIE", null, null, null, FiltreJournalAudit.LIMITE_MAX, 0));
    }

    private static int first(ElementPaieDto element) {
        return element.ligneNo();
    }

    private static final class JournalAuditEnEchec implements JournalAuditRepository {

        @Override
        public void enregistrer(JournalAudit entree) {
            throw new IllegalStateException("Audit indisponible.");
        }

        @Override
        public List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
            return List.of();
        }
    }
}

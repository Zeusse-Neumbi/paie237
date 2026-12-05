package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Test du cycle de vie des periodes : transitions, roles, audit et validation. */
class PeriodePaieServiceTest {

    @TempDir
    Path dossier;

    private Database database;
    private AuditService auditService;
    private JdbcJournalAuditRepository journalAuditRepository;
    private PeriodePaieService service;
    private PaieService paieService;
    private JdbcUtilisateurRepository utilisateurs;
    private Utilisateur adminUtilisateur;
    private Session admin;
    private Session comptable;
    private long periodeId;
    private long adminId;

    @BeforeEach
    void initialiser() {
        database = new Database(dossier.resolve("periode.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();
        new DemoDataSeeder(database).initialiser();

        journalAuditRepository = new JdbcJournalAuditRepository(database);
        auditService = new AuditService(journalAuditRepository);
        utilisateurs = new JdbcUtilisateurRepository(database);
        SessionService sessionService = new SessionService(utilisateurs, auditService);
        var periodeRepository = new JdbcPeriodePaieRepository(database);
        service = new PeriodePaieService(periodeRepository, auditService, sessionService, database);
        paieService = new PaieService(
                periodeRepository,
                service,
                new JdbcEmployeRepository(database),
                new JdbcContratRepository(database),
                new JdbcElementPaieRepository(database),
                new JdbcBulletinRepository(database),
                new JdbcReferentielRepository(database),
                new MoteurPaieStandard(),
                database);

        adminUtilisateur = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptableUtilisateur = utilisateurs.findByLogin("comptable").orElseThrow();
        admin = new Session(adminUtilisateur, Instant.now());
        comptable = new Session(comptableUtilisateur, Instant.now());
        adminId = Objects.requireNonNull(admin.utilisateurId(), "Identifiant admin");
        periodeId = Objects.requireNonNull(
                periodeRepository
                        .save(new PeriodePaie(
                                null,
                                2026,
                                5,
                                LocalDate.of(2026, 5, 1),
                                LocalDate.of(2026, 5, 31),
                                StatutPeriode.BROUILLON))
                        .id(),
                "Identifiant periode");
    }

    @Test
    void couranteEstBrouillonEtReutiliseLaPeriodeExistante() {
        PeriodePaie premiere = service.courante(admin);
        PeriodePaie seconde = service.courante(admin);

        assertThat(seconde.id()).isEqualTo(premiere.id());
        assertThat(seconde.statut()).isEqualTo(StatutPeriode.BROUILLON);
        assertThat(seconde.dateDebut().getDayOfMonth()).isEqualTo(1);
        assertThat(seconde.dateFin().getDayOfMonth())
                .isEqualTo(seconde.dateFin().lengthOfMonth());
    }

    @Test
    void listeLesPeriodesDeLaPlusRecenteALaPlusAncienne() {
        List<PeriodePaieDto> periodes = service.lister(admin);

        assertThat(periodes).hasSize(7);
        assertThat(periodes.getFirst().annee()).isEqualTo(2026);
        assertThat(periodes.getFirst().mois()).isEqualTo(11);
        assertThat(periodes.getFirst().libelle()).isEqualTo("novembre 2026");
        assertThat(periodes.getLast().mois()).isEqualTo(5);
        assertThat(periodes)
                .extracting(PeriodePaieDto::statut)
                .contains(StatutPeriode.CLOTUREE, StatutPeriode.VALIDEE, StatutPeriode.CALCULEE);
    }

    @Test
    void parcourtToutesLesTransitionsAutoriseesAvecUnAuditParEtape() {
        verifierTransition(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, admin);
        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.CALCULEE, admin);
        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.BROUILLON, admin);
        verifierTransition(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, admin);
        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.VALIDEE, admin);
        verifierTransition(StatutPeriode.VALIDEE, StatutPeriode.CLOTUREE, admin);

        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CLOTUREE);
        assertThat(journal()).hasSize(6);
    }

    @ParameterizedTest
    @MethodSource("transitionsInterdites")
    void refuseLesTransitionsInterditesSansRienPersisterNiAuditer(StatutPeriode source, StatutPeriode cible) {
        amenerA(source);
        int auditsAvant = journal().size();

        assertThatThrownBy(() -> service.changerStatut(periodeId, cible, admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Transition de periode interdite");

        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(source);
        assertThat(journal()).hasSize(auditsAvant);
    }

    @Test
    void comptableCalculeEtCorrigeMaisNeValideNiNeCloture() {
        verifierTransition(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, comptable);
        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.BROUILLON, comptable);
        verifierTransition(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, comptable);

        int auditsAvantRefus = journal().size();
        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.VALIDEE, comptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThat(journal()).hasSize(auditsAvantRefus + 1);
        assertThat(journal()).extracting(JournalAudit::action).contains(SessionService.ACTION_SESSION_REFUSEE);
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);

        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.VALIDEE, admin);
        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.CLOTUREE, comptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.VALIDEE);

        verifierTransition(StatutPeriode.VALIDEE, StatutPeriode.CLOTUREE, admin);
    }

    @Test
    void calculRouteParLeCycleDeVieEtAuditeUneSeuleFoisParCalcul() {
        ResultatCalculDto premier = paieService.calculerPeriode(periodeId, admin);

        assertThat(premier.bulletins()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);
        List<JournalAudit> apresPremier = journal();
        assertThat(apresPremier).hasSize(1);
        verifierEntreeAudit(apresPremier.getFirst(), StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, adminId);

        ResultatCalculDto second = paieService.calculerPeriode(periodeId, admin);

        assertThat(second.bulletins()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);
        List<JournalAudit> apresSecond = journal();
        assertThat(apresSecond).hasSize(2);
        verifierEntreeAudit(apresSecond.getFirst(), StatutPeriode.CALCULEE, StatutPeriode.CALCULEE, adminId);
    }

    @Test
    void refuseToutCalculApresClotureSansAuditer() {
        amenerA(StatutPeriode.CLOTUREE);
        int auditsAvant = journal().size();

        assertThatThrownBy(() -> paieService.calculerPeriode(periodeId, admin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("cloturee");

        assertThat(journal()).hasSize(auditsAvant);
        assertThat(paieService.bulletinsPeriode(periodeId, admin)).isEmpty();
    }

    @Test
    void persisteValideParALaValidationEtLeConserveALaCloture() {
        verifierTransition(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE, admin);
        assertThat(validePar(periodeId)).isEmpty();

        verifierTransition(StatutPeriode.CALCULEE, StatutPeriode.VALIDEE, admin);
        assertThat(validePar(periodeId)).contains(adminId);

        verifierTransition(StatutPeriode.VALIDEE, StatutPeriode.CLOTUREE, admin);
        assertThat(validePar(periodeId)).contains(adminId);
    }

    @Test
    void exigeUneSessionEtUnePeriodeExistante() {
        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.CALCULEE, null))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");
        assertThatThrownBy(() -> service.trouver(9999, admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("introuvable");
        assertThatThrownBy(() -> service.changerStatut(9999, StatutPeriode.CALCULEE, admin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void refuseUneSessionExpireeSansChangerLeStatut() {
        service.changerStatut(periodeId, StatutPeriode.CALCULEE, admin);
        Session expiree = new Session(
                adminUtilisateur, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));

        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.VALIDEE, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);
        assertThat(journal()).extracting(JournalAudit::action).contains(SessionService.ACTION_SESSION_EXPIREE);
    }

    @Test
    void refuseLesLecturesAvecUneSessionExpireeOuDesactivee() {
        Session expiree = new Session(
                adminUtilisateur, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));

        assertThatThrownBy(() -> service.courante(expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.trouver(periodeId, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> paieService.bulletinsPeriode(periodeId, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> paieService.etatPeriode(periodeId, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        utilisateurs.changerActivation(adminId, false);
        assertThatThrownBy(() -> service.trouver(periodeId, admin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("desactive");
    }

    @Test
    void refuseLesLecturesQuandLeRoleAChangeDepuisLOuverture() {
        utilisateurs.changerRole(adminId, Role.COMPTABLE);

        assertThatThrownBy(() -> service.courante(admin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");
        assertThatThrownBy(() -> service.trouver(periodeId, admin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");
    }

    @Test
    void refuseUnAdministrateurRetrogradeDepuisLOuvertureDeSaSession() {
        Utilisateur adminDeux = utilisateurs.save(
                new Utilisateur(null, "admin2", "hash", "Admin Deux", Role.ADMIN, true, 0, null, null));
        long adminDeuxId = Objects.requireNonNull(adminDeux.id(), "Identifiant admin2");
        Session sessionAdminDeux = new Session(adminDeux, Instant.now());
        service.changerStatut(periodeId, StatutPeriode.CALCULEE, admin);
        utilisateurs.changerRole(adminDeuxId, Role.COMPTABLE);

        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.VALIDEE, sessionAdminDeux))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");

        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);
    }

    @Test
    void refuseUnCompteDesactiveDepuisLOuvertureDeSaSession() {
        service.changerStatut(periodeId, StatutPeriode.CALCULEE, admin);
        utilisateurs.changerActivation(adminId, false);

        assertThatThrownBy(() -> service.changerStatut(periodeId, StatutPeriode.BROUILLON, admin))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("desactive");

        utilisateurs.changerActivation(adminId, true);
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.CALCULEE);
    }

    @Test
    void refuseLeCalculAvecUneSessionExpireeAvantTouteEcriture() {
        Session expiree = new Session(
                adminUtilisateur, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));

        assertThatThrownBy(() -> paieService.calculerPeriode(periodeId, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(paieService.bulletinsPeriode(periodeId, admin)).isEmpty();
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(StatutPeriode.BROUILLON);
        assertThat(journal()).extracting(JournalAudit::action).containsExactly(SessionService.ACTION_SESSION_EXPIREE);
    }

    private void verifierTransition(StatutPeriode avant, StatutPeriode cible, Session session) {
        int auditsAvant = journal().size();

        PeriodePaie resultat = service.changerStatut(periodeId, cible, session);

        assertThat(resultat.statut()).isEqualTo(cible);
        assertThat(service.trouver(periodeId, admin).statut()).isEqualTo(cible);
        List<JournalAudit> entrees = journal();
        assertThat(entrees).hasSize(auditsAvant + 1);
        Long utilisateurAttendu = Objects.requireNonNull(session.utilisateurId(), "Identifiant utilisateur");
        verifierEntreeAudit(entrees.getFirst(), avant, cible, utilisateurAttendu);
    }

    private void verifierEntreeAudit(
            JournalAudit entree, StatutPeriode avant, StatutPeriode apres, Long utilisateurId) {
        assertThat(entree.action()).isEqualTo("CHANGEMENT_STATUT_PERIODE");
        assertThat(entree.entite()).isEqualTo("PERIODE_PAIE");
        assertThat(entree.entiteId()).isEqualTo(periodeId);
        assertThat(entree.valeurAvant()).isEqualTo(avant.name());
        assertThat(entree.valeurApres()).isEqualTo(apres.name());
        assertThat(entree.utilisateurId()).isEqualTo(utilisateurId);
    }

    private void amenerA(StatutPeriode statut) {
        if (statut == StatutPeriode.BROUILLON) {
            return;
        }
        service.changerStatut(periodeId, StatutPeriode.CALCULEE, admin);
        if (statut == StatutPeriode.VALIDEE || statut == StatutPeriode.CLOTUREE) {
            service.changerStatut(periodeId, StatutPeriode.VALIDEE, admin);
        }
        if (statut == StatutPeriode.CLOTUREE) {
            service.changerStatut(periodeId, StatutPeriode.CLOTUREE, admin);
        }
    }

    private List<JournalAudit> journal() {
        return journalAuditRepository.rechercher(FiltreJournalAudit.tous());
    }

    private Optional<Long> validePar(long id) {
        return database.avecConnexion(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT valide_par FROM periode_paie WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next()) {
                        return Optional.empty();
                    }
                    long valeur = resultSet.getLong(1);
                    return resultSet.wasNull() ? Optional.empty() : Optional.of(valeur);
                }
            }
        });
    }

    static Stream<Arguments> transitionsInterdites() {
        return Stream.of(
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.CLOTUREE),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.CLOTUREE));
    }
}

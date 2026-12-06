package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.ContratDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContratServiceTest {

    private static final LocalDate DEBUT = LocalDate.of(2024, 1, 1);
    private static final LocalDate FIN_PREMIER = LocalDate.of(2024, 6, 30);
    private static final LocalDate DEBUT_SECOND = LocalDate.of(2024, 7, 1);
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 6);
    private static final LocalDate DEMAIN = AUJOURDHUI.plusDays(1);
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path dossier;

    private Database database;
    private JdbcContratRepository contrats;
    private JdbcJournalAuditRepository journal;
    private AuditService auditService;
    private SessionService sessionService;
    private EmployeService employeService;
    private ContratService service;
    private Session sessionAdmin;
    private Session sessionComptable;
    private Session sessionExpiree;

    @BeforeEach
    void initialiser() {
        database = new Database(dossier.resolve("contrats.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        journal = new JdbcJournalAuditRepository(database);
        auditService = new AuditService(journal);
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        sessionService = new SessionService(utilisateurs, auditService);
        JdbcEmployeRepository employes = new JdbcEmployeRepository(database);
        contrats = new JdbcContratRepository(database);
        employeService = new EmployeService(employes, contrats, auditService, sessionService, database);
        service = new ContratService(contrats, employes, auditService, sessionService, database, HORLOGE);

        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        sessionAdmin = new Session(admin, Instant.now());
        sessionComptable = new Session(comptable, Instant.now());
        sessionExpiree =
                new Session(admin, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));
    }

    @Test
    void creeUnContratQuandAucunNestActifEtConserveLHistoriqueOrdonne() {
        long employeId = identifiant(creerEmploye("MAT-230"));

        service.cloturer(employeId, FIN_PREMIER, sessionAdmin);
        ContratDto nouveau = service.creer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionAdmin);

        assertThat(nouveau.id()).isNotNull();
        assertThat(nouveau.actif()).isTrue();
        assertThat(nouveau.salaireBase()).isEqualByComparingTo("350000");
        assertThat(contrats.findActif(employeId)).hasValueSatisfying(actif -> {
            assertThat(actif.id()).isEqualTo(nouveau.id());
            assertThat(actif.poste()).isEqualTo("Comptable");
            assertThat(actif.service()).isEqualTo("Comptabilité");
        });

        List<ContratDto> historique = service.historique(employeId, sessionAdmin);
        assertThat(historique).hasSize(2);
        assertThat(historique).extracting(ContratDto::dateDebut).containsExactly(DEBUT_SECOND, DEBUT);
        assertThat(historique).extracting(ContratDto::actif).containsExactly(true, false);
        assertThat(historique.get(1).dateFin()).isEqualTo(FIN_PREMIER);
        assertThat(compterActifs(employeId)).isEqualTo(1);

        assertThat(audit("CREATION_CONTRAT")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurApres()).contains("CDI", "350000");
            assertThat(entree.description()).contains("NGONO Marie");
        });
    }

    @Test
    void changeLeContratDansUneTransactionEtConserveLAncien() {
        EmployeDto employe = creerEmploye("MAT-231");
        long employeId = identifiant(employe);
        Long premierId = Objects.requireNonNull(employe.contrat()).id();

        ContratDto nouveau =
                service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "400000"), sessionAdmin);

        assertThat(nouveau.actif()).isTrue();
        assertThat(nouveau.salaireBase()).isEqualByComparingTo("400000");
        assertThat(contrats.findById(Objects.requireNonNull(premierId))).hasValueSatisfying(ancien -> {
            assertThat(ancien.actif()).isFalse();
            assertThat(ancien.dateFin()).isEqualTo(FIN_PREMIER);
            assertThat(ancien.salaireBase()).isEqualByComparingTo("300000");
        });
        assertThat(contrats.findActif(employeId)).hasValueSatisfying(actif -> {
            assertThat(actif.id()).isEqualTo(nouveau.id());
            assertThat(actif.dateDebut()).isEqualTo(DEBUT_SECOND);
        });
        assertThat(compterActifs(employeId)).isEqualTo(1);

        List<ContratDto> historique = service.historique(employeId, sessionAdmin);
        assertThat(historique).extracting(ContratDto::dateDebut).containsExactly(DEBUT_SECOND, DEBUT);
        assertThat(audit("CHANGEMENT_CONTRAT")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurAvant()).contains("CDI", "300000");
            assertThat(entree.valeurApres()).contains("CDI", "400000");
            assertThat(entree.description()).contains("NGONO Marie");
        });
    }

    @Test
    void refuseUneDateNonPosterieureUnChevauchementEtUnSecondContratActif() {
        long employeId = identifiant(creerEmploye("MAT-232"));

        assertThatThrownBy(() -> service.changer(employeId, dto(TypeContrat.CDI, DEBUT, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("apres le debut");

        assertThatThrownBy(() ->
                        service.creer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("deja actif");

        assertThat(contrats.findActif(employeId)).isPresent();
        assertThat(contrats.findByEmployeId(employeId)).hasSize(1);

        service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionAdmin);
        service.cloturer(employeId, LocalDate.of(2024, 12, 31), sessionAdmin);

        assertThatThrownBy(() -> service.creer(
                        employeId, dto(TypeContrat.CDI, LocalDate.of(2024, 6, 15), null, "380000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("chevauche");
        assertThat(contrats.findByEmployeId(employeId)).hasSize(2);
        assertThat(compterActifs(employeId)).isZero();
    }

    @Test
    void refuseUnCddSansDateFinUnSalaireInvalideEtUneFinAnterieure() {
        long employeId = identifiant(creerEmploye("MAT-233"));

        assertThatThrownBy(() ->
                        service.changer(employeId, dto(TypeContrat.CDD, DEBUT_SECOND, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("date de fin");

        assertThatThrownBy(
                        () -> service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "0"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("positif");

        assertThatThrownBy(
                        () -> service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "0.4"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("positif");

        assertThatThrownBy(() -> service.changer(
                        employeId,
                        dto(TypeContrat.CDD, DEBUT_SECOND, DEBUT_SECOND.minusDays(1), "350000"),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("preceder");

        assertThat(contrats.findActif(employeId)).isPresent();
        assertThat(contrats.findByEmployeId(employeId)).hasSize(1);
    }

    @Test
    void accepteUnCddAvecUneDateDeFinFuture() {
        long employeId = identifiant(creerEmploye("MAT-239"));

        ContratDto cdd = service.changer(
                employeId, dto(TypeContrat.CDD, DEBUT_SECOND, LocalDate.of(2027, 6, 30), "350000"), sessionAdmin);

        assertThat(cdd.type()).isEqualTo(TypeContrat.CDD);
        assertThat(cdd.dateFin()).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(cdd.actif()).isTrue();
        assertThat(service.historique(employeId, sessionAdmin))
                .extracting(ContratDto::type)
                .containsExactly(TypeContrat.CDD, TypeContrat.CDI);
    }

    @Test
    void refuseUnDebutOuUneClotureDansLeFuturEtConserveLeContratActif() {
        long employeId = identifiant(creerEmploye("MAT-240"));

        assertThatThrownBy(() -> service.changer(employeId, dto(TypeContrat.CDI, DEMAIN, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("posterieure");

        assertThatThrownBy(() -> service.creer(employeId, dto(TypeContrat.CDI, DEMAIN, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("posterieure");

        assertThatThrownBy(() -> service.cloturer(employeId, DEMAIN, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("posterieure");

        assertThat(contrats.findActif(employeId)).hasValueSatisfying(actif -> {
            assertThat(actif.actif()).isTrue();
            assertThat(actif.dateDebut()).isEqualTo(DEBUT);
            assertThat(actif.dateFin()).isNull();
        });
        assertThat(contrats.findByEmployeId(employeId)).hasSize(1);
        assertThat(service.historique(employeId, sessionAdmin)).singleElement().satisfies(contrat -> {
            assertThat(contrat.actif()).isTrue();
            assertThat(contrat.dateDebut()).isEqualTo(DEBUT);
        });
    }

    @Test
    void clotureLeContratRefuseLaDoubleClotureEtUneDateAnterieure() {
        long employeId = identifiant(creerEmploye("MAT-234"));

        assertThatThrownBy(() -> service.cloturer(employeId, DEBUT.minusDays(1), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("preceder");
        assertThat(contrats.findActif(employeId)).isPresent();

        ContratDto cloture = service.cloturer(employeId, FIN_PREMIER, sessionAdmin);

        assertThat(cloture.actif()).isFalse();
        assertThat(cloture.dateFin()).isEqualTo(FIN_PREMIER);
        assertThat(contrats.findActif(employeId)).isEmpty();
        assertThat(service.historique(employeId, sessionAdmin)).singleElement().satisfies(contrat -> {
            assertThat(contrat.actif()).isFalse();
            assertThat(contrat.dateFin()).isEqualTo(FIN_PREMIER);
        });

        assertThatThrownBy(() -> service.cloturer(employeId, FIN_PREMIER.plusDays(1), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Aucun contrat actif");

        assertThat(audit("CLOTURE_CONTRAT")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurAvant()).contains("sans terme");
            assertThat(entree.valeurApres()).contains("30/06/2024");
        });
    }

    @Test
    void annuleLaClotureQuandLaCreationDuNouveauContratEchoue() {
        long employeId = identifiant(creerEmploye("MAT-235"));
        ContratService defaillant = new ContratService(
                new RepositoryDefaillant(contrats),
                new JdbcEmployeRepository(database),
                auditService,
                sessionService,
                database);

        assertThatThrownBy(() ->
                        defaillant.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "400000"), sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Echec simule");

        assertThat(contrats.findActif(employeId)).hasValueSatisfying(actif -> {
            assertThat(actif.actif()).isTrue();
            assertThat(actif.dateDebut()).isEqualTo(DEBUT);
            assertThat(actif.dateFin()).isNull();
        });
        assertThat(contrats.findByEmployeId(employeId)).hasSize(1);
        assertThat(audit("CHANGEMENT_CONTRAT")).isEmpty();
    }

    @Test
    void refuseUneSessionExpireeEtAuditeChaqueRefus() {
        long employeId = identifiant(creerEmploye("MAT-236"));

        assertThatThrownBy(() -> service.historique(employeId, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() ->
                        service.creer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() ->
                        service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.cloturer(employeId, FIN_PREMIER, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(audit("SESSION_EXPIREE")).hasSizeGreaterThanOrEqualTo(4);
    }

    @Test
    void refuseUnRoleModifieEtUneFicheArchivee() {
        EmployeDto employe = creerEmploye("MAT-237");
        long employeId = identifiant(employe);

        changerRole(Objects.requireNonNull(sessionComptable.utilisateurId()), "ADMIN");

        assertThatThrownBy(() -> service.changer(
                        employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("plus valide");
        assertThat(audit("SESSION_REFUSEE")).isNotEmpty();

        employeService.archiver(employeId, sessionAdmin);
        assertThatThrownBy(() ->
                        service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("archivee");
    }

    @Test
    void lesDeuxProfilsAuthentifiesGerentLesContrats() {
        long employeId = identifiant(creerEmploye("MAT-238"));

        ContratDto nouveau =
                service.changer(employeId, dto(TypeContrat.CDI, DEBUT_SECOND, null, "350000"), sessionComptable);
        assertThat(nouveau.actif()).isTrue();

        ContratDto cloture = service.cloturer(employeId, LocalDate.of(2024, 12, 31), sessionComptable);
        assertThat(cloture.actif()).isFalse();
        assertThat(service.historique(employeId, sessionComptable)).hasSize(2);
    }

    private EmployeDto creerEmploye(String matricule) {
        return employeService.creer(
                new NouvelEmployeDto(
                        matricule,
                        "NGONO",
                        "Marie",
                        null,
                        null,
                        null,
                        0,
                        null,
                        "699 00 00 00",
                        "marie.ngono@paie237.cm",
                        null,
                        null,
                        null,
                        null,
                        DEBUT,
                        TypeContrat.CDI,
                        null,
                        new BigDecimal("300000"),
                        "Comptable",
                        "Comptabilité"),
                sessionAdmin);
    }

    private static long identifiant(EmployeDto employe) {
        return Objects.requireNonNull(employe.id(), "Identifiant employe manquant.");
    }

    private static NouveauContratDto dto(TypeContrat type, LocalDate debut, @Nullable LocalDate fin, String salaire) {
        return new NouveauContratDto(type, debut, fin, new BigDecimal(salaire), "Comptable", "Comptabilité", "Cadre");
    }

    private int compterActifs(long employeId) {
        return database.avecConnexion(connection -> {
            String sql = "SELECT COUNT(*) FROM contrat WHERE employe_id = ? AND actif = 1";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, employeId);
                try (var resultat = statement.executeQuery()) {
                    if (!resultat.next()) {
                        throw new IllegalStateException("Comptage des contrats actifs impossible.");
                    }
                    return resultat.getInt(1);
                }
            }
        });
    }

    private void changerRole(long utilisateurId, String role) {
        database.enTransaction(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE utilisateur SET role = ? WHERE id = ?")) {
                statement.setString(1, role);
                statement.setLong(2, utilisateurId);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private List<JournalAudit> audit(String action) {
        return journal.rechercher(new FiltreJournalAudit(
                null, null, action, null, null, null, null, FiltreJournalAudit.LIMITE_DEFAUT, 0));
    }

    /** Delegue toutes les lectures mais refuse la creation du nouveau contrat. */
    private static final class RepositoryDefaillant implements ContratRepository {

        private final ContratRepository delegate;

        RepositoryDefaillant(ContratRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Optional<Contrat> findById(long contratId) {
            return delegate.findById(contratId);
        }

        @Override
        public Optional<Contrat> findActif(long employeId) {
            return delegate.findActif(employeId);
        }

        @Override
        public Optional<Contrat> findEnVigueurPour(long employeId, LocalDate date) {
            return delegate.findEnVigueurPour(employeId, date);
        }

        @Override
        public List<Contrat> findByEmployeId(long employeId) {
            return delegate.findByEmployeId(employeId);
        }

        @Override
        public Contrat save(Contrat contrat) {
            throw new RegleMetierException("Echec simule de creation du contrat.");
        }

        @Override
        public Contrat cloturer(long contratId, LocalDate dateFin) {
            return delegate.cloturer(contratId, dateFin);
        }
    }
}

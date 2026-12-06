package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.ModifierEmployeDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmployeServiceTest {

    @TempDir
    Path dossier;

    private JdbcEmployeRepository employes;
    private EmployeService service;
    private JdbcJournalAuditRepository journal;
    private Utilisateur admin;
    private Session sessionAdmin;
    private Session sessionComptable;
    private Session sessionExpiree;

    @BeforeEach
    void initialiser() {
        Database database = new Database(dossier.resolve("employes.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        AuditService auditService = new AuditService(new JdbcJournalAuditRepository(database));
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        employes = new JdbcEmployeRepository(database);
        journal = new JdbcJournalAuditRepository(database);
        service = new EmployeService(
                employes,
                new JdbcContratRepository(database),
                auditService,
                new SessionService(utilisateurs, auditService),
                database);

        admin = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptable = utilisateurs.findByLogin("comptable").orElseThrow();
        sessionAdmin = new Session(admin, Instant.now());
        sessionComptable = new Session(comptable, Instant.now());
        sessionExpiree =
                new Session(admin, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));
    }

    @Test
    void creeUnEmployeAvecToutesSesCoordonneesEtSonContrat() {
        NouvelEmployeDto dto = new NouvelEmployeDto(
                "MAT-100",
                "NGONO",
                "Marie",
                LocalDate.of(1992, 4, 12),
                Sexe.F,
                "Marié(e)",
                2,
                "Bonapriso, Douala",
                "699 11 22 33",
                "marie.ngono@paie237.cm",
                "CNPS-100",
                "M100000000001",
                "Afriland First Bank",
                "00123456789",
                LocalDate.of(2026, 1, 5),
                TypeContrat.CDD,
                LocalDate.of(2026, 12, 31),
                new BigDecimal("300000"),
                "Comptable",
                "Comptabilite");

        EmployeDto cree = service.creer(dto, sessionAdmin);

        assertThat(cree.id()).isNotNull();
        assertThat(cree.nomComplet()).isEqualTo("NGONO Marie");
        assertThat(cree.sexe()).isEqualTo(Sexe.F);
        assertThat(cree.situationFamiliale()).isEqualTo("Marié(e)");
        assertThat(cree.nombreEnfants()).isEqualTo(2);
        assertThat(cree.adresse()).isEqualTo("Bonapriso, Douala");
        assertThat(cree.numCnps()).isEqualTo("CNPS-100");
        assertThat(cree.numContribuable()).isEqualTo("M100000000001");
        assertThat(cree.banque()).isEqualTo("Afriland First Bank");
        assertThat(cree.numCompte()).isEqualTo("00123456789");
        assertThat(cree.statut()).isEqualTo(StatutEmploye.ACTIF);
        assertThat(cree.archive()).isFalse();
        ContratEmployeDto contrat = Objects.requireNonNull(cree.contrat());
        assertThat(contrat.type()).isEqualTo(TypeContrat.CDD);
        assertThat(contrat.salaireBase()).isEqualByComparingTo("300000");
        assertThat(contrat.service()).isEqualTo("Comptabilite");
        assertThat(contrat.dateFin()).isEqualTo(LocalDate.of(2026, 12, 31));

        assertThat(service.lister(sessionAdmin)).hasSize(1);
        assertThat(service.trouver(Objects.requireNonNull(cree.id()), sessionAdmin)
                        .contrat())
                .isEqualTo(contrat);
        assertThat(audit("CREATION_EMPLOYE")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurApres()).isEqualTo("MAT-100");
            assertThat(entree.description()).contains("NGONO Marie");
        });
    }

    @Test
    void refuseUnMatriculeDejaUtiliseEtLesDonneesInvalides() {
        service.creer(dto("MAT-100", "NGONO", "Marie", "Comptabilite"), sessionAdmin);

        assertThatThrownBy(() -> service.creer(dto("MAT-100", "MBALLA", "Jean", "Atelier"), sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("MAT-100");

        assertThatThrownBy(() -> service.creer(
                        new NouvelEmployeDto(
                                " ",
                                "MBALLA",
                                "Jean",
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
                                LocalDate.of(2026, 1, 5),
                                TypeContrat.CDI,
                                null,
                                new BigDecimal("300000"),
                                null,
                                "Atelier"),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("matricule");

        assertThatThrownBy(() -> service.creer(
                        new NouvelEmployeDto(
                                "MAT-101",
                                "MBALLA",
                                "Jean",
                                null,
                                null,
                                null,
                                -1,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                LocalDate.of(2026, 1, 5),
                                TypeContrat.CDI,
                                null,
                                new BigDecimal("300000"),
                                null,
                                "Atelier"),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("enfants");

        assertThatThrownBy(() -> service.creer(
                        new NouvelEmployeDto(
                                "MAT-102",
                                "MBALLA",
                                "Jean",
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
                                LocalDate.of(2026, 1, 5),
                                TypeContrat.CDI,
                                null,
                                new BigDecimal("0"),
                                null,
                                "Atelier"),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("positif");

        assertThatThrownBy(() -> service.creer(
                        new NouvelEmployeDto(
                                "MAT-103",
                                "MBALLA",
                                "Jean",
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
                                LocalDate.of(2026, 1, 5),
                                TypeContrat.CDD,
                                null,
                                new BigDecimal("300000"),
                                null,
                                "Atelier"),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("date de fin");
    }

    @Test
    void rechercheParMatriculeNomPrenomServiceEtStatut() {
        EmployeDto abena = service.creer(dto("MAT-200", "ABENA", "Alice", "Administration"), sessionAdmin);
        service.creer(dto("MAT-201", "MBALLA", "Bob", "Atelier"), sessionAdmin);

        assertThat(service.rechercher("MAT-201", sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("MBALLA Bob");
        assertThat(service.rechercher("abe", sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("ABENA Alice");
        assertThat(service.rechercher("Bob", sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("MBALLA Bob");
        assertThat(service.rechercher(null, null, "Atelier", sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("MBALLA Bob");
        assertThat(service.rechercher(null, StatutEmploye.ACTIF, null, sessionAdmin))
                .hasSize(2);

        changerStatut(Objects.requireNonNull(abena.id()), StatutEmploye.SUSPENDU);

        assertThat(service.rechercher(null, StatutEmploye.SUSPENDU, null, sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("ABENA Alice");
        assertThat(service.rechercher(null, StatutEmploye.ACTIF, null, sessionAdmin))
                .extracting(EmployeDto::nomComplet)
                .containsExactly("MBALLA Bob");
    }

    @Test
    void modifieLesChampsAdministratifsSansToucherAuContrat() {
        EmployeDto cree = service.creer(dto("MAT-300", "NGONO", "Marie", "Comptabilite"), sessionAdmin);
        long employeId = Objects.requireNonNull(cree.id());
        var contratInitial = Objects.requireNonNull(cree.contrat());

        EmployeDto modifie = service.modifier(
                employeId,
                new ModifierEmployeDto(
                        "MAT-300-B",
                        "NGONO",
                        "Marie-Claire",
                        LocalDate.of(1992, 4, 12),
                        Sexe.F,
                        "Marié(e)",
                        3,
                        "Akwa, Douala",
                        "699 44 55 66",
                        "marie.claire@paie237.cm",
                        "CNPS-300",
                        "M300000000001",
                        "BICEC",
                        "00987654321"),
                sessionAdmin);

        assertThat(modifie.id()).isEqualTo(employeId);
        assertThat(modifie.matricule()).isEqualTo("MAT-300-B");
        assertThat(modifie.prenom()).isEqualTo("Marie-Claire");
        assertThat(modifie.situationFamiliale()).isEqualTo("Marié(e)");
        assertThat(modifie.nombreEnfants()).isEqualTo(3);
        assertThat(modifie.adresse()).isEqualTo("Akwa, Douala");
        assertThat(modifie.banque()).isEqualTo("BICEC");
        assertThat(modifie.contrat()).isEqualTo(contratInitial);
        assertThat(modifie.dateEmbauche()).isEqualTo(cree.dateEmbauche());
        assertThat(audit("MODIFICATION_EMPLOYE")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurAvant()).contains("MAT-300");
            assertThat(entree.valeurApres()).contains("MAT-300-B");
        });

        assertThatThrownBy(() -> service.modifier(
                        employeId,
                        new ModifierEmployeDto(
                                "MAT-300-B",
                                " ",
                                "Marie",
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
                                null),
                        sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("nom");
    }

    @Test
    void archiveSeulementUnAdministrateurEtConserveLAudit() {
        EmployeDto cree = service.creer(dto("MAT-400", "ATANGANA", "Sylvie", "Commercial"), sessionAdmin);
        long employeId = Objects.requireNonNull(cree.id());

        assertThatThrownBy(() -> service.archiver(employeId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThat(service.lister(sessionAdmin)).hasSize(1);

        service.archiver(employeId, sessionAdmin);

        assertThat(service.lister(sessionAdmin)).isEmpty();
        assertThat(service.rechercher("ATANGANA", sessionAdmin)).isEmpty();
        EmployeDto archive = service.trouver(employeId, sessionAdmin);
        assertThat(archive.archive()).isTrue();
        assertThat(archive.statut()).isEqualTo(StatutEmploye.SORTI);
        assertThat(audit("ARCHIVAGE_EMPLOYE")).singleElement().satisfies(entree -> {
            assertThat(entree.valeurAvant()).isEqualTo("ACTIF");
            assertThat(entree.valeurApres()).isEqualTo("SORTI");
        });

        assertThatThrownBy(() -> service.archiver(employeId, sessionAdmin))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("deja archivee");
    }

    @Test
    void refuseUneSessionExpireeSurLesLecturesEtLesMutations() {
        assertThatThrownBy(() -> service.lister(sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.rechercher("NGONO", sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.trouver(1L, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.creer(dto("MAT-500", "NGONO", "Marie", "Comptabilite"), sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.archiver(1L, sessionExpiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
    }

    private void changerStatut(long employeId, StatutEmploye statut) {
        Employe existant =
                employes.findById(employeId).orElseThrow(() -> new AssertionError("Employe de test introuvable."));
        employes.save(new Employe(
                existant.id(),
                existant.matricule(),
                existant.nom(),
                existant.prenom(),
                existant.dateNaissance(),
                existant.sexe(),
                existant.situationFamiliale(),
                existant.nombreEnfants(),
                existant.adresse(),
                existant.telephone(),
                existant.email(),
                existant.numCnps(),
                existant.numContribuable(),
                existant.banque(),
                existant.numCompte(),
                existant.dateEmbauche(),
                statut,
                existant.archive()));
    }

    private List<JournalAudit> audit(String action) {
        return journal.rechercher(new FiltreJournalAudit(
                null, null, action, null, null, null, null, FiltreJournalAudit.LIMITE_DEFAUT, 0));
    }

    private static NouvelEmployeDto dto(String matricule, String nom, String prenom, String service) {
        return new NouvelEmployeDto(
                matricule,
                nom,
                prenom,
                null,
                null,
                null,
                0,
                null,
                "699 00 00 00",
                "test@paie237.cm",
                "CNPS-TEST",
                null,
                null,
                null,
                LocalDate.of(2026, 1, 5),
                TypeContrat.CDI,
                null,
                new BigDecimal("300000"),
                "Comptable",
                service);
    }
}

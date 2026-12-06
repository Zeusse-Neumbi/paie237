package cm.paie237.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ContratDto;
import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.ModifierEmployeDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Scenario d'integration de bout en bout : employe, contrat, paie et archivage sur une
 * base SQLite reelle, sans jeu de demonstration.
 *
 * <p>Le test prouve le parcours complet attendu par l'ecran Employes : creation avec
 * contrat CDI, modification de la fiche, changement de contrat avec historique, calcul
 * de deux periodes brouillon encadrant le changement, puis archivage. Chaque mutation
 * doit produire exactement une entree d'audit, sans doublon et sans secret.</p>
 */
class EmployeContratScenarioTest {

    private static final String MOT_DE_PASSE_ADMIN = "Admin@237!2026";
    private static final String MOT_DE_PASSE_COMPTABLE = "Comptable@237!2026";
    private static final String MATRICULE_INITIAL = "MAT-SC-001";
    private static final String MATRICULE_MODIFIE = "MAT-SC-002";
    private static final LocalDate EMBAUCHE = LocalDate.of(2026, 1, 5);
    private static final LocalDate DEBUT_NOUVEAU_CONTRAT = LocalDate.of(2026, 2, 1);
    private static final LocalDate FIN_ANCIEN_CONTRAT = DEBUT_NOUVEAU_CONTRAT.minusDays(1);

    @TempDir
    Path dossier;

    private AppConfig config;
    private JdbcJournalAuditRepository journal;
    private Session sessionAdmin;
    private Session sessionComptable;
    private long adminId;
    private long comptableId;

    @BeforeEach
    void initialiser() {
        config = AppConfig.creer(
                dossier.resolve("scenario-employe-contrat.db"), false, MOT_DE_PASSE_ADMIN, MOT_DE_PASSE_COMPTABLE);
        sessionAdmin = config.authentificationService().connecter("admin", MOT_DE_PASSE_ADMIN);
        sessionComptable = config.authentificationService().connecter("comptable", MOT_DE_PASSE_COMPTABLE);
        adminId = Objects.requireNonNull(sessionAdmin.utilisateurId(), "Identifiant admin manquant.");
        comptableId = Objects.requireNonNull(sessionComptable.utilisateurId(), "Identifiant comptable manquant.");
        journal = new JdbcJournalAuditRepository(config.database());
    }

    @AfterEach
    void fermer() {
        config.fermer();
    }

    @Test
    void parcourtLeCycleEmployeEtContratSansModifierLaPaieDeReference() {
        // 1. Creation de l'employe et de son contrat CDI.
        EmployeDto cree = config.employeService().creer(nouvelEmploye(), sessionAdmin);
        long employeId = Objects.requireNonNull(cree.id(), "Identifiant employe manquant.");
        ContratEmployeDto contratInitial = Objects.requireNonNull(cree.contrat(), "Contrat initial manquant.");
        Long contratInitialId = Objects.requireNonNull(contratInitial.id(), "Identifiant contrat initial manquant.");

        assertThat(cree.matricule()).isEqualTo(MATRICULE_INITIAL);
        assertThat(cree.statut()).isEqualTo(StatutEmploye.ACTIF);
        assertThat(cree.archive()).isFalse();
        assertThat(contratInitial.actif()).isTrue();
        assertThat(contratInitial.type()).isEqualTo(TypeContrat.CDI);
        assertThat(contratInitial.salaireBase()).isEqualByComparingTo("300000");
        assertThat(config.employeService().lister(sessionAdmin))
                .extracting(EmployeDto::matricule)
                .containsExactly(MATRICULE_INITIAL);
        assertThat(config.contratService().historique(employeId, sessionAdmin))
                .singleElement()
                .satisfies(contrat -> {
                    assertThat(contrat.id()).isEqualTo(contratInitialId);
                    assertThat(contrat.actif()).isTrue();
                });

        JournalAudit creation = audit("CREATION_EMPLOYE");
        assertThat(creation.entite()).isEqualTo("EMPLOYE");
        assertThat(creation.entiteId()).isEqualTo(employeId);
        assertThat(creation.utilisateurId()).isEqualTo(adminId);
        assertThat(creation.valeurAvant()).isNull();
        assertThat(creation.valeurApres()).isEqualTo(MATRICULE_INITIAL);
        assertThat(creation.description()).contains("NGONO Marie");

        // 2. Modification de la fiche administrative, sans toucher au contrat.
        EmployeDto modifie = config.employeService()
                .modifier(
                        employeId,
                        new ModifierEmployeDto(
                                MATRICULE_MODIFIE,
                                "NGONO",
                                "Marie-Claire",
                                LocalDate.of(1992, 4, 12),
                                Sexe.F,
                                null,
                                0,
                                "Akwa, Douala",
                                "699 44 55 66",
                                "marie.claire@paie237.cm",
                                "CNPS-SC-001",
                                "MSC000000001",
                                "BICEC",
                                "00987654321"),
                        sessionAdmin);

        assertThat(modifie.id()).isEqualTo(employeId);
        assertThat(modifie.matricule()).isEqualTo(MATRICULE_MODIFIE);
        assertThat(modifie.prenom()).isEqualTo("Marie-Claire");
        assertThat(modifie.adresse()).isEqualTo("Akwa, Douala");
        assertThat(modifie.contrat()).isEqualTo(contratInitial);

        JournalAudit modification = audit("MODIFICATION_EMPLOYE");
        assertThat(modification.entite()).isEqualTo("EMPLOYE");
        assertThat(modification.entiteId()).isEqualTo(employeId);
        assertThat(modification.utilisateurId()).isEqualTo(adminId);
        assertThat(modification.valeurAvant()).contains(MATRICULE_INITIAL, "NGONO Marie");
        assertThat(modification.valeurApres()).contains(MATRICULE_MODIFIE, "NGONO Marie-Claire");

        // 3. Changement de contrat : l'ancien est cloture la veille, le nouveau devient actif.
        ContratDto nouveauContrat = config.contratService()
                .changer(
                        employeId,
                        new NouveauContratDto(
                                TypeContrat.CDI,
                                DEBUT_NOUVEAU_CONTRAT,
                                null,
                                new BigDecimal("400000"),
                                "Comptable",
                                "Comptabilite",
                                "Cadre"),
                        sessionAdmin);
        Long nouveauContratId = Objects.requireNonNull(nouveauContrat.id(), "Identifiant nouveau contrat manquant.");

        List<ContratDto> historique = config.contratService().historique(employeId, sessionAdmin);
        assertThat(historique).hasSize(2);
        assertThat(historique).extracting(ContratDto::dateDebut).containsExactly(DEBUT_NOUVEAU_CONTRAT, EMBAUCHE);
        ContratDto ancienContrat = historique.get(1);
        assertThat(ancienContrat.id()).isEqualTo(contratInitialId);
        assertThat(ancienContrat.actif()).isFalse();
        assertThat(ancienContrat.dateFin()).isEqualTo(FIN_ANCIEN_CONTRAT);
        assertThat(ancienContrat.salaireBase()).isEqualByComparingTo("300000");
        ContratDto contratCourant = historique.getFirst();
        assertThat(contratCourant.id()).isEqualTo(nouveauContratId);
        assertThat(contratCourant.actif()).isTrue();
        assertThat(contratCourant.dateDebut()).isEqualTo(DEBUT_NOUVEAU_CONTRAT);
        assertThat(contratCourant.salaireBase()).isEqualByComparingTo("400000");

        JournalAudit changement = audit("CHANGEMENT_CONTRAT");
        assertThat(changement.entite()).isEqualTo("CONTRAT");
        assertThat(changement.entiteId()).isEqualTo(nouveauContratId);
        assertThat(changement.utilisateurId()).isEqualTo(adminId);
        assertThat(changement.valeurAvant()).contains("300000", "05/01/2026", "31/01/2026");
        assertThat(changement.valeurApres()).contains("400000", "01/02/2026");

        // 4. Deux periodes brouillon encadrent le changement de contrat.
        long periodeAvantId = creerPeriode(2026, 1);
        long periodeApresId = creerPeriode(2026, 2);
        assertThat(statutPeriode(periodeAvantId)).isEqualTo(StatutPeriode.BROUILLON);
        assertThat(statutPeriode(periodeApresId)).isEqualTo(StatutPeriode.BROUILLON);

        ResultatCalculDto avant = config.paieService().calculerPeriode(periodeAvantId, sessionAdmin);
        assertThat(avant.avertissements()).isEmpty();
        assertThat(avant.bulletins()).singleElement().satisfies(bulletin -> {
            verifierBulletinReference(bulletin);
            assertThat(bulletin.periode()).isEqualTo("janvier 2026");
        });
        assertThat(statutPeriode(periodeAvantId)).isEqualTo(StatutPeriode.CALCULEE);

        // Le bulletin reste fige : une relecture renvoie les memes valeurs de reference.
        assertThat(config.paieService().bulletinsPeriode(periodeAvantId, sessionAdmin))
                .singleElement()
                .satisfies(EmployeContratScenarioTest::verifierBulletinReference);

        ResultatCalculDto apres = config.paieService().calculerPeriode(periodeApresId, sessionAdmin);
        assertThat(apres.avertissements()).isEmpty();
        assertThat(apres.bulletins()).singleElement().satisfies(bulletin -> {
            assertThat(bulletin.matricule()).isEqualTo(MATRICULE_MODIFIE);
            assertThat(bulletin.periode()).isEqualTo("fevrier 2026");
            assertThat(bulletin.brut()).isEqualByComparingTo("400000");
            assertThat(bulletin.net()).isNotEqualByComparingTo("267269");
            assertThat(bulletin.coutEmployeur()).isNotEqualByComparingTo("346350");
            assertThat(bulletin.statut()).isEqualTo(StatutBulletin.CALCULE);
        });
        assertThat(statutPeriode(periodeApresId)).isEqualTo(StatutPeriode.CALCULEE);
        List<JournalAudit> statuts = entreesAudit("CHANGEMENT_STATUT_PERIODE");
        assertThat(statuts).hasSize(2);
        assertThat(statuts)
                .extracting(JournalAudit::entiteId)
                .containsExactlyInAnyOrder(periodeAvantId, periodeApresId);
        assertThat(statuts).allSatisfy(entree -> {
            assertThat(entree.utilisateurId()).isEqualTo(adminId);
            assertThat(entree.valeurAvant()).isEqualTo("BROUILLON");
            assertThat(entree.valeurApres()).isEqualTo("CALCULEE");
        });

        // 5. Archivage refuse au comptable, puis realise par l'administrateur.
        assertThatThrownBy(() -> config.employeService().archiver(employeId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThat(entreesAudit("ARCHIVAGE_EMPLOYE")).isEmpty();
        assertThat(config.employeService().lister(sessionAdmin)).hasSize(1);
        JournalAudit refus = audit("SESSION_REFUSEE");
        assertThat(refus.entite()).isEqualTo("UTILISATEUR");
        assertThat(refus.entiteId()).isEqualTo(comptableId);
        assertThat(refus.utilisateurId()).isEqualTo(comptableId);

        config.employeService().archiver(employeId, sessionAdmin);

        assertThat(config.employeService().lister(sessionAdmin)).isEmpty();
        assertThat(config.employeService().listerActifs(sessionAdmin)).isEmpty();
        assertThat(config.employeService().rechercher(MATRICULE_MODIFIE, sessionAdmin))
                .isEmpty();
        assertThat(config.employeService().rechercher("NGONO", sessionAdmin)).isEmpty();
        EmployeDto dossier = config.employeService().trouver(employeId, sessionAdmin);
        assertThat(dossier.archive()).isTrue();
        assertThat(dossier.statut()).isEqualTo(StatutEmploye.SORTI);

        JournalAudit archivage = audit("ARCHIVAGE_EMPLOYE");
        assertThat(archivage.entite()).isEqualTo("EMPLOYE");
        assertThat(archivage.entiteId()).isEqualTo(employeId);
        assertThat(archivage.utilisateurId()).isEqualTo(adminId);
        assertThat(archivage.valeurAvant()).isEqualTo("ACTIF");
        assertThat(archivage.valeurApres()).isEqualTo("SORTI");
        assertThat(archivage.description()).contains("NGONO Marie-Claire");

        // 6. Audit unique, complet et sans secret.
        List<JournalAudit> entrees = journal.rechercher(
                new FiltreJournalAudit(null, null, null, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0));
        assertThat(entrees).hasSize(9);
        assertThat(entrees.stream()
                        .map(entree -> entree.action() + "|" + entree.entite() + "|" + entree.entiteId())
                        .toList())
                .doesNotHaveDuplicates();
        assertThat(entrees.stream()
                        .filter(entree -> List.of(
                                        "CREATION_EMPLOYE",
                                        "MODIFICATION_EMPLOYE",
                                        "CHANGEMENT_CONTRAT",
                                        "ARCHIVAGE_EMPLOYE")
                                .contains(entree.action()))
                        .toList())
                .hasSize(4);
        verifierAbsenceDeSecret(entrees);
    }

    private static void verifierBulletinReference(BulletinDto bulletin) {
        assertThat(bulletin.matricule()).isEqualTo(MATRICULE_MODIFIE);
        assertThat(bulletin.brut()).isEqualByComparingTo("300000");
        assertThat(bulletin.net()).isEqualByComparingTo("267269");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("346350");
        assertThat(bulletin.statut()).isEqualTo(StatutBulletin.CALCULE);
    }

    private void verifierAbsenceDeSecret(List<JournalAudit> entrees) {
        Utilisateur admin = new JdbcUtilisateurRepository(config.database())
                .findByLogin("admin")
                .orElseThrow();
        Utilisateur comptable = new JdbcUtilisateurRepository(config.database())
                .findByLogin("comptable")
                .orElseThrow();
        String hashAdmin = Objects.requireNonNull(admin.motDePasseHash(), "Hash admin manquant.");
        String hashComptable = Objects.requireNonNull(comptable.motDePasseHash(), "Hash comptable manquant.");

        List<String> textes = entrees.stream()
                .flatMap(entree ->
                        Stream.of(entree.valeurAvant(), entree.valeurApres(), entree.description(), entree.machine()))
                .filter(Objects::nonNull)
                .toList();
        assertThat(textes).isNotEmpty();
        assertThat(textes)
                .allSatisfy(texte -> assertThat(texte)
                        .doesNotContain(MOT_DE_PASSE_ADMIN)
                        .doesNotContain(MOT_DE_PASSE_COMPTABLE)
                        .doesNotContain(hashAdmin)
                        .doesNotContain(hashComptable)
                        .doesNotContain("$2a$")
                        .doesNotContain("$2b$")
                        .doesNotContain("$2y$"));
    }

    private long creerPeriode(int annee, int mois) {
        YearMonth moisPaie = YearMonth.of(annee, mois);
        PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                .save(new PeriodePaie(
                        null, annee, mois, moisPaie.atDay(1), moisPaie.atEndOfMonth(), StatutPeriode.BROUILLON));
        return Objects.requireNonNull(periode.id(), "Identifiant periode manquant.");
    }

    private StatutPeriode statutPeriode(long periodeId) {
        return new JdbcPeriodePaieRepository(config.database())
                .findById(periodeId)
                .orElseThrow()
                .statut();
    }

    private List<JournalAudit> entreesAudit(String action) {
        return journal.rechercher(
                new FiltreJournalAudit(null, null, action, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0));
    }

    private JournalAudit audit(String action) {
        List<JournalAudit> entrees = entreesAudit(action);
        assertThat(entrees).as("Entrees d'audit " + action).hasSize(1);
        return entrees.getFirst();
    }

    private static NouvelEmployeDto nouvelEmploye() {
        return new NouvelEmployeDto(
                MATRICULE_INITIAL,
                "NGONO",
                "Marie",
                LocalDate.of(1992, 4, 12),
                Sexe.F,
                null,
                0,
                "Bonapriso, Douala",
                "699 11 22 33",
                "marie.ngono@paie237.cm",
                "CNPS-SC-000",
                "MSC000000000",
                "Afriland First Bank",
                "00123456789",
                EMBAUCHE,
                TypeContrat.CDI,
                null,
                new BigDecimal("300000"),
                "Comptable",
                "Comptabilite");
    }
}

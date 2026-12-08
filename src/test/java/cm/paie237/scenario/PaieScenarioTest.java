package cm.paie237.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ControleCalculDto;
import cm.paie237.application.dto.DiagnosticCalculDto;
import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.LigneBulletinDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.application.dto.SaisieElementPaieDto;
import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Scenario de paie mensuelle de bout en bout sur une base SQLite reelle, sans jeu de
 * demonstration et avec des comptes explicites.
 *
 * <p>Le test couvre la preparation d'une periode brouillon, les blocages et
 * avertissements avant calcul, la saisie d'elements variables (prime repetee, absence et
 * avance), le calcul fige des bulletins, le refus de validation au profil COMPTABLE, la
 * validation et la cloture par un administrateur, la lecture seule, la generation PDF et
 * Excel, puis l'audit complet sans doublon ni secret.</p>
 */
class PaieScenarioTest {

    private static final String MOT_DE_PASSE_ADMIN = "Admin@237!2026";
    private static final String MOT_DE_PASSE_COMPTABLE = "Comptable@237!2026";

    private static final String MATRICULE_PRIME = "MAT-PS-001";
    private static final String MATRICULE_REFERENCE = "MAT-PS-002";
    private static final String MATRICULE_CADRE = "MAT-PS-003";
    private static final LocalDate EMBAUCHE = LocalDate.of(2025, 1, 15);

    private static final int ANNEE = 2026;
    private static final int MOIS = 11;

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
                dossier.resolve("scenario-paie-mensuelle.db"), false, MOT_DE_PASSE_ADMIN, MOT_DE_PASSE_COMPTABLE);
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
    void derouleLaPaieMensuelleDeLaPreparationAuxDocuments() throws IOException {
        long periodeId = creerPeriode(ANNEE, MOIS);

        // 1. Periode brouillon vide : le controle signale le blocage avant toute saisie.
        ControleCalculDto controleVide = config.controlePaieService().controler(periodeId, sessionComptable);
        assertThat(controleVide.calculable()).isFalse();
        assertThat(controleVide.employesActifs()).isZero();
        assertThat(controleVide.referentielDisponible()).isTrue();
        assertThat(controleVide.blocages()).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.type()).isEqualTo(DiagnosticCalculDto.Type.AUCUN_EMPLOYE_ACTIF);
            assertThat(diagnostic.gravite()).isEqualTo(DiagnosticCalculDto.Gravite.BLOCAGE);
        });
        assertThat(config.paieService().bulletinsPeriode(periodeId, sessionAdmin))
                .isEmpty();

        // 2. Trois employes et leurs contrats CDI, dont un sans numero CNPS.
        EmployeDto employePrime =
                creerEmploye(MATRICULE_PRIME, "NGONO", "Alice", new BigDecimal("300000"), "CNPS-PS-001");
        EmployeDto employeReference =
                creerEmploye(MATRICULE_REFERENCE, "MBALLA", "Paul", new BigDecimal("300000"), null);
        EmployeDto employeCadre =
                creerEmploye(MATRICULE_CADRE, "ETOUNDI", "Claire", new BigDecimal("900000"), "CNPS-PS-003");
        long employePrimeId = idEmploye(employePrime);
        long employeCadreId = idEmploye(employeCadre);

        assertThat(config.employeService().listerActifs(sessionAdmin)).hasSize(3);
        assertThat(employePrime.contrat()).isNotNull();
        assertThat(Objects.requireNonNull(employePrime.contrat()).salaireBase()).isEqualByComparingTo("300000");
        assertThat(Objects.requireNonNull(employeCadre.contrat()).salaireBase()).isEqualByComparingTo("900000");

        ControleCalculDto controleAvantSaisie = config.controlePaieService().controler(periodeId, sessionComptable);
        assertThat(controleAvantSaisie.employesActifs()).isEqualTo(3);
        assertThat(controleAvantSaisie.employesEligibles()).isEqualTo(3);
        assertThat(controleAvantSaisie.blocages()).isEmpty();
        assertThat(controleAvantSaisie.calculable()).isTrue();
        assertThat(controleAvantSaisie.avertissements()).singleElement().satisfies(avertissement -> {
            assertThat(avertissement.type()).isEqualTo(DiagnosticCalculDto.Type.CNPS_MANQUANT);
            assertThat(avertissement.gravite()).isEqualTo(DiagnosticCalculDto.Gravite.AVERTISSEMENT);
            assertThat(avertissement.matricule()).isEqualTo(MATRICULE_REFERENCE);
        });

        // 3. Saisie des elements variables : deux primes multiples, une absence et une avance.
        List<ElementPaieDto> elements = config.elementPaieService()
                .enregistrer(
                        List.of(
                                SaisieElementPaieDto.montant(
                                        null, employePrimeId, periodeId, "PRIME", new BigDecimal("20000")),
                                SaisieElementPaieDto.montant(
                                        null, employePrimeId, periodeId, "PRIME", new BigDecimal("30000")),
                                SaisieElementPaieDto.quantite(
                                        null, employePrimeId, periodeId, "ABSENCE", new BigDecimal("2")),
                                SaisieElementPaieDto.montant(
                                        null, employePrimeId, periodeId, "AVANCE", new BigDecimal("30000"))),
                        List.of(),
                        sessionComptable);
        assertThat(elements).hasSize(4);
        assertThat(elements)
                .filteredOn(element -> "PRIME".equals(element.rubrique().code()))
                .extracting(ElementPaieDto::ligneNo)
                .containsExactly(1, 2);
        assertThat(elements).extracting(ElementPaieDto::id).doesNotHaveDuplicates();

        TotauxElementsDto totaux = config.elementPaieService().totaux(periodeId, sessionComptable);
        assertThat(totaux.nombreEmployesAvecSaisie()).isEqualTo(1);
        assertThat(totaux.nombreElements()).isEqualTo(4);
        assertThat(totaux.primes()).isEqualByComparingTo("50000");
        assertThat(totaux.absencesJours()).isEqualByComparingTo("2");
        assertThat(totaux.avances()).isEqualByComparingTo("30000");

        ControleCalculDto controleComplet = config.controlePaieService().controler(periodeId, sessionComptable);
        assertThat(controleComplet.elementsSaisis()).isEqualTo(4);
        assertThat(controleComplet.employesAvecElements()).isEqualTo(1);
        assertThat(controleComplet.blocages()).isEmpty();

        // 4. Calcul brouillon -> calculee par le comptable ; les avertissements ne bloquent pas.
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.BROUILLON);
        ResultatCalculDto resultat = config.paieService().calculerPeriode(periodeId, sessionComptable);
        assertThat(resultat.bulletins()).hasSize(3);
        assertThat(resultat.avertissements())
                .singleElement()
                .satisfies(avertissement -> assertThat(avertissement).contains(MATRICULE_REFERENCE, "CNPS"));
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.CALCULEE);

        BulletinDto bulletinPrime = bulletin(resultat, MATRICULE_PRIME);
        BulletinDto bulletinReference = bulletin(resultat, MATRICULE_REFERENCE);
        BulletinDto bulletinCadre = bulletin(resultat, MATRICULE_CADRE);
        verifierBulletinPrime(bulletinPrime);
        verifierReferenceT7(bulletinReference);
        verifierBulletinCadreT8(bulletinCadre);
        verifierTotaux(resultat.etat());

        // 5. Le comptable ne peut pas valider ; la periode reste calculee.
        assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, sessionComptable))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("administrateur");
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.CALCULEE);

        // 6. L'administrateur valide apres un recu conforme.
        RecuValidationDto recuAttente = config.etatPaieService().recuValidation(periodeId, sessionAdmin);
        assertThat(recuAttente.peutValider()).isTrue();
        assertThat(recuAttente.motifBlocage()).isNull();
        assertThat(recuAttente.effectif()).isEqualTo(3);
        assertThat(recuAttente.totalBrut()).isEqualByComparingTo("1520000");
        assertThat(recuAttente.totalRetenues()).isEqualByComparingTo("270453");
        assertThat(recuAttente.totalNet()).isEqualByComparingTo("1249547");
        assertThat(recuAttente.totalCoutEmployeur()).isEqualByComparingTo("1738040");
        assertThat(recuAttente.datePaiement()).isEqualTo(LocalDate.of(ANNEE, MOIS, 30));
        assertThat(recuAttente.cutoff()).isEqualTo(LocalDate.of(ANNEE, MOIS, 25));
        assertThat(recuAttente.variancesNonRevues()).isZero();

        RecuValidationDto recu = config.etatPaieService().valider(periodeId, sessionAdmin);
        assertThat(recu.valide()).isTrue();
        assertThat(recu.validePar()).isEqualTo("Administrateur PAIE 237");
        assertThat(recu.valideLe()).isNotNull();
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.VALIDEE);

        // 7. Lecture seule : saisie, recalcul et seconde validation refuses.
        EtatPaieVueDto vueValidee = config.etatPaieService().etat(periodeId, sessionAdmin);
        assertThat(vueValidee.calculee()).isTrue();
        assertThat(vueValidee.lectureSeule()).isTrue();
        assertThat(vueValidee.saisieAutorisee()).isFalse();
        assertThat(vueValidee.validationPossible()).isFalse();
        assertThat(vueValidee.variancesNonRevues()).isZero();
        assertThatThrownBy(() -> config.elementPaieService()
                        .creer(
                                SaisieElementPaieDto.montant(
                                        null, employePrimeId, periodeId, "PRIME", new BigDecimal("1000")),
                                sessionComptable))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("plus modifiables");
        assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("ne peut plus etre calculee");
        assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("impossible");

        // 8. Documents PDF et Excel generes depuis les bulletins figes.
        long bulletinReferenceId = Objects.requireNonNull(bulletinReference.id(), "Identifiant bulletin manquant.");
        Path pdf = dossier.resolve("bulletin-reference.pdf");
        try (OutputStream sortie = Files.newOutputStream(pdf)) {
            config.bulletinDocumentService()
                    .genererPdf(bulletinReference.employeId(), periodeId, sessionComptable, sortie);
        }
        byte[] octetsPdf = Files.readAllBytes(pdf);
        assertThat(new String(octetsPdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            String texte = new PDFTextStripper().getText(document);
            assertThat(texte)
                    .contains(
                            bulletinReference.numero(),
                            bulletinReference.matricule(),
                            bulletinReference.nomComplet(),
                            "PAIE 237 SARL",
                            "NET À PAYER");
        }

        Path excel = dossier.resolve("etat-des-paies.xlsx");
        try (OutputStream sortie = Files.newOutputStream(excel)) {
            config.etatPaieDocumentService().exporterExcel(periodeId, sessionComptable, sortie);
        }
        try (Workbook classeur = WorkbookFactory.create(excel.toFile())) {
            Sheet feuille = classeur.getSheet("État des paies");
            assertThat(feuille).isNotNull();
            Row totauxExcel = Objects.requireNonNull(feuille.getRow(8), "Ligne des totaux Excel");
            assertThat(totauxExcel.getCell(1).getStringCellValue()).isEqualTo("Effectif : 3");
            assertThat(BigDecimal.valueOf(totauxExcel.getCell(2).getNumericCellValue()))
                    .isEqualByComparingTo("1520000");
            assertThat(BigDecimal.valueOf(totauxExcel.getCell(9).getNumericCellValue()))
                    .isEqualByComparingTo("1249547");
            assertThat(BigDecimal.valueOf(totauxExcel.getCell(11).getNumericCellValue()))
                    .isEqualByComparingTo("1738040");
        }

        // 9. Cloture administrateur : statut terminal et lecture seule conservee.
        config.periodePaieService().changerStatut(periodeId, StatutPeriode.CLOTUREE, sessionAdmin);
        assertThat(statutPeriode(periodeId)).isEqualTo(StatutPeriode.CLOTUREE);
        EtatPaieVueDto vueCloturee = config.etatPaieService().etat(periodeId, sessionAdmin);
        assertThat(vueCloturee.lectureSeule()).isTrue();
        assertThat(vueCloturee.saisieAutorisee()).isFalse();
        assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, sessionAdmin))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("ne peut plus etre calculee");

        // 10. Audit : une entree par operation, aucun doublon, aucun secret.
        List<JournalAudit> entrees = journal.rechercher(
                new FiltreJournalAudit(null, null, null, null, null, null, null, FiltreJournalAudit.LIMITE_MAX, 0));
        assertThat(entrees).hasSize(15);
        assertThat(entrees)
                .extracting(entree -> entree.action() + "|" + entree.entite() + "|" + entree.entiteId() + "|"
                        + entree.valeurAvant() + "|" + entree.valeurApres())
                .doesNotHaveDuplicates();

        verifierAuditConnexions(entrees);
        verifierAuditEmployes(entrees, employePrimeId, idEmploye(employeReference), employeCadreId);
        verifierAuditElements(entrees);
        verifierAuditValidation(entrees, periodeId);
        verifierAuditDocuments(entrees, periodeId, bulletinReferenceId);
        verifierAbsenceDeSecret(entrees);
    }

    private static void verifierBulletinPrime(BulletinDto bulletin) {
        assertThat(bulletin.matricule()).isEqualTo(MATRICULE_PRIME);
        assertThat(bulletin.brut()).isEqualByComparingTo("320000");
        assertThat(bulletin.cotisationsSalarie()).isEqualByComparingTo("16640");
        assertThat(bulletin.cfcSalarie()).isEqualByComparingTo("3200");
        assertThat(bulletin.irpp()).isEqualByComparingTo("17001");
        assertThat(bulletin.cac()).isEqualByComparingTo("1700");
        assertThat(bulletin.autresRetenues()).isEqualByComparingTo("30000");
        assertThat(bulletin.net()).isEqualByComparingTo("254659");
        assertThat(bulletin.cotisationsPatronales()).isEqualByComparingTo("49440");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("369440");

        assertThat(ligne(bulletin, "SALAIRE_BASE").montant()).isEqualByComparingTo("300000");
        assertThat(bulletin.lignes().stream()
                        .filter(ligne -> "PRIME".equals(ligne.code()))
                        .map(LigneBulletinDto::montant)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("50000");
        assertThat(ligne(bulletin, "ABSENCE").montant()).isEqualByComparingTo("30000");
        assertThat(ligne(bulletin, "AVANCE").montant()).isEqualByComparingTo("30000");
    }

    private static void verifierReferenceT7(BulletinDto bulletin) {
        assertThat(bulletin.matricule()).isEqualTo(MATRICULE_REFERENCE);
        assertThat(bulletin.brut()).isEqualByComparingTo("300000");
        assertThat(bulletin.cotisationsSalarie()).isEqualByComparingTo("15600");
        assertThat(bulletin.cfcSalarie()).isEqualByComparingTo("3000");
        assertThat(bulletin.irpp()).isEqualByComparingTo("15573");
        assertThat(bulletin.cac()).isEqualByComparingTo("1558");
        assertThat(bulletin.autresRetenues()).isZero();
        assertThat(bulletin.net()).isEqualByComparingTo("267269");
        assertThat(bulletin.cotisationsPatronales()).isEqualByComparingTo("46350");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("346350");
    }

    private static void verifierBulletinCadreT8(BulletinDto bulletin) {
        assertThat(bulletin.matricule()).isEqualTo(MATRICULE_CADRE);
        assertThat(bulletin.brut()).isEqualByComparingTo("900000");
        LigneBulletinDto cnps = ligne(bulletin, "CNPS_PENSION");
        assertThat(Objects.requireNonNull(cnps.base(), "Base CNPS manquante.")).isEqualByComparingTo("750000");
        assertThat(cnps.montant()).isEqualByComparingTo("31500");
        assertThat(bulletin.cfcSalarie()).isEqualByComparingTo("9000");
        assertThat(bulletin.irpp()).isEqualByComparingTo("119892");
        assertThat(bulletin.cac()).isEqualByComparingTo("11989");
        assertThat(bulletin.net()).isEqualByComparingTo("727619");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("1022250");
    }

    private static void verifierTotaux(EtatPaieDto etat) {
        assertThat(etat.nombreBulletins()).isEqualTo(3);
        assertThat(etat.totalBrut()).isEqualByComparingTo("1520000");
        assertThat(etat.totalRetenues()).isEqualByComparingTo("270453");
        assertThat(etat.totalNet()).isEqualByComparingTo("1249547");
        assertThat(etat.totalCoutEmployeur()).isEqualByComparingTo("1738040");
    }

    private void verifierAuditConnexions(List<JournalAudit> entrees) {
        List<JournalAudit> connexions = filtrer(entrees, "CONNEXION");
        assertThat(connexions).hasSize(2);
        assertThat(connexions).extracting(JournalAudit::utilisateurId).containsExactlyInAnyOrder(adminId, comptableId);
    }

    private void verifierAuditEmployes(
            List<JournalAudit> entrees, long employePrimeId, long employeReferenceId, long employeCadreId) {
        List<JournalAudit> creations = filtrer(entrees, "CREATION_EMPLOYE");
        assertThat(creations).hasSize(3);
        assertThat(creations).extracting(JournalAudit::utilisateurId).containsOnly(adminId);
        assertThat(creations)
                .extracting(JournalAudit::valeurApres)
                .containsExactlyInAnyOrder(MATRICULE_PRIME, MATRICULE_REFERENCE, MATRICULE_CADRE);
        assertThat(creations)
                .extracting(JournalAudit::entiteId)
                .containsExactlyInAnyOrder(employePrimeId, employeReferenceId, employeCadreId);
    }

    private void verifierAuditElements(List<JournalAudit> entrees) {
        List<JournalAudit> creations = filtrer(entrees, "CREATION_ELEMENT_PAIE");
        assertThat(creations).hasSize(4);
        assertThat(creations).extracting(JournalAudit::entite).containsOnly("ELEMENT_PAIE");
        assertThat(creations).extracting(JournalAudit::utilisateurId).containsOnly(comptableId);
        assertThat(creations).extracting(JournalAudit::entiteId).doesNotHaveDuplicates();
    }

    private void verifierAuditValidation(List<JournalAudit> entrees, long periodeId) {
        List<JournalAudit> statuts = filtrer(entrees, "CHANGEMENT_STATUT_PERIODE");
        assertThat(statuts).hasSize(3);
        assertThat(statuts)
                .extracting(entree -> entree.valeurAvant() + "->" + entree.valeurApres())
                .containsExactly("VALIDEE->CLOTUREE", "CALCULEE->VALIDEE", "BROUILLON->CALCULEE");
        assertThat(statuts).extracting(JournalAudit::utilisateurId).containsExactly(adminId, adminId, comptableId);
        assertThat(statuts).extracting(JournalAudit::entiteId).containsOnly(periodeId);

        List<JournalAudit> refusValidation = filtrer(entrees, "SESSION_REFUSEE");
        assertThat(refusValidation).hasSize(1);
        JournalAudit refus = refusValidation.getFirst();
        assertThat(refus.entite()).isEqualTo("UTILISATEUR");
        assertThat(refus.entiteId()).isEqualTo(comptableId);
        assertThat(refus.utilisateurId()).isEqualTo(comptableId);
        assertThat(refus.description()).contains("Role insuffisant");
    }

    private void verifierAuditDocuments(List<JournalAudit> entrees, long periodeId, long bulletinId) {
        List<JournalAudit> generationsPdf = filtrer(entrees, "GENERATION_BULLETIN_PDF");
        assertThat(generationsPdf).hasSize(1);
        JournalAudit pdf = generationsPdf.getFirst();
        assertThat(pdf.entite()).isEqualTo("BULLETIN");
        assertThat(pdf.entiteId()).isEqualTo(bulletinId);
        assertThat(pdf.utilisateurId()).isEqualTo(comptableId);
        assertThat(pdf.description()).contains(MATRICULE_REFERENCE, "novembre 2026");

        List<JournalAudit> exportsExcel = filtrer(entrees, "EXPORT_ETAT_PAIE_EXCEL");
        assertThat(exportsExcel).hasSize(1);
        JournalAudit excel = exportsExcel.getFirst();
        assertThat(excel.entite()).isEqualTo("PERIODE_PAIE");
        assertThat(excel.entiteId()).isEqualTo(periodeId);
        assertThat(excel.utilisateurId()).isEqualTo(comptableId);
        assertThat(excel.description()).contains("novembre 2026", "3 bulletins", "1249547");
    }

    private void verifierAbsenceDeSecret(List<JournalAudit> entrees) {
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(config.database());
        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        Utilisateur comptable = utilisateurs.findByLogin("comptable").orElseThrow();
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

    private EmployeDto creerEmploye(
            String matricule, String nom, String prenom, BigDecimal salaire, @Nullable String numCnps) {
        return config.employeService()
                .creer(
                        new NouvelEmployeDto(
                                matricule,
                                nom,
                                prenom,
                                LocalDate.of(1990, 1, 1),
                                null,
                                null,
                                0,
                                "Douala",
                                "699 00 00 00",
                                "contact-" + matricule + "@paie237.cm",
                                numCnps,
                                "CN-" + matricule,
                                "Afriland First Bank",
                                "001" + matricule,
                                EMBAUCHE,
                                TypeContrat.CDI,
                                null,
                                salaire,
                                "Comptable",
                                "Comptabilite"),
                        sessionAdmin);
    }

    private long creerPeriode(int annee, int mois) {
        YearMonth moisPaie = YearMonth.of(annee, mois);
        PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                .save(new PeriodePaie(
                        null, annee, mois, moisPaie.atDay(1), moisPaie.atEndOfMonth(), StatutPeriode.BROUILLON));
        return Objects.requireNonNull(periode.id(), "Identifiant periode manquant.");
    }

    private StatutPeriode statutPeriode(long periodeId) {
        return config.periodePaieService().trouver(periodeId, sessionAdmin).statut();
    }

    private static long idEmploye(EmployeDto employe) {
        return Objects.requireNonNull(employe.id(), "Identifiant employe manquant : " + employe.matricule());
    }

    private static BulletinDto bulletin(ResultatCalculDto resultat, String matricule) {
        return resultat.bulletins().stream()
                .filter(bulletin -> bulletin.matricule().equals(matricule))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Bulletin absent pour " + matricule + "."));
    }

    private static LigneBulletinDto ligne(BulletinDto bulletin, String code) {
        return bulletin.lignes().stream()
                .filter(ligne -> ligne.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Ligne absente du bulletin " + bulletin.numero() + " : " + code));
    }

    private static List<JournalAudit> filtrer(List<JournalAudit> entrees, String action) {
        return entrees.stream().filter(entree -> action.equals(entree.action())).toList();
    }
}

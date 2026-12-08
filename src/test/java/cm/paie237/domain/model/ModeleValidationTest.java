package cm.paie237.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verrouille les invariants et les branches de validation des objets du domaine. */
class ModeleValidationTest {

    private static final LocalDate DEBUT = LocalDate.of(2024, 1, 15);

    @Test
    @SuppressWarnings("NullAway")
    void employeValideEtRefuseLesChampsObligatoires() {
        Employe employe = employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.ACTIF, false);

        assertThat(employe.nomComplet()).isEqualTo("NGONO Marie");
        assertThat(employe.estActif()).isTrue();
        assertThat(employe.archiver().estActif()).isFalse();
        assertThat(employe.avecId(2L).id()).isEqualTo(2L);

        assertThat(employe(null, "MAT-001", "NGONO", "Marie", StatutEmploye.ACTIF, false)
                        .id())
                .isNull();
        assertThatThrownBy(() -> employe(1L, " ", "NGONO", "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> employe(1L, "MAT-001", null, "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> employe(1L, "MAT-001", "NGONO", " ", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Employe(
                        1L,
                        "MAT-001",
                        "NGONO",
                        "Marie",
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
                        DEBUT,
                        StatutEmploye.ACTIF,
                        false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Employe(
                        1L,
                        "MAT-001",
                        "NGONO",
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
                        null,
                        null,
                        StatutEmploye.ACTIF,
                        false))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratValideEtRefuseLesIncoherences() {
        Contrat contrat = contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("300000"), true);

        assertThat(contrat.estActifPour(DEBUT)).isTrue();
        assertThat(contrat.estActifPour(DEBUT.minusDays(1))).isFalse();
        assertThat(contrat.desactiver().actif()).isFalse();
        assertThat(contrat.avecId(2L).id()).isEqualTo(2L);

        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, null, BigDecimal.ZERO, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> contrat(1L, TypeContrat.CDI, DEBUT, DEBUT.minusDays(1), new BigDecimal("300000"), true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDD, DEBUT, null, new BigDecimal("300000"), true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Contrat(
                        1L, null, TypeContrat.CDI, DEBUT, null, new BigDecimal("300000"), null, null, null, true))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void employeNormaliseLesChampsObligatoiresEtAppliqueLeStatutParDefaut() {
        Employe employe = new Employe(
                null,
                " MAT-001 ",
                " NGONO ",
                " Marie ",
                null,
                null,
                null,
                2,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                DEBUT,
                null,
                false);

        assertThat(employe.id()).isNull();
        assertThat(employe.matricule()).isEqualTo("MAT-001");
        assertThat(employe.nom()).isEqualTo("NGONO");
        assertThat(employe.prenom()).isEqualTo("Marie");
        assertThat(employe.nomComplet()).isEqualTo("NGONO Marie");
        assertThat(employe.nombreEnfants()).isEqualTo(2);
        assertThat(employe.statut()).isEqualTo(StatutEmploye.ACTIF);
        assertThat(employe.estActif()).isTrue();
    }

    @Test
    @SuppressWarnings("NullAway")
    void employeRefuseLesChampsObligatoiresNulsOuVides() {
        assertThatThrownBy(() -> employe(1L, null, "NGONO", "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ matricule");
        assertThatThrownBy(() -> employe(1L, " ", "NGONO", "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ matricule");
        assertThatThrownBy(() -> employe(1L, "MAT-001", null, "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ nom");
        assertThatThrownBy(() -> employe(1L, "MAT-001", " ", "Marie", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ nom");
        assertThatThrownBy(() -> employe(1L, "MAT-001", "NGONO", null, StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ prenom");
        assertThatThrownBy(() -> employe(1L, "MAT-001", "NGONO", " ", StatutEmploye.ACTIF, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("champ prenom");
        assertThatThrownBy(() -> new Employe(
                        1L,
                        "MAT-001",
                        "NGONO",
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
                        null,
                        null,
                        StatutEmploye.ACTIF,
                        false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("date d'embauche");
    }

    @Test
    void employeValideLesBornesDuNombreDEnfants() {
        assertThat(employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.ACTIF, false)
                        .nombreEnfants())
                .isZero();
        assertThat(new Employe(
                                1L,
                                "MAT-001",
                                "NGONO",
                                "Marie",
                                null,
                                null,
                                null,
                                3,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                DEBUT,
                                StatutEmploye.ACTIF,
                                false)
                        .nombreEnfants())
                .isEqualTo(3);
        assertThatThrownBy(() -> new Employe(
                        1L,
                        "MAT-001",
                        "NGONO",
                        "Marie",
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
                        DEBUT,
                        StatutEmploye.ACTIF,
                        false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("enfants");
    }

    @Test
    void employeDistingueLesStatutsEtLArchivage() {
        Employe actif = employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.ACTIF, false);
        assertThat(actif.estActif()).isTrue();
        assertThat(employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.ACTIF, true)
                        .estActif())
                .isFalse();
        assertThat(employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.SUSPENDU, false)
                        .estActif())
                .isFalse();
        assertThat(employe(1L, "MAT-001", "NGONO", "Marie", StatutEmploye.SORTI, false)
                        .estActif())
                .isFalse();

        Employe archive = actif.archiver();
        assertThat(archive.id()).isEqualTo(1L);
        assertThat(archive.matricule()).isEqualTo("MAT-001");
        assertThat(archive.nomComplet()).isEqualTo("NGONO Marie");
        assertThat(archive.statut()).isEqualTo(StatutEmploye.SORTI);
        assertThat(archive.archive()).isTrue();
        assertThat(archive.estActif()).isFalse();
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratRefuseLesReferencesObligatoiresNulles() {
        BigDecimal salaire = new BigDecimal("300000");

        assertThatThrownBy(() -> new Contrat(null, null, TypeContrat.CDI, DEBUT, null, salaire, null, null, null, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("employe");
        assertThatThrownBy(() -> new Contrat(null, 1L, null, DEBUT, null, salaire, null, null, null, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("type de contrat");
        assertThatThrownBy(() -> new Contrat(null, 1L, TypeContrat.CDI, null, null, salaire, null, null, null, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("date de debut");
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratRefuseUnSalaireNulNegatifOuArrondiAZero() {
        assertThatThrownBy(() -> new Contrat(null, 1L, TypeContrat.CDI, DEBUT, null, null, null, null, null, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("salaire de base");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, null, BigDecimal.ZERO, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictement positif");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("-1"), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictement positif");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("-0.01"), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictement positif");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("0.49"), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictement positif");
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratArronditLeSalaireAuFrancAvecHalfUp() {
        Contrat arrondiInferieur = contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("300000.49"), true);
        Contrat arrondiSuperieur = contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("300000.50"), true);
        Contrat demiFranc = contrat(1L, TypeContrat.CDI, DEBUT, null, new BigDecimal("0.5"), true);

        assertThat(arrondiInferieur.salaireBase()).isEqualTo(new BigDecimal("300000"));
        assertThat(arrondiInferieur.salaireBase().scale()).isZero();
        assertThat(arrondiSuperieur.salaireBase()).isEqualTo(new BigDecimal("300001"));
        assertThat(demiFranc.salaireBase()).isEqualTo(BigDecimal.ONE);
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratAppliqueLesReglesDeDateDeFin() {
        BigDecimal salaire = new BigDecimal("300000");
        LocalDate fin = DEBUT.plusMonths(3);

        assertThat(contrat(1L, TypeContrat.CDD, DEBUT, fin, salaire, true).dateFin())
                .isEqualTo(fin);
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDD, DEBUT, null, salaire, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("date de fin");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDD, DEBUT, DEBUT.minusDays(1), salaire, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preceder");
        assertThatThrownBy(() -> contrat(1L, TypeContrat.CDI, DEBUT, DEBUT.minusDays(1), salaire, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preceder");

        Contrat memeJour = contrat(1L, TypeContrat.CDD, DEBUT, DEBUT, salaire, true);
        assertThat(memeJour.dateFin()).isEqualTo(DEBUT);
        assertThat(contrat(1L, TypeContrat.CDI, DEBUT, null, salaire, true).dateFin())
                .isNull();
    }

    @Test
    @SuppressWarnings("NullAway")
    void contratEstActifSurLesBornesDeSaPeriode() {
        BigDecimal salaire = new BigDecimal("300000");
        LocalDate fin = DEBUT.plusMonths(3);

        Contrat cdd = contrat(1L, TypeContrat.CDD, DEBUT, fin, salaire, true);
        assertThat(cdd.estActifPour(DEBUT.minusDays(1))).isFalse();
        assertThat(cdd.estActifPour(DEBUT)).isTrue();
        assertThat(cdd.estActifPour(fin.minusDays(1))).isTrue();
        assertThat(cdd.estActifPour(fin)).isTrue();
        assertThat(cdd.estActifPour(fin.plusDays(1))).isFalse();
        assertThat(cdd.desactiver().estActifPour(DEBUT)).isFalse();
        assertThat(cdd.desactiver().estActifPour(fin)).isFalse();

        Contrat cdi = contrat(2L, TypeContrat.CDI, DEBUT, null, salaire, true);
        assertThat(cdi.estActifPour(DEBUT.minusDays(1))).isFalse();
        assertThat(cdi.estActifPour(DEBUT)).isTrue();
        assertThat(cdi.estActifPour(DEBUT.plusYears(10))).isTrue();

        Contrat jourUnique = contrat(3L, TypeContrat.CDD, DEBUT, DEBUT, salaire, true);
        assertThat(jourUnique.estActifPour(DEBUT.minusDays(1))).isFalse();
        assertThat(jourUnique.estActifPour(DEBUT)).isTrue();
        assertThat(jourUnique.estActifPour(DEBUT.plusDays(1))).isFalse();
    }

    @Test
    @SuppressWarnings("NullAway")
    void utilisateurGereLeVerrouillage() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 11, 29, 10, 0);
        Utilisateur utilisateur = utilisateur(1L, true, 0, null);

        assertThat(utilisateur.estVerrouille(maintenant)).isFalse();
        assertThat(utilisateur.avecSucces(maintenant).derniereConnexion()).isEqualTo(maintenant);
        assertThat(utilisateur.avecVerrouillageExpire().tentatives()).isZero();

        Utilisateur verrouille = utilisateur.avecEchec(maintenant, 1, Duration.ofMinutes(15));
        assertThat(verrouille.estVerrouille(maintenant)).isTrue();
        assertThat(verrouille.avecVerrouillageExpire().estVerrouille(maintenant))
                .isFalse();
        assertThat(verrouille.avecId(2L).id()).isEqualTo(2L);

        assertThatThrownBy(() -> utilisateur(1L, true, -1, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Utilisateur(1L, " ", "hash", "Nom", Role.ADMIN, true, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Utilisateur(1L, "admin", " ", "Nom", Role.ADMIN, true, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Utilisateur(1L, "admin", "hash", " ", Role.ADMIN, true, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Utilisateur(1L, "admin", "hash", "Nom", null, true, 0, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void periodePaieValideLeCalendrier() {
        PeriodePaie periode = new PeriodePaie(
                1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON);

        assertThat(periode.libelle()).isEqualTo("novembre 2026");
        assertThat(periode.estCloturee()).isFalse();
        assertThat(periode.avecStatut(StatutPeriode.CLOTUREE).estCloturee()).isTrue();
        assertThat(periode.avecId(2L).id()).isEqualTo(2L);
        assertThat(PeriodePaie.nomMois(1)).isEqualTo("janvier");
        assertThat(PeriodePaie.nomMois(12)).isEqualTo("decembre");

        assertThatThrownBy(() -> new PeriodePaie(
                        1L, 1999, 1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), StatutPeriode.BROUILLON))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PeriodePaie(
                        1L, 2026, 0, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), StatutPeriode.BROUILLON))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PeriodePaie(
                        1L, 2026, 13, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), StatutPeriode.BROUILLON))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PeriodePaie(
                        1L, 2026, 1, LocalDate.of(2026, 1, 31), LocalDate.of(2026, 1, 1), StatutPeriode.BROUILLON))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PeriodePaie.nomMois(13)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void rubriqueEtEntrepriseValidentLeursChamps() {
        Rubrique rubrique = new Rubrique(1L, " prime ", "Prime", TypeRubrique.GAIN, true, true, true, true, 20, true);

        assertThat(rubrique.code()).isEqualTo("PRIME");
        assertThat(rubrique.estGain()).isTrue();
        assertThat(rubrique.estRetenue()).isFalse();
        assertThat(new Entreprise(1L, " PAIE 237 ", null, null, null, null, null, null).nom())
                .isEqualTo("PAIE 237");

        assertThatThrownBy(() -> new Rubrique(1L, " ", "Prime", TypeRubrique.GAIN, true, true, true, true, 20, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rubrique(1L, "PRIME", " ", TypeRubrique.GAIN, true, true, true, true, 20, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rubrique(1L, "PRIME", "Prime", null, true, true, true, true, 20, true))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Entreprise(1L, " ", null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void bulletinEtLigneValidentLesMontants() {
        Bulletin bulletin = new Bulletin(
                1L,
                1L,
                1L,
                "B-001",
                BigDecimal.TEN,
                BigDecimal.ONE,
                BigDecimal.ONE,
                BigDecimal.ONE,
                BigDecimal.ONE,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                BigDecimal.ONE,
                BigDecimal.TEN,
                StatutBulletin.CALCULE,
                List.of());

        assertThat(bulletin.totalRetenues()).isEqualByComparingTo("3");
        assertThat(new Bulletin(
                                null,
                                1L,
                                1L,
                                "B-002",
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                null,
                                null)
                        .lignes())
                .isEmpty();
        assertThat(bulletin.avecId(2L).id()).isEqualTo(2L);

        assertThatThrownBy(() -> new Bulletin(
                        1L,
                        1L,
                        1L,
                        " ",
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        StatutBulletin.CALCULE,
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Bulletin(
                        1L,
                        1L,
                        1L,
                        "B",
                        new BigDecimal("-1"),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        StatutBulletin.CALCULE,
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        LigneBulletin ligne =
                new LigneBulletin("PRIME", "Prime", SensLigne.GAIN, BigDecimal.TEN, null, BigDecimal.ONE, 1);
        assertThat(ligne.taux()).isNull();
        assertThat(new LigneBulletin("PRIME", "Prime", SensLigne.GAIN, null, null, null, 1).base())
                .isEqualByComparingTo("0");

        assertThatThrownBy(
                        () -> new LigneBulletin(" ", "Prime", SensLigne.GAIN, BigDecimal.ZERO, null, BigDecimal.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new LigneBulletin("PRIME", " ", SensLigne.GAIN, BigDecimal.ZERO, null, BigDecimal.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LigneBulletin("PRIME", "Prime", null, BigDecimal.ZERO, null, BigDecimal.ONE, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LigneBulletin(
                        "PRIME", "Prime", SensLigne.INFORMATION, BigDecimal.ZERO, null, BigDecimal.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LigneBulletin(
                        "PRIME", "Prime", SensLigne.GAIN, new BigDecimal("-1"), null, BigDecimal.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void journalAuditValideLesChamps() {
        JournalAudit audit = JournalAudit.maintenant(null, "TEST", "ENTITE", null, null, null, null);

        assertThat(audit.action()).isEqualTo("TEST");
        assertThat(audit.description()).isNull();
        assertThatThrownBy(() -> JournalAudit.maintenant(null, " ", "ENTITE", null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> JournalAudit.maintenant(null, "TEST", " ", null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void elementPaieValideLesValeurs() {
        Rubrique rubrique = new Rubrique(1L, "PRIME", "Prime", TypeRubrique.GAIN, true, true, true, true, 20, true);
        ElementPaie element = new ElementPaie(1L, 1L, 1L, rubrique, 1, null, null, null, null);

        assertThat(element.base()).isEqualByComparingTo("0");
        assertThat(element.quantite()).isEqualByComparingTo("1");
        assertThat(element.montant()).isEqualByComparingTo("0");
        assertThat(element.avecId(2L).id()).isEqualTo(2L);

        assertThatThrownBy(() -> new ElementPaie(
                        1L, 1L, 1L, rubrique, 0, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementPaie(
                        1L, 1L, 1L, rubrique, 1, new BigDecimal("-1"), BigDecimal.ONE, null, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementPaie(
                        1L, 1L, 1L, rubrique, 1, BigDecimal.ZERO, new BigDecimal("-1"), null, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementPaie(
                        1L, 1L, 1L, rubrique, 1, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementPaie(
                        1L,
                        1L,
                        1L,
                        rubrique,
                        1,
                        BigDecimal.ZERO,
                        BigDecimal.ONE,
                        new BigDecimal("-0.10"),
                        BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("taux");
        assertThatThrownBy(() ->
                        new ElementPaie(1L, 1L, 1L, null, 1, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ZERO))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void elementPaieNormaliseLeCommentaire() {
        Rubrique rubrique = new Rubrique(1L, "PRIME", "Prime", TypeRubrique.GAIN, true, true, true, true, 20, true);
        ElementPaie sans = new ElementPaie(1L, 1L, 1L, rubrique, 1, null, null, null, null);

        assertThat(sans.commentaire()).isNull();
        assertThat(sans.avecCommentaire("  Note interne  ").commentaire()).isEqualTo("Note interne");
        assertThat(sans.avecCommentaire("   ").commentaire()).isNull();
        assertThat(sans.avecCommentaire("a".repeat(CommentaireElement.LONGUEUR_MAX))
                        .commentaire())
                .hasSize(CommentaireElement.LONGUEUR_MAX);

        String historique = "a".repeat(CommentaireElement.LONGUEUR_MAX + 1);
        assertThat(sans.avecCommentaire(historique).commentaire()).isEqualTo(historique);
        assertThat(CommentaireElement.normaliserLecture("  " + historique + "  "))
                .isEqualTo(historique);
        assertThat(CommentaireElement.normaliserLecture("   ")).isNull();
        assertThat(CommentaireElement.longueur("  " + historique + "  "))
                .isEqualTo(CommentaireElement.LONGUEUR_MAX + 1);
        assertThat(CommentaireElement.estTropLong(historique)).isTrue();
        assertThatThrownBy(() -> CommentaireElement.normaliser(historique))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(CommentaireElement.LONGUEUR_MAX));
        assertThat(sans.avecCommentaire("Note").avecId(7L).commentaire()).isEqualTo("Note");
    }

    @Test
    @SuppressWarnings("NullAway")
    void sessionExposeLesInformationsDeLUtilisateur() {
        Utilisateur admin = utilisateur(1L, true, 0, null);
        Session session = new Session(admin, Instant.parse("2026-11-29T10:00:00Z"));

        assertThat(session.utilisateurId()).isEqualTo(1L);
        assertThat(session.nomComplet()).isEqualTo("Administrateur");
        assertThat(session.role()).isEqualTo(Role.ADMIN);
        assertThat(session.estAdministrateur()).isTrue();
        assertThatThrownBy(() -> new Session(null, Instant.now())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(admin, null)).isInstanceOf(NullPointerException.class);
    }

    private static Employe employe(
            Long id, String matricule, String nom, String prenom, StatutEmploye statut, boolean archive) {
        return new Employe(
                id,
                matricule,
                nom,
                prenom,
                null,
                Sexe.F,
                null,
                0,
                null,
                null,
                null,
                "CNPS-001",
                null,
                null,
                null,
                DEBUT,
                statut,
                archive);
    }

    private static Contrat contrat(
            Long id, TypeContrat type, LocalDate debut, LocalDate fin, BigDecimal salaire, boolean actif) {
        return new Contrat(id, 1L, type, debut, fin, salaire, "Comptable", "Comptabilite", null, actif);
    }

    private static Utilisateur utilisateur(Long id, boolean actif, int tentatives, LocalDateTime verrou) {
        return new Utilisateur(id, "admin", "hash", "Administrateur", Role.ADMIN, actif, tentatives, verrou, null);
    }
}

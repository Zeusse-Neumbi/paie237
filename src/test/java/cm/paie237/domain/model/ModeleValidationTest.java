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
                        -1,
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
                        0,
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
                id, matricule, nom, prenom, null, Sexe.F, 0, null, null, "CNPS-001", null, DEBUT, statut, archive);
    }

    private static Contrat contrat(
            Long id, TypeContrat type, LocalDate debut, LocalDate fin, BigDecimal salaire, boolean actif) {
        return new Contrat(id, 1L, type, debut, fin, salaire, "Comptable", "Comptabilite", null, actif);
    }

    private static Utilisateur utilisateur(Long id, boolean actif, int tentatives, LocalDateTime verrou) {
        return new Utilisateur(id, "admin", "hash", "Administrateur", Role.ADMIN, actif, tentatives, verrou, null);
    }
}

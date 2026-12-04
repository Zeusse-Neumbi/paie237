package cm.paie237.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.TypeRubrique;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Cas limites du moteur, pour verrouiller les branches de validation et de calcul. */
class MoteurCouvertureTest {

    private static final ReferentielPaie REFERENTIEL = ReferentielPaie.reference2026();
    private static final BigDecimal SALAIRE = new BigDecimal("300000");

    @Test
    @SuppressWarnings("NullAway")
    void ligneCalculeeRefuseLesChampsInvalides() {
        assertThatThrownBy(() -> ligne(null, "Libelle", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ligne(" ", "Libelle", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ligne("CODE", null, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ligne("CODE", " ", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LigneCalculee("CODE", "Libelle", null, null, null, BigDecimal.ONE, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LigneCalculee("CODE", "Libelle", SensLigne.GAIN, null, null, null, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LigneCalculee(
                        "CODE", "Libelle", SensLigne.GAIN, new BigDecimal("-1"), null, BigDecimal.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new LigneCalculee("CODE", "Libelle", SensLigne.GAIN, null, null, new BigDecimal("-1"), 1))
                .isInstanceOf(IllegalArgumentException.class);

        LigneCalculee ligne = new LigneCalculee("CODE", "Libelle", SensLigne.GAIN, null, null, BigDecimal.ONE, 1);
        assertThat(ligne.avecMontant(new BigDecimal("2")).montant()).isEqualByComparingTo("2");
    }

    @Test
    @SuppressWarnings("NullAway")
    void trancheIrppCouvreLesBornesEtLesValidations() {
        assertThatThrownBy(() -> new TrancheIRPP(null, null, BigDecimal.ONE)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TrancheIRPP(BigDecimal.ZERO, null, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TrancheIRPP(new BigDecimal("-1"), null, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrancheIRPP(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrancheIRPP(BigDecimal.ZERO, null, new BigDecimal("-0.1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrancheIRPP(BigDecimal.ZERO, null, new BigDecimal("1.1")))
                .isInstanceOf(IllegalArgumentException.class);

        TrancheIRPP ouverte = new TrancheIRPP(BigDecimal.ZERO, null, new BigDecimal("0.10"));
        assertThat(ouverte.baseImposable(null)).isEqualByComparingTo("0");
        assertThat(ouverte.baseImposable(new BigDecimal("-1"))).isEqualByComparingTo("0");
        assertThat(ouverte.baseImposable(new BigDecimal("1000"))).isEqualByComparingTo("1000");
        assertThat(ouverte.impot(new BigDecimal("1000"))).isEqualByComparingTo("100");

        TrancheIRPP fermee = new TrancheIRPP(new BigDecimal("1000"), new BigDecimal("2000"), new BigDecimal("0.15"));
        assertThat(fermee.baseImposable(new BigDecimal("1500"))).isEqualByComparingTo("500");
        assertThat(fermee.baseImposable(new BigDecimal("3000"))).isEqualByComparingTo("1000");
    }

    @Test
    @SuppressWarnings("NullAway")
    void referentielValideLesParametres() {
        assertThatThrownBy(() -> referentiel(
                        REFERENTIEL.tauxCnpsPensionSalarie(),
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        new BigDecimal("-1"),
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        20,
                        REFERENTIEL.baremeIrpp()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> referentiel(
                        REFERENTIEL.tauxCnpsPensionSalarie(),
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        REFERENTIEL.plafondCnpsMensuel(),
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        0,
                        REFERENTIEL.baremeIrpp()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> referentiel(
                        REFERENTIEL.tauxCnpsPensionSalarie(),
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        REFERENTIEL.plafondCnpsMensuel(),
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        32,
                        REFERENTIEL.baremeIrpp()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> referentiel(
                        REFERENTIEL.tauxCnpsPensionSalarie(),
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        REFERENTIEL.plafondCnpsMensuel(),
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        20,
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> referentiel(
                        null,
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        REFERENTIEL.plafondCnpsMensuel(),
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        20,
                        REFERENTIEL.baremeIrpp()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void calculerImpotAnnuelCouvreLesTranches() {
        assertThat(REFERENTIEL.calculerImpotAnnuel(BigDecimal.ZERO)).isEqualByComparingTo("0");
        assertThat(REFERENTIEL.calculerImpotAnnuel(new BigDecimal("2000000"))).isEqualByComparingTo("200000");
        assertThat(REFERENTIEL.calculerImpotAnnuel(new BigDecimal("3000000"))).isEqualByComparingTo("350000");
        assertThat(REFERENTIEL.calculerImpotAnnuel(new BigDecimal("5000000"))).isEqualByComparingTo("850000");
        assertThat(REFERENTIEL.calculerImpotAnnuel(new BigDecimal("6000000"))).isEqualByComparingTo("1200000");
    }

    @Test
    void calculateurBrutCouvreGainsRetenuesEtInformations() {
        Rubrique prime = rubrique("PRIME", TypeRubrique.GAIN, true, true, true, 20);
        Rubrique heureSup = rubrique("HEURE_SUP", TypeRubrique.GAIN, true, true, true, 40);
        Rubrique autre = rubrique("AUTRE", TypeRubrique.RETENUE, false, false, false, 50);
        Rubrique information = rubrique("INFO", TypeRubrique.INFORMATION, false, false, false, 60);
        Rubrique inactive = rubrique("INACTIVE", TypeRubrique.GAIN, true, true, true, 70);
        Rubrique desactivee =
                new Rubrique(9L, "INACTIVE_2", "Inactive", TypeRubrique.GAIN, true, true, true, true, 80, false);

        List<ElementPaie> elements = List.of(
                element(prime, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("25000")),
                element(heureSup, BigDecimal.ZERO, new BigDecimal("8"), new BigDecimal("1500"), BigDecimal.ZERO),
                element(autre, new BigDecimal("1000"), BigDecimal.ONE, null, new BigDecimal("500")),
                element(information, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ZERO),
                element(desactivee, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("999")),
                element(
                        rubrique("CNPS_PENSION", TypeRubrique.RETENUE, false, false, false, 90),
                        BigDecimal.ZERO,
                        BigDecimal.ONE,
                        null,
                        new BigDecimal("999")),
                element(
                        rubrique("SALAIRE_BASE", TypeRubrique.GAIN, true, true, true, 1),
                        BigDecimal.ZERO,
                        BigDecimal.ONE,
                        null,
                        new BigDecimal("999")));

        CalculateurBrut.ResultatBrut resultat = new CalculateurBrut().calculer(contexte(elements));

        assertThat(resultat.brut()).isEqualByComparingTo("337000");
        assertThat(resultat.brutImposable()).isEqualByComparingTo("337000");
        assertThat(resultat.brutSoumisCnps()).isEqualByComparingTo("337000");
        assertThat(resultat.brutSoumisCfc()).isEqualByComparingTo("337000");
        assertThat(resultat.autresRetenues()).isEqualByComparingTo("500");
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("PRIME")
                        && l.base() != null
                        && l.base().compareTo(new BigDecimal("25000")) == 0);
        assertThat(resultat.lignes())
                .noneMatch(l -> l.code().equals("SALAIRE_BASE") && l.montant().compareTo(new BigDecimal("999")) == 0);
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("INFO") && l.montant().signum() == 0);
        assertThat(resultat.lignes()).noneMatch(l -> l.code().equals("INACTIVE_2"));
        assertThat(inactive.actif()).isTrue();
    }

    @Test
    void calculateurBrutCouvreLesFlagsDesGains() {
        Rubrique gain = rubrique("GAIN_LIBRE", TypeRubrique.GAIN, false, false, false, 20);
        ElementPaie element =
                element(gain, new BigDecimal("100000"), BigDecimal.ZERO, new BigDecimal("0.10"), BigDecimal.ZERO);

        CalculateurBrut.ResultatBrut resultat = new CalculateurBrut().calculer(contexte(List.of(element)));

        assertThat(resultat.brut()).isEqualByComparingTo("310000");
        assertThat(resultat.brutImposable()).isEqualByComparingTo("300000");
        assertThat(resultat.brutSoumisCnps()).isEqualByComparingTo("300000");
        assertThat(resultat.brutSoumisCfc()).isEqualByComparingTo("300000");
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("GAIN_LIBRE")
                        && l.base() != null
                        && l.base().compareTo(new BigDecimal("100000")) == 0);
    }

    @Test
    void calculateurBrutPrefereLeMontantExplicite() {
        Rubrique prime = rubrique("PRIME", TypeRubrique.GAIN, true, true, true, 20);
        ElementPaie element =
                element(prime, BigDecimal.ZERO, BigDecimal.ONE, new BigDecimal("0.5"), new BigDecimal("25000"));

        CalculateurBrut.ResultatBrut resultat = new CalculateurBrut().calculer(contexte(List.of(element)));

        assertThat(resultat.brut()).isEqualByComparingTo("325000");
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("PRIME") && l.montant().compareTo(new BigDecimal("25000")) == 0);
    }

    @Test
    void calculateurBrutUtiliseLaBaseDeLAbsence() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, 50);
        ElementPaie element = element(absence, new BigDecimal("100000"), new BigDecimal("2"), null, BigDecimal.ZERO);

        assertThat(new CalculateurBrut().calculer(contexte(List.of(element))).brut())
                .isEqualByComparingTo("290000");
    }

    @Test
    void calculateurBrutCouvreLesAbsencesEtLesAvances() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, 50);
        ElementPaie absenceDeuxJours = element(absence, SALAIRE, new BigDecimal("2"), null, BigDecimal.ZERO);
        ElementPaie avance = element(
                rubrique("AVANCE", TypeRubrique.RETENUE, false, false, false, 60),
                BigDecimal.ZERO,
                BigDecimal.ONE,
                null,
                new BigDecimal("50000"));

        CalculateurBrut.ResultatBrut resultat =
                new CalculateurBrut().calculer(contexte(List.of(absenceDeuxJours, avance)));

        assertThat(resultat.brut()).isEqualByComparingTo("270000");
        assertThat(resultat.avances()).isEqualByComparingTo("50000");
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("ABSENCE") && l.montant().compareTo(new BigDecimal("30000")) == 0);

        ElementPaie absenceForfait = element(absence, SALAIRE, BigDecimal.ZERO, null, new BigDecimal("30000"));
        assertThat(new CalculateurBrut()
                        .calculer(contexte(List.of(absenceForfait)))
                        .brut())
                .isEqualByComparingTo("270000");
    }

    @Test
    void calculateurBrutRefuseLesAbsencesInvalides() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, 50);

        assertThatThrownBy(() -> new CalculateurBrut()
                        .calculer(contexte(
                                List.of(element(absence, SALAIRE, new BigDecimal("21"), null, BigDecimal.ZERO)))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("depasser");

        assertThatThrownBy(() -> new CalculateurBrut()
                        .calculer(contexte(
                                List.of(element(absence, SALAIRE, BigDecimal.ONE, null, new BigDecimal("400000"))))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("depasse");
    }

    @Test
    void calculateurNetRefuseLesRetenuesExcessives() {
        CalculateurNet calculateur = new CalculateurNet();

        assertThatThrownBy(() -> calculateur.calculer(
                        SALAIRE,
                        new BigDecimal("400000"),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("retenues");

        assertThatThrownBy(() -> calculateur.calculer(
                        SALAIRE,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        new BigDecimal("400000"),
                        BigDecimal.ZERO))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("avance");
    }

    @Test
    void contextePaieRefuseUneIncoherenceEmployeContrat() {
        Employe employe = employe(1L);
        Contrat contrat = contrat(2L, SALAIRE);
        PeriodePaie periode = periode();

        assertThatThrownBy(() -> new ContextePaie(employe, contrat, periode, List.of(), REFERENTIEL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contrat");
    }

    @Test
    void calculateurBrutRefuseUnDoublonDeRubriqueNonMultiple() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, false, 50);
        ElementPaie premiere = element(absence, 1, 1L, 1L, new BigDecimal("10000"));
        ElementPaie seconde = element(absence, 2, 1L, 1L, new BigDecimal("20000"));

        assertThatThrownBy(() -> new CalculateurBrut().calculer(contexte(List.of(premiere, seconde))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("ABSENCE")
                .hasMessageContaining("non multiple");
    }

    @Test
    void calculateurBrutAcceptePlusieursSaisiesDUneRubriqueMultiple() {
        Rubrique prime = rubrique("PRIME", TypeRubrique.GAIN, true, true, true, true, 20);
        ElementPaie premiere = element(prime, 1, 1L, 1L, new BigDecimal("25000"));
        ElementPaie seconde = element(prime, 2, 1L, 1L, new BigDecimal("15000"));

        BulletinCalcule bulletin = new MoteurPaieStandard().calculer(contexte(List.of(premiere, seconde)));

        assertThat(bulletin.brut()).isEqualByComparingTo("340000");
        assertThat(bulletin.lignes())
                .filteredOn(ligne -> ligne.code().equals("PRIME"))
                .hasSize(2);
    }

    @Test
    void calculateurBrutRefuseUnElementDUnAutreEmploye() {
        Rubrique prime = rubrique("PRIME", TypeRubrique.GAIN, true, true, true, true, 20);
        ElementPaie element = element(prime, 1, 2L, 1L, new BigDecimal("25000"));

        assertThatThrownBy(() -> new CalculateurBrut().calculer(contexte(List.of(element))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PRIME")
                .hasMessageContaining("employe");
    }

    @Test
    void calculateurBrutRefuseUnElementDUneAutrePeriode() {
        Rubrique prime = rubrique("PRIME", TypeRubrique.GAIN, true, true, true, true, 20);
        ElementPaie element = element(prime, 1, 1L, 2L, new BigDecimal("25000"));

        assertThatThrownBy(() -> new CalculateurBrut().calculer(contexte(List.of(element))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PRIME")
                .hasMessageContaining("periode");
    }

    @Test
    @SuppressWarnings("NullAway")
    void bulletinCalculeRefuseLesMontantsNegatifs() {
        BulletinCalcule valide = new BulletinCalcule(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                List.of());

        assertThat(valide.totalRetenues()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> new BulletinCalcule(
                        new BigDecimal("-1"),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BulletinCalcule(
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void calculateurIrppCouvreLaBaseNulleEtLeSeuil() {
        CalculateurIRPP calculateur = new CalculateurIRPP();

        CalculateurIRPP.ResultatIRPP nul = calculateur.calculerSurBaseAnnuelle(BigDecimal.ZERO, REFERENTIEL);
        assertThat(nul.totalMensuel()).isEqualByComparingTo("0");
        assertThat(nul.lignes()).isEmpty();

        assertThat(calculateur
                        .calculer(new BigDecimal("62000"), new BigDecimal("61999"), BigDecimal.ZERO, REFERENTIEL)
                        .totalMensuel())
                .isEqualByComparingTo("0");
    }

    @Test
    void calculateurBrutAccepteUneAbsenceQuiEgaliseLeBrut() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, 50);
        ElementPaie vingtJours = element(absence, SALAIRE, new BigDecimal("20"), null, BigDecimal.ZERO);

        CalculateurBrut.ResultatBrut resultat = new CalculateurBrut().calculer(contexte(List.of(vingtJours)));

        assertThat(resultat.brut()).isEqualByComparingTo("0");
        assertThat(resultat.lignes())
                .anyMatch(l -> l.code().equals("ABSENCE") && l.montant().compareTo(SALAIRE) == 0);
    }

    @Test
    void calculateurBrutUtiliseLeSalaireBaseSiLAbsenceNaPasDeBase() {
        Rubrique absence = rubrique("ABSENCE", TypeRubrique.RETENUE, false, true, true, 50);
        ElementPaie sansBase = element(absence, BigDecimal.ZERO, new BigDecimal("2"), null, BigDecimal.ZERO);

        assertThat(new CalculateurBrut().calculer(contexte(List.of(sansBase))).brut())
                .isEqualByComparingTo("270000");
    }

    @Test
    void calculateurBrutTrieLesLignesParOrdre() {
        Rubrique tot = rubrique("TOT", TypeRubrique.GAIN, true, true, true, 20);
        Rubrique tard = rubrique("TARD", TypeRubrique.GAIN, true, true, true, 30);
        ContextePaie contexte = contexte(List.of(
                element(tard, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("1000")),
                element(tot, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("1000"))));

        CalculateurBrut.ResultatBrut brut = new CalculateurBrut().calculer(contexte);
        assertThat(brut.lignes()).extracting(LigneCalculee::code).containsSubsequence("TOT", "TARD");

        BulletinCalcule bulletin = new MoteurPaieStandard().calculer(contexte);
        assertThat(bulletin.lignes()).extracting(LigneCalculee::ordre).isSorted();
    }

    @Test
    void trancheIrppAccepteLesBornesExactes() {
        assertThatThrownBy(() -> new TrancheIRPP(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new TrancheIRPP(BigDecimal.ZERO, null, BigDecimal.ZERO).impot(BigDecimal.TEN))
                .isEqualByComparingTo("0");
        assertThat(new TrancheIRPP(BigDecimal.ZERO, null, BigDecimal.ONE).impot(BigDecimal.TEN))
                .isEqualByComparingTo("10");
        assertThat(new TrancheIRPP(BigDecimal.TEN, null, BigDecimal.ONE).baseImposable(BigDecimal.TEN))
                .isEqualByComparingTo("0");
    }

    @Test
    void referentielAccepteLesBornesDeJoursOuvrables() {
        assertThat(referentiel(
                                REFERENTIEL.tauxCnpsPensionSalarie(),
                                REFERENTIEL.tauxCnpsPensionPatronal(),
                                REFERENTIEL.tauxPrestationsFamiliales(),
                                REFERENTIEL.tauxAccidentTravail(),
                                REFERENTIEL.tauxCfcSalarie(),
                                REFERENTIEL.tauxCfcPatronal(),
                                REFERENTIEL.tauxFne(),
                                REFERENTIEL.tauxCac(),
                                REFERENTIEL.plafondCnpsMensuel(),
                                REFERENTIEL.abattementFraisProfessionnels(),
                                REFERENTIEL.abattementAnnuelIrpp(),
                                REFERENTIEL.seuilExonerationIrppMensuel(),
                                1,
                                REFERENTIEL.baremeIrpp())
                        .joursOuvrablesMois())
                .isEqualTo(1);
        assertThat(referentiel(
                                REFERENTIEL.tauxCnpsPensionSalarie(),
                                REFERENTIEL.tauxCnpsPensionPatronal(),
                                REFERENTIEL.tauxPrestationsFamiliales(),
                                REFERENTIEL.tauxAccidentTravail(),
                                REFERENTIEL.tauxCfcSalarie(),
                                REFERENTIEL.tauxCfcPatronal(),
                                REFERENTIEL.tauxFne(),
                                REFERENTIEL.tauxCac(),
                                REFERENTIEL.plafondCnpsMensuel(),
                                REFERENTIEL.abattementFraisProfessionnels(),
                                REFERENTIEL.abattementAnnuelIrpp(),
                                REFERENTIEL.seuilExonerationIrppMensuel(),
                                31,
                                REFERENTIEL.baremeIrpp())
                        .joursOuvrablesMois())
                .isEqualTo(31);
        assertThatThrownBy(() -> referentiel(
                        REFERENTIEL.tauxCnpsPensionSalarie(),
                        REFERENTIEL.tauxCnpsPensionPatronal(),
                        REFERENTIEL.tauxPrestationsFamiliales(),
                        REFERENTIEL.tauxAccidentTravail(),
                        REFERENTIEL.tauxCfcSalarie(),
                        REFERENTIEL.tauxCfcPatronal(),
                        REFERENTIEL.tauxFne(),
                        REFERENTIEL.tauxCac(),
                        BigDecimal.ZERO,
                        REFERENTIEL.abattementFraisProfessionnels(),
                        REFERENTIEL.abattementAnnuelIrpp(),
                        REFERENTIEL.seuilExonerationIrppMensuel(),
                        20,
                        REFERENTIEL.baremeIrpp()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void calculateurNetAccepteUnNetNul() {
        CalculateurNet calculateur = new CalculateurNet();

        CalculateurNet.ResultatNet sansAvance = calculateur.calculer(
                new BigDecimal("100"),
                new BigDecimal("100"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO);
        assertThat(sansAvance.netAvantAvances()).isZero();
        assertThat(sansAvance.netAPayer()).isZero();

        CalculateurNet.ResultatNet avecAvance = calculateur.calculer(
                new BigDecimal("100"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100"),
                BigDecimal.ZERO);
        assertThat(avecAvance.netAPayer()).isZero();
    }

    @Test
    void calculateurIrppCalculeAuSeuilExact() {
        CalculateurIRPP.ResultatIRPP resultat = new CalculateurIRPP()
                .calculer(new BigDecimal("62000"), new BigDecimal("62000"), BigDecimal.ZERO, REFERENTIEL);

        assertThat(resultat.totalMensuel()).isPositive();
    }

    @Test
    void arrondiAccepteZero() {
        assertThat(ArrondiMonetaire.auMillierInferieur(BigDecimal.ZERO)).isZero();
    }

    private static LigneCalculee ligne(String code, String libelle, BigDecimal montant) {
        return new LigneCalculee(code, libelle, SensLigne.GAIN, null, null, montant, 1);
    }

    private static ReferentielPaie referentiel(
            BigDecimal cnpsSalarie,
            BigDecimal cnpsPatronal,
            BigDecimal pf,
            BigDecimal at,
            BigDecimal cfcSalarie,
            BigDecimal cfcPatronal,
            BigDecimal fne,
            BigDecimal cac,
            BigDecimal plafond,
            BigDecimal abattement,
            BigDecimal abattementAnnuel,
            BigDecimal seuil,
            int jours,
            List<TrancheIRPP> bareme) {
        return new ReferentielPaie(
                cnpsSalarie,
                cnpsPatronal,
                pf,
                at,
                cfcSalarie,
                cfcPatronal,
                fne,
                cac,
                plafond,
                abattement,
                abattementAnnuel,
                seuil,
                jours,
                bareme);
    }

    private static ContextePaie contexte(List<ElementPaie> elements) {
        return new ContextePaie(employe(1L), contrat(1L, SALAIRE), periode(), elements, REFERENTIEL);
    }

    private static Employe employe(long id) {
        return new Employe(
                id,
                "MAT-001",
                "NGONO",
                "Marie",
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
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false);
    }

    private static Contrat contrat(long employeId, BigDecimal salaire) {
        return new Contrat(
                1L,
                employeId,
                TypeContrat.CDI,
                LocalDate.of(2024, 1, 15),
                null,
                salaire,
                "Comptable",
                "Comptabilite",
                null,
                true);
    }

    private static PeriodePaie periode() {
        return new PeriodePaie(
                1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON);
    }

    private static Rubrique rubrique(
            String code, TypeRubrique type, boolean imposable, boolean soumisCnps, boolean soumisCfc, int ordre) {
        return rubrique(code, type, imposable, soumisCnps, soumisCfc, true, ordre);
    }

    private static Rubrique rubrique(
            String code,
            TypeRubrique type,
            boolean imposable,
            boolean soumisCnps,
            boolean soumisCfc,
            boolean multiple,
            int ordre) {
        return new Rubrique(1L, code, code, type, imposable, soumisCnps, soumisCfc, multiple, ordre, true);
    }

    private static ElementPaie element(
            Rubrique rubrique, BigDecimal base, BigDecimal quantite, @Nullable BigDecimal taux, BigDecimal montant) {
        return new ElementPaie(1L, 1L, 1L, rubrique, 1, base, quantite, taux, montant);
    }

    private static ElementPaie element(
            Rubrique rubrique, int ligneNo, long employeId, long periodeId, BigDecimal montant) {
        return new ElementPaie(
                null, employeId, periodeId, rubrique, ligneNo, BigDecimal.ZERO, BigDecimal.ONE, null, montant);
    }
}

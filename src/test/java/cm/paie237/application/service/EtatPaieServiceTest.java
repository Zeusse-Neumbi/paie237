package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.application.dto.VariancePaieDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration de l'etat des paies, de la variance et de la validation. */
class EtatPaieServiceTest {

    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";

    @TempDir
    Path dossier;

    @Test
    void agregeLesTotauxEtLaVarianceDepuisLesBulletinsFiges() {
        AppConfig config = creerDemo("etat-nominal.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);

            EtatPaieVueDto vue = config.etatPaieService().etat(periodeId, session);

            assertThat(vue.lignes()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(vue.totaux()).isEqualTo(config.paieService().etatPeriode(periodeId, session));
            assertThat(vue.totaux().totalRetenues())
                    .isEqualByComparingTo(vue.lignes().stream()
                            .map(ligne -> ligne.bulletin().totalRetenues())
                            .reduce(BigDecimal.ZERO, BigDecimal::add));
            assertThat(vue.lignes().stream()
                            .filter(ligne -> "MAT-0001".equals(ligne.matricule()))
                            .findFirst()
                            .orElseThrow()
                            .bulletin()
                            .totalRetenues())
                    .isEqualByComparingTo("32731");
            assertThat(vue.periodePrecedente()).isNotNull();
            assertThat(vue.variances()).isNotEmpty();
            assertThat(vue.variances())
                    .isSortedAccordingTo(Comparator.comparing(VariancePaieDto::ecartNetAbsolu)
                            .reversed());
            assertThat(vue.variances())
                    .extracting(VariancePaieDto::explication)
                    .anyMatch(explication -> explication.contains("Prime")
                            || explication.contains("absence")
                            || explication.contains("Heures supplémentaires")
                            || explication.contains("Avance"));
            assertThat(vue.variancesNonRevues()).isEqualTo(vue.variances().size());
            assertThat(vue.lectureSeule()).isFalse();
            assertThat(vue.saisieAutorisee()).isFalse();
        } finally {
            config.fermer();
        }
    }

    @Test
    void marquerToutesLesVariancesRevuesDeverrouilleLaValidation() {
        AppConfig config = creerDemo("etat-revues.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            EtatPaieVueDto avant = config.etatPaieService().etat(periodeId, session);
            assertThat(avant.variancesNonRevues()).isPositive();
            assertThat(config.etatPaieService()
                            .recuValidation(periodeId, session)
                            .peutValider())
                    .isFalse();

            for (VariancePaieDto variance : avant.variances()) {
                config.etatPaieService().marquerVarianceRevue(periodeId, variance.employeId(), session);
            }

            EtatPaieVueDto apres = config.etatPaieService().etat(periodeId, session);
            assertThat(apres.variances()).allMatch(VariancePaieDto::revue);
            assertThat(apres.variancesNonRevues()).isZero();
            assertThat(apres.validationPossible()).isTrue();
            RecuValidationDto recu = config.etatPaieService().recuValidation(periodeId, session);
            assertThat(recu.peutValider()).isTrue();
            assertThat(recu.motifBlocage()).isNull();
        } finally {
            config.fermer();
        }
    }

    @Test
    void leRecuContientBrutNetCoutEffectifDateEtCutoff() {
        AppConfig config = creerDemo("etat-recu.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            EtatPaieVueDto vue = config.etatPaieService().etat(periodeId, session);

            RecuValidationDto recu = config.etatPaieService().recuValidation(periodeId, session);

            assertThat(recu.effectif()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(recu.totalBrut()).isEqualByComparingTo(vue.totaux().totalBrut());
            assertThat(recu.totalRetenues()).isEqualByComparingTo(vue.totaux().totalRetenues());
            assertThat(recu.totalNet()).isEqualByComparingTo(vue.totaux().totalNet());
            assertThat(recu.totalCoutEmployeur())
                    .isEqualByComparingTo(vue.totaux().totalCoutEmployeur());
            assertThat(recu.datePaiement()).isEqualTo(LocalDate.of(2026, 11, 30));
            assertThat(recu.cutoff()).isEqualTo(LocalDate.of(2026, 11, 25));
            assertThat(recu.genereLe()).isNotNull();
            assertThat(recu.preparePar()).isNotBlank();
            assertThat(recu.administrateur()).isTrue();
            assertThat(recu.valide()).isFalse();
            assertThat(recu.variancesNonRevues()).isPositive();
            assertThat(recu.motifBlocage()).contains("variance");
        } finally {
            config.fermer();
        }
    }

    @Test
    void unComptableNePeutPasValiderMemeAvecToutesLesVariancesRevues() {
        AppConfig config = creerDemo("etat-comptable.db");
        try {
            Session admin = session(config, "admin", ADMIN);
            Session comptable = session(config, "comptable", COMPTABLE);
            long periodeId = periodeId(config, 2026, 11);
            revoirToutesLesVariances(config, periodeId, admin);

            RecuValidationDto recu = config.etatPaieService().recuValidation(periodeId, comptable);
            assertThat(recu.administrateur()).isFalse();
            assertThat(recu.peutValider()).isFalse();
            assertThat(recu.motifBlocage()).contains("administrateurs");
            assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, comptable))
                    .isInstanceOf(AccesRefuseException.class)
                    .hasMessageContaining("administrateur");

            assertThat(statut(config, periodeId)).isEqualTo(StatutPeriode.CALCULEE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void laValidationAdminVerrouilleLaPeriodeEtRefuseToutRecalcul() {
        AppConfig config = creerDemo("etat-validation.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            revoirToutesLesVariances(config, periodeId, session);

            RecuValidationDto recu = config.etatPaieService().valider(periodeId, session);

            assertThat(recu.valide()).isTrue();
            assertThat(recu.valideLe()).isNotNull();
            assertThat(recu.validePar()).isEqualTo(session.nomComplet());
            assertThat(recu.periode().statut()).isEqualTo(StatutPeriode.VALIDEE);
            assertThat(recu.peutValider()).isFalse();
            assertThat(statut(config, periodeId)).isEqualTo(StatutPeriode.VALIDEE);
            assertThat(config.etatPaieService().etat(periodeId, session).lectureSeule())
                    .isTrue();
            assertThatThrownBy(() -> config.etatPaieService().verifierSaisieAutorisee(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("verrouillée");
            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("ne peut plus etre calculee");

            config.periodePaieService().changerStatut(periodeId, StatutPeriode.CLOTUREE, session);
            assertThat(statut(config, periodeId)).isEqualTo(StatutPeriode.CLOTUREE);
            assertThat(config.etatPaieService().etat(periodeId, session).lectureSeule())
                    .isTrue();
            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class);
        } finally {
            config.fermer();
        }
    }

    @Test
    void unRecalculQuiChangeUnEcartInvalideLaRevue() {
        AppConfig config = creerDemo("etat-invalidation-revue.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            VariancePaieDto cible = config.etatPaieService().etat(periodeId, session).variances().stream()
                    .filter(variance -> "MAT-0042".equals(variance.matricule()))
                    .findFirst()
                    .orElseThrow();
            config.etatPaieService().marquerVarianceRevue(periodeId, cible.employeId(), session);
            assertThat(config.etatPaieService().etat(periodeId, session).variances().stream()
                            .filter(variance -> "MAT-0042".equals(variance.matricule()))
                            .findFirst()
                            .orElseThrow()
                            .revue())
                    .isTrue();

            config.periodePaieService().changerStatut(periodeId, StatutPeriode.BROUILLON, session);
            JdbcElementPaieRepository elements = new JdbcElementPaieRepository(config.database());
            ElementPaie prime = elements.findByEmployeEtPeriode(cible.employeId(), periodeId).stream()
                    .filter(element -> "PRIME".equals(element.rubrique().code()))
                    .findFirst()
                    .orElseThrow();
            elements.save(new ElementPaie(
                    prime.id(),
                    prime.employeId(),
                    prime.periodeId(),
                    prime.rubrique(),
                    prime.ligneNo(),
                    prime.base(),
                    prime.quantite(),
                    prime.taux(),
                    new BigDecimal("80000")));
            config.paieService().calculerPeriode(periodeId, session);

            VariancePaieDto apres = config.etatPaieService().etat(periodeId, session).variances().stream()
                    .filter(variance -> "MAT-0042".equals(variance.matricule()))
                    .findFirst()
                    .orElseThrow();
            assertThat(apres.ecartNet()).isNotEqualByComparingTo(cible.ecartNet());
            assertThat(apres.revue()).isFalse();
        } finally {
            config.fermer();
        }
    }

    @Test
    void apresValidationLeRecuRechargeResteValide() {
        AppConfig config = creerDemo("etat-recu-recharge.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            revoirToutesLesVariances(config, periodeId, session);

            RecuValidationDto valide = config.etatPaieService().valider(periodeId, session);
            RecuValidationDto recharge = config.etatPaieService().recuValidation(periodeId, session);
            assertThat(recharge.valide()).isTrue();
            assertThat(recharge.motifBlocage()).isNull();
            assertThat(recharge.validePar()).isEqualTo(valide.validePar());
            assertThat(recharge.valideLe()).isNotNull();
            assertThat(recharge.variancesNonRevues()).isZero();
            assertThat(recharge.peutValider()).isFalse();

            config.periodePaieService().changerStatut(periodeId, StatutPeriode.CLOTUREE, session);
            RecuValidationDto cloture = config.etatPaieService().recuValidation(periodeId, session);
            assertThat(cloture.valide()).isTrue();
            assertThat(cloture.motifBlocage()).isNull();
            assertThat(cloture.validePar()).isEqualTo(valide.validePar());
            assertThat(cloture.valideLe()).isNotNull();
            assertThat(cloture.variancesNonRevues()).isZero();
            assertThat(cloture.periode().statut()).isEqualTo(StatutPeriode.CLOTUREE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void uneVarianceNonRevueEmpecheLaValidation() {
        AppConfig config = creerDemo("etat-variance-bloquante.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);

            assertThat(config.etatPaieService()
                            .recuValidation(periodeId, session)
                            .variancesNonRevues())
                    .isPositive();
            assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("variance");
            assertThat(statut(config, periodeId)).isEqualTo(StatutPeriode.CALCULEE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void unBlocageApparuApresLeCalculEmpecheLaValidation() {
        AppConfig config = creerDemo("etat-blocage-validation.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            revoirToutesLesVariances(config, periodeId, session);
            Employe employe = new JdbcEmployeRepository(config.database())
                    .findByMatricule("MAT-0042")
                    .orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "identifiant employe");
            config.contratService().cloturer(employeId, LocalDate.of(2026, 10, 31), session);

            RecuValidationDto recu = config.etatPaieService().recuValidation(periodeId, session);
            assertThat(recu.peutValider()).isFalse();
            assertThat(recu.motifBlocage()).contains("MAT-0042");
            assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("MAT-0042");
            assertThat(statut(config, periodeId)).isEqualTo(StatutPeriode.CALCULEE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void unePeriodeSansBulletinAfficheUnEtatVideEtRefuseLaValidation() {
        AppConfig config = AppConfig.creer(dossier.resolve("etat-vide.db"), false, ADMIN, COMPTABLE);
        try {
            Session session = session(config, "admin", ADMIN);
            PeriodePaie periode = config.periodePaieService().courante(session);
            long periodeId = Objects.requireNonNull(periode.id(), "identifiant periode");

            EtatPaieVueDto vue = config.etatPaieService().etat(periodeId, session);
            RecuValidationDto recu = config.etatPaieService().recuValidation(periodeId, session);

            assertThat(vue.calculee()).isFalse();
            assertThat(vue.lignes()).isEmpty();
            assertThat(vue.variances()).isEmpty();
            assertThat(vue.totaux().totalBrut()).isZero();
            assertThat(vue.totaux().totalNet()).isZero();
            assertThat(recu.effectif()).isZero();
            assertThat(recu.peutValider()).isFalse();
            assertThat(recu.motifBlocage()).contains("calculée");
            assertThatThrownBy(() -> config.etatPaieService().valider(periodeId, session))
                    .isInstanceOf(RegleMetierException.class);
        } finally {
            config.fermer();
        }
    }

    @Test
    void sansPeriodePrecedenteLaVarianceEstVideSansBloquerLEtat() {
        AppConfig config = creerDemo("etat-sans-precedent.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 6);

            EtatPaieVueDto vue = config.etatPaieService().etat(periodeId, session);

            assertThat(vue.lignes()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(vue.periodePrecedente()).isNull();
            assertThat(vue.variances()).isEmpty();
            assertThat(vue.variancesNonRevues()).isZero();
        } finally {
            config.fermer();
        }
    }

    private void revoirToutesLesVariances(AppConfig config, long periodeId, Session session) {
        EtatPaieVueDto vue = config.etatPaieService().etat(periodeId, session);
        for (VariancePaieDto variance : vue.variances()) {
            config.etatPaieService().marquerVarianceRevue(periodeId, variance.employeId(), session);
        }
    }

    private AppConfig creerDemo(String nom) {
        return AppConfig.creer(dossier.resolve(nom), true, ADMIN, COMPTABLE);
    }

    private static Session session(AppConfig config, String login, String motDePasse) {
        return Objects.requireNonNull(config.authentificationService().connecter(login, motDePasse), "session");
    }

    private static long periodeId(AppConfig config, int annee, int mois) {
        return Objects.requireNonNull(
                new JdbcPeriodePaieRepository(config.database())
                        .findByAnneeMois(annee, mois)
                        .orElseThrow()
                        .id(),
                "identifiant periode");
    }

    private static StatutPeriode statut(AppConfig config, long periodeId) {
        return new JdbcPeriodePaieRepository(config.database())
                .findById(periodeId)
                .orElseThrow()
                .statut();
    }
}

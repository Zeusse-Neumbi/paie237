package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.ControleCalculDto;
import cm.paie237.application.dto.DiagnosticCalculDto;
import cm.paie237.config.AppConfig;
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
import cm.paie237.infrastructure.persistence.jdbc.JdbcRubriqueRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests d'integration des controles avant calcul sur SQLite. */
class ControlePaieServiceTest {

    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";

    @TempDir
    Path dossier;

    @Test
    void controleLaPeriodeDeNovembreSansBlocageEtAvecAvertissements() {
        AppConfig config = creerDemo("controle-nominal.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.employesActifs()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(controle.employesEligibles()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(controle.elementsSaisis()).isEqualTo(10);
            assertThat(controle.employesAvecElements()).isEqualTo(8);
            assertThat(controle.referentielDisponible()).isTrue();
            assertThat(controle.calculable()).isTrue();
            assertThat(controle.blocages()).isEmpty();
            assertThat(controle.avertissements())
                    .extracting(DiagnosticCalculDto::type)
                    .contains(DiagnosticCalculDto.Type.CNPS_MANQUANT, DiagnosticCalculDto.Type.FIN_CONTRAT_PROCHE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void unEmployeActifSansContratBloqueLeCalculEtLesBulletinsRestentInchanges() {
        AppConfig config = creerDemo("controle-sans-contrat.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            Employe employe = new JdbcEmployeRepository(config.database())
                    .findByMatricule("MAT-0042")
                    .orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "identifiant employe");
            config.contratService().cloturer(employeId, LocalDate.of(2026, 10, 31), session);

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.calculable()).isFalse();
            assertThat(controle.blocages())
                    .extracting(DiagnosticCalculDto::type, DiagnosticCalculDto::matricule)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(DiagnosticCalculDto.Type.CONTRAT_ABSENT, "MAT-0042"));
            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("MAT-0042");
            assertThat(config.paieService().bulletinsPeriode(periodeId, session))
                    .hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
        } finally {
            config.fermer();
        }
    }

    @Test
    void aucunEmployeActifBloqueLeCalcul() {
        AppConfig config = AppConfig.creer(dossier.resolve("controle-vide.db"), false, ADMIN, COMPTABLE);
        try {
            Session session = session(config, "admin", ADMIN);
            PeriodePaie periode = config.periodePaieService().courante(session);
            long periodeId = Objects.requireNonNull(periode.id(), "identifiant periode");

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.employesActifs()).isZero();
            assertThat(controle.calculable()).isFalse();
            assertThat(controle.blocages())
                    .extracting(DiagnosticCalculDto::type)
                    .containsExactly(DiagnosticCalculDto.Type.AUCUN_EMPLOYE_ACTIF);
        } finally {
            config.fermer();
        }
    }

    @Test
    void unePeriodeValideeOuClotureeEstVerrouillee() {
        AppConfig config = creerDemo("controle-verrou.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            config.periodePaieService().changerStatut(periodeId, StatutPeriode.VALIDEE, session);

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.calculable()).isFalse();
            assertThat(controle.blocages())
                    .extracting(DiagnosticCalculDto::type)
                    .contains(DiagnosticCalculDto.Type.PERIODE_NON_CALCULABLE);
            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("ne peut plus etre calculee");
            assertThatThrownBy(() -> config.controlePaieService().verifierSaisieAutorisee(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("verrouillée");
            assertThat(new JdbcPeriodePaieRepository(config.database())
                            .findById(periodeId)
                            .orElseThrow()
                            .statut())
                    .isEqualTo(StatutPeriode.VALIDEE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void desElementsNonMultiplesEnDoubleBloquentLeCalcul() {
        AppConfig config = creerDemo("controle-elements.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            config.periodePaieService().changerStatut(periodeId, StatutPeriode.BROUILLON, session);
            Employe employe = new JdbcEmployeRepository(config.database())
                    .findByMatricule("MAT-0042")
                    .orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "identifiant employe");
            var rubrique = new JdbcRubriqueRepository(config.database())
                    .findByCode("SALAIRE_BASE")
                    .orElseThrow();
            JdbcElementPaieRepository elements = new JdbcElementPaieRepository(config.database());
            elements.save(new ElementPaie(
                    null,
                    employeId,
                    periodeId,
                    rubrique,
                    1,
                    BigDecimal.ZERO,
                    BigDecimal.ONE,
                    null,
                    new BigDecimal("300000")));
            elements.save(new ElementPaie(
                    null,
                    employeId,
                    periodeId,
                    rubrique,
                    2,
                    BigDecimal.ZERO,
                    BigDecimal.ONE,
                    null,
                    new BigDecimal("300000")));

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.calculable()).isFalse();
            assertThat(controle.blocages())
                    .extracting(DiagnosticCalculDto::type)
                    .contains(DiagnosticCalculDto.Type.ELEMENTS_INVALIDES);
            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("non multiple");
        } finally {
            config.fermer();
        }
    }

    @Test
    void leSmigConfigureAjouteSeulementUnAvertissement() {
        AppConfig config = creerDemo("controle-smig.db");
        try {
            Session session = session(config, "admin", ADMIN);
            long periodeId = periodeId(config, 2026, 11);
            config.database().avecConnexion(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO parametre_app (cle, valeur, description) VALUES (?, ?, ?)")) {
                    statement.setString(1, ControlePaieService.CLE_SMIG_MENSUEL);
                    statement.setString(2, "1000000");
                    statement.setString(3, "SMIG de test");
                    statement.executeUpdate();
                }
                return Boolean.TRUE;
            });

            ControleCalculDto controle = config.controlePaieService().controler(periodeId, session);

            assertThat(controle.calculable()).isTrue();
            assertThat(controle.avertissements())
                    .extracting(DiagnosticCalculDto::type)
                    .contains(DiagnosticCalculDto.Type.SALAIRE_SOUS_SMIG);
        } finally {
            config.fermer();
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
}

package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.AlerteTableauBordDto;
import cm.paie237.application.dto.CyclePaieDto;
import cm.paie237.application.dto.EtapeCyclePaieDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.PointMasseSalarialeDto;
import cm.paie237.application.dto.TableauBordDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test d'integration du tableau de bord sur SQLite et la fixture de demonstration. */
class TableauBordServiceTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-04T08:00:00Z"), ZoneOffset.UTC);
    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";

    @TempDir
    Path dossier;

    @Test
    void agregeLesKpisEtLeCycleDeNovembreDepuisLesBulletins() {
        AppConfig config = creer("tableau-bord.db", true);
        try {
            long periodeId = periodeId(config.database(), 2026, 11);
            EtatPaieDto attendu = config.paieService().etatPeriode(periodeId, session(config));

            TableauBordDto dto = charger(config, periodeId);

            assertThat(dto.effectifActif()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(dto.effectifSuspendu()).isEqualTo(3);
            assertThat(dto.etat()).isEqualTo(attendu);
            assertThat(dto.etat().nombreBulletins()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(dto.etat().totalBrut()).isPositive();
            assertThat(dto.etat().totalRetenues()).isPositive();
            assertThat(dto.etat().totalNet()).isPositive();
            assertThat(dto.etat().totalCoutEmployeur()).isGreaterThan(dto.etat().totalNet());
            assertThat(dto.etat().totalBrut().subtract(dto.etat().totalRetenues()))
                    .isEqualByComparingTo(dto.etat().totalNet());
            assertThat(dto.estCalculee()).isTrue();
            assertThat(dto.pointsGraphique()).isEqualTo(dto.evolution());
            assertThat(dto.calculBloque()).isFalse();
            assertThat(dto.cycle().statut()).isEqualTo(StatutPeriode.CALCULEE);
            assertThat(dto.cycle().calculable()).isTrue();
            assertThat(dto.cycle().etapes())
                    .extracting(EtapeCyclePaieDto::etat)
                    .containsExactly(
                            EtapeCyclePaieDto.Etat.TERMINEE,
                            EtapeCyclePaieDto.Etat.TERMINEE,
                            EtapeCyclePaieDto.Etat.A_VENIR);
        } finally {
            config.fermer();
        }
    }

    @Test
    void afficheLesSixDerniersMoisReellementCalculesDansLOrdre() {
        AppConfig config = creer("tableau-bord-evolution.db", true);
        try {
            JdbcPeriodePaieRepository periodes = new JdbcPeriodePaieRepository(config.database());
            periodes.save(new PeriodePaie(
                    null, 2026, 5, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31), StatutPeriode.CLOTUREE));
            long periodeId = periodeId(config.database(), 2026, 11);

            TableauBordDto dto = charger(config, periodeId);

            assertThat(dto.evolution()).hasSize(TableauBordService.MOIS_GRAPHIQUE);
            assertThat(dto.evolution())
                    .extracting(PointMasseSalarialeDto::libelle)
                    .containsExactly(
                            "juin 2026",
                            "juillet 2026",
                            "aout 2026",
                            "septembre 2026",
                            "octobre 2026",
                            "novembre 2026");
            assertThat(dto.evolution())
                    .extracting(PointMasseSalarialeDto::abrege)
                    .containsExactly("Juin", "Juil.", "Août", "Sept.", "Oct.", "Nov.");
            assertThat(dto.evolution()).allMatch(point -> point.totalBrut().signum() > 0);
            assertThat(dto.evolution().getFirst().courante()).isFalse();
            assertThat(dto.evolution().getLast().courante()).isTrue();

            Session session = session(config);
            for (PointMasseSalarialeDto point : dto.evolution()) {
                long id = periodeId(config.database(), point.annee(), point.mois());
                assertThat(point.totalBrut())
                        .as(point.libelle())
                        .isEqualByComparingTo(
                                config.paieService().etatPeriode(id, session).totalBrut());
            }
        } finally {
            config.fermer();
        }
    }

    @Test
    void ancreLaFenetreDuGraphiqueSurLaPeriodeSelectionnee() {
        AppConfig config = creer("tableau-bord-fenetre.db", true);
        try {
            JdbcPeriodePaieRepository periodes = new JdbcPeriodePaieRepository(config.database());
            periodes.save(new PeriodePaie(
                    null, 2026, 5, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31), StatutPeriode.CLOTUREE));
            long octobre = periodeId(config.database(), 2026, 10);

            TableauBordDto dto = charger(config, octobre);

            assertThat(dto.evolution())
                    .extracting(PointMasseSalarialeDto::libelle)
                    .containsExactly(
                            "mai 2026", "juin 2026", "juillet 2026", "aout 2026", "septembre 2026", "octobre 2026");
            assertThat(dto.evolution()).noneMatch(point -> point.mois() == 11);
            assertThat(dto.evolution().getLast().courante()).isTrue();
        } finally {
            config.fermer();
        }
    }

    @Test
    void masqueLePointCourantNonCalculeSansAfficherDeFauxZero() {
        AppConfig config = creer("tableau-bord-a-calculer.db", true);
        try {
            JdbcPeriodePaieRepository periodes = new JdbcPeriodePaieRepository(config.database());
            long decembre = Objects.requireNonNull(periodes.save(new PeriodePaie(
                            null,
                            2026,
                            12,
                            LocalDate.of(2026, 12, 1),
                            LocalDate.of(2026, 12, 31),
                            StatutPeriode.BROUILLON))
                    .id());

            TableauBordDto dto = charger(config, decembre);

            assertThat(dto.estCalculee()).isFalse();
            assertThat(dto.evolution()).hasSize(TableauBordService.MOIS_GRAPHIQUE);
            assertThat(dto.evolution().getLast().courante()).isTrue();
            assertThat(dto.evolution().getLast().totalBrut()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.pointsGraphique())
                    .hasSize(5)
                    .noneMatch(PointMasseSalarialeDto::courante)
                    .allMatch(point -> point.totalBrut().signum() > 0);
        } finally {
            config.fermer();
        }
    }

    @Test
    void ouvreLaPeriodeCouranteQuandAucuneNExisteAvecUneSession() {
        AppConfig config = creer("tableau-bord-periode-courante.db", false);
        try {
            Session session = session(config);
            SessionService sessionService = new SessionService(
                    new JdbcUtilisateurRepository(config.database()),
                    new AuditService(new JdbcJournalAuditRepository(config.database())),
                    HORLOGE);
            PeriodePaieService periodes = new PeriodePaieService(
                    new JdbcPeriodePaieRepository(config.database()),
                    new AuditService(new JdbcJournalAuditRepository(config.database())),
                    sessionService,
                    config.database(),
                    HORLOGE);

            assertThat(periodes.lister(session)).isEmpty();
            PeriodePaie courante = periodes.courante(session);
            assertThat(courante.id()).isNotNull();
            assertThat(courante.annee()).isEqualTo(2026);
            assertThat(courante.mois()).isEqualTo(12);
            assertThat(courante.statut()).isEqualTo(StatutPeriode.BROUILLON);
            assertThat(periodes.lister(session)).hasSize(1);
            assertThatThrownBy(() -> periodes.courante(null))
                    .isInstanceOf(AccesRefuseException.class)
                    .hasMessageContaining("connecte");
        } finally {
            config.fermer();
        }
    }

    @Test
    void refuseUneSessionExpireeAvantDeChargerLesDonnees() {
        AppConfig config = creer("tableau-bord-session-expiree.db", true);
        try {
            long periodeId = periodeId(config.database(), 2026, 11);
            Session expiree = new Session(
                    new JdbcUtilisateurRepository(config.database())
                            .findByLogin("admin")
                            .orElseThrow(),
                    Instant.parse("2026-12-04T00:00:00Z"));

            assertThatThrownBy(() -> service(config.database()).charger(periodeId, expiree))
                    .isInstanceOf(AccesRefuseException.class)
                    .hasMessageContaining("expire");
        } finally {
            config.fermer();
        }
    }

    @Test
    void calculeLesAlertesReellesAvecUneHorlogeFigee() {
        AppConfig config = creer("tableau-bord-alertes.db", true);
        try {
            long periodeId = periodeId(config.database(), 2026, 11);
            TableauBordDto dto = charger(config, periodeId);

            assertThat(dto.alertes()).hasSize(3);
            assertThat(dto.alertes())
                    .extracting(AlerteTableauBordDto::matricule)
                    .containsExactlyInAnyOrder("MAT-0010", "MAT-0031", "MAT-0014");
            assertThat(dto.alertes())
                    .filteredOn(alerte -> alerte.type() == AlerteTableauBordDto.Type.CNPS_MANQUANT)
                    .singleElement()
                    .satisfies(alerte -> {
                        assertThat(alerte.gravite()).isEqualTo(AlerteTableauBordDto.Gravite.AVERTISSEMENT);
                        assertThat(alerte.titre()).isEqualTo("Numéro CNPS manquant");
                        assertThat(alerte.description())
                                .contains("EWONDO Beatrice")
                                .contains("MAT-0010");
                    });
            assertThat(dto.alertes())
                    .filteredOn(alerte -> alerte.type() == AlerteTableauBordDto.Type.CONTRAT_EXPIRE_BIENTOT)
                    .extracting(AlerteTableauBordDto::description)
                    .anyMatch(description -> description.contains("13/12/2026 (9 j)"))
                    .anyMatch(description -> description.contains("22/12/2026 (18 j)"));
            assertThat(dto.alertes())
                    .extracting(AlerteTableauBordDto::type)
                    .doesNotContain(AlerteTableauBordDto.Type.SANS_CONTRAT_ACTIF);
        } finally {
            config.fermer();
        }
    }

    @Test
    void signaleUnEmployeActifSansContratEnVigueurEtPrioriseLeDanger() {
        AppConfig config = creer("tableau-bord-contrat.db", true);
        try {
            JdbcEmployeRepository employes = new JdbcEmployeRepository(config.database());
            JdbcContratRepository contrats = new JdbcContratRepository(config.database());
            Employe employe = employes.findByMatricule("MAT-0001").orElseThrow();
            long employeId = Objects.requireNonNull(employe.id());
            Contrat contrat = contrats.findActif(employeId).orElseThrow();
            contrats.cloturer(Objects.requireNonNull(contrat.id()), LocalDate.of(2026, 11, 29));

            TableauBordDto dto = charger(config, periodeId(config.database(), 2026, 11));

            assertThat(dto.alertes().getFirst().type()).isEqualTo(AlerteTableauBordDto.Type.SANS_CONTRAT_ACTIF);
            assertThat(dto.alertes().getFirst().matricule()).isEqualTo("MAT-0001");
            assertThat(dto.alertes().getFirst().gravite()).isEqualTo(AlerteTableauBordDto.Gravite.DANGER);
            assertThat(dto.alertes().getFirst().description()).contains("novembre 2026");
            assertThat(dto.calculBloque()).isTrue();
        } finally {
            config.fermer();
        }
    }

    @Test
    void unePeriodeSansBulletinNeFabriquePasDeMontants() {
        AppConfig config = creer("tableau-bord-vide.db", false);
        try {
            JdbcPeriodePaieRepository periodes = new JdbcPeriodePaieRepository(config.database());
            PeriodePaie periode = periodes.save(new PeriodePaie(
                    null, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON));
            long periodeId = Objects.requireNonNull(periode.id());

            TableauBordDto dto = charger(config, periodeId);

            assertThat(dto.effectifActif()).isZero();
            assertThat(dto.effectifSuspendu()).isZero();
            assertThat(dto.etat().nombreBulletins()).isZero();
            assertThat(dto.etat().totalBrut()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.etat().totalRetenues()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.etat().totalNet()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.etat().totalCoutEmployeur()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.estCalculee()).isFalse();
            assertThat(dto.alertes()).isEmpty();
            assertThat(dto.evolution()).hasSize(1);
            assertThat(dto.evolution().getFirst().courante()).isTrue();
            assertThat(dto.evolution().getFirst().totalBrut()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(dto.cycle().statut()).isEqualTo(StatutPeriode.BROUILLON);
            assertThat(dto.cycle().etapes().getFirst().etat()).isEqualTo(EtapeCyclePaieDto.Etat.EN_COURS);
        } finally {
            config.fermer();
        }
    }

    @Test
    void refuseUnePeriodeInconnueEtListeVideSansDemo() {
        AppConfig config = creer("tableau-bord-sans-demo.db", false);
        try {
            Session session = session(config);
            assertThatThrownBy(() -> service(config.database()).charger(9999, session))
                    .isInstanceOf(DonneesInvalidesException.class)
                    .hasMessageContaining("introuvable");
            PeriodePaieService periodes = new PeriodePaieService(
                    new JdbcPeriodePaieRepository(config.database()),
                    new AuditService(new JdbcJournalAuditRepository(config.database())),
                    new SessionService(
                            new JdbcUtilisateurRepository(config.database()),
                            new AuditService(new JdbcJournalAuditRepository(config.database())),
                            HORLOGE),
                    config.database(),
                    HORLOGE);
            assertThat(periodes.lister(session)).isEmpty();
        } finally {
            config.fermer();
        }
    }

    @Test
    void leCycleSuitLeStatutPersisteDeLaPeriode() {
        assertEtapes(StatutPeriode.BROUILLON, true, EtapeCyclePaieDto.Etat.EN_COURS);
        assertEtapes(StatutPeriode.CALCULEE, true, EtapeCyclePaieDto.Etat.TERMINEE);
        assertEtapes(StatutPeriode.VALIDEE, false, EtapeCyclePaieDto.Etat.TERMINEE);
        assertEtapes(StatutPeriode.CLOTUREE, false, EtapeCyclePaieDto.Etat.TERMINEE);
    }

    @Test
    void abregeLesDouzeMoisEtRefuseUnMoisInvalide() {
        List<String> attendus = List.of(
                "Janv.", "Févr.", "Mars", "Avr.", "Mai", "Juin", "Juil.", "Août", "Sept.", "Oct.", "Nov.", "Déc.");
        for (int mois = 1; mois <= 12; mois++) {
            assertThat(TableauBordService.abregerMois(mois)).isEqualTo(attendus.get(mois - 1));
        }
        assertThatThrownBy(() -> TableauBordService.abregerMois(13))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mois invalide");
    }

    private AppConfig creer(String nom, boolean demo) {
        return AppConfig.creer(dossier.resolve(nom), demo, ADMIN, COMPTABLE);
    }

    private static Session session(AppConfig config) {
        return config.authentificationService().connecter("admin", ADMIN);
    }

    private static TableauBordDto charger(AppConfig config, long periodeId) {
        return service(config.database()).charger(periodeId, session(config));
    }

    private static void assertEtapes(StatutPeriode statut, boolean calculable, EtapeCyclePaieDto.Etat etatSaisie) {
        PeriodePaieDto periode = new PeriodePaieDto(
                1L, 2026, 11, "novembre 2026", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), statut);
        CyclePaieDto cycle = CyclePaieDto.depuis(periode);

        assertThat(cycle.statut()).isEqualTo(statut);
        assertThat(cycle.calculable()).isEqualTo(calculable);
        assertThat(cycle.etapes()).hasSize(3);
        assertThat(cycle.etapes().get(0).etat()).isEqualTo(etatSaisie);
        EtapeCyclePaieDto.Etat etatFiches = statut == StatutPeriode.VALIDEE || statut == StatutPeriode.CLOTUREE
                ? EtapeCyclePaieDto.Etat.TERMINEE
                : EtapeCyclePaieDto.Etat.A_VENIR;
        assertThat(cycle.etapes().get(2).etat()).isEqualTo(etatFiches);
    }

    private static TableauBordService service(Database database) {
        AuditService auditService = new AuditService(new JdbcJournalAuditRepository(database));
        SessionService sessionService =
                new SessionService(new JdbcUtilisateurRepository(database), auditService, HORLOGE);
        return new TableauBordService(
                new JdbcEmployeRepository(database),
                new JdbcContratRepository(database),
                new JdbcBulletinRepository(database),
                new JdbcPeriodePaieRepository(database),
                sessionService,
                HORLOGE);
    }

    private static long periodeId(Database database, int annee, int mois) {
        return new JdbcPeriodePaieRepository(database)
                .findByAnneeMois(annee, mois)
                .flatMap(periode -> java.util.Optional.ofNullable(periode.id()))
                .orElseThrow(() -> new IllegalStateException("Periode absente : " + annee + "-" + mois));
    }
}

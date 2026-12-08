package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.VersionReferentielDto;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests des helpers purs de l'ecran Parametres, sans toolkit JavaFX. */
class ParametresControllerTest {

    private static final Instant OUVERTURE = Instant.parse("2026-12-08T08:00:00Z");

    @Test
    void lEtatTransversalRespecteLaPrioriteChargementErreurVideAucunResultat() {
        assertThat(ParametresController.etatVisible(true, true, true, true))
                .isEqualTo(ParametresController.Etat.CHARGEMENT);
        assertThat(ParametresController.etatVisible(false, true, true, true))
                .isEqualTo(ParametresController.Etat.ERREUR);
        assertThat(ParametresController.etatVisible(false, false, true, true))
                .isEqualTo(ParametresController.Etat.VIDE);
        assertThat(ParametresController.etatVisible(false, false, false, true))
                .isEqualTo(ParametresController.Etat.AUCUN_RESULTAT);
        assertThat(ParametresController.etatVisible(false, false, false, false))
                .isEqualTo(ParametresController.Etat.CONTENU);
    }

    @Test
    void laPeriodiciteEstDeduiteDesPeriodesReelles() {
        assertThat(ParametresController.periodicite(List.of())).isEqualTo("Non configurée");
        assertThat(ParametresController.periodicite(List.of(periode(2026, 11), periode(2026, 10))))
                .isEqualTo("Mensuelle");
        assertThat(ParametresController.periodicite(List.of(periode(2026, 6), periode(2026, 8))))
                .isEqualTo("Irrégulière");
    }

    @Test
    void laDateDePaiementVientDeLaDernierePeriode() {
        List<PeriodePaieDto> periodes = List.of(periode(2026, 10), periode(2026, 11), periode(2026, 9));

        assertThat(ParametresController.dernierePeriode(periodes))
                .get()
                .extracting(PeriodePaieDto::dateFin)
                .isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(ParametresController.dernierePeriode(List.of())).isEmpty();
    }

    @Test
    void laRechercheDeVersionPorteSurLaDateLeStatutEtLaValidite() {
        VersionReferentielDto applicable = version(LocalDate.of(2026, 1, 1), true, false);
        VersionReferentielDto future = version(LocalDate.of(2027, 1, 1), false, true);

        assertThat(ParametresController.correspondA(applicable, null)).isTrue();
        assertThat(ParametresController.correspondA(applicable, "  ")).isTrue();
        assertThat(ParametresController.correspondA(applicable, "01/01/2026")).isTrue();
        assertThat(ParametresController.correspondA(applicable, "applicable")).isTrue();
        assertThat(ParametresController.correspondA(future, "à venir")).isTrue();
        assertThat(ParametresController.correspondA(applicable, "2027")).isFalse();
    }

    @Test
    void seulsLesChampsSansServiceDeMiseAJourSontAnnoncesEnLectureSeule() {
        assertThat(ParametresController.raisonLectureSeule("des informations de l'entreprise"))
                .contains("Lecture seule")
                .contains("aucun service de mise à jour")
                .contains("des informations de l'entreprise");
    }

    @Test
    void laDateDEffetEstAfficheeEtLueAuFormatJjMmAAAA() {
        LocalDate date = LocalDate.of(2026, 12, 8);

        assertThat(FormulaireVersionReferentiel.formaterDate(date)).isEqualTo("08/12/2026");
        assertThat(FormulaireVersionReferentiel.lireDate("08/12/2026")).isEqualTo(date);
        assertThat(FormulaireVersionReferentiel.formaterDate(null)).isEmpty();
        assertThat(FormulaireVersionReferentiel.lireDate(null)).isNull();
        assertThat(FormulaireVersionReferentiel.lireDate("  ")).isNull();
    }

    @Test
    void leRoleEtLExpirationViennentDeLaSessionReelle() {
        Utilisateur utilisateur = new Utilisateur(1L, "admin", "hash", "Marie Njoya", Role.ADMIN, true, 0, null, null);
        Session session = new Session(utilisateur, OUVERTURE);

        assertThat(ParametresController.libelleRole(Role.ADMIN)).isEqualTo("Administrateur");
        assertThat(ParametresController.libelleRole(Role.COMPTABLE)).isEqualTo("Comptable");
        assertThat(ParametresController.etatSession(session, OUVERTURE.plusSeconds(7 * 3600)))
                .isEqualTo("Active");
        assertThat(ParametresController.etatSession(session, OUVERTURE.plusSeconds(8 * 3600)))
                .isEqualTo("Expirée");
        ZoneId utc = ZoneId.of("UTC");
        assertThat(ParametresController.texteSession(session, OUVERTURE.plusSeconds(3600), utc))
                .isEqualTo("Session active · ouverte à 08:00 · expire le 08/12/2026 à 16:00.");
        assertThat(ParametresController.texteSession(session, OUVERTURE.plusSeconds(8 * 3600), utc))
                .isEqualTo("Session expirée · ouverte à 08:00 · expire le 08/12/2026 à 16:00.");
    }

    private static PeriodePaieDto periode(int annee, int mois) {
        LocalDate debut = LocalDate.of(annee, mois, 1);
        return new PeriodePaieDto(
                (long) annee * 100 + mois,
                annee,
                mois,
                debut.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRANCE) + " " + annee,
                debut,
                debut.withDayOfMonth(debut.lengthOfMonth()),
                StatutPeriode.CALCULEE);
    }

    private static VersionReferentielDto version(LocalDate dateDebut, boolean applicable, boolean future) {
        return new VersionReferentielDto(dateDebut, null, applicable, future, List.of(), List.of(), List.of());
    }
}

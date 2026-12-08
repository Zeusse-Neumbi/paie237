package cm.paie237.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Test des invariants des versions et parametres du referentiel. */
class VersionReferentielTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);

    @Test
    void uneVersionValideEstApplicableSurUnIntervalleInclusif() {
        VersionReferentiel version = version(null);

        assertThat(version.estApplicable(DEBUT)).isTrue();
        assertThat(version.estApplicable(DEBUT.minusDays(1))).isFalse();
        assertThat(version.estApplicable(LocalDate.of(2099, 12, 31))).isTrue();

        VersionReferentiel cloturee = new VersionReferentiel(
                DEBUT, DEBUT.plusMonths(5), version.parametres(), version.baremeIrpp(), List.of());
        assertThat(cloturee.estApplicable(DEBUT.plusMonths(5))).isTrue();
        assertThat(cloturee.estApplicable(DEBUT.plusMonths(5).plusDays(1))).isFalse();
    }

    @Test
    void refuseUneDateDeFinAnterieureEtUnParametreDuplique() {
        assertThatThrownBy(() -> version(DEBUT.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("date de fin");

        assertThatThrownBy(() -> new VersionReferentiel(
                        DEBUT,
                        null,
                        List.of(
                                parametre("CNPS_PENSION", AssiettePaie.BRUT, "0.01"),
                                parametre("CNPS_PENSION", AssiettePaie.BRUT, "0.02")),
                        List.of(tranche("0", "1000", "0.10")),
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("present deux fois");
    }

    @Test
    void refuseUneVersionSansParametreOuSansBareme() {
        assertThatThrownBy(() ->
                        new VersionReferentiel(DEBUT, null, List.of(), List.of(tranche("0", null, "0.10")), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("au moins un parametre");

        assertThatThrownBy(() -> new VersionReferentiel(
                        DEBUT,
                        null,
                        List.of(parametre("CNPS_PENSION", AssiettePaie.BRUT, "0.01")),
                        List.of(),
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("au moins une tranche");
    }

    @Test
    void valideLesTauxLesPlafondsEtLesAssiettesDUnParametre() {
        assertThatThrownBy(() -> parametre("CNPS_PENSION", AssiettePaie.BRUT, "-0.01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("compris entre 0 et 1");
        assertThatThrownBy(() -> parametre("CNPS_PENSION", AssiettePaie.BRUT, "1.01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("compris entre 0 et 1");
        assertThatThrownBy(() -> new ParametrePaie(
                        "CNPS_PENSION",
                        "Pension",
                        AssiettePaie.BRUT,
                        new BigDecimal("0.04"),
                        new BigDecimal("0.04"),
                        BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictement positif");
        assertThatThrownBy(() -> new ParametrePaie(
                        "CNPS_PENSION",
                        "Pension",
                        AssiettePaie.BRUT,
                        new BigDecimal("0.04"),
                        new BigDecimal("0.04"),
                        new BigDecimal("750000.5")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("montant entier");
        assertThatThrownBy(() -> new ParametrePaie(
                        "CNPS_PENSION",
                        "Pension",
                        AssiettePaie.BRUT_PLAFONNE,
                        new BigDecimal("0.04"),
                        new BigDecimal("0.04"),
                        null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plafond de CNPS_PENSION est obligatoire");
        assertThatThrownBy(() -> new ParametrePaie(
                        "CNPS_PF",
                        "Prestations familiales",
                        AssiettePaie.BRUT_PLAFONNE,
                        new BigDecimal("0.04"),
                        new BigDecimal("0.07"),
                        new BigDecimal("750000")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("n'est pas utilise");
        assertThatThrownBy(() ->
                        new ParametrePaie(" ", "Pension", AssiettePaie.BRUT, BigDecimal.ZERO, BigDecimal.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code");
        assertThatThrownBy(() -> new ParametrePaie(
                        "CNPS_PENSION", " ", AssiettePaie.BRUT, BigDecimal.ZERO, BigDecimal.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("libelle");
    }

    @Test
    void unParametreSansPlafondResteValideSurUneAssietteNonPlafonnee() {
        ParametrePaie parametre = new ParametrePaie(
                "CNPS_AT", "Accidents du travail", AssiettePaie.BRUT, BigDecimal.ZERO, new BigDecimal("0.0175"), null);

        assertThat(parametre.plafond()).isNull();
        assertThat(parametre.code()).isEqualTo("CNPS_AT");
    }

    @Test
    void accepteLesBornesDesTauxEtRefuseChaqueTauxInvalideSeparement() {
        assertThatCode(() -> new ParametrePaie(
                        "BORNE", "Taux aux bornes", AssiettePaie.BRUT, BigDecimal.ZERO, BigDecimal.ONE, null))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> new ParametrePaie(
                        "SALARIE_INVALIDE",
                        "Taux salarie invalide",
                        AssiettePaie.BRUT,
                        new BigDecimal("-0.0001"),
                        new BigDecimal("0.05"),
                        null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("salarie");
        assertThatThrownBy(() -> new ParametrePaie(
                        "PATRONAL_INVALIDE",
                        "Taux patronal invalide",
                        AssiettePaie.BRUT,
                        new BigDecimal("0.05"),
                        new BigDecimal("1.0001"),
                        null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("patronal");
        assertThatCode(() -> new ParametrePaie(
                        "CNPS_PENSION",
                        "Plafond valide",
                        AssiettePaie.BRUT_PLAFONNE,
                        new BigDecimal("0.042"),
                        new BigDecimal("0.042"),
                        new BigDecimal("750000.00")))
                .doesNotThrowAnyException();
    }

    @Test
    void identifieLeSeulPlafondAppliqueParLeMoteur() {
        ParametrePaie pension = parametre("CNPS_PENSION", AssiettePaie.BRUT, "0.042");
        ParametrePaie accidents = parametre("CNPS_AT", AssiettePaie.BRUT, "0.0175");

        assertThat(pension.utilisePlafond()).isTrue();
        assertThat(accidents.utilisePlafond()).isFalse();
        assertThat(ParametrePaie.plafondUtilise(" CNPS_PENSION ")).isTrue();
        assertThat(ParametrePaie.plafondUtilise("CNPS_PF")).isFalse();
    }

    @Test
    void exposeLesLibellesDesAssiettesEtRefuseUneCleApplicativeVide() {
        assertThat(AssiettePaie.BRUT.libelle()).isEqualTo("Brut");
        assertThat(AssiettePaie.BRUT_PLAFONNE.libelle()).isEqualTo("Brut plafonne");
        assertThat(AssiettePaie.BRUT_ARRONDI_MILLIER.libelle()).isEqualTo("Brut arrondi au millier");
        assertThat(AssiettePaie.IRPP.libelle()).isEqualTo("IRPP");

        assertThatThrownBy(() -> new ParametreApplicationReference(" ", "0.10", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cle");
        assertThat(new ParametreApplicationReference(" TAUX_CAC ", "0.10", null).cle())
                .isEqualTo("TAUX_CAC");
    }

    private static VersionReferentiel version(@Nullable LocalDate dateFin) {
        return new VersionReferentiel(
                DEBUT,
                dateFin,
                List.of(parametre("CNPS_PENSION", AssiettePaie.BRUT, "0.042")),
                List.of(tranche("0", null, "0.10")),
                List.of(new ParametreApplicationReference("TAUX_CAC", "0.10", "Centimes additionnels")));
    }

    private static ParametrePaie parametre(String code, AssiettePaie assiette, String taux) {
        return new ParametrePaie(
                code,
                "Libelle " + code,
                assiette,
                new BigDecimal(taux),
                new BigDecimal(taux),
                ParametrePaie.plafondUtilise(code) ? new BigDecimal("750000") : null);
    }

    private static TrancheIRPP tranche(String min, @Nullable String max, String taux) {
        return new TrancheIRPP(new BigDecimal(min), max == null ? null : new BigDecimal(max), new BigDecimal(taux));
    }
}

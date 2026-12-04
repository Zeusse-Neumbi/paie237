package cm.paie237.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.DonneesInvalidesException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Validation des criteres de consultation du journal d'audit. */
class FiltreJournalAuditTest {

    private static final LocalDate JOUR = LocalDate.of(2026, 12, 4);

    @Test
    void leFiltreParDefautEstBorneEtSansCritere() {
        FiltreJournalAudit filtre = FiltreJournalAudit.tous();

        assertThat(filtre.utilisateurId()).isNull();
        assertThat(filtre.login()).isNull();
        assertThat(filtre.action()).isNull();
        assertThat(filtre.entite()).isNull();
        assertThat(filtre.entiteId()).isNull();
        assertThat(filtre.du()).isNull();
        assertThat(filtre.au()).isNull();
        assertThat(filtre.limite()).isEqualTo(FiltreJournalAudit.LIMITE_DEFAUT);
        assertThat(filtre.decalage()).isZero();
    }

    @Test
    void accepteLesBornesDePaginationEtDesDatesEgales() {
        FiltreJournalAudit filtre =
                new FiltreJournalAudit(null, null, null, null, null, JOUR, JOUR, FiltreJournalAudit.LIMITE_MAX, 5);

        assertThat(filtre.du()).isEqualTo(JOUR);
        assertThat(filtre.au()).isEqualTo(JOUR);
        assertThat(filtre.limite()).isEqualTo(FiltreJournalAudit.LIMITE_MAX);
        assertThat(filtre.decalage()).isEqualTo(5);
    }

    @Test
    void refuseUneLimiteHorsBornes() {
        for (int limite : new int[] {0, -1, FiltreJournalAudit.LIMITE_MAX + 1}) {
            assertThatThrownBy(() -> new FiltreJournalAudit(null, null, null, null, null, null, null, limite, 0))
                    .as("limite %s", limite)
                    .isInstanceOf(DonneesInvalidesException.class)
                    .hasMessageContaining("limite");
        }
    }

    @Test
    void refuseUnDecalageNegatif() {
        assertThatThrownBy(() -> new FiltreJournalAudit(null, null, null, null, null, null, null, 10, -1))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("decalage");
    }

    @Test
    void refuseUneDateDeDebutPosterieureALaDateDeFin() {
        assertThatThrownBy(() -> new FiltreJournalAudit(null, null, null, null, null, JOUR, JOUR.minusDays(1), 10, 0))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("date de debut");
    }

    @Test
    void refuseLesIdentifiantsNonPositifs() {
        assertThatThrownBy(() -> new FiltreJournalAudit(0L, null, null, null, null, null, null, 10, 0))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("utilisateur");
        assertThatThrownBy(() -> new FiltreJournalAudit(null, null, null, null, -1L, null, null, 10, 0))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("entite");
    }

    @Test
    void normaliseLesCriteresTextuels() {
        FiltreJournalAudit filtre =
                new FiltreJournalAudit(1L, "  admin  ", "  CONNEXION ", "  UTILISATEUR  ", 2L, null, null, 10, 0);

        assertThat(filtre.login()).isEqualTo("admin");
        assertThat(filtre.action()).isEqualTo("CONNEXION");
        assertThat(filtre.entite()).isEqualTo("UTILISATEUR");

        FiltreJournalAudit vides = new FiltreJournalAudit(null, "  ", " ", "", null, null, null, 10, 0);
        assertThat(vides.login()).isNull();
        assertThat(vides.action()).isNull();
        assertThat(vides.entite()).isNull();
    }
}

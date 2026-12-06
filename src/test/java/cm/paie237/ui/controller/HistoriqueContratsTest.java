package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.ContratDto;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class HistoriqueContratsTest {

    @Test
    void reessaieLeMemeEmployeApresUneErreurPuisChargeLeSucces() {
        AtomicInteger appels = new AtomicInteger();
        List<Long> demandes = new ArrayList<>();
        ContratDto contrat = new ContratDto(
                1L,
                42L,
                TypeContrat.CDI,
                LocalDate.of(2024, 1, 1),
                null,
                new BigDecimal("300000"),
                "Comptable",
                "Comptabilité",
                null,
                true);
        HistoriqueContrats historique = new HistoriqueContrats(id -> {
            demandes.add(id);
            if (appels.getAndIncrement() == 0) {
                throw new RegleMetierException("Historique indisponible.");
            }
            return List.of(contrat);
        });

        assertThatThrownBy(() -> historique.charger(42L))
                .isInstanceOf(RegleMetierException.class)
                .hasMessage("Historique indisponible.");
        assertThat(historique.erreur()).isEqualTo("Historique indisponible.");
        assertThat(historique.charge()).isFalse();
        assertThat(historique.chargementEnCours()).isFalse();
        assertThat(historique.employeId()).isEqualTo(42L);
        assertThat(historique.contrats()).isEmpty();

        historique.charger(historique.employeId());

        assertThat(demandes).containsExactly(42L, 42L);
        assertThat(appels).hasValue(2);
        assertThat(historique.erreur()).isNull();
        assertThat(historique.charge()).isTrue();
        assertThat(historique.chargementEnCours()).isFalse();
        assertThat(historique.contrats()).containsExactly(contrat);
    }

    @Test
    void remplaceLHistoriqueApresUneMutationSansRechargement() {
        HistoriqueContrats historique = new HistoriqueContrats(id -> List.of());
        historique.demarrer(7L);
        ContratDto contrat = new ContratDto(
                2L,
                7L,
                TypeContrat.CDD,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31),
                new BigDecimal("350000"),
                null,
                null,
                null,
                true);

        historique.remplacer(7L, List.of(contrat));

        assertThat(historique.employeId()).isEqualTo(7L);
        assertThat(historique.contrats()).containsExactly(contrat);
        assertThat(historique.charge()).isTrue();
        assertThat(historique.chargementEnCours()).isFalse();
    }

    @Test
    void reinitialiseLEtatALaFermetureDuDossier() {
        HistoriqueContrats historique = new HistoriqueContrats(id -> List.of());
        historique.demarrer(9L);

        historique.reinitialiser();

        assertThat(historique.employeId()).isEqualTo(-1);
        assertThat(historique.contrats()).isEmpty();
        assertThat(historique.erreur()).isNull();
        assertThat(historique.charge()).isFalse();
        assertThat(historique.chargementEnCours()).isFalse();
    }
}

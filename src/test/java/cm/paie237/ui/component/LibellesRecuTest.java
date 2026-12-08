package cm.paie237.ui.component;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.domain.model.StatutPeriode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Tests headless des libelles du recu de validation. */
class LibellesRecuTest {

    @Test
    void afficheUnFallbackSansTraceDAudit() {
        assertThat(LibellesRecu.validation(recu(null, null)))
                .isEqualTo("Validation antérieure (trace d'audit indisponible)");
        assertThat(LibellesRecu.validation(recu("Alice Abena", null)))
                .isEqualTo("Validé par Alice Abena (date d'audit indisponible)");
        assertThat(LibellesRecu.validation(recu(null, LocalDateTime.of(2026, 11, 30, 10, 0))))
                .isEqualTo("Validé le 30/11/2026 à 10:00");
        assertThat(LibellesRecu.validation(recu("Alice Abena", LocalDateTime.of(2026, 11, 30, 10, 0))))
                .isEqualTo("Validé par Alice Abena le 30/11/2026 à 10:00");
    }

    private static RecuValidationDto recu(@Nullable String validePar, @Nullable LocalDateTime valideLe) {
        return new RecuValidationDto(
                new PeriodePaieDto(
                        1L,
                        2026,
                        11,
                        "novembre 2026",
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30),
                        StatutPeriode.VALIDEE),
                39,
                new BigDecimal("14700650"),
                new BigDecimal("1936111"),
                new BigDecimal("12764539"),
                new BigDecimal("16971893"),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 11, 25),
                0,
                LocalDateTime.of(2026, 11, 30, 9, 0),
                "Administrateur",
                true,
                true,
                valideLe,
                validePar,
                null);
    }
}

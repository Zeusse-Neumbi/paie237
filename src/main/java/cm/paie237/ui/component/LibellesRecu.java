package cm.paie237.ui.component;

import cm.paie237.application.dto.RecuValidationDto;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Libelles du recu, sans dependance JavaFX pour rester testables en headless. */
final class LibellesRecu {

    private static final DateTimeFormatter DATE_HEURE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE);

    private LibellesRecu() {}

    static String validation(RecuValidationDto recu) {
        if (recu.validePar() == null && recu.valideLe() == null) {
            return "Validation antérieure (trace d'audit indisponible)";
        }
        if (recu.validePar() == null) {
            return "Validé le " + DATE_HEURE.format(Objects.requireNonNull(recu.valideLe()));
        }
        if (recu.valideLe() == null) {
            return "Validé par " + recu.validePar() + " (date d'audit indisponible)";
        }
        return "Validé par " + recu.validePar() + " le " + DATE_HEURE.format(recu.valideLe());
    }
}

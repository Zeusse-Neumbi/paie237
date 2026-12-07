package cm.paie237.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Recu de validation d'une paie.
 *
 * <p>Le recu reprend uniquement des montants figes et des dates derivees de la
 * periode. Il est affiche avant confirmation puis conserve comme resultat de la
 * validation. Le cutoff correspond a la date limite de saisie affichee par le
 * produit ({@code dateFin - 5 jours}) et la date de paiement a la fin de periode.</p>
 *
 * @param periode periode concernee
 * @param effectif nombre de bulletins figes
 * @param totalBrut masse salariale brute
 * @param totalRetenues total des retenues
 * @param totalNet net a payer
 * @param totalCoutEmployeur cout employeur
 * @param datePaiement date de paiement prevue
 * @param cutoff date limite de saisie
 * @param variancesNonRevues nombre d'ecarts non revus
 * @param genereLe horodatage de preparation du recu
 * @param preparePar nom de l'utilisateur qui a prepare le recu
 * @param administrateur vrai si le compte courant est administrateur
 * @param valide vrai si la validation a ete effectuee
 * @param valideLe horodatage de validation, ou {@code null}
 * @param validePar nom de l'utilisateur qui a valide, ou {@code null}
 * @param motifBlocage raison du blocage, ou {@code null} si la validation est possible
 */
public record RecuValidationDto(
        PeriodePaieDto periode,
        int effectif,
        BigDecimal totalBrut,
        BigDecimal totalRetenues,
        BigDecimal totalNet,
        BigDecimal totalCoutEmployeur,
        LocalDate datePaiement,
        LocalDate cutoff,
        int variancesNonRevues,
        LocalDateTime genereLe,
        String preparePar,
        boolean administrateur,
        boolean valide,
        @Nullable LocalDateTime valideLe,
        @Nullable String validePar,
        @Nullable String motifBlocage) {

    public RecuValidationDto {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(totalBrut, "Le brut est obligatoire.");
        Objects.requireNonNull(totalRetenues, "Les retenues sont obligatoires.");
        Objects.requireNonNull(totalNet, "Le net est obligatoire.");
        Objects.requireNonNull(totalCoutEmployeur, "Le cout employeur est obligatoire.");
        Objects.requireNonNull(datePaiement, "La date de paiement est obligatoire.");
        Objects.requireNonNull(cutoff, "Le cutoff est obligatoire.");
        Objects.requireNonNull(genereLe, "L'horodatage de generation est obligatoire.");
        preparePar = obligatoire(preparePar, "preparePar");
        if (valide && valideLe == null) {
            throw new IllegalArgumentException("Un recu valide doit porter sa date de validation.");
        }
        if (variancesNonRevues < 0) {
            throw new IllegalArgumentException("Le nombre de variances non revues ne peut pas etre negatif.");
        }
        if (motifBlocage != null && motifBlocage.isBlank()) {
            motifBlocage = null;
        }
    }

    /** Indique que l'action de validation est autorisee par tous les controles. */
    public boolean peutValider() {
        return motifBlocage == null && !valide;
    }

    private static String obligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le champ " + champ + " du recu est obligatoire.");
        }
        return valeur.strip();
    }
}

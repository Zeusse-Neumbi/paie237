package cm.paie237.application.dto;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Saisie d'un element variable : creation si {@code elementId} est nul, mise a jour
 * sinon.
 *
 * <p>Le numero de ligne n'est jamais fourni par l'interface : le service le calcule de
 * maniere deterministe pour chaque couple employe / periode / rubrique.</p>
 *
 * <p>Le commentaire est facultatif et transporte brut : le service le normalise
 * (espaces de bord retires, vide converti en {@code null}) et refuse un depassement de
 * {@value cm.paie237.domain.model.CommentaireElement#LONGUEUR_MAX} caracteres.</p>
 *
 * @param elementId identifiant de la ligne a modifier, ou {@code null} pour creer
 * @param employeId employe cible
 * @param periodeId periode de paie cible
 * @param codeRubrique code de la rubrique existante
 * @param base base de calcul eventuelle, jamais negative
 * @param quantite quantite ou nombre de jours, jamais negative
 * @param taux taux eventuel, jamais negatif
 * @param montant montant en FCFA, jamais negatif
 * @param commentaire commentaire libre facultatif, normalise par le service
 */
public record SaisieElementPaieDto(
        @Nullable Long elementId,
        long employeId,
        long periodeId,
        String codeRubrique,
        BigDecimal base,
        BigDecimal quantite,
        @Nullable BigDecimal taux,
        BigDecimal montant,
        @Nullable String commentaire) {

    public SaisieElementPaieDto {
        if (employeId <= 0) {
            throw new IllegalArgumentException("L'employe est obligatoire.");
        }
        if (periodeId <= 0) {
            throw new IllegalArgumentException("La periode est obligatoire.");
        }
        if (codeRubrique == null || codeRubrique.isBlank()) {
            throw new IllegalArgumentException("La rubrique est obligatoire.");
        }
        base = Objects.requireNonNullElse(base, BigDecimal.ZERO);
        quantite = Objects.requireNonNullElse(quantite, BigDecimal.ONE);
        montant = Objects.requireNonNullElse(montant, BigDecimal.ZERO);
        codeRubrique = codeRubrique.strip().toUpperCase(java.util.Locale.ROOT);
    }

    /** Cree une saisie sans commentaire. */
    public SaisieElementPaieDto(
            @Nullable Long elementId,
            long employeId,
            long periodeId,
            String codeRubrique,
            BigDecimal base,
            BigDecimal quantite,
            @Nullable BigDecimal taux,
            BigDecimal montant) {
        this(elementId, employeId, periodeId, codeRubrique, base, quantite, taux, montant, null);
    }

    /** Cree une saisie exprimee en montant. */
    public static SaisieElementPaieDto montant(
            @Nullable Long elementId, long employeId, long periodeId, String codeRubrique, BigDecimal montant) {
        return new SaisieElementPaieDto(
                elementId, employeId, periodeId, codeRubrique, BigDecimal.ZERO, BigDecimal.ONE, null, montant);
    }

    /** Cree une saisie exprimee en quantite (jours d'absence). */
    public static SaisieElementPaieDto quantite(
            @Nullable Long elementId, long employeId, long periodeId, String codeRubrique, BigDecimal quantite) {
        return new SaisieElementPaieDto(
                elementId, employeId, periodeId, codeRubrique, BigDecimal.ZERO, quantite, null, BigDecimal.ZERO);
    }
}

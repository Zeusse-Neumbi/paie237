package cm.paie237.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Element variable saisi pour un employe sur une periode : prime, indemnite,
 * heure supplementaire, absence, avance, etc.
 */
public record ElementPaie(
        @Nullable Long id,
        Long employeId,
        Long periodeId,
        Rubrique rubrique,
        int ligneNo,
        BigDecimal base,
        BigDecimal quantite,
        @Nullable BigDecimal taux,
        BigDecimal montant,
        @Nullable String commentaire) {

    public ElementPaie {
        Objects.requireNonNull(employeId, "L'employe est obligatoire.");
        Objects.requireNonNull(periodeId, "La periode est obligatoire.");
        Objects.requireNonNull(rubrique, "La rubrique est obligatoire.");
        if (ligneNo < 1) {
            throw new IllegalArgumentException("Le numero de ligne doit etre superieur ou egal a 1.");
        }
        base = base == null ? BigDecimal.ZERO : base;
        quantite = quantite == null ? BigDecimal.ONE : quantite;
        montant = montant == null ? BigDecimal.ZERO : montant;
        if (base.signum() < 0 || quantite.signum() < 0 || montant.signum() < 0) {
            throw new IllegalArgumentException("Les montants et quantites doivent etre positifs ou nuls.");
        }
        if (taux != null && taux.signum() < 0) {
            throw new IllegalArgumentException("Le taux doit etre positif ou nul.");
        }
        commentaire = CommentaireElement.normaliserLecture(commentaire);
    }

    /** Cree un element sans commentaire. */
    public ElementPaie(
            @Nullable Long id,
            Long employeId,
            Long periodeId,
            Rubrique rubrique,
            int ligneNo,
            BigDecimal base,
            BigDecimal quantite,
            @Nullable BigDecimal taux,
            BigDecimal montant) {
        this(id, employeId, periodeId, rubrique, ligneNo, base, quantite, taux, montant, null);
    }

    public ElementPaie avecId(long nouvelId) {
        return new ElementPaie(
                nouvelId, employeId, periodeId, rubrique, ligneNo, base, quantite, taux, montant, commentaire);
    }

    public ElementPaie avecCommentaire(@Nullable String nouveauCommentaire) {
        return new ElementPaie(
                id, employeId, periodeId, rubrique, ligneNo, base, quantite, taux, montant, nouveauCommentaire);
    }
}

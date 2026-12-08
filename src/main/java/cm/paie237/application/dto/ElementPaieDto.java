package cm.paie237.application.dto;

import cm.paie237.domain.model.ElementPaie;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Vue d'un element variable saisi pour un employe et une periode.
 *
 * <p>Le montant, la base et la quantite restent des {@link BigDecimal} : aucun
 * arrondi ni calcul monetaire n'est fait dans l'interface.</p>
 */
public record ElementPaieDto(
        long id,
        long employeId,
        long periodeId,
        RubriqueDto rubrique,
        int ligneNo,
        BigDecimal base,
        BigDecimal quantite,
        @Nullable BigDecimal taux,
        BigDecimal montant,
        @Nullable String commentaire) {

    public ElementPaieDto {
        Objects.requireNonNull(rubrique, "La rubrique est obligatoire.");
        Objects.requireNonNull(base, "La base est obligatoire.");
        Objects.requireNonNull(quantite, "La quantite est obligatoire.");
        Objects.requireNonNull(montant, "Le montant est obligatoire.");
    }

    /** Cree une vue sans commentaire. */
    public ElementPaieDto(
            long id,
            long employeId,
            long periodeId,
            RubriqueDto rubrique,
            int ligneNo,
            BigDecimal base,
            BigDecimal quantite,
            @Nullable BigDecimal taux,
            BigDecimal montant) {
        this(id, employeId, periodeId, rubrique, ligneNo, base, quantite, taux, montant, null);
    }

    public static ElementPaieDto depuis(ElementPaie element) {
        Objects.requireNonNull(element, "element");
        return new ElementPaieDto(
                Objects.requireNonNull(element.id(), "Element de paie sans identifiant."),
                element.employeId(),
                element.periodeId(),
                RubriqueDto.depuis(element.rubrique()),
                element.ligneNo(),
                element.base(),
                element.quantite(),
                element.taux(),
                element.montant(),
                element.commentaire());
    }

    public boolean estGain() {
        return rubrique.estGain();
    }

    /** Retourne la meme ligne avec un nouveau commentaire. */
    public ElementPaieDto avecCommentaire(@Nullable String nouveauCommentaire) {
        return new ElementPaieDto(
                id, employeId, periodeId, rubrique, ligneNo, base, quantite, taux, montant, nouveauCommentaire);
    }
}

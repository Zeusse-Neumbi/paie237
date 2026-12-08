package cm.paie237.domain.document;

import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Apercu d'un document genere, sans dependance a une bibliotheque de rendu.
 *
 * <p>Un PDF fournit l'image PNG de sa premiere page ; un classeur fournit les premieres
 * lignes de sa premiere feuille. {@link #description()} resume ce qui est reellement
 * affiche afin que l'interface ne presente jamais un apercu partiel comme le document
 * complet.</p>
 */
public final class ApercuDocument {

    private final @Nullable ImageApercu imagePremierePage;
    private final List<List<String>> lignesPremierePage;
    private final String description;

    /**
     * Cree un apercu.
     *
     * @param imagePremierePage image de la premiere page, ou {@code null} si indisponible
     * @param lignesPremierePage lignes de la premiere feuille, vide pour un PDF
     * @param description description lisible du contenu affiche
     */
    public ApercuDocument(
            @Nullable ImageApercu imagePremierePage, List<List<String>> lignesPremierePage, String description) {
        this.imagePremierePage = imagePremierePage;
        this.lignesPremierePage =
                Objects.requireNonNull(lignesPremierePage, "Les lignes de l'apercu sont obligatoires.").stream()
                        .map(List::copyOf)
                        .toList();
        this.description = Objects.requireNonNull(description, "La description de l'apercu est obligatoire.");
    }

    /** Image de la premiere page, ou {@code null} si indisponible. */
    public @Nullable ImageApercu imagePremierePage() {
        return imagePremierePage;
    }

    /** Lignes de la premiere feuille, vide pour un PDF. */
    public List<List<String>> lignesPremierePage() {
        return lignesPremierePage;
    }

    /** Description lisible du contenu affiche. */
    public String description() {
        return description;
    }

    /** Indique si l'apercu contient une image de premiere page. */
    public boolean aUneImage() {
        return imagePremierePage != null;
    }

    /** Indique si l'apercu contient des lignes de tableur. */
    public boolean aDesLignes() {
        return !lignesPremierePage.isEmpty();
    }
}

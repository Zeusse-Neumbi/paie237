package cm.paie237.ui.component;

import java.util.Objects;
import java.util.function.Function;
import javafx.geometry.Pos;
import javafx.scene.control.TableCell;

/**
 * Cellule de table affichant un statut sous forme de badge.
 *
 * <p>Le texte du statut est toujours affiche : la couleur complete
 * l'information mais ne la remplace pas.</p>
 *
 * @param <T> type de la ligne
 */
public final class BadgeCell<T> extends TableCell<T, String> {

    private final Function<String, Badge.Variante> variante;

    /** Cree une cellule de badge neutre. */
    public BadgeCell() {
        this(texte -> Badge.Variante.NEUTRE);
    }

    /**
     * Cree une cellule de badge avec un mapping de variante.
     *
     * @param variante fonction associant un statut a une variante
     */
    public BadgeCell(Function<String, Badge.Variante> variante) {
        this.variante = Objects.requireNonNull(variante, "variante");
        getStyleClass().add("badge-cell");
        setAlignment(Pos.CENTER_LEFT);
    }

    @Override
    protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null || item.isBlank()) {
            setText(null);
            setGraphic(null);
            setAccessibleText(null);
            return;
        }
        Badge badge = new Badge(item, Objects.requireNonNullElse(variante.apply(item), Badge.Variante.NEUTRE));
        setText(null);
        setGraphic(badge);
        setAccessibleText(item);
    }
}

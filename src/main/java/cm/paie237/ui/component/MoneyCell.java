package cm.paie237.ui.component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import javafx.geometry.Pos;
import javafx.scene.control.TableCell;

/**
 * Cellule de table pour un montant en FCFA.
 *
 * <p>Les montants sont alignes a droite, groupes par milliers avec une espace
 * fine insecable, et exposes avec leur unite aux lecteurs d'ecran.</p>
 *
 * @param <T> type de la ligne
 */
public final class MoneyCell<T> extends TableCell<T, BigDecimal> {

    private static final NumberFormat FORMAT = NumberFormat.getNumberInstance(Locale.FRANCE);

    static {
        FORMAT.setGroupingUsed(true);
        FORMAT.setMinimumFractionDigits(0);
        FORMAT.setMaximumFractionDigits(0);
    }

    /** Cree une cellule de montant. */
    public MoneyCell() {
        getStyleClass().add("money-cell");
        setAlignment(Pos.CENTER_RIGHT);
    }

    /**
     * Formate un montant pour l'affichage.
     *
     * @param montant montant en FCFA
     * @return montant groupe, sans unite
     */
    public static String formater(BigDecimal montant) {
        return FORMAT.format(montant).replace('\u00A0', '\u202F');
    }

    @Override
    protected void updateItem(BigDecimal item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            setText(null);
            setGraphic(null);
            setAccessibleText(null);
            return;
        }
        String texte = formater(item);
        setText(texte);
        setGraphic(null);
        setAccessibleText(texte + " FCFA");
    }
}

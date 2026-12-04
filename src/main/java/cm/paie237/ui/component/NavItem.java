package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;

/**
 * Entree de navigation de la barre laterale.
 *
 * <p>L'etat actif est explicite et ne repose pas uniquement sur la couleur :
 * le libelle reste lisible et l'icone passe en navy sur fond orange.</p>
 */
public final class NavItem extends Button {

    private static final String ACTIF = "nav-item-actif";

    /**
     * Cree une entree de navigation.
     *
     * @param icone icone de section
     * @param libelle libelle de section
     */
    public NavItem(IconName icone, String libelle) {
        super(libelle, new Icon(icone, 18));
        getStyleClass().add("nav-item");
        setMaxWidth(Double.MAX_VALUE);
        setAlignment(Pos.CENTER_LEFT);
        setContentDisplay(ContentDisplay.LEFT);
        setGraphicTextGap(12);
        setAccessibleText(libelle);
    }

    /**
     * Marque l'entree comme active ou inactive.
     *
     * @param actif {@code true} si la section est courante
     */
    public void setActif(boolean actif) {
        if (actif) {
            if (!getStyleClass().contains(ACTIF)) {
                getStyleClass().add(ACTIF);
            }
            setAccessibleHelp("Section courante");
        } else {
            getStyleClass().remove(ACTIF);
            setAccessibleHelp(null);
        }
    }
}

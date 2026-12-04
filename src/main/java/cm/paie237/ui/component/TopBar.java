package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Barre haute de l'application.
 *
 * <p>Affiche le titre de l'ecran et un espace d'actions a droite (selecteur de
 * periode, notifications, compte). La barre est globale et reste visible sur
 * les ecrans principaux.</p>
 */
public final class TopBar extends HBox {

    private final Label titre;
    private final HBox actions;

    /**
     * Cree une barre haute avec son titre.
     *
     * @param titre titre de l'ecran courant
     */
    public TopBar(String titre) {
        getStyleClass().add("app-topbar");
        setAlignment(Pos.CENTER_LEFT);

        this.titre = new Label(titre);
        this.titre.getStyleClass().add("app-topbar-title");

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);

        this.actions = new HBox();
        this.actions.getStyleClass().add("app-topbar-actions");
        this.actions.setAlignment(Pos.CENTER_RIGHT);

        getChildren().addAll(this.titre, espace, this.actions);
    }

    /**
     * Zone d'actions a droite de la barre.
     *
     * @return conteneur des actions
     */
    public HBox actions() {
        return actions;
    }

    /**
     * Change le titre de l'ecran.
     *
     * @param titre nouveau titre
     */
    public void setTitre(String titre) {
        this.titre.setText(titre);
    }
}

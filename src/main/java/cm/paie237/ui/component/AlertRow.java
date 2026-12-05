package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Ligne d'alerte cliquable du tableau de bord.
 *
 * <p>La gravite est portee par une icone, une couleur de fond et le texte du
 * titre : la couleur ne suffit jamais. La ligne entiere est focusable et
 * activable au clavier pour rester accessible.</p>
 */
public final class AlertRow extends HBox {

    /** Gravite visuelle de l'alerte. */
    public enum Gravite {
        DANGER("danger", IconName.ALERTE_CERCLE),
        AVERTISSEMENT("warning", IconName.ALERTE_TRIANGLE);

        private final String classe;
        private final IconName icone;

        Gravite(String classe, IconName icone) {
            this.classe = classe;
            this.icone = icone;
        }

        String classe() {
            return classe;
        }

        IconName icone() {
            return icone;
        }
    }

    /**
     * Cree une ligne d'alerte.
     *
     * @param gravite gravite de l'alerte
     * @param titre probleme constate
     * @param description personne concernee et correction attendue
     * @param action action executee au clic ou a la touche Entree
     */
    public AlertRow(Gravite gravite, String titre, String description, Runnable action) {
        super(12);
        getStyleClass().addAll("alert-row", "alert-row-" + gravite.classe());
        setMaxWidth(Double.MAX_VALUE);
        setAlignment(Pos.CENTER_LEFT);
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.BUTTON);
        setAccessibleText(titre + ". " + description);
        setOnMouseClicked(evenement -> action.run());
        setOnKeyPressed(evenement -> {
            if (evenement.getCode() == KeyCode.ENTER || evenement.getCode() == KeyCode.SPACE) {
                action.run();
                evenement.consume();
            }
        });

        StackPane pastille = new StackPane(new Icon(gravite.icone(), 18));
        pastille.getStyleClass().addAll("alert-icon", "alert-icon-" + gravite.classe());
        pastille.setMinSize(32, 32);
        pastille.setPrefSize(32, 32);
        pastille.setMaxSize(32, 32);

        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("alert-row-title");
        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("alert-row-subtitle");
        descriptionLabel.setWrapText(true);

        VBox textes = new VBox(2, titreLabel, descriptionLabel);
        HBox.setHgrow(textes, Priority.ALWAYS);

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);

        getChildren().addAll(pastille, textes, espace, new Icon(IconName.CHEVRON_DROITE, 14));
    }
}

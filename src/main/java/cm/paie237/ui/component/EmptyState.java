package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Etat vide d'une liste, d'une table ou d'une carte.
 *
 * <p>L'etat vide n'est jamais un cul-de-sac : il explique la situation et
 * propose l'action suivante.</p>
 */
public final class EmptyState extends VBox {

    private final HBox actions;

    /**
     * Cree un etat vide.
     *
     * @param icone icone illustrative
     * @param titre titre court
     * @param texte explication
     */
    public EmptyState(IconName icone, String titre, String texte) {
        getStyleClass().add("empty-state");
        setAlignment(Pos.CENTER);

        StackPane pastille = new StackPane(new Icon(icone, 30));
        pastille.getStyleClass().add("empty-state-icon");

        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("empty-state-title");

        Label texteLabel = new Label(texte);
        texteLabel.getStyleClass().add("empty-state-text");
        texteLabel.setWrapText(true);
        texteLabel.setMaxWidth(420);

        this.actions = new HBox();
        this.actions.getStyleClass().add("empty-state-actions");
        this.actions.setAlignment(Pos.CENTER);
        this.actions.setVisible(false);
        this.actions.setManaged(false);

        getChildren().addAll(pastille, titreLabel, texteLabel, actions);
    }

    /**
     * Ajoute une action primaire a l'etat vide.
     *
     * @param libelle libelle du bouton
     * @param action action executee
     * @return bouton cree
     */
    public Button ajouterAction(String libelle, Runnable action) {
        Button bouton = new Button(libelle);
        bouton.getStyleClass().addAll("btn", "btn-primary");
        bouton.setOnAction(evenement -> action.run());
        ajouterAction(bouton);
        return bouton;
    }

    /**
     * Ajoute un noeud d'action (bouton ou lien).
     *
     * @param action noeud a ajouter
     */
    public void ajouterAction(Node action) {
        actions.getChildren().add(action);
        actions.setVisible(true);
        actions.setManaged(true);
    }
}

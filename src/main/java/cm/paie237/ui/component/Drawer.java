package cm.paie237.ui.component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Panneau lateral du design system.
 *
 * <p>Le panneau fait 480 px, garde le shell et la liste visibles, ferme par
 * {@code Esc} et rend le focus au declencheur. Le contenu est porte par un
 * {@link ScrollPane} pour conserver un pied d'actions fixe.</p>
 */
public final class Drawer extends StackPane {

    private final VBox carte;
    private final VBox corps;
    private final HBox actions;
    private final Button fermer;
    private final Label titre;
    private final Label sousTitre;
    private @Nullable Node declencheur;
    private @Nullable Runnable surFermeture;

    /**
     * Cree un panneau lateral vide.
     *
     * @param titre titre visible et accessible
     * @param sousTitre contexte affiche sous le titre
     */
    public Drawer(String titre, String sousTitre) {
        getStyleClass().add("drawer-layer");
        setAlignment(Pos.CENTER_RIGHT);
        setAccessibleRole(AccessibleRole.DIALOG);
        setAccessibleText(titre);
        setFocusTraversable(true);

        this.titre = new Label(titre);
        this.titre.getStyleClass().add("drawer-title");
        this.titre.setWrapText(true);

        this.sousTitre = new Label(sousTitre);
        this.sousTitre.getStyleClass().add("drawer-subtitle");
        this.sousTitre.setWrapText(true);

        VBox textes = new VBox(2, this.titre, this.sousTitre);
        HBox.setHgrow(textes, Priority.ALWAYS);

        this.fermer = new Button();
        this.fermer.setGraphic(new Icon(IconName.FERMER, 18));
        this.fermer.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        this.fermer.setAccessibleText("Fermer le panneau");
        this.fermer.setOnAction(evenement -> demanderFermeture());

        HBox entete = new HBox(12, textes, this.fermer);
        entete.getStyleClass().add("drawer-header");
        entete.setAlignment(Pos.TOP_LEFT);

        this.corps = new VBox();
        this.corps.getStyleClass().add("drawer-body");
        ScrollPane defilement = new ScrollPane(this.corps);
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.getStyleClass().add("drawer-scroll");
        VBox.setVgrow(defilement, Priority.ALWAYS);

        this.actions = new HBox();
        this.actions.getStyleClass().add("drawer-footer");
        this.actions.setAlignment(Pos.CENTER_RIGHT);

        this.carte = new VBox(entete, defilement, this.actions);
        this.carte.getStyleClass().add("drawer");
        this.carte.setMinWidth(480);
        this.carte.setPrefWidth(480);
        this.carte.setMaxWidth(480);
        this.carte.setMaxHeight(Double.MAX_VALUE);

        getChildren().add(this.carte);
        setOnMouseClicked(evenement -> {
            if (Objects.equals(evenement.getTarget(), this)) {
                demanderFermeture();
            }
        });
        addEventFilter(KeyEvent.KEY_PRESSED, this::gererTouche);
    }

    /** Definit le contenu defilant du panneau. */
    public void setContenu(Node contenu) {
        corps.getChildren().setAll(contenu);
    }

    /** Ajoute une action dans le pied fixe. */
    public void ajouterAction(Node action) {
        actions.getChildren().add(action);
    }

    /** Remplace le sous-titre. */
    public void setSousTitre(String texte) {
        sousTitre.setText(texte);
        boolean visible = texte != null && !texte.isBlank();
        sousTitre.setVisible(visible);
        sousTitre.setManaged(visible);
    }

    /** Remplace le titre. */
    public void setTitre(String texte) {
        titre.setText(texte);
        setAccessibleText(texte);
    }

    /** Intercepte la demande de fermeture (par exemple pour un garde-fou). */
    public void setSurFermeture(@Nullable Runnable action) {
        this.surFermeture = action;
    }

    /** Ouvre le panneau dans son hote. */
    public void ouvrir(StackPane hote) {
        if (getParent() != null) {
            return;
        }
        Scene scene = hote.getScene();
        declencheur = scene == null ? null : scene.getFocusOwner();
        hote.getChildren().add(this);
        setManaged(true);
        setVisible(true);
        Platform.runLater(fermer::requestFocus);
    }

    /** Ferme le panneau et rend le focus au declencheur. */
    public void fermer() {
        if (getParent() instanceof Pane parent) {
            parent.getChildren().remove(this);
        }
        setVisible(false);
        setManaged(false);
        if (declencheur != null) {
            Node cible = declencheur;
            declencheur = null;
            Platform.runLater(cible::requestFocus);
        }
    }

    /** Indique si le panneau est ouvert. */
    public boolean estOuvert() {
        return isVisible() && getParent() != null;
    }

    private void demanderFermeture() {
        if (surFermeture == null) {
            fermer();
        } else {
            surFermeture.run();
        }
    }

    private void gererTouche(KeyEvent evenement) {
        if (evenement.getCode() == KeyCode.ESCAPE) {
            demanderFermeture();
            evenement.consume();
            return;
        }
        if (evenement.getCode() != KeyCode.TAB) {
            return;
        }
        List<Node> focusables = new ArrayList<>();
        collecterFocusables(carte, focusables);
        if (focusables.isEmpty()) {
            evenement.consume();
            return;
        }
        Scene scene = getScene();
        @Nullable Node focus = scene == null ? null : scene.getFocusOwner();
        int indice = focusables.indexOf(focus);
        if (evenement.isShiftDown()) {
            if (indice <= 0) {
                focusables.getLast().requestFocus();
                evenement.consume();
            }
        } else if (indice == -1 || indice == focusables.size() - 1) {
            focusables.getFirst().requestFocus();
            evenement.consume();
        }
    }

    private static void collecterFocusables(Node noeud, List<Node> resultat) {
        if (!noeud.isVisible()) {
            return;
        }
        if (noeud.isFocusTraversable() && !noeud.isDisabled()) {
            resultat.add(noeud);
        }
        if (noeud instanceof Parent parent) {
            for (Node enfant : parent.getChildrenUnmodifiable()) {
                collecterFocusables(enfant, resultat);
            }
        }
    }
}

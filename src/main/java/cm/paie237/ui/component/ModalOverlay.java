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
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Modale du design system.
 *
 * <p>Le scrim couvre l'ecran, la carte fait 560 px et le focus est piege dans
 * la modale. {@code Esc} ferme, un clic exterieur ferme sauf pour une action
 * destructive, et le focus revient au declencheur a la fermeture.</p>
 */
public final class ModalOverlay extends StackPane {

    private final Region scrim;
    private final VBox carte;
    private final VBox corps;
    private final HBox actions;
    private final Button fermer;
    private boolean destructif;
    private @Nullable Node declencheur;

    /**
     * Cree une modale vide.
     *
     * @param titre titre accessible et visible
     */
    public ModalOverlay(String titre) {
        getStyleClass().add("modal-overlay");
        setAlignment(Pos.CENTER);
        setVisible(false);
        setManaged(false);
        setAccessibleRole(AccessibleRole.DIALOG);
        setAccessibleText(titre);
        setFocusTraversable(true);

        this.scrim = new Region();
        this.scrim.getStyleClass().add("modal-scrim");
        this.scrim.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        this.scrim.setOnMouseClicked(evenement -> {
            if (Objects.equals(evenement.getTarget(), scrim) && !destructif) {
                fermer();
            }
        });

        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("modal-title");
        titreLabel.setWrapText(true);

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);

        this.fermer = new Button();
        this.fermer.setGraphic(new Icon(IconName.FERMER, 18));
        this.fermer.getStyleClass().addAll("btn", "btn-icon", "modal-close");
        this.fermer.setAccessibleText("Fermer la fenetre");
        this.fermer.setOnAction(evenement -> fermer());

        HBox entete = new HBox(12, titreLabel, espace, this.fermer);
        entete.getStyleClass().add("modal-header");
        entete.setAlignment(Pos.TOP_LEFT);

        this.corps = new VBox();
        this.corps.getStyleClass().add("modal-body");

        this.actions = new HBox();
        this.actions.getStyleClass().add("modal-footer");
        this.actions.setAlignment(Pos.CENTER_RIGHT);

        this.carte = new VBox(24, entete, corps, actions);
        this.carte.getStyleClass().add("modal-card");
        this.carte.setMaxWidth(560);
        this.carte.setMaxHeight(Region.USE_PREF_SIZE);

        getChildren().addAll(scrim, carte);
        addEventFilter(KeyEvent.KEY_PRESSED, this::gererTouche);
    }

    /**
     * Definit le contenu de la modale.
     *
     * @param contenu noeud principal
     */
    public void setContenu(Node contenu) {
        corps.getChildren().setAll(contenu);
    }

    /**
     * Ajoute une action en pied de modale.
     *
     * @param action bouton ou noeud d'action
     */
    public void ajouterAction(Node action) {
        actions.getChildren().add(action);
    }

    /**
     * Marque la modale comme destructive : le clic exterieur ne ferme plus.
     *
     * @param destructif {@code true} pour une confirmation destructive
     */
    public void setDestructif(boolean destructif) {
        this.destructif = destructif;
    }

    /**
     * Ouvre la modale dans son hote.
     *
     * @param hote conteneur de la scene
     */
    public void ouvrir(StackPane hote) {
        if (getParent() != null) {
            return;
        }
        Scene scene = hote.getScene();
        declencheur = scene == null ? null : scene.getFocusOwner();
        hote.getChildren().add(this);
        setManaged(true);
        setVisible(true);
        Platform.runLater(this::donnerFocusInitial);
    }

    /**
     * Ferme la modale et rend le focus au declencheur.
     */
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

    /**
     * Indique si la modale est ouverte.
     *
     * @return {@code true} si visible
     */
    public boolean estOuverte() {
        return isVisible() && getParent() != null;
    }

    /**
     * Carte de contenu, utile pour les apercus de galerie.
     *
     * @return carte de la modale
     */
    public VBox carte() {
        return carte;
    }

    private void donnerFocusInitial() {
        List<Node> candidats = new ArrayList<>();
        collecterFocusables(corps, candidats);
        if (candidats.isEmpty()) {
            collecterFocusables(actions, candidats);
        }
        Node cible = fermer;
        for (Node candidat : candidats) {
            if (!candidat.getStyleClass().contains("btn-danger")) {
                cible = candidat;
                break;
            }
        }
        cible.requestFocus();
    }

    private void gererTouche(KeyEvent evenement) {
        if (evenement.getCode() == KeyCode.ESCAPE) {
            fermer();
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
                focusables.get(focusables.size() - 1).requestFocus();
                evenement.consume();
            }
        } else if (indice == -1 || indice == focusables.size() - 1) {
            focusables.get(0).requestFocus();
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

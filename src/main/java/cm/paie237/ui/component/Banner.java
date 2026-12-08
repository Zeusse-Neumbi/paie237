package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import org.jspecify.annotations.Nullable;

/**
 * Bandeau de retour utilisateur.
 *
 * <p>Chaque variante associe une icone, une couleur et un message textuel.
 * L'action et la fermeture sont optionnelles.</p>
 */
public final class Banner extends HBox {

    /** Variantes de bandeau. */
    public enum Variante {
        /** Succes. */
        SUCCES("success", IconName.COCHE_CERCLE, "Message de succes"),
        /** Avertissement. */
        AVERTISSEMENT("warning", IconName.ALERTE_TRIANGLE, "Message d'avertissement"),
        /** Erreur. */
        DANGER("danger", IconName.ALERTE_CERCLE, "Message d'erreur"),
        /** Information. */
        INFO("info", IconName.INFO, "Message d'information"),
        /** Permission insuffisante. */
        PERMISSION("permission", IconName.VERROU, "Acces restreint");

        private final String classe;
        private final IconName icone;
        private final String description;

        Variante(String classe, IconName icone, String description) {
            this.classe = classe;
            this.icone = icone;
            this.description = description;
        }

        /**
         * Suffixe de classe CSS.
         *
         * @return suffixe sans prefixe
         */
        public String classe() {
            return classe;
        }

        /**
         * Icone associee.
         *
         * @return icone du bandeau
         */
        public IconName icone() {
            return icone;
        }

        /**
         * Description accessible de la variante.
         *
         * @return description en francais
         */
        public String description() {
            return description;
        }
    }

    private final Label message;
    private final HBox actions;
    private final Button fermer;
    private @Nullable Runnable surFermeture;

    /**
     * Cree un bandeau fermable.
     *
     * @param variante variante de statut
     * @param texte message affiche
     */
    public Banner(Variante variante, String texte) {
        getStyleClass().addAll("banner", "banner-" + variante.classe());
        setAlignment(Pos.CENTER_LEFT);
        setAccessibleRoleDescription(variante.description());
        setAccessibleText(texte);

        this.message = new Label(texte);
        this.message.getStyleClass().add("banner-message");
        this.message.setWrapText(true);
        HBox.setHgrow(this.message, Priority.ALWAYS);

        this.actions = new HBox();
        this.actions.getStyleClass().add("banner-actions");
        this.actions.setAlignment(Pos.CENTER_RIGHT);

        this.fermer = new Button();
        this.fermer.setGraphic(new Icon(IconName.FERMER, 16));
        this.fermer.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        this.fermer.setAccessibleText("Fermer le message");
        this.fermer.setOnAction(evenement -> fermer());

        getChildren().addAll(new Icon(variante.icone(), 18), message, actions, fermer);
    }

    /**
     * Ajoute une action textuelle au bandeau.
     *
     * @param libelle libelle du bouton
     * @param action action executee
     */
    public void setAction(String libelle, Runnable action) {
        Button bouton = new Button(libelle);
        bouton.getStyleClass().add("btn-link");
        bouton.setOnAction(evenement -> action.run());
        actions.getChildren().setAll(bouton);
    }

    /**
     * Affiche ou masque le bouton de fermeture.
     *
     * @param fermable {@code true} pour permettre la fermeture
     */
    public void setFermable(boolean fermable) {
        fermer.setVisible(fermable);
        fermer.setManaged(fermable);
    }

    /**
     * Action executee a la fermeture.
     *
     * @param action action ou {@code null}
     */
    public void setSurFermeture(@Nullable Runnable action) {
        this.surFermeture = action;
    }

    /**
     * Met a jour le message.
     *
     * @param texte nouveau message
     */
    public void setMessage(String texte) {
        message.setText(texte);
        setAccessibleText(texte);
    }

    private void fermer() {
        setVisible(false);
        setManaged(false);
        if (surFermeture != null) {
            surFermeture.run();
        }
    }
}

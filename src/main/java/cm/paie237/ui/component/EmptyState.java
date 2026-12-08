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
 * propose l'action suivante. Les variantes {@link Variante#AUCUN_RESULTAT},
 * {@link Variante#ERREUR} et {@link Variante#PERMISSION} reutilisent le meme
 * composant pour garder un seul langage visuel sur tous les ecrans.</p>
 */
public final class EmptyState extends VBox {

    /** Nature de l'etat affiche. */
    public enum Variante {
        /** Aucune donnee n'existe encore. */
        VIDE("vide", IconName.PARAMETRES),
        /** Des donnees existent mais les filtres ne les retournent pas. */
        AUCUN_RESULTAT("aucun-resultat", IconName.RECHERCHE),
        /** Le chargement a echoue. */
        ERREUR("erreur", IconName.ALERTE_CERCLE),
        /** Le role courant ne permet pas l'action. */
        PERMISSION("permission", IconName.VERROU);

        private final String classe;
        private final IconName icone;

        Variante(String classe, IconName icone) {
            this.classe = classe;
            this.icone = icone;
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
         * Icone associee a la variante.
         *
         * @return icone de l'etat
         */
        public IconName icone() {
            return icone;
        }
    }

    private final HBox actions;

    /**
     * Cree un etat vide generique.
     *
     * @param icone icone illustrative
     * @param titre titre court
     * @param texte explication
     */
    public EmptyState(IconName icone, String titre, String texte) {
        this(Variante.VIDE, icone, titre, texte);
    }

    /**
     * Cree un etat avec une variante standard.
     *
     * @param variante nature de l'etat
     * @param titre titre court
     * @param texte explication
     */
    public EmptyState(Variante variante, String titre, String texte) {
        this(variante, variante.icone(), titre, texte);
    }

    /**
     * Cree un etat de permission avec le verrou et le style commun.
     *
     * @param titre titre court
     * @param texte explication
     * @return etat de permission
     */
    public static EmptyState permission(String titre, String texte) {
        return new EmptyState(Variante.PERMISSION, titre, texte);
    }

    /**
     * Cree un etat sans resultat avec l'icone de recherche.
     *
     * @param titre titre court
     * @param texte explication
     * @return etat sans resultat
     */
    public static EmptyState aucunResultat(String titre, String texte) {
        return new EmptyState(Variante.AUCUN_RESULTAT, titre, texte);
    }

    private EmptyState(Variante variante, IconName icone, String titre, String texte) {
        getStyleClass().addAll("empty-state", "empty-state-" + variante.classe());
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

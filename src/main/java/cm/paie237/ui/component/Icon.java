package cm.paie237.ui.component;

import javafx.scene.Group;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Icone vectorielle JavaFX.
 *
 * <p>Une icone est un {@link SVGPath} Lucide dessine dans une grille 24x24 et
 * mis a l'echelle sans perte. La couleur par defaut vient de la feuille de
 * style ({@code .icon-path}) ; {@link #setCouleur(Color)} permet de la forcer
 * pour un usage ponctuel.</p>
 */
public final class Icon extends StackPane {

    private static final double GRILLE = 24.0;

    private final SVGPath chemin;
    private double taille;

    /**
     * Cree une icone de 18 px.
     *
     * @param nom icone a dessiner
     */
    public Icon(IconName nom) {
        this(nom, 18);
    }

    /**
     * Cree une icone a la taille demandee.
     *
     * @param nom icone a dessiner
     * @param taille taille en pixels
     */
    public Icon(IconName nom, double taille) {
        this.chemin = new SVGPath();
        this.chemin.setContent(nom.contenu());
        this.chemin.getStyleClass().add("icon-path");
        this.chemin.setFill(Color.TRANSPARENT);
        this.chemin.setStrokeWidth(1.8);
        this.chemin.setStrokeLineCap(StrokeLineCap.ROUND);
        this.chemin.setStrokeLineJoin(StrokeLineJoin.ROUND);
        this.chemin.setMouseTransparent(true);

        Group groupe = new Group(chemin);
        groupe.setMouseTransparent(true);
        getChildren().add(groupe);
        getStyleClass().add("icon");
        setMouseTransparent(true);
        setFocusTraversable(false);
        setTaille(taille);
    }

    /**
     * Change la taille rendue de l'icone.
     *
     * @param taille taille en pixels, superieure a zero
     */
    public void setTaille(double taille) {
        this.taille = Math.max(1.0, taille);
        double facteur = this.taille / GRILLE;
        chemin.setScaleX(facteur);
        chemin.setScaleY(facteur);
        setMinSize(this.taille, this.taille);
        setPrefSize(this.taille, this.taille);
        setMaxSize(this.taille, this.taille);
    }

    /**
     * Taille courante de l'icone.
     *
     * @return taille en pixels
     */
    public double taille() {
        return taille;
    }

    /**
     * Force la couleur du trait, independamment des jetons du theme.
     *
     * @param couleur couleur du trait
     */
    public void setCouleur(Color couleur) {
        chemin.setStroke(couleur);
    }
}

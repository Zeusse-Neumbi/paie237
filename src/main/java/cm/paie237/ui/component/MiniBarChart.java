package cm.paie237.ui.component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Graphique en barres du design system.
 *
 * <p>Composant maison : une grille, des barres de 24 px et des libelles, sans
 * {@code BarChart} JavaFX. Le mois courant est mis en avant par une barre
 * orange ; les autres restent bleu clair. Un resume textuel est toujours
 * expose pour les lecteurs d'ecran.</p>
 */
public final class MiniBarChart extends VBox {

    private static final BigDecimal MILLION = new BigDecimal("1000000");
    private static final double HAUTEUR_LABELS = 40.0;

    /**
     * Point de donnee du graphique.
     *
     * @param libelle libelle de l'axe (mois)
     * @param valeur montant en FCFA
     * @param courante {@code true} pour le mois courant
     */
    public record Donnee(String libelle, BigDecimal valeur, boolean courante) {}

    private final StackPane zone;
    private final Pane grille;
    private final HBox barres;
    private final Label resume;
    private List<Donnee> donnees = List.of();

    /** Cree un graphique vide. */
    public MiniBarChart() {
        getStyleClass().add("mini-chart");
        setSpacing(8);

        this.zone = new StackPane();
        this.zone.getStyleClass().add("mini-chart-plot");
        this.zone.setMinHeight(180);
        this.zone.setPrefHeight(180);

        this.grille = new Pane();
        this.grille.setMouseTransparent(true);
        for (int i = 0; i <= 4; i++) {
            Region ligne = new Region();
            ligne.getStyleClass().add("mini-chart-grid");
            ligne.layoutYProperty().bind(zone.heightProperty().multiply(i / 4.0).subtract(0.5));
            ligne.prefWidthProperty().bind(zone.widthProperty());
            grille.getChildren().add(ligne);
        }

        this.barres = new HBox();
        this.barres.getStyleClass().add("mini-chart-bars");
        this.barres.setFillHeight(true);

        this.zone.getChildren().addAll(grille, barres);
        this.resume = new Label();
        this.resume.getStyleClass().add("mini-chart-summary");
        this.resume.setWrapText(true);
        this.resume.setVisible(false);
        this.resume.setManaged(false);

        getChildren().addAll(zone, resume);
        afficherPlaceholder("Aucune donnee disponible.");
    }

    /**
     * Remplace les donnees du graphique.
     *
     * @param nouvellesDonnees points ordonnes de gauche a droite
     */
    public void setDonnees(List<Donnee> nouvellesDonnees) {
        this.donnees = List.copyOf(nouvellesDonnees);
        barres.getChildren().clear();
        if (donnees.isEmpty()) {
            afficherPlaceholder("Aucune donnee disponible.");
            return;
        }

        BigDecimal maximum =
                donnees.stream().map(Donnee::valeur).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        for (Donnee donnee : donnees) {
            barres.getChildren().add(creerColonne(donnee, maximum));
        }
    }

    /**
     * Affiche le resume textuel du graphique.
     *
     * @param texte resume, ou {@code null} pour le masquer
     */
    public void setResume(@Nullable String texte) {
        boolean visible = texte != null && !texte.isBlank();
        resume.setText(visible ? texte : "");
        resume.setVisible(visible);
        resume.setManaged(visible);
        setAccessibleText(visible ? texte : null);
    }

    /**
     * Donnees courantes.
     *
     * @return copie de la liste
     */
    public List<Donnee> donnees() {
        return donnees;
    }

    private VBox creerColonne(Donnee donnee, BigDecimal maximum) {
        Label valeur = new Label(donnee.courante() ? formaterCompact(donnee.valeur()) : "");
        valeur.getStyleClass().add("mini-chart-value");
        valeur.setMinHeight(16);

        Region barre = new Region();
        barre.getStyleClass().add("mini-chart-bar");
        if (donnee.courante()) {
            barre.getStyleClass().add("mini-chart-bar-current");
        }
        double ratio = maximum.signum() == 0
                ? 0
                : donnee.valeur().divide(maximum, 4, RoundingMode.HALF_UP).doubleValue();
        barre.setMinHeight(2);
        barre.setMaxHeight(Region.USE_PREF_SIZE);
        barre.prefHeightProperty()
                .bind(zone.heightProperty().subtract(HAUTEUR_LABELS).multiply(Math.max(0, Math.min(1, ratio))));
        barre.setAccessibleText(donnee.libelle() + " : " + MoneyCell.formater(donnee.valeur()) + " FCFA");

        Label mois = new Label(donnee.libelle());
        mois.getStyleClass().add("mini-chart-label");

        VBox colonne = new VBox(4, valeur, barre, mois);
        colonne.getStyleClass().add("mini-chart-column");
        colonne.setMaxHeight(Double.MAX_VALUE);
        HBox.setHgrow(colonne, Priority.ALWAYS);
        return colonne;
    }

    private void afficherPlaceholder(String texte) {
        Label placeholder = new Label(texte);
        placeholder.getStyleClass().add("text-small");
        barres.getChildren().setAll(placeholder);
    }

    private static String formaterCompact(BigDecimal valeur) {
        BigDecimal millions = valeur.divide(MILLION, 1, RoundingMode.HALF_UP);
        return millions.toPlainString().replace('.', ',') + " M";
    }
}

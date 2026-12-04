package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Carte KPI du tableau de bord.
 *
 * <p>Affiche un libelle, une valeur, une unite optionnelle et une indication.
 * La variante accentuee reprend le fond ivoire et la bordure orange du
 * design system.</p>
 */
public final class StatCard extends VBox {

    private final Label valeurLabel;
    private final Label uniteLabel;
    private final Label indicationLabel;
    private final Label deltaLabel;

    /**
     * Cree une carte sans unite ni indication.
     *
     * @param libelle libelle du KPI
     * @param valeur valeur affichee
     */
    public StatCard(String libelle, String valeur) {
        this(libelle, valeur, null, null);
    }

    /**
     * Cree une carte KPI complete.
     *
     * @param libelle libelle du KPI
     * @param valeur valeur affichee
     * @param unite unite optionnelle (FCFA, employes...)
     * @param indication indication optionnelle
     */
    public StatCard(String libelle, String valeur, @Nullable String unite, @Nullable String indication) {
        getStyleClass().add("kpi-card");
        setSpacing(4);

        Label libelleLabel = new Label(libelle);
        libelleLabel.getStyleClass().add("kpi-label");

        this.valeurLabel = new Label(valeur);
        this.valeurLabel.getStyleClass().add("kpi-value");

        this.uniteLabel = new Label(unite == null ? "" : unite);
        this.uniteLabel.getStyleClass().add("kpi-unit");
        this.uniteLabel.setVisible(unite != null);
        this.uniteLabel.setManaged(unite != null);

        HBox valeurRow = new HBox(6, this.valeurLabel, this.uniteLabel);
        valeurRow.setAlignment(Pos.BASELINE_LEFT);

        this.indicationLabel = new Label(indication == null ? "" : indication);
        this.indicationLabel.getStyleClass().add("kpi-hint");
        this.indicationLabel.setVisible(indication != null);
        this.indicationLabel.setManaged(indication != null);

        this.deltaLabel = new Label();
        this.deltaLabel.setVisible(false);
        this.deltaLabel.setManaged(false);

        HBox indicationRow = new HBox(6, this.indicationLabel, this.deltaLabel);
        indicationRow.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        getChildren().addAll(libelleLabel, valeurRow, indicationRow, spacer);
        setMaxWidth(Double.MAX_VALUE);
        setMinHeight(120);
    }

    /**
     * Active ou desactive la variante accentuee.
     *
     * @param accent {@code true} pour la variante accentuee
     */
    public void setAccent(boolean accent) {
        if (accent) {
            if (!getStyleClass().contains("kpi-card-accent")) {
                getStyleClass().add("kpi-card-accent");
            }
        } else {
            getStyleClass().remove("kpi-card-accent");
        }
    }

    /**
     * Met a jour la valeur affichee.
     *
     * @param valeur nouvelle valeur
     */
    public void setValeur(String valeur) {
        valeurLabel.setText(valeur);
    }

    /**
     * Met a jour l'indication sous la valeur.
     *
     * @param indication texte ou {@code null} pour masquer
     */
    public void setIndication(@Nullable String indication) {
        indicationLabel.setText(indication == null ? "" : indication);
        indicationLabel.setVisible(indication != null);
        indicationLabel.setManaged(indication != null);
    }

    /**
     * Ajoute un indicateur de variation.
     *
     * @param texte variation affichee
     * @param positif {@code true} pour une variation positive
     */
    public void setDelta(String texte, boolean positif) {
        deltaLabel.setText(texte);
        deltaLabel.getStyleClass().removeAll("kpi-delta-up", "kpi-delta-down");
        deltaLabel.getStyleClass().add(positif ? "kpi-delta-up" : "kpi-delta-down");
        deltaLabel.setVisible(true);
        deltaLabel.setManaged(true);
    }
}

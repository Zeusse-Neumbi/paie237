package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/**
 * Selecteur de periode de paie.
 *
 * <p>La periode et son etat sont toujours visibles. L'etat combine un point de
 * couleur et un libelle textuel : la couleur seule ne porte jamais
 * l'information.</p>
 */
public final class PeriodSelector extends Button {

    /** Etats possibles d'une periode de paie. */
    public enum Etat {
        /** Periode non ouverte. */
        BROUILLON("Brouillon", "brouillon"),
        /** Periode ouverte, calcul a lancer. */
        A_CALCULER("À calculer", "a-calculer"),
        /** Periode calculee, validation a faire. */
        CALCULE("Calculé", "calcule"),
        /** Periode validee, lecture seule. */
        VALIDE("Validé", "valide"),
        /** Periode cloturee, statut terminal. */
        CLOTURE("Clôturé", "cloture");

        private final String libelle;
        private final String classe;

        Etat(String libelle, String classe) {
            this.libelle = libelle;
            this.classe = classe;
        }

        /**
         * Libelle affiche.
         *
         * @return libelle francais
         */
        public String libelle() {
            return libelle;
        }

        /**
         * Suffixe de classe CSS.
         *
         * @return suffixe sans prefixe
         */
        public String classe() {
            return classe;
        }
    }

    private final Label periodeLabel;
    private final Label statutLabel;
    private final Region point;
    private Etat etat;

    /**
     * Cree un selecteur de periode.
     *
     * @param periode libelle de la periode (par exemple « Novembre 2026 »)
     * @param etat etat courant de la periode
     */
    public PeriodSelector(String periode, Etat etat) {
        this.periodeLabel = new Label(periode);
        this.periodeLabel.getStyleClass().add("period-label");

        this.statutLabel = new Label(etat.libelle());
        this.statutLabel.getStyleClass().add("period-status");

        this.point = new Region();
        this.point.getStyleClass().add("period-dot");

        HBox statut = new HBox(6, point, statutLabel);
        statut.setAlignment(Pos.CENTER_LEFT);

        HBox contenu = new HBox(
                8, new Icon(IconName.CALENDRIER, 16), periodeLabel, statut, new Icon(IconName.CHEVRON_BAS, 14));
        contenu.setAlignment(Pos.CENTER_LEFT);
        setGraphic(contenu);

        getStyleClass().add("period-selector");
        setAlignment(Pos.CENTER_LEFT);
        this.etat = etat;
        appliquerEtat(etat);
    }

    /**
     * Change la periode affichee.
     *
     * @param periode nouveau libelle
     */
    public void setPeriode(String periode) {
        periodeLabel.setText(periode);
        mettreAJourAccessibleText();
    }

    /**
     * Change l'etat de la periode.
     *
     * @param etat nouvel etat
     */
    public void setEtat(Etat etat) {
        this.etat = etat;
        appliquerEtat(etat);
    }

    /**
     * Etat courant.
     *
     * @return etat
     */
    public Etat etat() {
        return etat;
    }

    private void appliquerEtat(Etat nouvelEtat) {
        statutLabel.setText(nouvelEtat.libelle());
        statutLabel.getStyleClass().removeIf(classe -> classe.startsWith("period-status-"));
        statutLabel.getStyleClass().add("period-status-" + nouvelEtat.classe());
        point.getStyleClass().removeIf(classe -> classe.startsWith("period-dot-"));
        point.getStyleClass().add("period-dot-" + nouvelEtat.classe());
        mettreAJourAccessibleText();
    }

    private void mettreAJourAccessibleText() {
        setAccessibleText("Période de paie : " + periodeLabel.getText() + ", " + etat.libelle());
    }
}

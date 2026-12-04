package cm.paie237.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Champ de formulaire avec libelle, indicateur requis, aide et erreur.
 *
 * <p>Le libelle reste au-dessus du controle. Une erreur ne vide jamais la
 * saisie : elle ajoute un message et une bordure danger, puis rend le focus au
 * premier champ en erreur.</p>
 */
public final class FormField extends VBox {

    private final Label libelle;
    private final Label marqueurRequis;
    private final Control controle;
    private final Label aide;
    private final Label erreur;
    private boolean requis;

    /**
     * Cree un champ de formulaire.
     *
     * @param libelle libelle affiche au-dessus du controle
     * @param controle controle JavaFX (TextField, ComboBox, DatePicker...)
     */
    public FormField(String libelle, Control controle) {
        this.controle = controle;
        this.libelle = new Label(libelle);
        this.libelle.getStyleClass().add("field-label");
        this.libelle.setLabelFor(controle);

        this.marqueurRequis = new Label("*");
        this.marqueurRequis.getStyleClass().add("field-required");
        this.marqueurRequis.setVisible(false);
        this.marqueurRequis.setManaged(false);
        this.marqueurRequis.setAccessibleText("Champ obligatoire");

        HBox entete = new HBox(4, this.libelle, this.marqueurRequis);
        entete.setAlignment(Pos.CENTER_LEFT);

        if (!controle.getStyleClass().contains("field")) {
            controle.getStyleClass().add("field");
        }

        this.aide = new Label();
        this.aide.getStyleClass().add("field-help");
        this.aide.setWrapText(true);
        this.aide.setVisible(false);
        this.aide.setManaged(false);

        this.erreur = new Label();
        this.erreur.getStyleClass().add("field-error-message");
        this.erreur.setWrapText(true);
        this.erreur.setVisible(false);
        this.erreur.setManaged(false);

        getStyleClass().add("form-field");
        getChildren().addAll(entete, controle, aide, erreur);
    }

    /**
     * Marque le champ comme obligatoire.
     *
     * @param requis {@code true} pour afficher l'asterisque
     */
    public void setRequis(boolean requis) {
        this.requis = requis;
        marqueurRequis.setVisible(requis);
        marqueurRequis.setManaged(requis);
        mettreAJourAideAccessible();
    }

    /**
     * Indique si le champ est obligatoire.
     *
     * @return {@code true} si obligatoire
     */
    public boolean estRequis() {
        return requis;
    }

    /**
     * Affiche ou masque une aide sous le champ.
     *
     * @param texte aide, ou {@code null} pour masquer
     */
    public void setAide(@Nullable String texte) {
        boolean visible = texte != null && !texte.isBlank();
        aide.setText(visible ? texte : "");
        aide.setVisible(visible);
        aide.setManaged(visible);
    }

    /**
     * Affiche une erreur sans effacer la saisie.
     *
     * @param texte message d'erreur, ou {@code null} pour effacer
     */
    public void setErreur(@Nullable String texte) {
        boolean visible = texte != null && !texte.isBlank();
        erreur.setText(visible ? texte : "");
        erreur.setVisible(visible);
        erreur.setManaged(visible);
        if (visible) {
            if (!controle.getStyleClass().contains("field-error")) {
                controle.getStyleClass().add("field-error");
            }
        } else {
            controle.getStyleClass().remove("field-error");
        }
        mettreAJourAideAccessible();
    }

    /**
     * Indique si une erreur est affichee.
     *
     * @return {@code true} si le champ est en erreur
     */
    public boolean estEnErreur() {
        return erreur.isVisible();
    }

    /**
     * Active la presentation des montants : alignement a droite et filtre de
     * saisie (chiffres, espaces, separateurs). La conversion en
     * {@code BigDecimal} reste a la charge de l'appelant.
     *
     * @param montant {@code true} pour un champ montant
     */
    @SuppressWarnings("NullAway") // TextFormatter utilise null pour rejeter une saisie.
    public void setMontant(boolean montant) {
        if (!montant) {
            controle.getStyleClass().remove("field-montant");
            return;
        }
        if (!controle.getStyleClass().contains("field-montant")) {
            controle.getStyleClass().add("field-montant");
        }
        if (controle instanceof TextField champ) {
            champ.setAlignment(Pos.CENTER_RIGHT);
        }
        if (controle instanceof TextInputControl champ && champ.getTextFormatter() == null) {
            champ.setTextFormatter(new TextFormatter<String>(change ->
                    change.isContentChange() && !change.getControlNewText().matches("[0-9\\s\\u00A0\\u202F.,-]*")
                            ? null
                            : change));
        }
    }

    /**
     * Controle porte par le champ.
     *
     * @return controle JavaFX
     */
    public Control controle() {
        return controle;
    }

    /**
     * Donne le focus au controle.
     */
    public void demanderFocus() {
        controle.requestFocus();
    }

    private void mettreAJourAideAccessible() {
        if (erreur.isVisible()) {
            controle.setAccessibleHelp(erreur.getText());
        } else if (requis) {
            controle.setAccessibleHelp("Champ obligatoire");
        } else {
            controle.setAccessibleHelp(null);
        }
    }
}

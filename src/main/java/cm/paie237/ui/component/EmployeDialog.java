package cm.paie237.ui.component;

import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.net.URL;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/** Formulaire minimal de creation d'un employe et de son contrat initial. */
public final class EmployeDialog {

    private EmployeDialog() {}

    public static Optional<NouvelEmployeDto> afficher(Window proprietaire) {
        Dialog<NouvelEmployeDto> dialog = new Dialog<>();
        dialog.initOwner(proprietaire);
        dialog.setTitle("Nouvel employe");
        dialog.setHeaderText("Creer une fiche employe et son contrat initial");

        ButtonType valider = new ButtonType("Creer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(valider, ButtonType.CANCEL);

        TextField matricule = new TextField();
        matricule.setPromptText("MAT-004");
        TextField nom = new TextField();
        TextField prenom = new TextField();
        DatePicker naissance = new DatePicker();
        TextField telephone = new TextField();
        TextField email = new TextField();
        TextField numCnps = new TextField();
        DatePicker embauche = new DatePicker(LocalDate.now(ZoneId.systemDefault()));
        ComboBox<TypeContrat> type = new ComboBox<>();
        type.getItems().setAll(TypeContrat.values());
        type.setValue(TypeContrat.CDI);
        DatePicker fin = new DatePicker();
        TextField salaire = new TextField();
        salaire.setPromptText("300000");
        TextField poste = new TextField();
        TextField service = new TextField();
        Label erreur = new Label();
        erreur.getStyleClass().add("field-error-message");
        erreur.setWrapText(true);

        GridPane grille = new GridPane();
        grille.setHgap(14);
        grille.setVgap(8);
        grille.setPadding(new Insets(10, 4, 4, 4));
        int ligne = 0;
        ajouter(grille, ligne++, "Matricule *", matricule);
        ajouter(grille, ligne++, "Nom *", nom);
        ajouter(grille, ligne++, "Prenom *", prenom);
        ajouter(grille, ligne++, "Date de naissance", naissance);
        ajouter(grille, ligne++, "Telephone", telephone);
        ajouter(grille, ligne++, "Email", email);
        ajouter(grille, ligne++, "Numero CNPS", numCnps);
        ajouter(grille, ligne++, "Date d'embauche *", embauche);
        ajouter(grille, ligne++, "Type de contrat *", type);
        ajouter(grille, ligne++, "Fin de contrat (CDD)", fin);
        ajouter(grille, ligne++, "Salaire de base (FCFA) *", salaire);
        ajouter(grille, ligne++, "Poste", poste);
        ajouter(grille, ligne++, "Service", service);
        grille.add(erreur, 0, ligne, 2, 1);

        dialog.getDialogPane().setContent(grille);
        dialog.getDialogPane().setPrefWidth(520);
        URL css = EmployeDialog.class.getResource("/cm/paie237/ui/view/paie237.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        dialog.getDialogPane().getStyleClass().add("employe-dialog");

        Button boutonValider = (Button) dialog.getDialogPane().lookupButton(valider);
        boutonValider.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                validerChamps(matricule, nom, prenom, embauche, type, fin, salaire);
                erreur.setText("");
            } catch (RuntimeException ex) {
                erreur.setText(ex.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != valider) {
                return null;
            }
            return new NouvelEmployeDto(
                    matricule.getText(),
                    nom.getText(),
                    prenom.getText(),
                    naissance.getValue(),
                    texteOuNull(telephone.getText()),
                    texteOuNull(email.getText()),
                    texteOuNull(numCnps.getText()),
                    embauche.getValue(),
                    type.getValue(),
                    fin.getValue(),
                    new BigDecimal(salaire.getText().trim().replace(" ", "").replace(",", ".")),
                    texteOuNull(poste.getText()),
                    texteOuNull(service.getText()));
        });

        return dialog.showAndWait();
    }

    private static void validerChamps(
            TextField matricule,
            TextField nom,
            TextField prenom,
            DatePicker embauche,
            ComboBox<TypeContrat> type,
            DatePicker fin,
            TextField salaire) {
        if (vide(matricule) || vide(nom) || vide(prenom)) {
            throw new IllegalArgumentException("Matricule, nom et prenom sont obligatoires.");
        }
        if (embauche.getValue() == null) {
            throw new IllegalArgumentException("La date d'embauche est obligatoire.");
        }
        if (type.getValue() == null) {
            throw new IllegalArgumentException("Le type de contrat est obligatoire.");
        }
        if (type.getValue().exigeDateFin() && fin.getValue() == null) {
            throw new IllegalArgumentException("Un CDD doit avoir une date de fin.");
        }
        if (vide(salaire)) {
            throw new IllegalArgumentException("Le salaire de base est obligatoire.");
        }
        BigDecimal montant;
        try {
            montant = new BigDecimal(salaire.getText().trim().replace(" ", "").replace(",", "."));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Le salaire doit etre un nombre entier en FCFA.");
        }
        if (montant.signum() <= 0) {
            throw new IllegalArgumentException("Le salaire doit etre strictement positif.");
        }
    }

    private static void ajouter(GridPane grille, int ligne, String libelle, javafx.scene.Node controle) {
        Label etiquette = new Label(libelle);
        etiquette.getStyleClass().add("field-label");
        grille.add(etiquette, 0, ligne);
        grille.add(controle, 1, ligne);
    }

    private static boolean vide(TextField champ) {
        return champ.getText() == null || champ.getText().isBlank();
    }

    private static @Nullable String texteOuNull(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }
}

package cm.paie237.ui.component;

import cm.paie237.application.dto.VariancePaieDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Table de variance entre la paie courante et la periode precedente.
 *
 * <p>Les ecarts sont deja tries par le service. Chaque ligne expose l'ecart signe,
 * son explication et une action de revue. La couleur ne porte jamais seule
 * l'information : le signe et le libelle restent visibles.</p>
 */
public final class VarianceTable extends TableView<VariancePaieDto> {

    private boolean lectureSeule;

    /**
     * Cree la table.
     *
     * @param surRevue action appelee pour marquer une variance revue
     */
    public VarianceTable(Consumer<VariancePaieDto> surRevue) {
        getStyleClass().addAll("data-table", "variance-table");
        setFixedCellSize(58);
        setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        setAccessibleText("Variances de paie par rapport à la période précédente");

        TableColumn<VariancePaieDto, VariancePaieDto> employe = new TableColumn<>("Employé");
        employe.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        employe.setCellFactory(colonne -> new EmployeVarianceCell());
        employe.setPrefWidth(250);
        employe.setMinWidth(200);

        TableColumn<VariancePaieDto, BigDecimal> ecart = new TableColumn<>("Écart net (FCFA)");
        ecart.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().ecartNet()));
        ecart.setCellFactory(colonne -> new EcartCell());
        ecart.setPrefWidth(140);
        ecart.setMinWidth(120);

        TableColumn<VariancePaieDto, String> explication = new TableColumn<>("Explication");
        explication.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().explication()));
        explication.setCellFactory(colonne -> new ExplicationCell());
        explication.setPrefWidth(430);
        explication.setMinWidth(260);

        TableColumn<VariancePaieDto, VariancePaieDto> revue = new TableColumn<>("Revue");
        revue.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        revue.setCellFactory(colonne -> new RevueCell(surRevue, () -> lectureSeule));
        revue.setSortable(false);
        revue.setPrefWidth(140);
        revue.setMinWidth(120);

        getColumns().setAll(List.of(employe, ecart, explication, revue));
    }

    /**
     * Active ou desactive l'action de revue pour une periode en lecture seule.
     *
     * @param lectureSeule {@code true} lorsque la periode est validee ou cloturee
     */
    public void setLectureSeule(boolean lectureSeule) {
        this.lectureSeule = lectureSeule;
        refresh();
    }

    /**
     * Remplace les lignes affichees.
     *
     * @param variances variances deja triees
     */
    public void setDonnees(List<VariancePaieDto> variances) {
        setItems(FXCollections.observableArrayList(variances));
        if (!variances.isEmpty()) {
            getSelectionModel().selectFirst();
        }
    }

    private static final class EmployeVarianceCell extends TableCell<VariancePaieDto, VariancePaieDto> {

        @Override
        protected void updateItem(VariancePaieDto item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            Label nom = new Label(item.nomComplet());
            nom.getStyleClass().add("table-employe-nom");
            Label detail = new Label(item.matricule() + (item.service() == null ? "" : " · " + item.service()));
            detail.getStyleClass().add("table-employe-matricule");
            VBox contenu = new VBox(1, nom, detail);
            contenu.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(contenu);
            setAccessibleText(item.nomComplet() + ", matricule " + item.matricule());
        }
    }

    private static final class EcartCell extends TableCell<VariancePaieDto, BigDecimal> {

        EcartCell() {
            getStyleClass().add("money-cell");
            setAlignment(Pos.CENTER_RIGHT);
        }

        @Override
        protected void updateItem(BigDecimal item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().removeAll("variance-up", "variance-down");
            if (empty || item == null) {
                setText(null);
                setAccessibleText(null);
                return;
            }
            String texte = (item.signum() > 0 ? "+" : "") + MoneyCell.formater(item);
            setText(texte);
            getStyleClass().add(item.signum() >= 0 ? "variance-up" : "variance-down");
            setAccessibleText("Écart de net " + texte + " FCFA");
        }
    }

    private static final class ExplicationCell extends TableCell<VariancePaieDto, String> {

        private final Label label = new Label();

        ExplicationCell() {
            label.getStyleClass().add("variance-explanation");
            label.setWrapText(true);
            label.setMaxWidth(Double.MAX_VALUE);
            setGraphic(label);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            label.setText(item);
            setGraphic(label);
            setAccessibleText(item);
        }
    }

    private static final class RevueCell extends TableCell<VariancePaieDto, VariancePaieDto> {

        private final Button marquer = new Button("Marquer revu");
        private final HBox revu = new HBox(8);
        private final Consumer<VariancePaieDto> surRevue;
        private final BooleanSupplier lectureSeule;

        RevueCell(Consumer<VariancePaieDto> surRevue, BooleanSupplier lectureSeule) {
            this.surRevue = surRevue;
            this.lectureSeule = lectureSeule;
            marquer.getStyleClass().add("btn-link");
            marquer.setMnemonicParsing(false);
            marquer.setAccessibleText("Marquer cet écart comme revu");
            marquer.setOnAction(evenement -> {
                VariancePaieDto item = getItem();
                if (item != null && !this.lectureSeule.getAsBoolean()) {
                    this.surRevue.accept(item);
                }
            });
            Label libelle = new Label("Revu");
            libelle.getStyleClass().addAll("badge", "badge-success");
            revu.getChildren().add(libelle);
            revu.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(VariancePaieDto item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            boolean verrouille = lectureSeule.getAsBoolean();
            marquer.setDisable(verrouille);
            marquer.setAccessibleHelp(verrouille ? "Période en lecture seule : la revue est désactivée." : null);
            setText(null);
            setGraphic(item.revue() ? revu : marquer);
            setAccessibleText(
                    item.revue()
                            ? "Écart revu"
                            : verrouille ? "Écart à examiner, revue désactivée en lecture seule" : "Écart à examiner");
        }
    }
}

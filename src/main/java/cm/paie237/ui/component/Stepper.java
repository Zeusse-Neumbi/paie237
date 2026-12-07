package cm.paie237.ui.component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Etapes d'un parcours lineaire.
 *
 * <p>L'etape courante est orange, les etapes terminees sont navy avec une
 * coche, les etapes futures sont neutres. Une etape n'est cliquable que si
 * l'etat courant l'autorise.</p>
 */
public final class Stepper extends HBox {

    /**
     * Etape du parcours.
     *
     * @param titre titre court
     * @param sousTitre precision optionnelle
     */
    public record Etape(String titre, @Nullable String sousTitre) {}

    private static final class Vue {
        private final HBox racine;
        private final StackPane cercle;
        private final Label numero;
        private final Label titre;

        private Vue(HBox racine, StackPane cercle, Label numero, Label titre) {
            this.racine = racine;
            this.cercle = cercle;
            this.numero = numero;
            this.titre = titre;
        }
    }

    private final List<Vue> vues = new ArrayList<>();
    private final List<HBox> connecteurs = new ArrayList<>();
    private int courante;
    private int maxAccessible;
    private boolean selectionnable = true;
    private @Nullable IntConsumer surSelection;

    /**
     * Cree un parcours.
     *
     * @param etapes etapes ordonnees
     */
    public Stepper(List<Etape> etapes) {
        if (etapes.isEmpty()) {
            throw new IllegalArgumentException("Un stepper doit avoir au moins une etape.");
        }
        getStyleClass().add("stepper");
        setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < etapes.size(); i++) {
            if (i > 0) {
                HBox connecteur = new HBox();
                connecteur.getStyleClass().add("step-connector");
                connecteurs.add(connecteur);
                getChildren().add(connecteur);
            }
            getChildren().add(construireEtape(i, etapes.get(i)));
        }
        maxAccessible = 0;
        setEtapeCourante(0);
    }

    /**
     * Change l'etape courante et met a jour les etats visuels.
     *
     * @param indice indice de l'etape, borne a la liste
     */
    public void setEtapeCourante(int indice) {
        courante = Math.max(0, Math.min(indice, vues.size() - 1));
        for (int i = 0; i < vues.size(); i++) {
            Vue vue = vues.get(i);
            vue.racine.getStyleClass().removeAll("step-current", "step-done", "step-future");
            String etat;
            if (i < courante) {
                etat = "step-done";
            } else if (i == courante) {
                etat = "step-current";
            } else {
                etat = "step-future";
            }
            vue.racine.getStyleClass().add(etat);
            if (i < courante) {
                vue.cercle.getChildren().setAll(new Icon(IconName.COCHE, 16));
                vue.numero.setVisible(false);
            } else {
                vue.cercle.getChildren().setAll(vue.numero);
                vue.numero.setText(String.valueOf(i + 1));
                vue.numero.setVisible(true);
            }
            boolean accessible = i <= maxAccessible;
            vue.racine.setAccessibleText(
                    "Etape " + (i + 1) + " : " + vue.titre.getText() + (i == courante ? ", etape courante" : ""));
            vue.racine.setAccessibleHelp(accessible ? null : "Etape non accessible pour le moment");
        }
        for (int i = 0; i < connecteurs.size(); i++) {
            if (i < courante) {
                if (!connecteurs.get(i).getStyleClass().contains("step-connector-done")) {
                    connecteurs.get(i).getStyleClass().add("step-connector-done");
                }
            } else {
                connecteurs.get(i).getStyleClass().remove("step-connector-done");
            }
        }
    }

    /**
     * Indice de l'etape courante.
     *
     * @return indice
     */
    public int etapeCourante() {
        return courante;
    }

    /**
     * Limite les etapes selectionnables par l'utilisateur.
     *
     * @param indice indice maximal accessible
     */
    public void setEtapeMaxAccessible(int indice) {
        maxAccessible = Math.max(0, Math.min(indice, vues.size() - 1));
        setEtapeCourante(courante);
    }

    /**
     * Active ou desactive la selection par l'utilisateur.
     *
     * <p>Un stepper purement indicatif reste focusable pour les lecteurs d'ecran mais
     * ne change pas d'etape au clic.</p>
     *
     * @param selectionnable {@code false} pour un indicateur non interactif
     */
    public void setSelectionnable(boolean selectionnable) {
        this.selectionnable = selectionnable;
    }

    /**
     * Action appelee quand une etape accessible est activee.
     *
     * @param action action ou {@code null}
     */
    public void setOnEtapeSelectionnee(@Nullable IntConsumer action) {
        surSelection = action;
    }

    private HBox construireEtape(int indice, Etape etape) {
        Label numero = new Label(String.valueOf(indice + 1));
        StackPane cercle = new StackPane(numero);
        cercle.getStyleClass().add("step-circle");

        Label titre = new Label(etape.titre());
        titre.getStyleClass().add("step-title");
        titre.setWrapText(true);

        VBox textes = new VBox(2, titre);
        textes.setAlignment(Pos.CENTER_LEFT);
        if (etape.sousTitre() != null && !etape.sousTitre().isBlank()) {
            Label sousTitre = new Label(etape.sousTitre());
            sousTitre.getStyleClass().add("step-subtitle");
            sousTitre.setWrapText(true);
            textes.getChildren().add(sousTitre);
        }

        HBox racine = new HBox(12, cercle, textes);
        racine.getStyleClass().add("step");
        racine.setAlignment(Pos.CENTER_LEFT);
        racine.setFocusTraversable(true);
        racine.setOnMouseClicked(evenement -> selectionner(indice));
        racine.setOnKeyPressed(evenement -> {
            if (evenement.getCode() == KeyCode.ENTER || evenement.getCode() == KeyCode.SPACE) {
                selectionner(indice);
                evenement.consume();
            }
        });

        vues.add(new Vue(racine, cercle, numero, titre));
        return racine;
    }

    private void selectionner(int indice) {
        if (selectionnable && indice <= maxAccessible) {
            setEtapeCourante(indice);
            if (surSelection != null) {
                surSelection.accept(indice);
            }
        }
    }
}

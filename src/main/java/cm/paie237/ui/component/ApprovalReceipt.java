package cm.paie237.ui.component;

import cm.paie237.application.dto.RecuValidationDto;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Recu de validation d'une paie.
 *
 * <p>Le composant ne calcule rien : il affiche les montants figes et les dates du
 * {@link RecuValidationDto}. Il est utilise avant la confirmation et comme preuve
 * apres la validation.</p>
 */
public final class ApprovalReceipt extends VBox {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final DateTimeFormatter DATE_HEURE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE);

    /**
     * Cree le recu.
     *
     * @param recu donnees figees de la periode
     */
    public ApprovalReceipt(RecuValidationDto recu) {
        super(14);
        getStyleClass().add("approval-receipt");
        setMaxWidth(Double.MAX_VALUE);

        Label eyebrow = new Label("REÇU DE VALIDATION");
        eyebrow.getStyleClass().add("receipt-eyebrow");
        Label periode = new Label(recu.periode().libelle());
        periode.getStyleClass().add("receipt-period");
        Label statut = new Label(recu.valide() ? "VALIDÉE" : "À VALIDER");
        statut.getStyleClass().addAll("badge", recu.valide() ? "badge-success" : "badge-info");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox entete = new HBox(12, new VBox(2, eyebrow, periode), espace, statut);
        entete.setAlignment(Pos.CENTER_LEFT);

        VBox lignes = new VBox(0);
        lignes.getStyleClass().add("receipt-lines");
        lignes.getChildren()
                .addAll(
                        ligne("Effectif", recu.effectif() + (recu.effectif() == 1 ? " employé" : " employés"), false),
                        ligne("Masse salariale brute", montant(recu.totalBrut()), false),
                        ligne("Total des retenues", montant(recu.totalRetenues()), false),
                        ligne("Net à payer", montant(recu.totalNet()), true),
                        separateur(),
                        ligne("Coût employeur", montant(recu.totalCoutEmployeur()), false),
                        ligne("Date de paiement", DATE.format(recu.datePaiement()), false),
                        ligne("Cutoff · date limite de saisie", DATE.format(recu.cutoff()), false),
                        ligne(
                                "Variances non revues",
                                recu.variancesNonRevues() == 0 ? "Aucune" : recu.variancesNonRevues() + " à examiner",
                                false));

        Label pied = new Label("Préparé par " + recu.preparePar() + " le " + DATE_HEURE.format(recu.genereLe()));
        pied.getStyleClass().add("receipt-footnote");
        pied.setWrapText(true);

        getChildren().addAll(entete, lignes, pied);
        if (recu.valide()) {
            Label validation = new Label("Validé par " + obligatoire(recu.validePar()) + " le "
                    + (recu.valideLe() == null ? "—" : DATE_HEURE.format(recu.valideLe())));
            validation.getStyleClass().add("receipt-footnote-strong");
            validation.setWrapText(true);
            getChildren().add(validation);
        }

        setAccessibleText("Reçu de validation de " + recu.periode().libelle() + ". Effectif "
                + recu.effectif() + ". Brut " + montant(recu.totalBrut()) + ". Net à payer "
                + montant(recu.totalNet()) + ". Coût employeur " + montant(recu.totalCoutEmployeur())
                + ". Date de paiement " + DATE.format(recu.datePaiement()) + ". Cutoff "
                + DATE.format(recu.cutoff()) + ". " + recu.variancesNonRevues() + " variance(s) non revue(s).");
    }

    private static HBox ligne(String libelle, String valeur, boolean accent) {
        Label cle = new Label(libelle);
        cle.getStyleClass().add("receipt-label");
        Label montant = new Label(valeur);
        montant.getStyleClass().add(accent ? "receipt-value-strong" : "receipt-value");
        montant.setWrapText(true);
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox ligne = new HBox(12, cle, espace, montant);
        ligne.getStyleClass().add(accent ? "receipt-line receipt-line-strong" : "receipt-line");
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }

    private static Region separateur() {
        Region separateur = new Region();
        separateur.getStyleClass().add("receipt-divider");
        return separateur;
    }

    private static String montant(java.math.BigDecimal montant) {
        return MoneyCell.formater(montant) + " FCFA";
    }

    private static String obligatoire(@org.jspecify.annotations.Nullable String valeur) {
        return valeur == null || valeur.isBlank() ? "—" : valeur;
    }
}

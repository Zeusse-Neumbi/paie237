package cm.paie237.ui.component;

import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import java.util.Locale;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Contenu en lecture seule du dossier employe.
 *
 * <p>Le panneau presente l'identite, les coordonnees administratives et le contrat
 * courant. Les contrats restent en lecture seule tant que l'ecran dedie (#23) n'est
 * pas livre ; aucune action factice n'est affichee.</p>
 */
public final class DossierEmploye extends VBox {

    private final boolean administrateur;

    /**
     * Cree le contenu du dossier.
     *
     * @param employe employe charge par le service
     * @param administrateur indique si l'archivage est propose
     */
    public DossierEmploye(EmployeDto employe, boolean administrateur) {
        this.administrateur = administrateur;
        getStyleClass().add("dossier");
        setSpacing(4);
        getChildren()
                .addAll(
                        section("Informations personnelles", informationsPersonnelles(employe)),
                        separateur(),
                        section("Contrat et rémunération", contrat(employe.contrat())),
                        separateur(),
                        section("Coordonnées de paie", coordonneesPaie(employe)),
                        separateur(),
                        section("Archivage", archivage()));
    }

    private static Node informationsPersonnelles(EmployeDto employe) {
        GridPane grille = grille();
        int ligne = 0;
        ligne = ajouter(grille, ligne, "Nom complet", employe.nomComplet());
        ligne = ajouter(grille, ligne, "Matricule", employe.matricule());
        ligne = ajouter(grille, ligne, "Date de naissance", LibellesEmploye.date(employe.dateNaissance()));
        ligne = ajouter(grille, ligne, "Sexe", LibellesEmploye.sexe(employe.sexe()));
        ligne = ajouter(grille, ligne, "Situation familiale", LibellesEmploye.texte(employe.situationFamiliale()));
        ligne = ajouter(grille, ligne, "Enfants", LibellesEmploye.enfants(employe.nombreEnfants()));
        ligne = ajouter(grille, ligne, "Téléphone", LibellesEmploye.texte(employe.telephone()));
        ligne = ajouter(grille, ligne, "Email", LibellesEmploye.texte(employe.email()));
        ajouter(grille, ligne, "Adresse", LibellesEmploye.texte(employe.adresse()));
        return grille;
    }

    private static Node contrat(@Nullable ContratEmployeDto contrat) {
        if (contrat == null) {
            VBox vide = new VBox(8);
            Banner avertissement = new Banner(
                    Banner.Variante.AVERTISSEMENT,
                    "Aucun contrat actif : la paie de cet employé ne peut pas être calculée.");
            avertissement.setFermable(false);
            Label note = new Label(
                    "La gestion et l'historique des contrats seront disponibles " + "dans une prochaine version.");
            note.getStyleClass().add("text-small");
            note.setWrapText(true);
            vide.getChildren().addAll(avertissement, note);
            return vide;
        }

        GridPane grille = grille();
        int ligne = 0;
        ligne = ajouter(grille, ligne, "Type", LibellesEmploye.typeContrat(contrat.type()));
        ligne = ajouter(grille, ligne, "Service", LibellesEmploye.texte(contrat.service()));
        ligne = ajouter(grille, ligne, "Poste", LibellesEmploye.texte(contrat.poste()));
        ligne = ajouter(grille, ligne, "Salaire de base", MoneyCell.formater(contrat.salaireBase()) + " FCFA");
        ligne = ajouter(grille, ligne, "Date d'entrée", LibellesEmploye.date(contrat.dateDebut()));
        ligne = ajouter(grille, ligne, "Date de fin", LibellesEmploye.date(contrat.dateFin()));
        ajouter(grille, ligne, "Catégorie", LibellesEmploye.texte(contrat.categorie()));

        VBox contenu = new VBox(10, grille);
        Label note = new Label(
                "La gestion et l'historique des contrats seront disponibles " + "dans une prochaine version.");
        note.getStyleClass().add("drawer-note");
        note.setWrapText(true);
        contenu.getChildren().add(note);
        return contenu;
    }

    private static Node coordonneesPaie(EmployeDto employe) {
        GridPane grille = grille();
        int ligne = 0;
        ligne = ajouter(grille, ligne, "Numéro CNPS", LibellesEmploye.texte(employe.numCnps()));
        ligne = ajouter(grille, ligne, "Numéro contribuable", LibellesEmploye.texte(employe.numContribuable()));
        ligne = ajouter(grille, ligne, "Banque", LibellesEmploye.texte(employe.banque()));
        ajouter(grille, ligne, "Numéro de compte", LibellesEmploye.texte(employe.numCompte()));
        return grille;
    }

    private Node archivage() {
        VBox zone = new VBox(6);
        Label explication = new Label(
                administrateur
                        ? "L'archivage retire la fiche des listes et conserve les bulletins déjà émis."
                        : "L'archivage est réservé aux administrateurs.");
        explication.getStyleClass().add("drawer-note");
        explication.setWrapText(true);
        zone.getChildren().add(explication);
        return zone;
    }

    private static Node section(String titre, Node contenu) {
        Label titreLabel = new Label(titre.toUpperCase(Locale.FRANCE));
        titreLabel.getStyleClass().add("drawer-section-title");
        VBox section = new VBox(10, titreLabel, contenu);
        section.getStyleClass().add("drawer-section");
        return section;
    }

    private static Region separateur() {
        Region region = new Region();
        region.getStyleClass().add("separator-line");
        return region;
    }

    private static GridPane grille() {
        GridPane grille = new GridPane();
        grille.getStyleClass().add("drawer-grid");
        grille.setHgap(12);
        grille.setVgap(10);
        ColumnConstraints libelle = new ColumnConstraints();
        libelle.setMinWidth(128);
        libelle.setPrefWidth(128);
        ColumnConstraints valeur = new ColumnConstraints();
        valeur.setHgrow(Priority.ALWAYS);
        grille.getColumnConstraints().addAll(libelle, valeur);
        return grille;
    }

    private static int ajouter(GridPane grille, int ligne, String libelle, String valeur) {
        Label etiquette = new Label(libelle);
        etiquette.getStyleClass().add("drawer-field-label");
        Label texte = new Label(valeur);
        texte.getStyleClass().add("drawer-field-value");
        texte.setWrapText(true);
        texte.setMaxWidth(Double.MAX_VALUE);
        grille.add(etiquette, 0, ligne);
        grille.add(texte, 1, ligne);
        GridPane.setHgrow(texte, Priority.ALWAYS);
        return ligne + 1;
    }
}

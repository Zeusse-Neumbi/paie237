package cm.paie237.ui.component;

import cm.paie237.application.dto.ContratDto;
import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import java.util.List;
import java.util.Locale;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Contenu du dossier employe : identite, contrat courant, historique, coordonnees.
 *
 * <p>Le panneau ne realise aucun appel applicatif : il affiche le contrat courant et
 * l'historique fournis par le controleur. Les actions de contrat sont des rappels
 * optionnels, ouverts dans {@link ModalOverlay} par l'ecran Employes.</p>
 */
public final class DossierEmploye extends VBox {

    private final boolean administrateur;

    /**
     * Cree le contenu du dossier.
     *
     * @param employe employe charge par le service
     * @param historique contrats de l'employe, du plus recent au plus ancien
     * @param historiqueEnChargement vrai tant que l'historique n'est pas charge
     * @param erreurHistorique message d'erreur de chargement, ou {@code null}
     * @param administrateur indique si l'archivage est propose
     * @param surNouveauContrat action de creation, ou {@code null}
     * @param surCloture action de cloture, ou {@code null}
     * @param surReessayer action de reessai du chargement de l'historique, ou {@code null}
     */
    public DossierEmploye(
            EmployeDto employe,
            List<ContratDto> historique,
            boolean historiqueEnChargement,
            @Nullable String erreurHistorique,
            boolean administrateur,
            @Nullable Runnable surNouveauContrat,
            @Nullable Runnable surCloture,
            @Nullable Runnable surReessayer) {
        this.administrateur = administrateur;
        getStyleClass().add("dossier");
        setSpacing(4);
        getChildren()
                .addAll(
                        section("Informations personnelles", informationsPersonnelles(employe)),
                        separateur(),
                        section(
                                "Contrat et rémunération",
                                contrat(
                                        employe.contrat(),
                                        historique,
                                        historiqueEnChargement,
                                        erreurHistorique,
                                        surNouveauContrat,
                                        surCloture,
                                        surReessayer)),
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

    private static Node contrat(
            @Nullable ContratEmployeDto contrat,
            List<ContratDto> historique,
            boolean chargement,
            @Nullable String erreur,
            @Nullable Runnable surNouveauContrat,
            @Nullable Runnable surCloture,
            @Nullable Runnable surReessayer) {
        VBox contenu = new VBox(12);

        HBox actions = new HBox(8);
        actions.getStyleClass().add("contract-actions");
        actions.setAlignment(Pos.CENTER_LEFT);
        if (surNouveauContrat != null) {
            actions.getChildren().add(bouton("Nouveau contrat", "btn-secondary", surNouveauContrat));
        }
        if (contrat != null && surCloture != null) {
            actions.getChildren().add(bouton("Clôturer le contrat", "btn-danger", surCloture));
        }
        if (!actions.getChildren().isEmpty()) {
            contenu.getChildren().add(actions);
        }

        if (contrat == null) {
            Banner avertissement = new Banner(
                    Banner.Variante.AVERTISSEMENT,
                    "Aucun contrat actif : la paie de cet employé ne peut pas être calculée.");
            avertissement.setFermable(false);
            Label note = new Label("Créez un nouveau contrat pour rétablir la rémunération de cet employé.");
            note.getStyleClass().add("drawer-note");
            note.setWrapText(true);
            contenu.getChildren().addAll(avertissement, note);
        } else {
            GridPane grille = grille();
            int ligne = 0;
            ligne = ajouter(grille, ligne, "Statut", "Actif");
            ligne = ajouter(grille, ligne, "Type", LibellesEmploye.typeContrat(contrat.type()));
            ligne = ajouter(grille, ligne, "Service", LibellesEmploye.texte(contrat.service()));
            ligne = ajouter(grille, ligne, "Poste", LibellesEmploye.texte(contrat.poste()));
            ligne = ajouter(grille, ligne, "Salaire de base", MoneyCell.formater(contrat.salaireBase()) + " FCFA");
            ligne = ajouter(grille, ligne, "Date d'entrée", LibellesEmploye.date(contrat.dateDebut()));
            ligne = ajouter(grille, ligne, "Date de fin", LibellesEmploye.date(contrat.dateFin()));
            ajouter(grille, ligne, "Catégorie", LibellesEmploye.texte(contrat.categorie()));
            contenu.getChildren().add(grille);
        }

        contenu.getChildren().add(historique(historique, chargement, erreur, surReessayer));
        return contenu;
    }

    private static Node historique(
            List<ContratDto> contrats, boolean chargement, @Nullable String erreur, @Nullable Runnable surReessayer) {
        VBox zone = new VBox(8);
        zone.getStyleClass().add("contract-history");
        Label titre = new Label("HISTORIQUE DES CONTRATS");
        titre.getStyleClass().add("form-section-title");
        if (erreur != null) {
            Banner banniere = new Banner(Banner.Variante.DANGER, erreur);
            banniere.setFermable(false);
            if (surReessayer != null) {
                banniere.setAction("Réessayer", surReessayer);
            }
            zone.getChildren().addAll(titre, banniere);
        } else if (chargement) {
            Label attente = new Label("Chargement de l'historique…");
            attente.getStyleClass().add("contract-history-empty");
            zone.getChildren().addAll(titre, attente);
        } else if (contrats.isEmpty()) {
            Label vide = new Label("Aucun contrat enregistré.");
            vide.getStyleClass().add("contract-history-empty");
            zone.getChildren().addAll(titre, vide);
        } else {
            zone.getChildren().add(titre);
            for (ContratDto contrat : contrats) {
                zone.getChildren().add(ligneHistorique(contrat));
            }
        }
        return zone;
    }

    private static Node ligneHistorique(ContratDto contrat) {
        Label type = new Label(LibellesEmploye.typeContrat(contrat.type()));
        type.getStyleClass().add("contract-history-type");
        Badge statut = new Badge(
                contrat.actif() ? "Actif" : "Clôturé", contrat.actif() ? Badge.Variante.SUCCES : Badge.Variante.NEUTRE);
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        Label salaire = new Label(MoneyCell.formater(contrat.salaireBase()) + " FCFA");
        salaire.getStyleClass().add("contract-history-salary");
        HBox entete = new HBox(8, type, statut, espace, salaire);
        entete.setAlignment(Pos.CENTER_LEFT);

        Label dates = new Label(periode(contrat));
        dates.getStyleClass().add("contract-history-dates");
        dates.setWrapText(true);

        VBox ligne = new VBox(4, entete, dates);
        ligne.getStyleClass().add("contract-history-row");
        return ligne;
    }

    private static String periode(ContratDto contrat) {
        String debut = "Du " + LibellesEmploye.date(contrat.dateDebut());
        if (contrat.dateFin() == null) {
            return debut + " · sans terme";
        }
        return debut + " au " + LibellesEmploye.date(contrat.dateFin());
    }

    private static Button bouton(String texte, String classe, Runnable action) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", classe);
        bouton.setOnAction(evenement -> action.run());
        return bouton;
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

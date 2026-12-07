package cm.paie237.ui.gallery;

import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.BadgeCell;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.FormField;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.MiniBarChart;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.component.MoneyCell;
import cm.paie237.ui.component.NavItem;
import cm.paie237.ui.component.PeriodSelector;
import cm.paie237.ui.component.StatCard;
import cm.paie237.ui.component.Stepper;
import cm.paie237.ui.component.TopBar;
import cm.paie237.ui.theme.Theme;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.jspecify.annotations.Nullable;

/**
 * Galerie de validation du design system, reservee au developpement.
 *
 * <p>Classe placee dans les sources de test : elle n'est jamais packagee dans
 * l'application. Lancer avec {@code --capture} pour produire les captures de la
 * PR dans {@code target/ui-snapshots/}.</p>
 */
public final class GalleryApp extends Application {

    private @Nullable Button boutonFocus;
    private @Nullable ModalOverlay modale;

    /**
     * Point d'entree de la galerie.
     *
     * @param args {@code --capture} et {@code --sortie=<dossier>} optionnels
     */
    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        if (getParameters().getRaw().contains("--capture")) {
            capturer();
            Platform.exit();
            return;
        }
        StackPane racine = construire();
        Scene scene = new Scene(racine, 1440, 1024);
        Theme.appliquerTheme(scene);
        stage.setTitle("PAIE 237 - Galerie du design system");
        stage.setMinWidth(1024);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
        Platform.runLater(() -> {
            if (boutonFocus != null) {
                boutonFocus.requestFocus();
            }
        });
    }

    private StackPane construire() {
        StackPane hote = new StackPane();
        ModalOverlay overlay = creerModale();
        modale = overlay;

        BorderPane racine = new BorderPane();
        racine.setLeft(construireSidebar());
        racine.setCenter(construireCentre(hote, overlay));
        hote.getChildren().add(racine);
        return hote;
    }

    private Node construireSidebar() {
        VBox barre = new VBox(8);
        barre.getStyleClass().add("app-sidebar");
        barre.setPrefWidth(236);
        barre.setMinWidth(236);
        barre.setMaxWidth(236);

        Label marque = new Label("P237");
        marque.getStyleClass().add("app-brand-mark");
        Label titre = new Label("PAIE 237");
        titre.getStyleClass().add("app-brand-title");
        Label sousTitre = new Label("GESTION DE LA PAIE");
        sousTitre.getStyleClass().add("app-brand-sub");
        HBox marqueLigne = new HBox(12, marque, new VBox(1, titre, sousTitre));
        marqueLigne.setAlignment(Pos.CENTER_LEFT);
        marqueLigne.setPadding(new Insets(0, 0, 8, 0));

        Label entreprise = new Label("LES ATELIERS DU WOURI");
        entreprise.getStyleClass().add("company-name");
        Label ville = new Label("Douala, Cameroun");
        ville.getStyleClass().add("company-place");
        VBox carteEntreprise = new VBox(2, entreprise, ville);
        carteEntreprise.getStyleClass().add("company-card");

        NavItem tableau = new NavItem(IconName.TABLEAU_DE_BORD, "Tableau de bord");
        tableau.setActif(true);
        NavItem employes = new NavItem(IconName.EMPLOYES, "Employés");
        NavItem elements = new NavItem(IconName.ELEMENTS, "Éléments de paie");
        NavItem calcul = new NavItem(IconName.CALCUL, "Calcul de la paie");
        NavItem etat = new NavItem(IconName.ETAT, "État des paies");
        NavItem fiches = new NavItem(IconName.FICHES, "Fiches de paie");
        NavItem parametres = new NavItem(IconName.PARAMETRES, "Paramètres");

        Region espace = new Region();
        VBox.setVgrow(espace, Priority.ALWAYS);

        Label note = new Label("Un mois de paie serein.");
        note.getStyleClass().add("sidebar-note");
        note.setStyle("-fx-text-fill: -cp-surface; -fx-font-weight: 600;");
        Label note2 = new Label("Vos données, en toute confiance.");
        note2.getStyleClass().add("sidebar-note");
        Label libelleDeconnexion = new Label("Déconnexion");
        libelleDeconnexion.getStyleClass().add("sidebar-note");
        HBox deconnexion = new HBox(8, new Icon(IconName.DECONNEXION, 16), libelleDeconnexion);
        deconnexion.setAlignment(Pos.CENTER_LEFT);

        barre.getChildren()
                .addAll(
                        marqueLigne,
                        carteEntreprise,
                        tableau,
                        employes,
                        elements,
                        calcul,
                        etat,
                        fiches,
                        parametres,
                        espace,
                        note,
                        note2,
                        deconnexion);
        return barre;
    }

    private Node construireCentre(StackPane hote, ModalOverlay overlay) {
        TopBar topbar = new TopBar("Galerie du design system");
        PeriodSelector periode = new PeriodSelector("Novembre 2026", PeriodSelector.Etat.A_CALCULER);
        Button notifications = boutonIcone(IconName.CLOCHE, "Notifications : 3 alertes");
        topbar.actions().getChildren().addAll(periode, notifications, blocUtilisateur());

        VBox contenu = new VBox(24);
        contenu.getStyleClass().add("page");
        contenu.setPadding(new Insets(32));
        contenu.getChildren()
                .addAll(
                        enteteGalerie(),
                        section("Typographie", "Echelle de texte et poids du contrat de marque.", carteTypographie()),
                        section("Couleurs", "Jetons de tokens.css, source unique de la palette.", carteCouleurs()),
                        section("Boutons", "Primaire, secondaire, fantome, danger et etats.", carteBoutons()),
                        section("Champs", "Libelle, requis, aide, erreur et saisie preservee.", carteChamps()),
                        section(
                                "Badges et tags",
                                "Statuts avec texte et couleur, jamais couleur seule.",
                                carteBadges()),
                        section("Cartes KPI", "Valeurs, unites et variation.", carteKpi()),
                        section(
                                "Navigation et periode",
                                "Entrees de navigation, selecteur global et barre haute.",
                                carteNavigation()),
                        section("Table", "En-tete 44 px, lignes 48 px, montants a droite.", carteTable()),
                        section("Stepper", "Etapes terminee, courante et future.", carteStepper()),
                        section("Bandeaux", "Succes, avertissement, danger et information.", carteBandeaux()),
                        section("Etat vide", "Une sortie claire, jamais un cul-de-sac.", carteEtatVide()),
                        section("Graphique", "Barres maison, grille et resume accessible.", carteGraphique()),
                        section("Modale", "Scrim, focus trap, Esc et retour du focus.", carteModale(hote, overlay)),
                        section("Chargement", "Squelettes de chargement d'une table.", carteChargement()));

        ScrollPane defilement = new ScrollPane(contenu);
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.getStyleClass().add("gallery-scroll");
        VBox.setVgrow(defilement, Priority.ALWAYS);

        VBox centre = new VBox(topbar, defilement);
        VBox.setVgrow(defilement, Priority.ALWAYS);
        return centre;
    }

    private Node enteteGalerie() {
        Label eyebrow = new Label("E7.2 · FONDATION UI");
        eyebrow.getStyleClass().add("eyebrow");
        Label titre = new Label("Galerie du design system");
        titre.getStyleClass().add("page-title");
        Button primaire = new Button("Nouvel employé", new Icon(IconName.PLUS, 16));
        primaire.getStyleClass().addAll("btn", "btn-primary");
        Button secondaire = new Button("Actualiser", new Icon(IconName.ACTUALISER, 16));
        secondaire.getStyleClass().addAll("btn", "btn-secondary");
        HBox actions = new HBox(12, secondaire, primaire);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMinWidth(Region.USE_PREF_SIZE);

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox ligneTitre = new HBox(16, titre, espace, actions);
        ligneTitre.setAlignment(Pos.CENTER_LEFT);

        Label sousTitre = new Label("Tokens, composants et états validés à 1440×1024 et 1280×800. "
                + "Cette galerie n'est jamais packagee dans l'application.");
        sousTitre.getStyleClass().add("page-subtitle");
        sousTitre.setWrapText(true);
        return new VBox(4, eyebrow, ligneTitre, sousTitre);
    }

    private Node carteTypographie() {
        VBox gauche = new VBox(
                12,
                ligneType("display", "Paie 237", "text-display"),
                ligneType("page-title", "Tableau de bord", "page-title"),
                ligneType("section", "Votre cycle de paie", "section-title"),
                ligneType("card-title", "Évolution de la masse salariale", "card-title"),
                ligneType("body", "Les 42 bulletins seront générés.", "text-body"),
                ligneType("body-strong", "Marie Njoya", "text-strong"));
        VBox droite = new VBox(
                12,
                ligneType("small", "Dernière mise à jour : aujourd'hui à 09:42", "text-small"),
                ligneType("label", "NET À PAYER", "text-label"),
                ligneType("kpi", "18 450 000", "kpi-value"),
                ligneType("money", "450 000", "money"),
                ligneType("mono", "MAT-0042", "mono"));
        HBox colonnes = new HBox(48, gauche, droite);
        HBox.setHgrow(gauche, Priority.ALWAYS);
        HBox.setHgrow(droite, Priority.ALWAYS);
        return carte(colonnes);
    }

    private Node carteCouleurs() {
        FlowPane couleurs = new FlowPane(12, 12);
        couleurs.getChildren()
                .addAll(
                        pastille("navy", "-cp-navy"),
                        pastille("orange", "-cp-orange"),
                        pastille("orange-soft", "-cp-orange-soft"),
                        pastille("page", "-cp-page"),
                        pastille("surface", "-cp-surface"),
                        pastille("border", "-cp-border"),
                        pastille("success", "-cp-success"),
                        pastille("warning", "-cp-warning"),
                        pastille("danger", "-cp-danger"),
                        pastille("info", "-cp-info"),
                        pastille("chart-1", "-cp-chart-1"),
                        pastille("focus", "-cp-focus"),
                        pastille("focus-on-dark", "-cp-focus-on-dark"));
        return carte(couleurs);
    }

    private Node carteBoutons() {
        Button primaire = new Button("Ajouter un employé", new Icon(IconName.PLUS, 16));
        primaire.getStyleClass().addAll("btn", "btn-primary");
        Button secondaire = new Button("Actualiser", new Icon(IconName.ACTUALISER, 16));
        secondaire.getStyleClass().addAll("btn", "btn-secondary");
        Button fantome = new Button("Annuler");
        fantome.getStyleClass().addAll("btn", "btn-ghost");
        Button danger = new Button("Supprimer", new Icon(IconName.POUBELLE, 16));
        danger.getStyleClass().addAll("btn", "btn-danger");
        HBox variantes = new HBox(12, primaire, secondaire, fantome, danger);

        Button desactive = new Button("Action indisponible");
        desactive.getStyleClass().addAll("btn", "btn-primary");
        desactive.setDisable(true);
        Button icone = boutonIcone(IconName.CLOCHE, "Notifications");
        Button chargement = new Button("Calcul en cours", new ProgressIndicator());
        chargement.getStyleClass().addAll("btn", "btn-secondary", "btn-loading");
        chargement.setMouseTransparent(true);

        Button focus = new Button("Focus visible", new Icon(IconName.CIBLE, 16));
        focus.getStyleClass().addAll("btn", "btn-secondary");
        focus.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
        boutonFocus = focus;

        Button survol = new Button("État survol", new Icon(IconName.POUBELLE, 16));
        survol.getStyleClass().addAll("btn", "btn-danger");
        survol.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true);

        HBox etats = new HBox(
                16,
                demonstration("désactivé", desactive),
                demonstration("icône", icone),
                demonstration("chargement", chargement),
                demonstration("focus", focus),
                demonstration("survol", survol));
        VBox contenu = new VBox(18, variantes, etats);
        return carte(contenu);
    }

    private Node carteChamps() {
        TextField nom = new TextField();
        nom.setPromptText("Paul Nkou");
        FormField champNom = new FormField("Nom complet", nom);
        champNom.setRequis(true);
        champNom.setAide("Tel qu'il figure sur la carte nationale d'identité.");

        TextField email = new TextField("paul.nkou@example.invalid");
        FormField champEmail = new FormField("Adresse e-mail", email);
        champEmail.setErreur("Adresse e-mail invalide. Vérifiez le format.");

        PasswordField motDePasse = new PasswordField();
        motDePasse.setPromptText("Saisissez votre mot de passe");
        FormField champMotDePasse = new FormField("Mot de passe", motDePasse);
        champMotDePasse.setRequis(true);

        ComboBox<String> service = new ComboBox<>();
        service.getItems().addAll("Atelier", "Administration", "Logistique");
        service.setValue("Atelier");
        FormField champService = new FormField("Service", service);
        champService.setRequis(true);

        TextField salaire = new TextField();
        salaire.setPromptText("450 000");
        FormField champSalaire = new FormField("Salaire de base", salaire);
        champSalaire.setMontant(true);
        champSalaire.setAide("Montant en FCFA.");

        DatePicker embauche = new DatePicker();
        FormField champEmbauche = new FormField("Date d'embauche", embauche);
        champEmbauche.setRequis(true);

        TextField matricule = new TextField("MAT-0042");
        matricule.setDisable(true);
        FormField champDesactive = new FormField("Matricule", matricule);
        champDesactive.setAide("Attribué automatiquement par l'application.");

        GridPane grille = new GridPane();
        grille.setHgap(24);
        grille.setVgap(18);
        grille.add(champNom, 0, 0);
        grille.add(champEmail, 1, 0);
        grille.add(champMotDePasse, 0, 1);
        grille.add(champService, 1, 1);
        grille.add(champSalaire, 0, 2);
        grille.add(champEmbauche, 1, 2);
        grille.add(champDesactive, 0, 3);
        for (Node enfant : grille.getChildren()) {
            GridPane.setHgrow(enfant, Priority.ALWAYS);
            if (enfant instanceof Region region) {
                region.setMaxWidth(Double.MAX_VALUE);
            }
        }
        return carte(grille);
    }

    private Node carteBadges() {
        HBox badges = new HBox(
                8,
                new Badge("Validé", Badge.Variante.SUCCES),
                new Badge("À calculer", Badge.Variante.AVERTISSEMENT),
                new Badge("Bloqué", Badge.Variante.DANGER),
                new Badge("Brouillon", Badge.Variante.NEUTRE),
                new Badge("Nouveau", Badge.Variante.INFO));
        Label tag = new Label("Novembre 2026");
        tag.getStyleClass().add("tag");
        Label tagSelectionne = new Label("Novembre 2026");
        tagSelectionne.getStyleClass().addAll("tag", "tag-selected");
        HBox tags = new HBox(8, tag, tagSelectionne);
        VBox contenu = new VBox(16, badges, tags);
        return carte(contenu);
    }

    private Node carteKpi() {
        StatCard employes = new StatCard("Employés", "42", null, "39 actifs · 3 en congé");
        StatCard masse = new StatCard("Masse salariale brute", "18 450 000", "FCFA", "Novembre 2026");
        masse.setDelta("+4,2 % sur octobre", true);
        StatCard retenues = new StatCard("Total des retenues", "3 120 000", "FCFA", "Cotisations et impôts");
        StatCard net = new StatCard("Net à payer", "15 330 000", "FCFA", "Après retenues et avances");
        net.setAccent(true);

        HBox cartes = new HBox(16, employes, masse, retenues, net);
        for (Node carte : cartes.getChildren()) {
            HBox.setHgrow(carte, Priority.ALWAYS);
        }
        return cartes;
    }

    private Node carteNavigation() {
        VBox miniSidebar = new VBox(6);
        miniSidebar.getStyleClass().add("app-sidebar");
        miniSidebar.setPrefWidth(236);
        miniSidebar.setMinWidth(236);
        miniSidebar.setMaxWidth(236);
        NavItem actif = new NavItem(IconName.TABLEAU_DE_BORD, "Tableau de bord");
        actif.setActif(true);
        miniSidebar
                .getChildren()
                .addAll(
                        actif,
                        new NavItem(IconName.EMPLOYES, "Employés"),
                        new NavItem(IconName.CALCUL, "Calcul de la paie"),
                        new NavItem(IconName.PARAMETRES, "Paramètres"));

        VBox selecteurs = new VBox(
                12,
                etiquette("PERIODE DE PAIE", "text-label"),
                new PeriodSelector("Novembre 2026", PeriodSelector.Etat.A_CALCULER),
                new PeriodSelector("Octobre 2026", PeriodSelector.Etat.CALCULE),
                new PeriodSelector("Septembre 2026", PeriodSelector.Etat.VALIDE),
                new PeriodSelector("Août 2026", PeriodSelector.Etat.BROUILLON));

        TopBar exempleTopbar = new TopBar("Tableau de bord");
        exempleTopbar.actions().getChildren().add(new PeriodSelector("Novembre 2026", PeriodSelector.Etat.A_CALCULER));
        exempleTopbar.setMaxWidth(Double.MAX_VALUE);

        VBox droite = new VBox(16, etiquette("BARRE HAUTE", "text-label"), exempleTopbar, selecteurs);
        HBox.setHgrow(droite, Priority.ALWAYS);

        HBox contenu = new HBox(24, miniSidebar, droite);
        contenu.setAlignment(Pos.TOP_LEFT);
        return contenu;
    }

    private Node carteTable() {
        Label compte = new Label("42 employés");
        compte.getStyleClass().add("text-strong");
        Label devise = new Label("Montants en FCFA");
        devise.getStyleClass().add("text-small");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox entete = new HBox(8, compte, espace, devise);
        entete.setAlignment(Pos.CENTER_LEFT);

        TableView<EmployeDemo> table = new TableView<>();
        table.getStyleClass().add("data-table");
        table.setFixedCellSize(48);
        table.setPrefHeight(240);
        table.setMaxWidth(Double.MAX_VALUE);
        table.setItems(javafx.collections.FXCollections.observableArrayList(
                new EmployeDemo("Paul Nkou", "MAT-0042", "Atelier", new BigDecimal("450000"), "Actif"),
                new EmployeDemo("Alice Abena", "MAT-0017", "Administration", new BigDecimal("620000"), "Actif"),
                new EmployeDemo("Brice Tchoumi", "MAT-0031", "Logistique", new BigDecimal("380000"), "En congé")));

        TableColumn<EmployeDemo, EmployeDemo> colEmploye = new TableColumn<>("EMPLOYÉ");
        colEmploye.setPrefWidth(260);
        colEmploye.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        colEmploye.setCellFactory(colonne -> new TableCell<EmployeDemo, EmployeDemo>() {
            private final Label nom = new Label();
            private final Label matricule = new Label();
            private final VBox boite = new VBox(2, nom, matricule);

            {
                nom.getStyleClass().add("text-strong");
                matricule.getStyleClass().add("text-small");
            }

            @Override
            protected void updateItem(EmployeDemo item, boolean vide) {
                super.updateItem(item, vide);
                if (vide || item == null) {
                    setGraphic(null);
                    return;
                }
                nom.setText(item.nom());
                matricule.setText(item.matricule());
                setGraphic(boite);
            }
        });

        TableColumn<EmployeDemo, String> colService = new TableColumn<>("SERVICE");
        colService.setPrefWidth(180);
        colService.setCellValueFactory(
                donnees -> new ReadOnlyStringWrapper(donnees.getValue().service()));

        TableColumn<EmployeDemo, BigDecimal> colBrut = new TableColumn<>("BRUT (FCFA)");
        colBrut.setPrefWidth(160);
        colBrut.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().brut()));
        colBrut.setCellFactory(colonne -> new MoneyCell<>());

        TableColumn<EmployeDemo, String> colStatut = new TableColumn<>("STATUT");
        colStatut.setPrefWidth(150);
        colStatut.setCellValueFactory(
                donnees -> new ReadOnlyStringWrapper(donnees.getValue().statut()));
        colStatut.setCellFactory(colonne -> new BadgeCell<>(statut -> switch (statut) {
            case "Actif" -> Badge.Variante.SUCCES;
            case "En congé" -> Badge.Variante.INFO;
            case "Bloqué" -> Badge.Variante.DANGER;
            default -> Badge.Variante.NEUTRE;
        }));

        TableColumn<EmployeDemo, String> colAction = new TableColumn<>("");
        colAction.setPrefWidth(110);
        colAction.setCellValueFactory(donnees -> new ReadOnlyStringWrapper("Voir"));
        colAction.setCellFactory(colonne -> new TableCell<>() {
            private final Button lien = new Button("Voir →");

            {
                lien.getStyleClass().add("btn-link");
            }

            @Override
            protected void updateItem(String item, boolean vide) {
                super.updateItem(item, vide);
                setGraphic(vide || item == null ? null : lien);
            }
        });

        table.getColumns().addAll(List.of(colEmploye, colService, colBrut, colStatut, colAction));
        VBox contenu = new VBox(12, entete, table);
        return carte(contenu);
    }

    private Node carteStepper() {
        Stepper stepper = new Stepper(List.of(
                new Stepper.Etape("Préparation", "Vérifier les éléments"),
                new Stepper.Etape("Calcul", "Lancer le calcul"),
                new Stepper.Etape("Validation", "Contrôler et valider")));
        stepper.setEtapeCourante(1);
        stepper.setEtapeMaxAccessible(1);
        return carte(stepper);
    }

    private Node carteBandeaux() {
        Banner succes = new Banner(Banner.Variante.SUCCES, "La saisie de novembre a été enregistrée.");
        Banner avertissement =
                new Banner(Banner.Variante.AVERTISSEMENT, "Un calcul indicatif, à contrôler avant validation.");
        avertissement.setAction("Consulter les alertes", () -> {});
        Banner danger = new Banner(
                Banner.Variante.DANGER, "La période ne peut pas être validée : 3 alertes bloquent le calcul.");
        Banner info = new Banner(Banner.Variante.INFO, "Période ouverte : 1 – 30 novembre 2026. Montants en FCFA.");
        VBox contenu = new VBox(12, succes, avertissement, danger, info);
        return carte(contenu);
    }

    private Node carteEtatVide() {
        EmptyState vide = new EmptyState(
                IconName.FICHES,
                "Aucune fiche de paie",
                "Les fiches seront générées après le calcul de la paie de novembre.");
        vide.ajouterAction("Calculer la paie", () -> {});
        return carte(vide);
    }

    private Node carteGraphique() {
        Label titre = new Label("Évolution de la masse salariale");
        titre.getStyleClass().add("card-title");
        Label sousTitre = new Label("6 derniers mois · FCFA");
        sousTitre.getStyleClass().add("text-small");
        VBox entete = new VBox(2, titre, sousTitre);

        MiniBarChart graphique = new MiniBarChart();
        graphique.setDonnees(List.of(
                new MiniBarChart.Donnee("Juin", new BigDecimal("15000000"), false),
                new MiniBarChart.Donnee("Juillet", new BigDecimal("15800000"), false),
                new MiniBarChart.Donnee("Août", new BigDecimal("16100000"), false),
                new MiniBarChart.Donnee("Sept.", new BigDecimal("17200000"), false),
                new MiniBarChart.Donnee("Oct.", new BigDecimal("17700000"), false),
                new MiniBarChart.Donnee("Nov.", new BigDecimal("18450000"), true)));
        graphique.setResume(
                "Masse salariale de juin à novembre 2026, de 15,0 à 18,45 millions de FCFA, +4,2 % sur octobre.");

        VBox contenu = new VBox(12, entete, graphique);
        return carte(contenu);
    }

    private Node carteModale(StackPane hote, ModalOverlay overlay) {
        Label explication = new Label("La modale capture le focus, ferme sur Esc et rend le focus au déclencheur. "
                + "Le clic extérieur est désactivé pour une confirmation destructive.");
        explication.getStyleClass().add("text-body");
        explication.setWrapText(true);
        Button ouvrir = new Button("Ouvrir la modale de démonstration");
        ouvrir.getStyleClass().addAll("btn", "btn-primary");
        ouvrir.setOnAction(evenement -> overlay.ouvrir(hote));
        return carte(new VBox(14, explication, ouvrir));
    }

    private Node carteChargement() {
        Label legende = new Label("Chargement d'une table");
        legende.getStyleClass().add("text-label");
        VBox lignes = new VBox(10);
        for (int i = 0; i < 3; i++) {
            HBox ligne = new HBox(16, squelette(180), squelette(120), squelette(80), squelette(60));
            ligne.setAlignment(Pos.CENTER_LEFT);
            lignes.getChildren().add(ligne);
        }
        return carte(new VBox(12, legende, lignes));
    }

    private ModalOverlay creerModale() {
        ModalOverlay overlay = new ModalOverlay("Valider la paie de novembre");
        Label intro = new Label(
                "Les 42 bulletins seront générés. La validation clôture la période et rend les fiches en lecture seule.");
        intro.getStyleClass().add("text-body");
        intro.setWrapText(true);

        GridPane recu = new GridPane();
        recu.setHgap(24);
        recu.setVgap(10);
        recu.add(etiquette("Brut total", "text-label"), 0, 0);
        recu.add(etiquette("18 450 000 FCFA", "text-strong"), 1, 0);
        recu.add(etiquette("Retenues", "text-label"), 0, 1);
        recu.add(etiquette("3 120 000 FCFA", "text-strong"), 1, 1);
        recu.add(etiquette("Net à payer", "text-label"), 0, 2);
        recu.add(etiquette("15 330 000 FCFA", "text-strong"), 1, 2);
        recu.add(etiquette("Effectif", "text-label"), 0, 3);
        recu.add(etiquette("42 employés", "text-strong"), 1, 3);
        recu.add(etiquette("Date de paiement", "text-label"), 0, 4);
        recu.add(etiquette("30 novembre 2026", "text-strong"), 1, 4);

        Label consequence =
                new Label("Cette action est définitive. Aucune correction ne sera possible sans réouverture.");
        consequence.getStyleClass().add("text-small");
        consequence.setWrapText(true);

        Button annuler = new Button("Annuler");
        annuler.getStyleClass().addAll("btn", "btn-secondary");
        annuler.setOnAction(evenement -> overlay.fermer());
        Button valider = new Button("Valider la paie de novembre");
        valider.getStyleClass().addAll("btn", "btn-danger");
        valider.setOnAction(evenement -> overlay.fermer());

        overlay.setContenu(new VBox(16, intro, recu, consequence));
        overlay.ajouterAction(annuler);
        overlay.ajouterAction(valider);
        overlay.setDestructif(true);
        return overlay;
    }

    private Node blocUtilisateur() {
        Label avatar = new Label("MN");
        avatar.getStyleClass().add("avatar");
        Label nom = new Label("Marie Njoya");
        nom.getStyleClass().add("user-name");
        Label role = new Label("Comptable");
        role.getStyleClass().add("user-role");
        HBox bloc = new HBox(10, avatar, new VBox(1, nom, role), new Icon(IconName.CHEVRON_BAS, 14));
        bloc.getStyleClass().add("user-block");
        bloc.setAlignment(Pos.CENTER_LEFT);
        return bloc;
    }

    private static Button boutonIcone(IconName icone, String accessible) {
        Button bouton = new Button();
        bouton.setGraphic(new Icon(icone, 18));
        bouton.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        bouton.setAccessibleText(accessible);
        return bouton;
    }

    private static VBox demonstration(String legende, Node noeud) {
        VBox boite = new VBox(6, etiquette(legende.toUpperCase(Locale.FRANCE), "text-label"), noeud);
        boite.setAlignment(Pos.CENTER_LEFT);
        return boite;
    }

    private static HBox ligneType(String nom, String echantillon, String style) {
        Label etiquette = new Label(nom);
        etiquette.getStyleClass().add("mono");
        etiquette.setMinWidth(86);
        Label valeur = new Label(echantillon);
        valeur.getStyleClass().add(style);
        valeur.setWrapText(true);
        HBox ligne = new HBox(16, etiquette, valeur);
        ligne.setAlignment(Pos.BASELINE_LEFT);
        HBox.setHgrow(valeur, Priority.ALWAYS);
        return ligne;
    }

    private static VBox pastille(String nom, String token) {
        Region couleur = new Region();
        couleur.setPrefSize(96, 40);
        couleur.setMinSize(96, 40);
        couleur.setStyle("-fx-background-color: " + token
                + "; -fx-background-radius: 8; -fx-border-color: -cp-border; -fx-border-radius: 8;");
        Label libelle = new Label(nom);
        libelle.getStyleClass().add("mono");
        libelle.setStyle("-fx-font-size: 10px;");
        VBox boite = new VBox(4, couleur, libelle);
        boite.setAlignment(Pos.CENTER_LEFT);
        return boite;
    }

    private static Region squelette(double largeur) {
        Region region = new Region();
        region.getStyleClass().add("skeleton");
        region.setPrefSize(largeur, 14);
        region.setMinSize(largeur, 14);
        return region;
    }

    private static Label etiquette(String texte, String style) {
        Label label = new Label(texte);
        label.getStyleClass().add(style);
        return label;
    }

    private static VBox carte(Node contenu) {
        VBox carte = new VBox(contenu);
        carte.getStyleClass().add("card");
        carte.setMaxWidth(Double.MAX_VALUE);
        return carte;
    }

    private static VBox section(String titre, String sousTitre, Node contenu) {
        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("section-title");
        Label sousTitreLabel = new Label(sousTitre);
        sousTitreLabel.getStyleClass().add("text-small");
        sousTitreLabel.setWrapText(true);
        return new VBox(8, titreLabel, sousTitreLabel, contenu);
    }

    private void capturer() {
        String dossier = "target/ui-snapshots";
        for (String argument : getParameters().getRaw()) {
            if (argument.startsWith("--sortie=")) {
                dossier = argument.substring("--sortie=".length());
            }
        }
        File repertoire = new File(dossier);
        if (!repertoire.isDirectory() && !repertoire.mkdirs()) {
            throw new IllegalStateException("Dossier de captures impossible : " + repertoire);
        }
        capturerTaille(repertoire, 1440, 1024, "galerie-1440x1024.png", false);
        capturerTaille(repertoire, 1280, 800, "galerie-1280x800.png", false);
        capturerTaille(repertoire, 1440, 1024, "galerie-modale-1440x1024.png", true);
        if (getParameters().getRaw().contains("--complet")) {
            capturerTaille(repertoire, 1440, 4600, "galerie-complete.png", false);
        }
    }

    private void capturerTaille(File repertoire, int largeur, int hauteur, String nom, boolean ouvrirModale) {
        StackPane racine = construire();
        Scene scene = new Scene(racine, largeur, hauteur);
        Theme.appliquerTheme(scene);
        racine.applyCss();
        racine.layout();
        if (boutonFocus != null) {
            boutonFocus.requestFocus();
        }
        if (ouvrirModale && modale != null) {
            modale.ouvrir(racine);
        }
        racine.applyCss();
        racine.layout();
        WritableImage image = scene.snapshot(null);
        ecrirePng(image, new File(repertoire, nom));
    }

    private static void ecrirePng(WritableImage image, File fichier) {
        int largeur = (int) Math.round(image.getWidth());
        int hauteur = (int) Math.round(image.getHeight());
        PixelReader lecteur = Objects.requireNonNull(image.getPixelReader(), "pixelReader");
        BufferedImage tampon = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < hauteur; y++) {
            for (int x = 0; x < largeur; x++) {
                tampon.setRGB(x, y, lecteur.getArgb(x, y));
            }
        }
        try {
            ImageIO.write(tampon, "png", fichier);
        } catch (IOException ex) {
            throw new IllegalStateException("Ecriture de la capture impossible : " + fichier, ex);
        }
    }

    private record EmployeDemo(String nom, String matricule, String service, BigDecimal brut, String statut) {}
}

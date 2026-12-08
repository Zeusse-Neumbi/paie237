package cm.paie237.ui.controller;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.document.ImageApercu;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.BadgeCell;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.document.ApercuPrepare;
import cm.paie237.ui.document.AtelierDocuments;
import cm.paie237.ui.document.DocumentLigne;
import cm.paie237.ui.document.TypeDocument;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran Fiches de paie : liste des documents de la periode, apercu et telechargement.
 *
 * <p>La liste vient des bulletins figes charges par l'atelier applicatif. Chaque apercu
 * est genere a partir du vrai document (premiere page PDF ou premieres lignes Excel),
 * puis lu par le service d'apercu ; aucun faux visualiseur n'est affiche. Les PDF et
 * XLSX s'ouvrent avec l'application associee du systeme.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class DocumentsController {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentsController.class);
    private static final String TOUS_DOCUMENTS = "Tous les documents";
    private static final String BULLETINS_PDF = "Bulletins PDF";
    private static final String ETATS_EXCEL = "État des paies Excel";
    private static final String VALEUR_ABSENTE = "—";
    private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");

    private final Session session;
    private final @Nullable PeriodePaieDto periode;
    private final AtelierDocuments atelier;
    private final Runnable surSessionExpiree;
    private final ObservableList<DocumentLigne> documents = FXCollections.observableArrayList();
    private final ObservableList<DocumentLigne> documentsAffiches = FXCollections.observableArrayList();

    private long generationListe;
    private long generationApercu;
    private boolean initialise;
    private boolean reinitialisation;
    private boolean miseAJourListe;
    private boolean telechargementEnCours;
    private @Nullable DocumentLigne documentCourant;
    private @Nullable ApercuPrepare apercuCourant;
    private Button boutonEffacer;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private Button exporterButton;

    @FXML
    private StackPane rechercheBox;

    @FXML
    private TextField rechercheField;

    @FXML
    private ComboBox<String> filtreType;

    @FXML
    private Label compteurLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private VBox aucunDocumentHost;

    @FXML
    private VBox erreurBox;

    @FXML
    private TableView<DocumentLigne> tableDocuments;

    @FXML
    private Label piedLabel;

    @FXML
    private Label apercuTitre;

    @FXML
    private Label apercuSousTitre;

    @FXML
    private Label apercuFormatLabel;

    @FXML
    private Button ouvrirButton;

    @FXML
    private Button telechargerButton;

    @FXML
    private GridPane metaGrid;

    @FXML
    private StackPane apercuHost;

    @FXML
    private Label apercuNote;

    public DocumentsController(
            Session session, @Nullable PeriodePaieDto periode, AtelierDocuments atelier, Runnable surSessionExpiree) {
        this.session = session;
        this.periode = periode;
        this.atelier = atelier;
        this.surSessionExpiree = surSessionExpiree;
    }

    @FXML
    private void initialize() {
        PeriodePaieDto courante = periode;
        sousTitreLabel.setText(
                courante == null
                        ? "Aucune période sélectionnée : choisissez une période dans la barre supérieure."
                        : "Prévisualisez et téléchargez les bulletins PDF et l'état des paies de "
                                + courante.libelle().toLowerCase(Locale.FRANCE) + ".");
        configurerRecherche();
        configurerFiltres();
        configurerTable();
        configurerCycleDeVie();
        initialise = true;
        chargerDocuments();
    }

    @FXML
    private void onReinitialiser() {
        reinitialisation = true;
        rechercheField.clear();
        filtreType.setValue(TOUS_DOCUMENTS);
        reinitialisation = false;
        if (boutonEffacer != null) {
            boutonEffacer.setVisible(false);
            boutonEffacer.setManaged(false);
        }
        appliquerFiltres();
        rechercheField.requestFocus();
    }

    @FXML
    private void onExporterEtat() {
        if (telechargementEnCours) {
            return;
        }
        documents.stream()
                .filter(document -> document.type() == TypeDocument.ETAT_PAIE_EXCEL)
                .findFirst()
                .ifPresent(this::telecharger);
    }

    @FXML
    private void onOuvrir() {
        ApercuPrepare prepare = apercuCourant;
        if (prepare == null) {
            return;
        }
        try {
            atelier.ouvrir(prepare.fichier());
        } catch (RuntimeException ex) {
            afficherErreurGlobale(messageErreur(ex, "Impossible d'ouvrir le document."));
        }
    }

    @FXML
    private void onTelecharger() {
        DocumentLigne document = documentCourant;
        if (document != null) {
            telecharger(document);
        }
    }

    private void configurerRecherche() {
        Icon loupe = new Icon(IconName.RECHERCHE, 16);
        loupe.getStyleClass().add("search-icon");
        StackPane.setAlignment(loupe, Pos.CENTER_LEFT);
        StackPane.setMargin(loupe, new Insets(0, 0, 0, 12));

        boutonEffacer = new Button();
        boutonEffacer.setGraphic(new Icon(IconName.FERMER, 14));
        boutonEffacer.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        boutonEffacer.setMinSize(36, 36);
        boutonEffacer.setPrefSize(36, 36);
        boutonEffacer.setMaxSize(36, 36);
        boutonEffacer.setAccessibleText("Effacer la recherche");
        boutonEffacer.setVisible(false);
        boutonEffacer.setManaged(false);
        boutonEffacer.setOnAction(evenement -> {
            rechercheField.clear();
            rechercheField.requestFocus();
        });
        StackPane.setAlignment(boutonEffacer, Pos.CENTER_RIGHT);
        StackPane.setMargin(boutonEffacer, new Insets(0, 2, 0, 0));

        rechercheBox.getChildren().addAll(loupe, boutonEffacer);
        rechercheField.getStyleClass().add("search-field");
        rechercheField.textProperty().addListener((observable, ancien, nouveau) -> {
            boolean rempli = nouveau != null && !nouveau.isBlank();
            boutonEffacer.setVisible(rempli);
            boutonEffacer.setManaged(rempli);
            if (initialise && !reinitialisation) {
                appliquerFiltres();
            }
        });
    }

    private void configurerFiltres() {
        filtreType.getItems().setAll(TOUS_DOCUMENTS, BULLETINS_PDF, ETATS_EXCEL);
        filtreType.setValue(TOUS_DOCUMENTS);
        filtreType.valueProperty().addListener((observable, ancien, nouveau) -> {
            if (initialise && !reinitialisation) {
                appliquerFiltres();
            }
        });
    }

    private void configurerTable() {
        TableColumn<DocumentLigne, DocumentLigne> document = new TableColumn<>("Document");
        document.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        document.setCellFactory(colonne -> new DocumentCell());
        document.setComparator(Comparator.comparing(DocumentLigne::titre, String.CASE_INSENSITIVE_ORDER));
        document.setPrefWidth(300);
        document.setMinWidth(220);

        TableColumn<DocumentLigne, String> format = new TableColumn<>("Format");
        format.setCellValueFactory(donnees ->
                new ReadOnlyStringWrapper(libelleFormat(donnees.getValue().type())));
        format.setCellFactory(colonne -> new BadgeCell<>(DocumentsController::varianteBadge));
        format.setPrefWidth(100);
        format.setMinWidth(90);

        tableDocuments.getColumns().setAll(List.of(document, format));
        tableDocuments.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableDocuments.setFixedCellSize(56);
        tableDocuments.setItems(documentsAffiches);
        tableDocuments.getSelectionModel().selectedItemProperty().addListener((observable, ancien, nouveau) -> {
            if (!miseAJourListe) {
                if (nouveau == null) {
                    viderApercu();
                } else {
                    afficherDocument(nouveau);
                }
            }
        });
    }

    private void configurerCycleDeVie() {
        tableDocuments.sceneProperty().addListener((observable, ancienne, nouvelle) -> {
            if (nouvelle == null) {
                generationListe++;
                viderApercu();
            }
        });
    }

    private void chargerDocuments() {
        viderApercu();
        documents.clear();
        documentsAffiches.clear();
        exporterButton.setDisable(true);
        PeriodePaieDto courante = periode;
        if (courante == null) {
            afficherAucunDocument(false);
            return;
        }
        long generation = ++generationListe;
        afficherChargement();
        Task<List<DocumentLigne>> tache = new Task<>() {
            @Override
            protected List<DocumentLigne> call() {
                return atelier.lister(courante, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationListe) {
                return;
            }
            appliquerDocuments(tache.getValue());
        });
        tache.setOnFailed(evenement -> {
            if (generation != generationListe) {
                return;
            }
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherErreur(erreur);
        });
        demarrer(tache, "documents-paie237");
    }

    private void appliquerDocuments(List<DocumentLigne> resultats) {
        documents.setAll(resultats);
        exporterButton.setDisable(resultats.isEmpty());
        if (resultats.isEmpty()) {
            afficherAucunDocument(false);
            return;
        }
        appliquerFiltres();
    }

    private void appliquerFiltres() {
        if (documents.isEmpty()) {
            afficherAucunDocument(false);
            return;
        }
        List<DocumentLigne> filtres =
                documents.stream().filter(this::correspond).toList();
        miseAJourListe = true;
        documentsAffiches.setAll(filtres);
        DocumentLigne selection = documentCourant;
        if (selection != null && filtres.contains(selection)) {
            tableDocuments.getSelectionModel().select(selection);
        } else if (!filtres.isEmpty()) {
            tableDocuments.getSelectionModel().selectFirst();
        } else {
            tableDocuments.getSelectionModel().clearSelection();
        }
        miseAJourListe = false;
        mettreAJourCompteur(filtres.size());
        if (filtres.isEmpty()) {
            afficherAucunDocument(true);
            return;
        }
        afficherContenu();
        DocumentLigne cible = tableDocuments.getSelectionModel().getSelectedItem();
        if (cible == null) {
            viderApercu();
        } else {
            afficherDocument(cible);
        }
    }

    private boolean correspond(DocumentLigne document) {
        TypeDocument type = typeSelectionne();
        if (type != null && document.type() != type) {
            return false;
        }
        String terme = rechercheField.getText();
        if (terme == null || terme.isBlank()) {
            return true;
        }
        String recherche = normaliser(terme);
        if (normaliser(document.titre()).contains(recherche)
                || normaliser(document.sousTitre()).contains(recherche)
                || normaliser(document.nomFichier()).contains(recherche)) {
            return true;
        }
        BulletinDto bulletin = document.bulletin();
        return bulletin != null
                && (normaliser(bulletin.matricule()).contains(recherche)
                        || normaliser(bulletin.numero()).contains(recherche)
                        || normaliser(bulletin.nomComplet()).contains(recherche));
    }

    private @Nullable TypeDocument typeSelectionne() {
        String valeur = filtreType.getValue();
        if (valeur == null || TOUS_DOCUMENTS.equals(valeur)) {
            return null;
        }
        return BULLETINS_PDF.equals(valeur) ? TypeDocument.BULLETIN_PDF : TypeDocument.ETAT_PAIE_EXCEL;
    }

    private void afficherDocument(DocumentLigne document) {
        if (Objects.equals(document, documentCourant)) {
            return;
        }
        viderApercu();
        documentCourant = document;
        apercuTitre.setText(document.titre());
        apercuSousTitre.setText(document.sousTitre());
        apercuFormatLabel.setText(libelleFormat(document.type()));
        apercuFormatLabel.getStyleClass().setAll("document-format-badge");
        apercuFormatLabel.getStyleClass().add(document.estBulletin() ? "document-format-pdf" : "document-format-excel");
        construireMeta(document);
        apercuNote.setText(
                document.estBulletin()
                        ? "Aperçu de la première page du PDF généré à partir du bulletin figé. "
                                + "Le document complet s'ouvre dans l'application associée à votre système."
                        : "Aperçu des premières lignes du classeur généré à partir des bulletins figés. "
                                + "Le fichier complet s'ouvre dans votre tableur.");
        telechargerButton.setDisable(false);
        ouvrirButton.setDisable(true);
        chargerApercu(document);
        mettreAJourActions();
    }

    private void construireMeta(DocumentLigne document) {
        metaGrid.getChildren().clear();
        metaGrid.getColumnConstraints().clear();
        ColumnConstraints libelles = new ColumnConstraints();
        libelles.setMinWidth(96);
        ColumnConstraints valeurs = new ColumnConstraints();
        valeurs.setHgrow(Priority.ALWAYS);
        metaGrid.getColumnConstraints().addAll(libelles, valeurs);

        ajouterMeta(0, "Format", document.estBulletin() ? "PDF · Bulletin individuel" : "Excel · État des paies");
        ajouterMeta(1, "Période", document.periode().libelle());
        if (document.estBulletin()) {
            BulletinDto bulletin =
                    Objects.requireNonNull(document.bulletin(), "Un bulletin PDF exige un bulletin fige.");
            ajouterMeta(2, "Périmètre", bulletin.nomComplet() + " · " + bulletin.matricule());
            ajouterMeta(3, "Source", "Bulletin " + bulletin.numero());
        } else {
            ajouterMeta(2, "Périmètre", "Tous les employés de la période");
            ajouterMeta(3, "Source", document.sousTitre());
        }
        ajouterMeta(4, "Fichier proposé", document.nomFichier());
    }

    private void ajouterMeta(int ligne, String libelle, String valeur) {
        Label libelleLabel = new Label(libelle);
        libelleLabel.getStyleClass().add("document-meta-label");
        Label valeurLabel = new Label(valeur);
        valeurLabel.getStyleClass().add("document-meta-value");
        valeurLabel.setWrapText(true);
        metaGrid.add(libelleLabel, 0, ligne);
        metaGrid.add(valeurLabel, 1, ligne);
    }

    private void chargerApercu(DocumentLigne document) {
        long generation = ++generationApercu;
        apercuCourant = null;
        ouvrirButton.setDisable(true);
        afficherPreparationApercu();
        Task<ApercuPrepare> tache = new Task<>() {
            @Override
            protected ApercuPrepare call() {
                return atelier.preparerApercu(document, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            ApercuPrepare prepare = tache.getValue();
            if (generation != generationApercu || !Objects.equals(document, documentCourant)) {
                atelier.supprimerApercu(prepare.fichier());
                return;
            }
            apercuCourant = prepare;
            try {
                afficherApercu(prepare.apercu());
            } catch (RuntimeException ex) {
                apercuCourant = null;
                atelier.supprimerApercu(prepare.fichier());
                afficherErreurApercu(ex);
                return;
            }
            ouvrirButton.setDisable(telechargementEnCours);
        });
        tache.setOnFailed(evenement -> {
            if (generation != generationApercu) {
                return;
            }
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            apercuCourant = null;
            afficherErreurApercu(erreur);
        });
        demarrer(tache, "apercu-document-paie237");
    }

    private void afficherPreparationApercu() {
        ProgressIndicator indicateur = new ProgressIndicator();
        indicateur.setPrefSize(30, 30);
        indicateur.setMaxSize(30, 30);
        indicateur.setAccessibleText("Préparation de l'aperçu");
        Label titre = new Label("Préparation de l'aperçu…");
        titre.getStyleClass().add("text-strong");
        Label detail = new Label("Génération du document et lecture de la première page.");
        detail.getStyleClass().add("text-small");
        detail.setWrapText(true);
        VBox contenu = new VBox(8, indicateur, titre, detail);
        contenu.setAlignment(Pos.CENTER);
        contenu.getStyleClass().add("document-preview-empty");
        apercuHost.getChildren().setAll(contenu);
        apercuHost.getStyleClass().remove("document-preview-ready");
        apercuHost.setAccessibleText("Préparation de l'aperçu du document");
    }

    private void afficherApercu(ApercuDocument apercu) {
        apercuHost.getChildren().clear();
        apercuHost.setAccessibleText(apercu.description());
        VBox contenu = new VBox(10);
        contenu.setAlignment(Pos.TOP_CENTER);
        contenu.setMaxWidth(Double.MAX_VALUE);

        @Nullable ImageApercu image = apercu.imagePremierePage();
        if (image != null) {
            contenu.getChildren().add(construireImage(image.png(), apercu.description()));
        } else if (apercu.aDesLignes()) {
            contenu.getChildren().add(construireGrille(apercu));
        } else {
            Label indisponible = new Label("Aperçu non disponible. Téléchargez le document pour l'ouvrir.");
            indisponible.getStyleClass().add("text-small");
            indisponible.setWrapText(true);
            contenu.getChildren().add(indisponible);
        }
        Label legende = new Label(apercu.description());
        legende.getStyleClass().add("document-preview-caption");
        legende.setWrapText(true);
        contenu.getChildren().add(legende);
        apercuHost.getChildren().setAll(contenu);
        if (!apercuHost.getStyleClass().contains("document-preview-ready")) {
            apercuHost.getStyleClass().add("document-preview-ready");
        }
    }

    private Node construireImage(byte[] octets, String description) {
        Image image = new Image(new ByteArrayInputStream(octets));
        if (image.isError()) {
            throw new RegleMetierException("L'image de la première page n'a pas pu être lue.");
        }
        ImageView vue = new ImageView(image);
        vue.setPreserveRatio(true);
        vue.setSmooth(true);
        vue.getStyleClass().add("document-preview-image");
        vue.setAccessibleText(description);
        ScrollPane defilement = new ScrollPane(vue);
        defilement.getStyleClass().add("document-preview-scroll");
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setPrefViewportHeight(420);
        defilement.setMaxWidth(Double.MAX_VALUE);
        vue.fitWidthProperty()
                .bind(javafx.beans.binding.Bindings.max(
                        240, defilement.widthProperty().subtract(28)));
        return defilement;
    }

    private Node construireGrille(ApercuDocument apercu) {
        GridPane grille = new GridPane();
        grille.setHgap(1);
        grille.setVgap(1);
        grille.getStyleClass().add("document-grid");
        grille.setAccessibleText("Aperçu du classeur : " + apercu.description());
        List<List<String>> lignes = apercu.lignesPremierePage();
        int colonnes = lignes.stream().mapToInt(List::size).max().orElse(0);
        for (int ligne = 0; ligne < lignes.size(); ligne++) {
            List<String> valeurs = lignes.get(ligne);
            for (int colonne = 0; colonne < colonnes; colonne++) {
                String valeur = colonne < valeurs.size() ? valeurs.get(colonne) : "";
                Label cellule = new Label(valeur);
                cellule.getStyleClass().add("document-grid-cell");
                if (ligne == 0) {
                    cellule.getStyleClass().add("document-grid-cell-title");
                } else if (ligne % 2 == 0) {
                    cellule.getStyleClass().add("document-grid-cell-alt");
                }
                cellule.setMinWidth(88);
                cellule.setPrefWidth(116);
                cellule.setMaxWidth(190);
                grille.add(cellule, colonne, ligne);
            }
        }
        ScrollPane defilement = new ScrollPane(grille);
        defilement.getStyleClass().add("document-preview-scroll");
        defilement.setFitToWidth(false);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setPrefViewportHeight(420);
        return defilement;
    }

    private void afficherErreurApercu(@Nullable Throwable erreur) {
        ouvrirButton.setDisable(true);
        apercuHost.getStyleClass().remove("document-preview-ready");
        apercuHost.setAccessibleText("Aperçu indisponible");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Aperçu indisponible",
                messageErreur(erreur, "Le document n'a pas pu être préparé. Téléchargez-le ou réessayez."));
        etat.ajouterAction("Réessayer", () -> {
            DocumentLigne document = documentCourant;
            if (document != null) {
                chargerApercu(document);
            }
        });
        apercuHost.getChildren().setAll(etat);
        if (erreur != null) {
            LOG.error("Preparation de l'apercu impossible", erreur);
        }
    }

    private void telecharger(DocumentLigne document) {
        if (telechargementEnCours) {
            return;
        }
        Optional<Path> destination;
        try {
            destination = atelier.choisirDestination(document);
        } catch (RuntimeException ex) {
            afficherErreurGlobale(messageErreur(ex, "Le choix du dossier de destination a échoué."));
            return;
        }
        if (destination.isEmpty()) {
            return;
        }
        lancerEnregistrement(document, destination.get());
    }

    private void lancerEnregistrement(DocumentLigne document, Path cible) {
        telechargementEnCours = true;
        mettreAJourActions();
        afficherProgression("Génération de « " + document.nomFichier() + " »…");
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                atelier.enregistrer(document, session, cible);
                return null;
            }
        };
        tache.setOnSucceeded(evenement -> {
            telechargementEnCours = false;
            mettreAJourActions();
            afficherSucces(
                    "Document enregistré : " + cible.getFileName() + " dans "
                            + Objects.requireNonNullElse(cible.getParent(), cible)
                                    .toString() + ".",
                    () -> ouvrirFichier(cible));
        });
        tache.setOnFailed(evenement -> {
            telechargementEnCours = false;
            mettreAJourActions();
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherErreurGlobale(messageErreur(erreur, "L'enregistrement du document a échoué. Réessayez."));
        });
        demarrer(tache, "telechargement-document-paie237");
    }

    private void ouvrirFichier(Path fichier) {
        try {
            atelier.ouvrir(fichier);
        } catch (RuntimeException ex) {
            afficherErreurGlobale(messageErreur(ex, "Impossible d'ouvrir le document enregistré."));
        }
    }

    private void mettreAJourActions() {
        telechargerButton.setDisable(documentCourant == null || telechargementEnCours);
        ouvrirButton.setDisable(apercuCourant == null || telechargementEnCours);
        exporterButton.setDisable(documents.isEmpty() || telechargementEnCours);
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        aucunDocumentHost.setVisible(false);
        aucunDocumentHost.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        compteurLabel.setText("Chargement…");
        piedLabel.setText("Préparation des documents de la période.");
        construireSquelette();
    }

    private void afficherContenu() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        aucunDocumentHost.setVisible(false);
        aucunDocumentHost.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
    }

    private void afficherAucunDocument(boolean filtres) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        aucunDocumentHost.setVisible(true);
        aucunDocumentHost.setManaged(true);
        viderApercu();
        compteurLabel.setText("0 document");
        piedLabel.setText("Aucun document à afficher.");
        if (filtres) {
            EmptyState etat = new EmptyState(
                    IconName.RECHERCHE,
                    "Aucun document ne correspond à ces filtres.",
                    "Modifiez la recherche ou réinitialisez les filtres pour retrouver les documents.");
            etat.ajouterAction("Réinitialiser", this::onReinitialiser);
            aucunDocumentHost.getChildren().setAll(etat);
            return;
        }
        PeriodePaieDto courante = periode;
        if (courante == null) {
            EmptyState etat = new EmptyState(
                    IconName.CALENDRIER,
                    "Aucune période sélectionnée",
                    "Choisissez une période dans la barre supérieure pour consulter ses documents.");
            aucunDocumentHost.getChildren().setAll(etat);
            return;
        }
        EmptyState etat = new EmptyState(
                IconName.FICHES,
                "Aucun document pour cette période",
                "Les bulletins PDF et l'état des paies apparaissent après le calcul de la paie de "
                        + courante.libelle().toLowerCase(Locale.FRANCE)
                        + ". Calculez la paie puis revenez sur cet écran.");
        etat.ajouterAction("Actualiser", this::chargerDocuments);
        aucunDocumentHost.getChildren().setAll(etat);
    }

    private void afficherErreur(@Nullable Throwable erreur) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        aucunDocumentHost.setVisible(false);
        aucunDocumentHost.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        compteurLabel.setText(VALEUR_ABSENTE);
        piedLabel.setText("Documents indisponibles.");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Documents indisponibles",
                "Les documents de la période n'ont pas pu être chargés. "
                        + messageErreur(erreur, "Réessayez dans un instant."));
        etat.ajouterAction("Réessayer", this::chargerDocuments);
        erreurBox.getChildren().setAll(etat);
        if (erreur != null) {
            LOG.error("Chargement des documents impossible", erreur);
        }
    }

    private void mettreAJourCompteur(int visibles) {
        String compteur = visibles + (visibles == 1 ? " document" : " documents");
        if (filtresActifs()) {
            compteur += " · filtres actifs";
        }
        compteurLabel.setText(compteur);
        String pied = documents.size() + (documents.size() == 1 ? " document" : " documents");
        pied += " · "
                + (filtresActifs()
                        ? visibles + (visibles == 1 ? " affiché" : " affichés")
                        : "PDF et Excel disponibles");
        piedLabel.setText(pied);
    }

    private boolean filtresActifs() {
        String terme = rechercheField.getText();
        return (terme != null && !terme.isBlank()) || !TOUS_DOCUMENTS.equals(filtreType.getValue());
    }

    private void construireSquelette() {
        VBox contenu = new VBox();
        HBox entete = new HBox(24);
        entete.getStyleClass().addAll("skeleton-row", "skeleton-header");
        entete.getChildren().addAll(squelette(220, 10), squelette(70, 10));
        contenu.getChildren().add(entete);
        for (int index = 0; index < 6; index++) {
            HBox rangee = new HBox(24);
            rangee.getStyleClass().add("skeleton-row");
            rangee.getChildren().addAll(squelette(240, 12), squelette(70, 22));
            contenu.getChildren().add(rangee);
        }
        chargementBox.getChildren().setAll(contenu);
    }

    private static Region squelette(double largeur, double hauteur) {
        Region region = new Region();
        region.getStyleClass().add("skeleton");
        region.setPrefSize(largeur, hauteur);
        region.setMaxWidth(largeur);
        return region;
    }

    private void viderApercu() {
        generationApercu++;
        ApercuPrepare ancien = apercuCourant;
        apercuCourant = null;
        documentCourant = null;
        if (ancien != null) {
            atelier.supprimerApercu(ancien.fichier());
        }
        apercuTitre.setText("Aucun document sélectionné");
        apercuSousTitre.setText("Choisissez un document dans la liste pour afficher son aperçu.");
        apercuFormatLabel.setText("");
        apercuFormatLabel.getStyleClass().setAll("document-format-badge");
        metaGrid.getChildren().clear();
        apercuHost.getChildren().clear();
        apercuHost.getStyleClass().remove("document-preview-ready");
        apercuHost.setAccessibleText("Aucun aperçu sélectionné");
        apercuNote.setText("");
        ouvrirButton.setDisable(true);
        telechargerButton.setDisable(true);
    }

    private void afficherProgression(String message) {
        ProgressIndicator indicateur = new ProgressIndicator();
        indicateur.setPrefSize(20, 20);
        indicateur.setMaxSize(20, 20);
        Label texte = new Label(message);
        texte.getStyleClass().add("text-body");
        texte.setWrapText(true);
        HBox boite = new HBox(10, indicateur, texte);
        boite.setAlignment(Pos.CENTER_LEFT);
        boite.getStyleClass().add("document-progress");
        boite.setAccessibleText(message);
        messageHost.getChildren().setAll(boite);
    }

    private void afficherSucces(String message, @Nullable Runnable action) {
        Banner banniere = new Banner(Banner.Variante.SUCCES, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().remove(banniere));
        if (action != null) {
            banniere.setAction("Ouvrir le fichier", action);
        }
        messageHost.getChildren().setAll(banniere);
    }

    private void afficherErreurGlobale(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().remove(banniere));
        messageHost.getChildren().setAll(banniere);
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur instanceof RegleMetierException && erreur.getMessage() != null) {
            return erreur.getMessage();
        }
        if (erreur == null) {
            return defaut;
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank() ? defaut : defaut + " " + message;
    }

    private static String normaliser(String valeur) {
        return DIACRITIQUES
                .matcher(Normalizer.normalize(valeur, Normalizer.Form.NFD))
                .replaceAll("")
                .toLowerCase(Locale.FRANCE);
    }

    private static String libelleFormat(TypeDocument type) {
        return type.estBulletin() ? "PDF" : "Excel";
    }

    private static Badge.Variante varianteBadge(String format) {
        return "PDF".equals(format) ? Badge.Variante.INFO : Badge.Variante.NEUTRE;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    private static final class DocumentCell extends TableCell<DocumentLigne, DocumentLigne> {

        @Override
        protected void updateItem(DocumentLigne item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            Label titre = new Label(item.titre());
            titre.getStyleClass().add("table-employe-nom");
            Label sousTitre = new Label(item.sousTitre());
            sousTitre.getStyleClass().add("table-employe-matricule");
            VBox contenu = new VBox(2, titre, sousTitre);
            contenu.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(contenu);
            setAccessibleText(
                    item.titre() + ", " + item.sousTitre() + ", " + item.type().libelle());
        }
    }
}

package cm.paie237.ui.controller;

import cm.paie237.application.dto.AlerteTableauBordDto;
import cm.paie237.application.dto.CyclePaieDto;
import cm.paie237.application.dto.EtapeCyclePaieDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.PointMasseSalarialeDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.application.dto.TableauBordDto;
import cm.paie237.application.service.PaieService;
import cm.paie237.application.service.TableauBordService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Route;
import cm.paie237.ui.component.AlertRow;
import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.MiniBarChart;
import cm.paie237.ui.component.MoneyCell;
import cm.paie237.ui.component.StatCard;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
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

/** Controleur du tableau de bord : KPI, graphique six mois, alertes et cycle de paie. */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class DashboardController {

    private static final int ALERTES_AFFICHEES = 3;
    private static final double LARGEUR_KPI_QUATRE_COLONNES = 1000;

    private final Session session;
    private final PeriodePaieDto periode;
    private final TableauBordService tableauBordService;
    private final PaieService paieService;
    private final Consumer<Route> navigateur;
    private final IntConsumer surNombreAlertes;
    private final Runnable surChargement;
    private final Runnable surSessionExpiree;

    @FXML
    private Label bonjourLabel;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private Button calculerButton;

    @FXML
    private Label blockersLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private VBox erreurBox;

    private boolean chargementEnCours;
    private boolean calculEnCours;
    private @Nullable String messageSucces;

    public DashboardController(
            Session session,
            PeriodePaieDto periode,
            TableauBordService tableauBordService,
            PaieService paieService,
            Consumer<Route> navigateur,
            IntConsumer surNombreAlertes,
            Runnable surChargement,
            Runnable surSessionExpiree) {
        this.session = session;
        this.periode = periode;
        this.tableauBordService = tableauBordService;
        this.paieService = paieService;
        this.navigateur = navigateur;
        this.surNombreAlertes = surNombreAlertes;
        this.surChargement = surChargement;
        this.surSessionExpiree = surSessionExpiree;
    }

    @FXML
    private void initialize() {
        bonjourLabel.setText("Bonjour " + prenom() + ",");
        sousTitreLabel.setText(
                "Voici l'essentiel de votre paie de " + periode.libelle().toLowerCase(Locale.FRANCE) + ".");
        chargerDonnees();
    }

    @FXML
    private void onCalculer() {
        if (chargementEnCours || calculEnCours) {
            return;
        }
        calculEnCours = true;
        messageSucces = null;
        calculerButton.setDisable(true);
        calculerButton.setText("Calcul en cours...");
        Long periodeId = periode.id();
        Task<ResultatCalculDto> tache = new Task<>() {
            @Override
            protected ResultatCalculDto call() {
                return paieService.calculerPeriode(periodeId, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            calculEnCours = false;
            ResultatCalculDto resultat = tache.getValue();
            messageSucces = resultat.etat().nombreBulletins() + " bulletins calculés · Net à payer "
                    + MoneyCell.formater(resultat.etat().totalNet()) + " FCFA · Coût employeur "
                    + MoneyCell.formater(resultat.etat().totalCoutEmployeur()) + " FCFA.";
            if (!resultat.avertissements().isEmpty()) {
                messageSucces += " " + resultat.avertissements().size() + " avertissement(s) à contrôler.";
            }
            chargerDonnees();
        });
        tache.setOnFailed(evenement -> {
            calculEnCours = false;
            calculerButton.setDisable(!periode.accepteCalcul());
            calculerButton.setText("Calculer la paie");
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherMessage(
                    Banner.Variante.DANGER,
                    "Le calcul n'a pas pu aboutir. "
                            + Objects.requireNonNullElse(erreur == null ? null : erreur.getMessage(), "Réessayez."));
        });
        demarrer(tache, "calcul-paie237");
    }

    private void chargerDonnees() {
        if (chargementEnCours) {
            return;
        }
        chargementEnCours = true;
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        Long periodeId = periode.id();
        Task<TableauBordDto> tache = new Task<>() {
            @Override
            protected TableauBordDto call() {
                return tableauBordService.charger(periodeId, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            chargementEnCours = false;
            afficher(tache.getValue());
        });
        tache.setOnFailed(evenement -> {
            chargementEnCours = false;
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherErreur(erreur);
        });
        demarrer(tache, "tableau-bord-paie237");
    }

    private void afficher(TableauBordDto donnees) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        contenuBox.getChildren().clear();
        contenuBox
                .getChildren()
                .addAll(construireKpis(donnees), construireLigneCentrale(donnees), construireCycle(donnees));
        mettreAJourBlocage(donnees);
        afficherMessages(donnees);
        surNombreAlertes.accept(donnees.alertes().size());
        surChargement.run();
    }

    private Node construireKpis(TableauBordDto donnees) {
        String suspendus = donnees.effectifSuspendu() == 1 ? "1 suspendu" : donnees.effectifSuspendu() + " suspendus";
        StatCard effectif = new StatCard("Effectif actif", String.valueOf(donnees.effectifActif()), null, suspendus);
        StatCard masse = montantCard(
                "Masse salariale brute",
                donnees,
                donnees.etat().totalBrut(),
                "Période " + donnees.periode().libelle());
        StatCard retenues =
                montantCard("Total des retenues", donnees, donnees.etat().totalRetenues(), "Cotisations et impôts");
        StatCard net = montantCard("Net à payer", donnees, donnees.etat().totalNet(), "Après retenues et avances");
        net.setAccent(true);

        List<StatCard> cartes = List.of(effectif, masse, retenues, net);
        GridPane grille = new GridPane();
        grille.setHgap(16);
        grille.setVgap(16);
        grille.setMaxWidth(Double.MAX_VALUE);
        for (StatCard carte : cartes) {
            carte.setMaxWidth(Double.MAX_VALUE);
            GridPane.setHgrow(carte, Priority.ALWAYS);
        }
        repartirKpis(grille, cartes, 4);
        int[] colonnes = {4};
        grille.widthProperty().addListener((observable, ancienne, nouvelle) -> {
            int souhaite = nouvelle.doubleValue() >= LARGEUR_KPI_QUATRE_COLONNES ? 4 : 2;
            if (souhaite != colonnes[0]) {
                colonnes[0] = souhaite;
                repartirKpis(grille, cartes, souhaite);
            }
        });
        return grille;
    }

    private static StatCard montantCard(
            String libelle, TableauBordDto donnees, java.math.BigDecimal montant, String indication) {
        if (!donnees.estCalculee()) {
            return new StatCard(
                    libelle,
                    "À calculer",
                    null,
                    "Aucun bulletin pour " + donnees.periode().libelle());
        }
        return new StatCard(libelle, MoneyCell.formater(montant), "FCFA", indication);
    }

    private static void repartirKpis(GridPane grille, List<StatCard> cartes, int colonnes) {
        grille.getColumnConstraints().clear();
        grille.getChildren().clear();
        for (int index = 0; index < colonnes; index++) {
            ColumnConstraints contrainte = new ColumnConstraints();
            contrainte.setPercentWidth(100.0 / colonnes);
            contrainte.setHgrow(Priority.ALWAYS);
            grille.getColumnConstraints().add(contrainte);
        }
        for (int index = 0; index < cartes.size(); index++) {
            grille.add(cartes.get(index), index % colonnes, index / colonnes);
        }
    }

    private Node construireLigneCentrale(TableauBordDto donnees) {
        VBox carteGraphique = construireCarteGraphique(donnees);
        VBox carteAlertes = construireCarteAlertes(donnees);
        HBox.setHgrow(carteGraphique, Priority.ALWAYS);
        carteAlertes.setMinWidth(320);
        carteAlertes.setPrefWidth(360);
        HBox ligne = new HBox(24, carteGraphique, carteAlertes);
        ligne.setAlignment(Pos.TOP_LEFT);
        return ligne;
    }

    private VBox construireCarteGraphique(TableauBordDto donnees) {
        VBox carte = new VBox(12);
        carte.getStyleClass().addAll("card", "chart-card");
        carte.setMaxWidth(Double.MAX_VALUE);

        Label titre = new Label("Évolution de la masse salariale");
        titre.getStyleClass().add("card-title");
        Label sousTitre = new Label(
                donnees.estCalculee()
                        ? "6 derniers mois · montants en FCFA"
                        : "Mois précédents · " + donnees.periode().libelle() + " : à calculer");
        sousTitre.getStyleClass().add("text-small");
        VBox entete = new VBox(2, titre, sousTitre);

        List<PointMasseSalarialeDto> points = donnees.pointsGraphique();
        boolean vide = points.isEmpty()
                || points.stream().allMatch(point -> point.totalBrut().signum() == 0);
        if (vide) {
            EmptyState etatVide = new EmptyState(
                    IconName.ETAT,
                    "Aucun bulletin calculé",
                    "Le graphique s'affichera après le premier calcul de paie de la période.");
            carte.getChildren().addAll(entete, etatVide);
            VBox.setVgrow(etatVide, Priority.ALWAYS);
            return carte;
        }

        MiniBarChart graphique = new MiniBarChart();
        graphique.setDonnees(points.stream()
                .map(point -> new MiniBarChart.Donnee(point.abrege(), point.totalBrut(), point.courante()))
                .toList());
        String premier = points.getFirst().libelle();
        String dernier = points.getLast().libelle();
        String resume = "Masse salariale de " + premier + " à " + dernier + " : de "
                + MoneyCell.formater(points.getFirst().totalBrut()) + " à "
                + MoneyCell.formater(points.getLast().totalBrut()) + " FCFA.";
        graphique.setResume(resume);
        carte.getChildren().addAll(entete, graphique);
        VBox.setVgrow(graphique, Priority.ALWAYS);
        return carte;
    }

    private VBox construireCarteAlertes(TableauBordDto donnees) {
        VBox carte = new VBox(8);
        carte.getStyleClass().addAll("card", "alerts-card");
        carte.setMaxWidth(Double.MAX_VALUE);

        Label titre = new Label("Alertes récentes");
        titre.getStyleClass().add("card-title");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        Badge compteur = donnees.alertes().isEmpty()
                ? new Badge("Aucune", Badge.Variante.NEUTRE)
                : new Badge(
                        donnees.alertes().size() + (donnees.alertes().size() == 1 ? " alerte" : " alertes"),
                        Badge.Variante.AVERTISSEMENT);
        HBox entete = new HBox(8, titre, espace, compteur);
        entete.setAlignment(Pos.CENTER_LEFT);
        carte.getChildren().add(entete);

        if (donnees.alertes().isEmpty()) {
            Label vide = new Label("Aucune alerte calculée pour cette période.");
            vide.getStyleClass().add("text-small");
            vide.setWrapText(true);
            carte.getChildren().add(vide);
            return carte;
        }

        for (AlerteTableauBordDto alerte :
                donnees.alertes().stream().limit(ALERTES_AFFICHEES).toList()) {
            AlertRow.Gravite gravite = alerte.gravite() == AlerteTableauBordDto.Gravite.DANGER
                    ? AlertRow.Gravite.DANGER
                    : AlertRow.Gravite.AVERTISSEMENT;
            carte.getChildren()
                    .add(new AlertRow(
                            gravite, alerte.titre(), alerte.description(), () -> navigateur.accept(Route.EMPLOYES)));
        }
        if (donnees.alertes().size() > ALERTES_AFFICHEES) {
            Button toutVoir = new Button("Tout voir →");
            toutVoir.getStyleClass().add("btn-link");
            toutVoir.setOnAction(evenement -> navigateur.accept(Route.EMPLOYES));
            carte.getChildren().add(toutVoir);
        }
        return carte;
    }

    private VBox construireCycle(TableauBordDto donnees) {
        VBox carte = new VBox(16);
        carte.getStyleClass().addAll("card", "cycle-card");
        carte.setMaxWidth(Double.MAX_VALUE);

        Label titre = new Label("Votre cycle de paie");
        titre.getStyleClass().add("card-title");
        Label sousTitre = new Label(donnees.cycle().periodeLibelle());
        sousTitre.getStyleClass().add("text-small");
        VBox textes = new VBox(2, titre, sousTitre);
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox entete = new HBox(12, textes, espace, badgeStatut(donnees.cycle()));
        entete.setAlignment(Pos.CENTER_LEFT);

        List<Route> routes = List.of(Route.ELEMENTS, Route.CALCUL, Route.FICHES);
        HBox etapes = new HBox(24);
        etapes.setAlignment(Pos.TOP_LEFT);
        List<EtapeCyclePaieDto> cycle = donnees.cycle().etapes();
        for (int index = 0; index < cycle.size(); index++) {
            EtapeCyclePaieDto etape = cycle.get(index);
            Route route = routes.get(index);
            VBox vue = construireEtape(index + 1, etape, route);
            HBox.setHgrow(vue, Priority.ALWAYS);
            vue.setMaxWidth(Double.MAX_VALUE);
            etapes.getChildren().add(vue);
        }
        carte.getChildren().addAll(entete, etapes);
        return carte;
    }

    private VBox construireEtape(int numero, EtapeCyclePaieDto etape, Route route) {
        Label pastille = new Label(String.valueOf(numero));
        pastille.getStyleClass().addAll("cycle-step-circle", classeEtape(etape.etat()));
        if (etape.etat() == EtapeCyclePaieDto.Etat.TERMINEE) {
            pastille.setText("✓");
        }
        Label titre = new Label(etape.titre());
        titre.getStyleClass().add("cycle-step-title");
        Label sousTitre = new Label(etape.sousTitre());
        sousTitre.getStyleClass().add("cycle-step-subtitle");
        VBox textes = new VBox(2, titre, sousTitre);
        HBox entete = new HBox(12, pastille, textes);
        entete.setAlignment(Pos.CENTER_LEFT);
        Button action = new Button("Ouvrir →");
        action.getStyleClass().add("btn-link");
        action.setOnAction(evenement -> navigateur.accept(route));
        VBox vue = new VBox(10, entete, action);
        vue.getStyleClass().add("cycle-step");
        return vue;
    }

    private void mettreAJourBlocage(TableauBordDto donnees) {
        long sansContrat = donnees.alertes().stream()
                .filter(alerte -> alerte.type() == AlerteTableauBordDto.Type.SANS_CONTRAT_ACTIF)
                .count();
        blockersLabel.getStyleClass().removeAll("muted", "warning-text", "danger-text");
        if (!donnees.periode().accepteCalcul()) {
            blockersLabel.setText("Période " + libelleStatut(donnees.periode().statut()) + " : le calcul est fermé.");
            blockersLabel.getStyleClass().add("warning-text");
            calculerButton.setDisable(true);
        } else if (donnees.effectifActif() == 0) {
            blockersLabel.setText("Aucun employé actif : le calcul est impossible.");
            blockersLabel.getStyleClass().add("danger-text");
            calculerButton.setDisable(true);
        } else if (donnees.calculBloque()) {
            blockersLabel.setText("Calcul bloqué : " + sansContrat + " employé(s) sans contrat en vigueur.");
            blockersLabel.getStyleClass().add("danger-text");
            calculerButton.setDisable(true);
        } else if (!donnees.alertes().isEmpty()) {
            blockersLabel.setText(donnees.alertes().size() + " alerte(s) à contrôler avant le calcul.");
            blockersLabel.getStyleClass().add("warning-text");
            calculerButton.setDisable(false);
        } else {
            blockersLabel.setText("Aucune alerte bloquante.");
            blockersLabel.getStyleClass().add("muted");
            calculerButton.setDisable(false);
        }
        calculerButton.setText("Calculer la paie");
    }

    private void afficherMessages(TableauBordDto donnees) {
        messageHost.getChildren().clear();
        if (messageSucces != null) {
            afficherMessage(Banner.Variante.SUCCES, messageSucces);
        } else if (donnees.calculBloque()) {
            Banner avertissement = new Banner(
                    Banner.Variante.AVERTISSEMENT,
                    "Des employés actifs n'ont aucun contrat en vigueur : le calcul est bloqué jusqu'à régularisation.");
            avertissement.setFermable(false);
            avertissement.setAction("Consulter les alertes", () -> navigateur.accept(Route.EMPLOYES));
            messageHost.getChildren().add(avertissement);
        }
    }

    private void afficherMessage(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        messageHost.getChildren().setAll(banniere);
    }

    private void afficherErreur(@Nullable Throwable erreur) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        calculerButton.setDisable(true);
        String detail = erreur == null ? "" : " " + Objects.requireNonNullElse(erreur.getMessage(), "");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Tableau de bord indisponible",
                "Les données de la période n'ont pas pu être chargées." + detail);
        etat.ajouterAction("Réessayer", this::chargerDonnees);
        erreurBox.getChildren().setAll(etat);
    }

    private String prenom() {
        String nomComplet = session.nomComplet().trim();
        int espace = nomComplet.indexOf(' ');
        return espace > 0 ? nomComplet.substring(0, espace) : nomComplet;
    }

    private static Badge badgeStatut(CyclePaieDto cycle) {
        String libelle = libelleStatut(cycle.statut());
        Badge.Variante variante = switch (cycle.statut()) {
            case BROUILLON -> Badge.Variante.AVERTISSEMENT;
            case CALCULEE -> Badge.Variante.INFO;
            case VALIDEE -> Badge.Variante.SUCCES;
            case CLOTUREE -> Badge.Variante.NEUTRE;
        };
        return new Badge(libelle, variante);
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "Brouillon";
            case CALCULEE -> "Calculé";
            case VALIDEE -> "Validé";
            case CLOTUREE -> "Clôturé";
        };
    }

    private static String classeEtape(EtapeCyclePaieDto.Etat etat) {
        return switch (etat) {
            case TERMINEE -> "cycle-step-circle-terminee";
            case EN_COURS -> "cycle-step-circle-en-cours";
            case A_VENIR -> "cycle-step-circle-a-venir";
        };
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }
}

package cm.paie237.ui.controller;

import cm.paie237.application.dto.ControleCalculDto;
import cm.paie237.application.dto.DiagnosticCalculDto;
import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.application.dto.VariancePaieDto;
import cm.paie237.application.service.ControlePaieService;
import cm.paie237.application.service.EtatPaieService;
import cm.paie237.application.service.PaieService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Route;
import cm.paie237.ui.component.AlertRow;
import cm.paie237.ui.component.ApprovalReceipt;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.MoneyCell;
import cm.paie237.ui.component.StatCard;
import cm.paie237.ui.component.Stepper;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * Ecran Calcul de la paie : controles, calcul en arriere-plan, resultat et recu.
 *
 * <p>Le controleur ne lit que les services applicatifs et les DTO. Le calcul tourne
 * dans un {@link Task} et signale sa progression ; l'annulation est cooperative et
 * laisse les bulletins et le statut inchanges. Aucun montant n'est code en dur.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class CalculController {

    private static final double LARGEUR_BARRE_MAX = 320;
    private static final double LARGEUR_KPI_QUATRE_COLONNES = 1000;

    private final Session session;
    private final ControlePaieService controlePaieService;
    private final PaieService paieService;
    private final EtatPaieService etatPaieService;
    private final Consumer<Route> navigateur;
    private final Consumer<PeriodePaieDto> surPeriodeMiseAJour;
    private final Runnable surSessionExpiree;

    private PeriodePaieDto periode;
    private @Nullable Task<ResultatCalculDto> tacheCalcul;
    private @Nullable ControleCalculDto dernierControle;
    private @Nullable String messageSucces;
    private @Nullable String messageTransitoire;
    private @Nullable List<StatCard> kpiCards;
    private int kpiColonnes;
    private boolean chargementEnCours;
    private boolean calculEnCours;

    @FXML
    private VBox racine;

    @FXML
    private Label titreLabel;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private Label statutBadge;

    @FXML
    private VBox stepperHost;

    @FXML
    private Label stepperAideLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private VBox preparationBox;

    @FXML
    private VBox controlesHost;

    @FXML
    private VBox syntheseHost;

    @FXML
    private Button lancerButton;

    @FXML
    private Label lancerAideLabel;

    @FXML
    private VBox avertissementsHost;

    @FXML
    private VBox progressionBox;

    @FXML
    private Label progressionLabel;

    @FXML
    private ProgressBar progressBar;

    @FXML
    private Button annulerButton;

    @FXML
    private VBox resultatBox;

    @FXML
    private VBox resultatMessageHost;

    @FXML
    private Label resultatTitreLabel;

    @FXML
    private Label resultatSousTitreLabel;

    @FXML
    private Label lectureSeuleBadge;

    @FXML
    private VBox kpisHost;

    @FXML
    private VBox repartitionHost;

    @FXML
    private VBox receiptHost;

    @FXML
    private VBox varianceHost;

    @FXML
    private VBox resultatActionsHost;

    @FXML
    private VBox erreurBox;

    private Stepper stepper;

    public CalculController(
            Session session,
            PeriodePaieDto periode,
            ControlePaieService controlePaieService,
            PaieService paieService,
            EtatPaieService etatPaieService,
            Consumer<Route> navigateur,
            Consumer<PeriodePaieDto> surPeriodeMiseAJour,
            Runnable surSessionExpiree) {
        this.session = session;
        this.periode = periode;
        this.controlePaieService = controlePaieService;
        this.paieService = paieService;
        this.etatPaieService = etatPaieService;
        this.navigateur = navigateur;
        this.surPeriodeMiseAJour = surPeriodeMiseAJour;
        this.surSessionExpiree = surSessionExpiree;
    }

    @FXML
    private void initialize() {
        titreLabel.setText("Préparez votre paie de " + periode.libelle());
        sousTitreLabel.setText("Contrôlez les dossiers, lancez le calcul puis validez la paie.");
        construireStepper();
        kpisHost.widthProperty().addListener((observable, ancienne, nouvelle) -> afficherKpisSelonLargeur());
        lancerButton.setGraphic(new Icon(IconName.CALCUL, 16));
        racine.addEventFilter(KeyEvent.KEY_PRESSED, evenement -> {
            if (evenement.isControlDown() && evenement.getCode() == KeyCode.ENTER) {
                onCalculer();
                evenement.consume();
            }
        });
        charger();
    }

    private void construireStepper() {
        stepper = new Stepper(List.of(
                new Stepper.Etape("Préparation", "Vérifier les dossiers"),
                new Stepper.Etape("Calcul", "Générer les bulletins"),
                new Stepper.Etape("Validation", "Contrôler et approuver")));
        stepper.setSelectionnable(false);
        stepper.setEtapeMaxAccessible(2);
        stepperHost.getChildren().setAll(stepper);
        mettreAJourEtape();
    }

    private void mettreAJourEtape() {
        int etape = etapeStepper(periode.statut(), calculEnCours);
        stepper.setEtapeCourante(etape);
        if (calculEnCours) {
            stepperAideLabel.setText("Étape 2 sur 3 — calcul des bulletins en cours.");
            return;
        }
        stepperAideLabel.setText(
                switch (periode.statut()) {
                    case BROUILLON -> "Étape 1 sur 3 — contrôlez les dossiers avant de lancer le calcul.";
                    case CALCULEE -> "Étape 3 sur 3 — vérifiez le résultat, les écarts puis validez.";
                    case VALIDEE -> "Période validée : la paie est en lecture seule.";
                    case CLOTUREE -> "Période clôturée : la paie est en lecture seule et ne peut plus être rouverte.";
                });
    }

    /**
     * Indice de l'etape du stepper selon l'etat du calcul.
     *
     * @param statut statut de la periode
     * @param calculEnCours vrai pendant le calcul
     * @return 0 preparation, 1 calcul, 2 validation
     */
    static int etapeStepper(StatutPeriode statut, boolean calculEnCours) {
        if (calculEnCours) {
            return 1;
        }
        return switch (statut) {
            case BROUILLON -> 0;
            case CALCULEE, VALIDEE, CLOTUREE -> 2;
        };
    }

    @FXML
    private void onCalculer() {
        if (chargementEnCours || calculEnCours) {
            return;
        }
        ControleCalculDto controle = dernierControle;
        if (controle != null && !controle.calculable()) {
            afficherBanner(Banner.Variante.DANGER, "Le calcul est bloqué : " + premierBlocage(controle) + ".");
            return;
        }
        demarrerCalcul();
    }

    private void demarrerCalcul() {
        calculEnCours = true;
        messageSucces = null;
        afficherProgression();
        long periodeId = periode.id();
        Task<ResultatCalculDto> tache = new Task<>() {
            @Override
            protected ResultatCalculDto call() {
                return paieService.calculerPeriode(
                        periodeId,
                        session,
                        progression -> {
                            if (progression.total() > 0) {
                                updateProgress(progression.traites(), progression.total());
                                updateMessage(progression.etape() + " — " + progression.traites() + " sur "
                                        + progression.total());
                            } else {
                                updateProgress(-1, 1);
                                updateMessage(progression.etape() + "…");
                            }
                        },
                        this::isCancelled);
            }
        };
        tacheCalcul = tache;
        progressBar.progressProperty().bind(tache.progressProperty());
        progressionLabel.textProperty().bind(tache.messageProperty());
        tache.setOnSucceeded(evenement -> {
            calculEnCours = false;
            detacherProgression();
            ResultatCalculDto resultat = tache.getValue();
            messageSucces = resultat.etat().nombreBulletins() + " bulletins calculés · Net à payer "
                    + MoneyCell.formater(resultat.etat().totalNet()) + " FCFA · Coût employeur "
                    + MoneyCell.formater(resultat.etat().totalCoutEmployeur()) + " FCFA.";
            if (!resultat.avertissements().isEmpty()) {
                messageSucces += " " + resultat.avertissements().size() + " avertissement(s) à contrôler.";
            }
            charger();
        });
        tache.setOnFailed(evenement -> {
            calculEnCours = false;
            detacherProgression();
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            if (tache.isCancelled() || erreur instanceof CancellationException) {
                afficherCalculAnnule();
                return;
            }
            afficherErreurCalcul(messageErreur(erreur, "Le calcul n'a pas pu aboutir. Réessayez."));
        });
        tache.setOnCancelled(evenement -> {
            calculEnCours = false;
            detacherProgression();
            afficherCalculAnnule();
        });
        demarrer(tache, "calcul-paie237");
    }

    @FXML
    private void onAnnulerCalcul() {
        Task<ResultatCalculDto> tache = tacheCalcul;
        if (tache == null || !calculEnCours) {
            return;
        }
        annulerButton.setDisable(true);
        annulerButton.setText("Annulation…");
        tache.cancel();
    }

    private void afficherProgression() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        preparationBox.setVisible(false);
        preparationBox.setManaged(false);
        resultatBox.setVisible(false);
        resultatBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        progressionBox.setVisible(true);
        progressionBox.setManaged(true);
        annulerButton.setDisable(false);
        annulerButton.setText("Annuler le calcul");
        progressionLabel.textProperty().unbind();
        progressionLabel.setText("Préparation du calcul…");
        progressBar.progressProperty().unbind();
        progressBar.setProgress(-1);
        mettreAJourEtape();
    }

    private void detacherProgression() {
        progressionLabel.textProperty().unbind();
        progressBar.progressProperty().unbind();
        progressionBox.setVisible(false);
        progressionBox.setManaged(false);
        progressBar.setProgress(0);
    }

    private void afficherCalculAnnule() {
        messageSucces = null;
        afficherErreurCalcul("Calcul annulé. Les bulletins et le statut de la période n'ont pas été modifiés.");
    }

    private void afficherErreurCalcul(String message) {
        messageTransitoire = message;
        charger();
    }

    private void charger() {
        if (chargementEnCours || calculEnCours) {
            return;
        }
        chargementEnCours = true;
        afficherChargement();
        long periodeId = periode.id();
        Task<DonneesCalcul> tache = new Task<>() {
            @Override
            protected DonneesCalcul call() {
                ControleCalculDto controle = controlePaieService.controler(periodeId, session);
                EtatPaieVueDto vue = etatPaieService.etat(periodeId, session);
                RecuValidationDto recu = etatPaieService.recuValidation(periodeId, session);
                return new DonneesCalcul(controle, vue, recu);
            }
        };
        tache.setOnSucceeded(evenement -> {
            chargementEnCours = false;
            DonneesCalcul donnees = tache.getValue();
            periode = donnees.controle().periode();
            surPeriodeMiseAJour.accept(periode);
            afficher(donnees);
        });
        tache.setOnFailed(evenement -> {
            chargementEnCours = false;
            afficherErreur(tache.getException());
        });
        demarrer(tache, "etat-calcul-paie237");
    }

    private void afficher(DonneesCalcul donnees) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        dernierControle = donnees.controle();
        mettreAJourBadge();
        mettreAJourEtape();
        if (periode.statut() != StatutPeriode.BROUILLON && donnees.vue().calculee()) {
            afficherResultat(donnees);
        } else {
            afficherPreparation(donnees.controle());
        }
    }

    private void afficherPreparation(ControleCalculDto controle) {
        resultatBox.setVisible(false);
        resultatBox.setManaged(false);
        preparationBox.setVisible(true);
        preparationBox.setManaged(true);
        progressionBox.setVisible(false);
        progressionBox.setManaged(false);
        construireControles(controle);
        construireSynthese(controle);
        afficherAvertissements(controle);
        lancerButton.setDisable(!controle.calculable());
        lancerButton.setText(controle.dejaCalculee() ? "Recalculer la paie →" : "Lancer le calcul →");
        String aide = aideCalcul(controle);
        lancerAideLabel.setText(aide);
        lancerButton.setAccessibleHelp(controle.calculable() ? null : aide);
        Tooltip.install(lancerButton, new Tooltip(aide));
        afficherMessagesPreparation(controle);
    }

    private void construireControles(ControleCalculDto controle) {
        controlesHost.getChildren().clear();
        boolean employesOk = controle.employesActifs() > 0;
        boolean contratsOk = controle.employesEligibles() == controle.employesActifs();
        controlesHost
                .getChildren()
                .add(ligneCheck(
                        employesOk && contratsOk ? IconName.COCHE_CERCLE : IconName.ALERTE_CERCLE,
                        employesOk && contratsOk ? "success" : "danger",
                        "Employés à traiter",
                        controle.employesActifs() + " actifs · " + controle.employesEligibles()
                                + " éligibles au "
                                + periode.dateFin()
                                        .format(java.time.format.DateTimeFormatter.ofPattern(
                                                "dd/MM/yyyy", Locale.FRANCE)),
                        null));
        String elements = controle.elementsSaisis() == 0
                ? "Aucun élément variable saisi pour cette période."
                : controle.elementsSaisis() + " élément(s) pour " + controle.employesAvecElements() + " employé(s).";
        controlesHost.getChildren().add(ligneCheck(IconName.ELEMENTS, "info", "Éléments variables", elements, null));
        controlesHost
                .getChildren()
                .add(ligneCheck(
                        controle.referentielDisponible() ? IconName.COCHE_CERCLE : IconName.ALERTE_CERCLE,
                        controle.referentielDisponible() ? "success" : "danger",
                        "Paramètres de paie",
                        controle.referentielDisponible()
                                ? "Référentiel chargé pour la fin de période."
                                : "Référentiel indisponible : le calcul est bloqué.",
                        null));
        int alertes = controle.avertissements().size();
        Button consulter = new Button("Consulter les alertes →");
        consulter.getStyleClass().add("btn-link");
        consulter.setOnAction(evenement -> navigateur.accept(Route.EMPLOYES));
        controlesHost
                .getChildren()
                .add(ligneCheck(
                        alertes == 0 ? IconName.COCHE_CERCLE : IconName.ALERTE_TRIANGLE,
                        alertes == 0 ? "success" : "warning",
                        "Alertes",
                        alertes == 0 ? "Aucune alerte à contrôler." : alertes + " avertissement(s) à contrôler.",
                        alertes == 0 ? null : consulter));
    }

    private void construireSynthese(ControleCalculDto controle) {
        syntheseHost.getChildren().clear();
        Label eyebrow = new Label("LA PAIE DU MOIS");
        eyebrow.getStyleClass().add("card-navy-label");
        Label effectif = new Label(String.valueOf(controle.employesEligibles()));
        effectif.getStyleClass().add("card-navy-value");
        Label effectifTexte = new Label(controle.employesEligibles() == 1 ? "employé éligible" : "employés éligibles");
        effectifTexte.getStyleClass().add("card-navy-text");
        Label elements = new Label(controle.elementsSaisis() + " élément(s) · FCFA (XAF)");
        elements.getStyleClass().add("card-navy-hint");
        syntheseHost.getChildren().addAll(eyebrow, effectif, effectifTexte, elements);

        if (controle.blocages().isEmpty()) {
            Label ok = new Label("Aucun blocage détecté. Le calcul peut démarrer.");
            ok.getStyleClass().add("card-navy-ok");
            ok.setWrapText(true);
            syntheseHost.getChildren().add(ok);
        } else {
            for (DiagnosticCalculDto blocage : controle.blocages()) {
                Label titre = new Label(blocage.titre());
                titre.getStyleClass().add("card-navy-alert-title");
                Label detail = new Label(blocage.detail());
                detail.getStyleClass().add("card-navy-alert-text");
                detail.setWrapText(true);
                Button corriger = new Button("Corriger →");
                corriger.getStyleClass().addAll("btn-link", "card-navy-link");
                corriger.setOnAction(evenement -> navigateur.accept(Route.EMPLOYES));
                VBox diagnostic = new VBox(3, titre, detail, corriger);
                diagnostic.getStyleClass().add("card-navy-alert");
                syntheseHost.getChildren().add(diagnostic);
            }
        }
    }

    private void afficherAvertissements(ControleCalculDto controle) {
        avertissementsHost.getChildren().clear();
        if (controle.avertissements().isEmpty()) {
            return;
        }
        Label titre = new Label("Avertissements — ils ne bloquent pas le calcul");
        titre.getStyleClass().add("card-title");
        avertissementsHost.getChildren().add(titre);
        for (DiagnosticCalculDto avertissement : controle.avertissements()) {
            avertissementsHost
                    .getChildren()
                    .add(new AlertRow(
                            AlertRow.Gravite.AVERTISSEMENT,
                            avertissement.titre(),
                            avertissement.detail(),
                            () -> navigateur.accept(Route.EMPLOYES)));
        }
    }

    private void afficherResultat(DonneesCalcul donnees) {
        preparationBox.setVisible(false);
        preparationBox.setManaged(false);
        progressionBox.setVisible(false);
        progressionBox.setManaged(false);
        resultatBox.setVisible(true);
        resultatBox.setManaged(true);
        messageHost.getChildren().clear();
        resultatMessageHost.getChildren().clear();
        boolean lectureSeule = donnees.vue().lectureSeule();
        lectureSeuleBadge.setVisible(lectureSeule);
        lectureSeuleBadge.setManaged(lectureSeule);
        resultatTitreLabel.setText(
                switch (periode.statut()) {
                    case BROUILLON, CALCULEE -> "Le calcul de la paie est terminé";
                    case VALIDEE -> "La paie est validée";
                    case CLOTUREE -> "La paie est clôturée";
                });
        resultatSousTitreLabel.setText(
                donnees.vue().lignes().size() + " bulletins figés · " + periode.libelle() + " · montants en FCFA");
        afficherMessagesResultat(donnees);
        construireKpis(donnees.vue());
        construireRepartition(donnees.vue());
        construireRecu(donnees.recu());
        construireVariance(donnees.vue());
        construireActionsResultat(donnees);
    }

    private void afficherMessagesResultat(DonneesCalcul donnees) {
        if (messageTransitoire != null) {
            afficherResultatBanner(Banner.Variante.INFO, messageTransitoire);
            messageTransitoire = null;
            return;
        }
        if (messageSucces != null) {
            afficherResultatBanner(Banner.Variante.SUCCES, messageSucces);
            return;
        }
        if (donnees.vue().lectureSeule()) {
            afficherResultatBanner(
                    Banner.Variante.INFO,
                    "Période " + libelleStatut(periode.statut())
                            + " : la paie est en lecture seule. Aucune réouverture n'est disponible dans cette version.");
        } else if (!donnees.controle().avertissements().isEmpty()) {
            afficherResultatBanner(
                    Banner.Variante.AVERTISSEMENT,
                    donnees.controle().avertissements().size()
                            + " avertissement(s) restent à contrôler avant la validation.");
        } else {
            afficherResultatBanner(
                    Banner.Variante.SUCCES, "Le calcul est terminé. Contrôlez les écarts puis validez la paie.");
        }
    }

    private void afficherResultatBanner(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> resultatMessageHost.getChildren().clear());
        resultatMessageHost.getChildren().setAll(banniere);
    }

    private void construireKpis(EtatPaieVueDto vue) {
        List<StatCard> cartes = List.of(
                new StatCard(
                        "Masse salariale brute", MoneyCell.formater(vue.totaux().totalBrut()), "FCFA", "Brut figé"),
                new StatCard(
                        "Total des retenues",
                        MoneyCell.formater(vue.totaux().totalRetenues()),
                        "FCFA",
                        "Cotisations et impôts"),
                new StatCard(
                        "Net à payer",
                        MoneyCell.formater(vue.totaux().totalNet()),
                        "FCFA",
                        "Après retenues et avances"),
                new StatCard(
                        "Coût employeur",
                        MoneyCell.formater(vue.totaux().totalCoutEmployeur()),
                        "FCFA",
                        "Brut et cotisations patronales"));
        cartes.getLast().setAccent(true);
        kpiCards = List.copyOf(cartes);
        afficherKpisSelonLargeur();
    }

    private void afficherKpisSelonLargeur() {
        List<StatCard> cartes = kpiCards;
        if (cartes == null) {
            return;
        }
        int colonnes = colonnesKpi(kpisHost.getWidth());
        if (colonnes == kpiColonnes && !kpisHost.getChildren().isEmpty()) {
            return;
        }
        kpiColonnes = colonnes;
        kpisHost.getChildren().setAll(repartirKpis(cartes, colonnes));
    }

    /**
     * Nombre de colonnes KPI selon la largeur utile du contenu.
     *
     * @param largeur largeur disponible en pixels
     * @return 4 colonnes au-dessus du seuil, 2 sinon
     */
    static int colonnesKpi(double largeur) {
        return largeur >= LARGEUR_KPI_QUATRE_COLONNES ? 4 : 2;
    }

    private static VBox repartirKpis(List<StatCard> cartes, int colonnes) {
        VBox grille = new VBox(16);
        grille.setMaxWidth(Double.MAX_VALUE);
        for (int debut = 0; debut < cartes.size(); debut += colonnes) {
            HBox ligne = new HBox(16);
            ligne.setMaxWidth(Double.MAX_VALUE);
            for (int index = debut; index < Math.min(debut + colonnes, cartes.size()); index++) {
                StatCard carte = cartes.get(index);
                carte.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(carte, Priority.ALWAYS);
                ligne.getChildren().add(carte);
            }
            grille.getChildren().add(ligne);
        }
        return grille;
    }

    private void construireRepartition(EtatPaieVueDto vue) {
        repartitionHost.getChildren().clear();
        Label titre = new Label("Répartition des montants");
        titre.getStyleClass().add("card-title");
        Label sousTitre = new Label("Lecture proportionnelle des montants figés.");
        sousTitre.getStyleClass().add("text-small");
        repartitionHost.getChildren().addAll(titre, sousTitre);

        BigDecimal maximum = vue.totaux().totalCoutEmployeur();
        if (maximum.signum() <= 0) {
            return;
        }
        ajouterBarre("Brut", vue.totaux().totalBrut(), maximum, "bar-brut");
        ajouterBarre("Retenues", vue.totaux().totalRetenues(), maximum, "bar-retenues");
        ajouterBarre("Net à payer", vue.totaux().totalNet(), maximum, "bar-net");
        ajouterBarre("Coût employeur", vue.totaux().totalCoutEmployeur(), maximum, "bar-cout");
    }

    private void ajouterBarre(String libelle, BigDecimal montant, BigDecimal maximum, String classe) {
        Label valeur = new Label(MoneyCell.formater(montant) + " FCFA");
        valeur.getStyleClass().add("text-strong");
        Label nom = new Label(libelle);
        nom.getStyleClass().add("text-small");
        Region barre = new Region();
        barre.getStyleClass().addAll("repartition-bar", classe);
        double ratio = montant.doubleValue() / maximum.doubleValue();
        barre.setPrefWidth(Math.max(8, LARGEUR_BARRE_MAX * ratio));
        barre.setMinWidth(Math.max(8, LARGEUR_BARRE_MAX * ratio));
        barre.setMaxWidth(Math.max(8, LARGEUR_BARRE_MAX * ratio));
        barre.setAccessibleText(libelle + " : " + MoneyCell.formater(montant) + " FCFA");
        HBox ligne = new HBox(12, nom, barre, new Region(), valeur);
        HBox.setHgrow(ligne.getChildren().get(2), Priority.ALWAYS);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("repartition-row");
        repartitionHost.getChildren().add(ligne);
    }

    private void construireRecu(RecuValidationDto recu) {
        receiptHost.getChildren().clear();
        Label titre = new Label("Reçu d'approbation");
        titre.getStyleClass().add("card-title");
        receiptHost.getChildren().addAll(titre, new ApprovalReceipt(recu));
    }

    private void construireVariance(EtatPaieVueDto vue) {
        varianceHost.getChildren().clear();
        if (vue.periodePrecedente() == null) {
            varianceHost.setVisible(false);
            varianceHost.setManaged(false);
            return;
        }
        varianceHost.setVisible(true);
        varianceHost.setManaged(true);
        Label titre = new Label("Variance vs " + vue.periodePrecedente().libelle());
        titre.getStyleClass().add("card-title");
        String resume = vue.variances().isEmpty()
                ? "Aucun écart significatif avec la période précédente."
                : vue.variances().size() + " écart(s) · " + vue.variancesNonRevues() + " non revu(s).";
        Label sousTitre = new Label(resume);
        sousTitre.getStyleClass().add("text-small");
        sousTitre.setWrapText(true);
        varianceHost.getChildren().addAll(titre, sousTitre);
        if (vue.variances().isEmpty()) {
            return;
        }
        List<VariancePaieDto> top = vue.variances().stream()
                .sorted(Comparator.comparing(VariancePaieDto::ecartNetAbsolu).reversed())
                .limit(3)
                .toList();
        for (VariancePaieDto variance : top) {
            Label nom = new Label(variance.nomComplet() + " · " + variance.matricule());
            nom.getStyleClass().add("text-strong");
            Label ecart = new Label(
                    (variance.ecartNet().signum() > 0 ? "+" : "") + MoneyCell.formater(variance.ecartNet()) + " FCFA");
            ecart.getStyleClass().add(variance.ecartNet().signum() >= 0 ? "variance-up" : "variance-down");
            Label explication = new Label(variance.explication());
            explication.getStyleClass().add("text-small");
            explication.setWrapText(true);
            VBox texte = new VBox(2, nom, explication);
            HBox.setHgrow(texte, Priority.ALWAYS);
            HBox ligne = new HBox(12, texte, ecart);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("variance-compact-row");
            varianceHost.getChildren().add(ligne);
        }
        Button examiner = new Button("Examiner dans l'état des paies →");
        examiner.getStyleClass().add("btn-link");
        examiner.setOnAction(evenement -> navigateur.accept(Route.ETAT));
        varianceHost.getChildren().add(examiner);
    }

    private void construireActionsResultat(DonneesCalcul donnees) {
        resultatActionsHost.getChildren().clear();
        Button etat = boutonSecondaire("Consulter l'état des paies");
        etat.setOnAction(evenement -> navigateur.accept(Route.ETAT));
        if (donnees.vue().lectureSeule()) {
            Label lecture = new Label("Les bulletins sont figés. Aucune correction de période n'est proposée.");
            lecture.getStyleClass().add("text-small");
            lecture.setWrapText(true);
            Button fiches = boutonSecondaire("Éditer les fiches");
            fiches.setDisable(true);
            String raison = "L'écran Fiches de paie sera livré avec l'export documentaire (#32).";
            fiches.setAccessibleHelp(raison);
            Tooltip.install(fiches, new Tooltip(raison));
            HBox actions = new HBox(12, etat, fiches);
            actions.setAlignment(Pos.CENTER_LEFT);
            resultatActionsHost.getChildren().addAll(lecture, actions);
            return;
        }
        Button recalculer = boutonSecondaire("Recalculer");
        recalculer.setOnAction(evenement -> onCalculer());
        Button valider = boutonPrimaire("Valider la paie");
        valider.setOnAction(evenement -> navigateur.accept(Route.ETAT));
        HBox actions = new HBox(12, recalculer, etat);
        if (donnees.recu().administrateur()) {
            actions.getChildren().add(valider);
        } else {
            Label permission = new Label("La validation est réservée aux administrateurs.");
            permission.getStyleClass().add("text-small");
            permission.setWrapText(true);
            resultatActionsHost.getChildren().add(permission);
        }
        if (!donnees.controle().avertissements().isEmpty()) {
            Button alertes = boutonSecondaire("Consulter les alertes");
            alertes.setOnAction(evenement -> navigateur.accept(Route.EMPLOYES));
            actions.getChildren().add(alertes);
        }
        actions.setAlignment(Pos.CENTER_LEFT);
        resultatActionsHost.getChildren().add(actions);
    }

    @FXML
    private void onRetourElements() {
        navigateur.accept(Route.ELEMENTS);
    }

    private void afficherMessagesPreparation(ControleCalculDto controle) {
        messageHost.getChildren().clear();
        if (messageTransitoire != null) {
            afficherBanner(Banner.Variante.INFO, messageTransitoire);
            messageTransitoire = null;
            return;
        }
        if (messageSucces != null) {
            afficherBanner(Banner.Variante.SUCCES, messageSucces);
            return;
        }
        if (!controle.blocages().isEmpty()) {
            afficherBanner(
                    Banner.Variante.DANGER,
                    "Calcul bloqué : " + controle.blocages().size() + " problème(s) à corriger avant de lancer.");
        } else if (!controle.avertissements().isEmpty()) {
            afficherBanner(
                    Banner.Variante.AVERTISSEMENT,
                    controle.avertissements().size() + " avertissement(s) à contrôler. Ils ne bloquent pas le calcul.");
        }
    }

    private void afficherBanner(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        mettreAJourBadge();
    }

    private void afficherErreur(@Nullable Throwable erreur) {
        if (erreur instanceof AccesRefuseException) {
            surSessionExpiree.run();
            return;
        }
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        String detail = erreur == null ? "" : " " + Objects.requireNonNullElse(erreur.getMessage(), "");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Calcul indisponible",
                "Les contrôles de la période n'ont pas pu être chargés." + detail);
        etat.ajouterAction("Réessayer", this::charger);
        erreurBox.getChildren().setAll(etat);
    }

    private void mettreAJourBadge() {
        statutBadge.getStyleClass().removeAll("badge-warning", "badge-info", "badge-success", "badge-neutral");
        statutBadge.setText(
                switch (periode.statut()) {
                    case BROUILLON -> "À CALCULER";
                    case CALCULEE -> "CALCULÉ";
                    case VALIDEE -> "VALIDÉ";
                    case CLOTUREE -> "CLÔTURÉ";
                });
        statutBadge
                .getStyleClass()
                .add(
                        switch (periode.statut()) {
                            case BROUILLON -> "badge-warning";
                            case CALCULEE -> "badge-info";
                            case VALIDEE -> "badge-success";
                            case CLOTUREE -> "badge-neutral";
                        });
    }

    private static HBox ligneCheck(
            IconName icone, String variante, String titre, String detail, @Nullable Node action) {
        StackPane pastille = new StackPane(new Icon(icone, 18));
        pastille.getStyleClass().addAll("check-icon", "check-icon-" + variante);
        pastille.setMinSize(32, 32);
        pastille.setPrefSize(32, 32);
        pastille.setMaxSize(32, 32);
        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("check-title");
        Label detailLabel = new Label(detail);
        detailLabel.getStyleClass().add("check-detail");
        detailLabel.setWrapText(true);
        VBox textes = new VBox(2, titreLabel, detailLabel);
        HBox.setHgrow(textes, Priority.ALWAYS);
        HBox ligne = new HBox(12, pastille, textes);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("check-row");
        if (action != null) {
            ligne.getChildren().add(action);
        }
        return ligne;
    }

    private static String aideCalcul(ControleCalculDto controle) {
        if (!controle.periode().accepteCalcul()) {
            return "La période est fermée : le calcul et le recalcul sont désactivés.";
        }
        if (controle.employesActifs() == 0) {
            return "Aucun employé actif : créez ou réactivez une fiche avant de calculer.";
        }
        if (!controle.blocages().isEmpty()) {
            return premierBlocage(controle);
        }
        if (controle.dejaCalculee()) {
            return "Le recalcul remplacera les bulletins de la période par de nouveaux bulletins figés.";
        }
        return "Le calcul générera un bulletin figé par employé éligible. Les avertissements ne bloquent pas.";
    }

    private static String premierBlocage(ControleCalculDto controle) {
        return controle.blocages().isEmpty()
                ? "aucun employé éligible"
                : controle.blocages().getFirst().detail();
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur == null) {
            return defaut;
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank() ? defaut : message;
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "brouillon";
            case CALCULEE -> "calculée";
            case VALIDEE -> "validée";
            case CLOTUREE -> "clôturée";
        };
    }

    private static Button boutonPrimaire(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-primary");
        return bouton;
    }

    private static Button boutonSecondaire(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-secondary");
        return bouton;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    private record DonneesCalcul(ControleCalculDto controle, EtatPaieVueDto vue, RecuValidationDto recu) {}
}

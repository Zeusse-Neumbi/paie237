package cm.paie237.ui.controller;

import cm.paie237.application.dto.JournalAuditDto;
import cm.paie237.application.service.ConsultationAuditService;
import cm.paie237.application.service.SauvegardeService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.maintenance.EtatSelection;
import cm.paie237.ui.maintenance.PiloteMaintenance;
import cm.paie237.ui.maintenance.ResultatOperation;
import cm.paie237.ui.maintenance.ResultatSelection;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran de maintenance : sauvegarde et restauration de la base SQLite.
 *
 * <p>Le controleur ne manipule aucun fichier de donnees et n'ecrit jamais d'audit : il
 * choisit des chemins via {@link cm.paie237.ui.maintenance.SelecteurSauvegarde}, puis
 * delegue au {@link PiloteMaintenance} qui appelle {@code SauvegardeService}. La
 * restauration exige une confirmation destructive nommant le fichier et la sauvegarde
 * de securite. Apres une restauration, la session n'est plus consideree comme fiable :
 * les operations sont desactivees et l'utilisateur doit se reconnecter.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class MaintenanceController {

    private static final Logger LOG = LoggerFactory.getLogger(MaintenanceController.class);
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.FRANCE);
    private static final String AUCUNE_DESTINATION = "Aucune destination choisie pour le moment.";
    private static final String AUCUN_FICHIER = "Aucun fichier de sauvegarde choisi pour le moment.";
    private static final int LIGNES_JOURNAL = 6;

    private final Session session;
    private final PiloteMaintenance pilote;
    private final ConsultationAuditService consultationAuditService;
    private final StackPane overlayHost;
    private final Consumer<String> surRetourConnexion;
    private final Runnable surParametres;

    private @Nullable Path destination;
    private @Nullable Path source;
    private boolean operationEnCours;
    private boolean restaurationEffectuee;
    private long generationJournal;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private Label roleBadge;

    @FXML
    private VBox permissionHost;

    @FXML
    private VBox operationsBox;

    @FXML
    private VBox sauvegardeAvertissementHost;

    @FXML
    private Label destinationLabel;

    @FXML
    private Button choisirDestinationButton;

    @FXML
    private Button sauvegarderButton;

    @FXML
    private HBox sauvegardeProgressBox;

    @FXML
    private VBox sauvegardeResultHost;

    @FXML
    private VBox restaurationAvertissementHost;

    @FXML
    private Label sourceLabel;

    @FXML
    private Button choisirSourceButton;

    @FXML
    private Button restaurerButton;

    @FXML
    private HBox restaurationProgressBox;

    @FXML
    private VBox restaurationResultHost;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox journalCard;

    @FXML
    private Button actualiserJournalButton;

    @FXML
    private VBox journalHost;

    @FXML
    private Label journalEtatLabel;

    @FXML
    private HBox sessionHost;

    @FXML
    private Button reconnecterButton;

    public MaintenanceController(
            Session session,
            PiloteMaintenance pilote,
            ConsultationAuditService consultationAuditService,
            StackPane overlayHost,
            Consumer<String> surRetourConnexion,
            Runnable surParametres) {
        this.session = Objects.requireNonNull(session, "La session est obligatoire.");
        this.pilote = Objects.requireNonNull(pilote, "Le pilote de maintenance est obligatoire.");
        this.consultationAuditService =
                Objects.requireNonNull(consultationAuditService, "Le service d'audit est obligatoire.");
        this.overlayHost = Objects.requireNonNull(overlayHost, "L'hote des modales est obligatoire.");
        this.surRetourConnexion =
                Objects.requireNonNull(surRetourConnexion, "Le retour a la connexion est obligatoire.");
        this.surParametres = Objects.requireNonNull(surParametres, "Le retour aux parametres est obligatoire.");
    }

    @FXML
    private void initialize() {
        boolean administrateur = pilote.estAdministrateur();
        roleBadge.setText(administrateur ? "ADMINISTRATEUR" : "COMPTABLE");
        roleBadge.getStyleClass().setAll("badge", administrateur ? "badge-info" : "badge-neutral");
        sousTitreLabel.setText("Sauvegardez et restaurez la base de données. Chaque opération est revalidée par "
                + "la session et tracée dans le journal d'audit.");
        destinationLabel.setText(AUCUNE_DESTINATION);
        sourceLabel.setText(AUCUN_FICHIER);
        configurerAvertissements();
        configurerActions();
        permissionHost.setVisible(!administrateur);
        permissionHost.setManaged(!administrateur);
        operationsBox.setVisible(administrateur);
        operationsBox.setManaged(administrateur);
        journalCard.setVisible(administrateur);
        journalCard.setManaged(administrateur);
        sessionHost.setVisible(false);
        sessionHost.setManaged(false);
        mettreAJourBoutons();
        if (administrateur) {
            chargerJournal();
        }
    }

    private void configurerAvertissements() {
        Banner sauvegarde = new Banner(
                Banner.Variante.INFO,
                "La sauvegarde est une copie complète de la base. Elle contient les données de paie et "
                        + "les hashes de mots de passe : protégez-la comme la base elle-même.");
        sauvegarde.setFermable(false);
        sauvegardeAvertissementHost.getChildren().setAll(sauvegarde);
        Banner restauration = new Banner(
                Banner.Variante.AVERTISSEMENT,
                "La restauration remplace toutes les données actuelles. Une sauvegarde de sécurité est "
                        + "créée avant le remplacement ; après l'opération, la session doit être rouverte.");
        restauration.setFermable(false);
        restaurationAvertissementHost.getChildren().setAll(restauration);
    }

    private void configurerActions() {
        choisirDestinationButton.setGraphic(new Icon(IconName.TELECHARGER, 16));
        sauvegarderButton.setGraphic(new Icon(IconName.BOUCLIER, 16));
        choisirSourceButton.setGraphic(new Icon(IconName.RECHERCHE, 16));
        restaurerButton.setGraphic(new Icon(IconName.ACTUALISER, 16));
        actualiserJournalButton.setGraphic(new Icon(IconName.ACTUALISER, 16));
        reconnecterButton.setGraphic(new Icon(IconName.DECONNEXION, 16));
        reconnecterButton.setOnAction(evenement -> retourConnexionApresRestauration());
        actualiserJournalButton.setOnAction(evenement -> chargerJournal());
    }

    @FXML
    private void onChoisirDestination() {
        if (operationEnCours || restaurationEffectuee) {
            return;
        }
        ResultatSelection selection = pilote.choisirDestination();
        if (selection.etat() == EtatSelection.REFUSE) {
            afficherRefus();
            return;
        }
        if (selection.etat() == EtatSelection.ANNULE) {
            return;
        }
        destination = selection.chemin();
        destinationLabel.setText(libelleChemin(destination));
        destinationLabel.setAccessibleText("Destination de sauvegarde : " + destination);
        mettreAJourBoutons();
        sauvegarderButton.requestFocus();
    }

    @FXML
    private void onSauvegarder() {
        if (operationEnCours || restaurationEffectuee) {
            return;
        }
        if (!pilote.estAdministrateur()) {
            afficherRefus();
            return;
        }
        Path cible = destination;
        if (cible == null) {
            afficherBanniere(Banner.Variante.INFO, "Choisissez d'abord une destination pour la sauvegarde.");
            return;
        }
        lancerSauvegarde(cible);
    }

    @FXML
    private void onChoisirSource() {
        if (operationEnCours || restaurationEffectuee) {
            return;
        }
        ResultatSelection selection = pilote.choisirSource();
        if (selection.etat() == EtatSelection.REFUSE) {
            afficherRefus();
            return;
        }
        if (selection.etat() == EtatSelection.ANNULE) {
            return;
        }
        source = selection.chemin();
        sourceLabel.setText(libelleChemin(source));
        sourceLabel.setAccessibleText("Fichier de sauvegarde à restaurer : " + source);
        mettreAJourBoutons();
        restaurerButton.requestFocus();
    }

    @FXML
    private void onRestaurer() {
        if (operationEnCours || restaurationEffectuee) {
            return;
        }
        if (!pilote.estAdministrateur()) {
            afficherRefus();
            return;
        }
        Path fichier = source;
        if (fichier == null) {
            afficherBanniere(Banner.Variante.INFO, "Choisissez d'abord un fichier de sauvegarde à restaurer.");
            return;
        }
        ouvrirConfirmation(fichier);
    }

    @FXML
    private void onParametres() {
        surParametres.run();
    }

    private void ouvrirConfirmation(Path fichier) {
        String nom = fichier.getFileName() == null
                ? fichier.toString()
                : fichier.getFileName().toString();
        ModalOverlay modal = new ModalOverlay("Restaurer la base depuis « " + nom + " » ?");
        modal.setDestructif(true);

        Label consequence = new Label(PiloteMaintenance.consequenceRestauration(fichier));
        consequence.getStyleClass().add("text-body");
        consequence.setWrapText(true);

        Label chemin = new Label("Fichier : " + fichier.toAbsolutePath().normalize());
        chemin.getStyleClass().add("maintenance-path");
        chemin.setWrapText(true);

        Label apres = new Label("La session sera interrompue après la restauration : vous devrez vous reconnecter "
                + "avec un compte présent dans la base restaurée. Un redémarrage n'est nécessaire que si un autre "
                + "écran affiche encore des données de l'ancienne base.");
        apres.getStyleClass().add("text-small");
        apres.setWrapText(true);

        Banner danger = new Banner(
                Banner.Variante.DANGER,
                "Cette action remplace toutes les données de paie actuelles. Elle est irréversible sans la "
                        + "sauvegarde de sécurité créée automatiquement.");
        danger.setFermable(false);

        VBox corps = new VBox(14, consequence, chemin, danger, apres);
        modal.setContenu(corps);

        Button annuler = new Button("Annuler");
        annuler.getStyleClass().addAll("btn", "btn-secondary");
        annuler.setOnAction(evenement -> modal.fermer());

        Button confirmer = new Button("Restaurer la base");
        confirmer.getStyleClass().addAll("btn", "btn-danger");
        confirmer.setAccessibleText("Confirmer la restauration et remplacer la base actuelle");
        confirmer.setOnAction(evenement -> {
            if (confirmer.isDisabled()) {
                return;
            }
            confirmer.setDisable(true);
            confirmer.setText("Restauration…");
            modal.fermer();
            lancerRestauration(fichier);
        });

        modal.ajouterAction(annuler);
        modal.ajouterAction(confirmer);
        modal.ouvrir(overlayHost);
    }

    private void lancerSauvegarde(Path cible) {
        operationEnCours = true;
        messageHost.getChildren().clear();
        sauvegardeResultHost.setVisible(false);
        sauvegardeResultHost.setManaged(false);
        sauvegardeProgressBox.setVisible(true);
        sauvegardeProgressBox.setManaged(true);
        mettreAJourBoutons();

        Task<ResultatOperation> tache = new Task<>() {
            @Override
            protected ResultatOperation call() {
                return pilote.sauvegarder(cible);
            }
        };
        tache.setOnSucceeded(evenement -> {
            operationEnCours = false;
            sauvegardeProgressBox.setVisible(false);
            sauvegardeProgressBox.setManaged(false);
            traiterSauvegarde(tache.getValue());
            mettreAJourBoutons();
        });
        tache.setOnFailed(evenement -> {
            operationEnCours = false;
            sauvegardeProgressBox.setVisible(false);
            sauvegardeProgressBox.setManaged(false);
            LOG.error("Sauvegarde de maintenance interrompue", tache.getException());
            afficherBanniere(
                    Banner.Variante.DANGER,
                    "La sauvegarde a échoué de façon inattendue. Vérifiez le fichier de destination et le journal "
                            + "de l'application avant de réessayer.");
            mettreAJourBoutons();
        });
        demarrer(tache, "maintenance-sauvegarde");
    }

    private void traiterSauvegarde(ResultatOperation resultat) {
        switch (resultat.etat()) {
            case SUCCES -> {
                destination = null;
                destinationLabel.setText(AUCUNE_DESTINATION);
                destinationLabel.setAccessibleText("Aucune destination de sauvegarde choisie");
                afficherResultatSauvegarde(resultat);
                afficherBanniere(Banner.Variante.SUCCES, resultat.message());
                chargerJournal();
            }
            case REFUSE -> afficherBanniere(Banner.Variante.AVERTISSEMENT, resultat.message());
            case SESSION_EXPIREE -> surRetourConnexion.accept(resultat.message());
            case ECHEC -> {
                Banner banniere = afficherBanniere(Banner.Variante.DANGER, resultat.message());
                Path cible = destination;
                if (cible != null) {
                    banniere.setAction("Réessayer", () -> lancerSauvegarde(cible));
                }
            }
            case ANNULE -> {
                // Une annulation ne produit ni fichier ni entree d'audit.
            }
        }
    }

    private void lancerRestauration(Path fichier) {
        operationEnCours = true;
        messageHost.getChildren().clear();
        restaurationResultHost.setVisible(false);
        restaurationResultHost.setManaged(false);
        restaurationProgressBox.setVisible(true);
        restaurationProgressBox.setManaged(true);
        mettreAJourBoutons();

        Task<ResultatOperation> tache = new Task<>() {
            @Override
            protected ResultatOperation call() {
                return pilote.restaurer(fichier, true);
            }
        };
        tache.setOnSucceeded(evenement -> {
            operationEnCours = false;
            restaurationProgressBox.setVisible(false);
            restaurationProgressBox.setManaged(false);
            traiterRestauration(tache.getValue());
            mettreAJourBoutons();
        });
        tache.setOnFailed(evenement -> {
            operationEnCours = false;
            restaurationProgressBox.setVisible(false);
            restaurationProgressBox.setManaged(false);
            LOG.error("Restauration de maintenance interrompue", tache.getException());
            afficherBanniere(
                    Banner.Variante.DANGER,
                    "La restauration a échoué de façon inattendue. Vérifiez l'état de la base et la sauvegarde "
                            + "de sécurité avant de réessayer.");
            mettreAJourBoutons();
        });
        demarrer(tache, "maintenance-restauration");
    }

    private void traiterRestauration(ResultatOperation resultat) {
        switch (resultat.etat()) {
            case SUCCES -> {
                restaurationEffectuee = true;
                afficherResultatRestauration(resultat);
                afficherBanniere(Banner.Variante.SUCCES, resultat.message());
                sessionHost.setVisible(true);
                sessionHost.setManaged(true);
                journalCard.setDisable(true);
                journalEtatLabel.setText("Journal relu après reconnexion : la base active vient d'être restaurée.");
                journalHost.getChildren().clear();
                Platform.runLater(reconnecterButton::requestFocus);
            }
            case REFUSE -> afficherBanniere(Banner.Variante.AVERTISSEMENT, resultat.message());
            case SESSION_EXPIREE -> surRetourConnexion.accept(resultat.message());
            case ECHEC -> {
                Banner banniere = afficherBanniere(Banner.Variante.DANGER, resultat.message());
                banniere.setAction("Réessayer", this::onRestaurer);
            }
            case ANNULE -> afficherBanniere(Banner.Variante.INFO, resultat.message());
        }
    }

    private void afficherResultatSauvegarde(ResultatOperation resultat) {
        Path chemin = Objects.requireNonNull(resultat.chemin(), "Le chemin de sauvegarde est obligatoire.");
        Label titre = new Label("Sauvegarde créée");
        titre.getStyleClass().add("card-title");
        Label audit = new Label("Journal d'audit : une entrée SAUVEGARDE_BASE a été écrite par le service.");
        audit.getStyleClass().add("text-small");
        audit.setWrapText(true);
        VBox contenu = new VBox(6, titre, cheminLabel(chemin), audit);
        contenu.getStyleClass().add("maintenance-result");
        sauvegardeResultHost.getChildren().setAll(contenu);
        sauvegardeResultHost.setVisible(true);
        sauvegardeResultHost.setManaged(true);
    }

    private void afficherResultatRestauration(ResultatOperation resultat) {
        Path sauvegarde = Objects.requireNonNull(
                resultat.sauvegardeSecurite(), "La sauvegarde de securite est obligatoire apres restauration.");
        Integer version = Objects.requireNonNull(
                resultat.versionSource(), "La version source est obligatoire apres restauration.");
        Label titre = new Label("Restauration terminée");
        titre.getStyleClass().add("card-title");
        Label versionLabel = new Label("Version de schéma restaurée : " + version);
        versionLabel.getStyleClass().add("text-strong");
        Label securiteLabel = new Label("Sauvegarde de sécurité de la base remplacée :");
        securiteLabel.getStyleClass().add("text-small");
        Label audit = new Label("Journal d'audit : une entrée RESTAURATION_BASE a été écrite par le service.");
        audit.getStyleClass().add("text-small");
        audit.setWrapText(true);
        Label reprise = new Label("Pour revenir à l'état précédent, utilisez la sauvegarde de sécurité ci-dessus "
                + "avec l'action de restauration, après vous être reconnecté.");
        reprise.getStyleClass().add("text-small");
        reprise.setWrapText(true);
        VBox contenu = new VBox(6, titre, versionLabel, securiteLabel, cheminLabel(sauvegarde), audit, reprise);
        contenu.getStyleClass().add("maintenance-result");
        restaurationResultHost.getChildren().setAll(contenu);
        restaurationResultHost.setVisible(true);
        restaurationResultHost.setManaged(true);
    }

    private Label cheminLabel(Path chemin) {
        Label label = new Label(chemin.toAbsolutePath().normalize().toString());
        label.getStyleClass().add("maintenance-path");
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setAccessibleText("Chemin : " + chemin.toAbsolutePath().normalize());
        return label;
    }

    private void chargerJournal() {
        if (!pilote.estAdministrateur() || restaurationEffectuee) {
            return;
        }
        long generation = ++generationJournal;
        journalEtatLabel.setText("Chargement du journal d'audit…");
        journalHost.getChildren().clear();
        FiltreJournalAudit filtre =
                new FiltreJournalAudit(null, null, null, SauvegardeService.ENTITE, null, null, null, LIGNES_JOURNAL, 0);
        Task<List<JournalAuditDto>> tache = new Task<>() {
            @Override
            protected List<JournalAuditDto> call() {
                return consultationAuditService.consulter(filtre, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationJournal || restaurationEffectuee) {
                return;
            }
            afficherJournal(tache.getValue());
        });
        tache.setOnFailed(evenement -> {
            if (generation != generationJournal || restaurationEffectuee) {
                return;
            }
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException acces) {
                surRetourConnexion.accept(Objects.requireNonNullElse(
                        acces.getMessage(), "Votre session n'est plus valide. Reconnectez-vous."));
                return;
            }
            LOG.warn("Consultation du journal de maintenance impossible", erreur);
            journalEtatLabel.setText("Journal indisponible : "
                    + Objects.requireNonNullElse(erreur == null ? null : erreur.getMessage(), "réessayez."));
        });
        demarrer(tache, "maintenance-journal");
    }

    private void afficherJournal(List<JournalAuditDto> entrees) {
        journalHost.getChildren().clear();
        if (entrees.isEmpty()) {
            EmptyState vide = new EmptyState(
                    IconName.BOUCLIER,
                    "Aucune opération enregistrée",
                    "Les sauvegardes et restaurations apparaîtront ici après leur première exécution.");
            vide.getStyleClass().add("maintenance-empty");
            journalHost.getChildren().setAll(vide);
            journalEtatLabel.setText("Une entrée par opération, succès comme échec.");
            return;
        }
        VBox liste = new VBox(0);
        for (JournalAuditDto entree : entrees) {
            liste.getChildren().add(ligneJournal(entree));
        }
        journalHost.getChildren().setAll(liste);
        journalEtatLabel.setText(entrees.size() + " opération(s) affichée(s), de la plus récente à la plus ancienne.");
    }

    private Node ligneJournal(JournalAuditDto entree) {
        Label action = new Label(libelleAction(entree.action()));
        action.getStyleClass().add("text-strong");
        Label date = new Label(DATE_HEURE.format(entree.horodatage()));
        date.getStyleClass().add("text-small");
        Region espace = new Region();
        HBox.setHgrow(espace, javafx.scene.layout.Priority.ALWAYS);
        HBox entete = new HBox(10, date, action, espace);
        entete.setAlignment(Pos.CENTER_LEFT);
        Label description = new Label(Objects.requireNonNullElse(entree.description(), "Action " + entree.action()));
        description.getStyleClass().add("text-small");
        description.setWrapText(true);
        VBox bloc = new VBox(2, entete, description);
        bloc.getStyleClass().add("maintenance-journal-item");
        return bloc;
    }

    private Banner afficherBanniere(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
        return banniere;
    }

    private void afficherRefus() {
        afficherBanniere(Banner.Variante.AVERTISSEMENT, PiloteMaintenance.MESSAGE_REFUS);
    }

    private void retourConnexionApresRestauration() {
        surRetourConnexion.accept("La base a été restaurée. Reconnectez-vous avec un compte présent dans la base "
                + "restaurée pour continuer.");
    }

    private void mettreAJourBoutons() {
        boolean actif = !operationEnCours && !restaurationEffectuee;
        boolean administrateur = pilote.estAdministrateur();
        choisirDestinationButton.setDisable(!actif || !administrateur);
        sauvegarderButton.setDisable(!actif || !administrateur || destination == null);
        choisirSourceButton.setDisable(!actif || !administrateur);
        restaurerButton.setDisable(!actif || !administrateur || source == null);
        actualiserJournalButton.setDisable(operationEnCours || restaurationEffectuee);
    }

    private static String libelleChemin(@Nullable Path chemin) {
        return chemin == null
                ? AUCUN_FICHIER
                : chemin.toAbsolutePath().normalize().toString();
    }

    private static String libelleAction(String action) {
        return switch (action) {
            case SauvegardeService.ACTION_SAUVEGARDE -> "Sauvegarde";
            case SauvegardeService.ACTION_SAUVEGARDE_ECHEC -> "Sauvegarde échouée";
            case SauvegardeService.ACTION_RESTAURATION -> "Restauration";
            case SauvegardeService.ACTION_RESTAURATION_ECHEC -> "Restauration échouée";
            default -> action;
        };
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }
}

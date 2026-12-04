package cm.paie237.ui.controller;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.application.service.AuthentificationService;
import cm.paie237.application.service.EmployeService;
import cm.paie237.application.service.PaieService;
import cm.paie237.application.service.PeriodePaieService;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Navigation;
import cm.paie237.ui.component.EmployeDialog;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Controleur du tableau de bord : indicateurs, liste des employes et calcul de la paie. */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class DashboardController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRENCH);
    private static final DateTimeFormatter DATE_LONGUE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    private final Navigation navigation;
    private final Session session;
    private final AuthentificationService authentificationService;
    private final EmployeService employeService;
    private final PaieService paieService;
    private final PeriodePaieService periodePaieService;

    private PeriodePaie periode;

    @FXML
    private Label utilisateurLabel;

    @FXML
    private Label roleLabel;

    @FXML
    private Label dateLabel;

    @FXML
    private Label periodeLabel;

    @FXML
    private Label statutLabel;

    @FXML
    private Label nbEmployesLabel;

    @FXML
    private Label nbBulletinsLabel;

    @FXML
    private Label netTotalLabel;

    @FXML
    private Label messageLabel;

    @FXML
    private TableView<EmployeDto> tableEmployes;

    @FXML
    private TableColumn<EmployeDto, String> colMatricule;

    @FXML
    private TableColumn<EmployeDto, String> colNom;

    @FXML
    private TableColumn<EmployeDto, String> colPrenom;

    @FXML
    private TableColumn<EmployeDto, String> colDate;

    @FXML
    private TableColumn<EmployeDto, String> colStatut;

    @FXML
    private Button calculerButton;

    public DashboardController(
            Navigation navigation,
            Session session,
            AuthentificationService authentificationService,
            EmployeService employeService,
            PaieService paieService,
            PeriodePaieService periodePaieService) {
        this.navigation = navigation;
        this.session = session;
        this.authentificationService = authentificationService;
        this.employeService = employeService;
        this.paieService = paieService;
        this.periodePaieService = periodePaieService;
    }

    @FXML
    private void initialize() {
        utilisateurLabel.setText(session.nomComplet());
        roleLabel.setText(session.role().name());
        dateLabel.setText(LocalDate.now(ZoneId.systemDefault()).format(DATE_LONGUE));
        configurerTable();
        periode = periodePaieService.courante(session);
        rafraichir();
    }

    private void configurerTable() {
        tableEmployes.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        colMatricule.setCellValueFactory(
                data -> new ReadOnlyStringWrapper(data.getValue().matricule()));
        colNom.setCellValueFactory(
                data -> new ReadOnlyStringWrapper(data.getValue().nom()));
        colPrenom.setCellValueFactory(
                data -> new ReadOnlyStringWrapper(data.getValue().prenom()));
        colDate.setCellValueFactory(data -> new ReadOnlyStringWrapper(
                data.getValue().dateEmbauche() == null
                        ? ""
                        : data.getValue().dateEmbauche().format(DATE)));
        colStatut.setCellValueFactory(
                data -> new ReadOnlyStringWrapper(data.getValue().statut().name()));
    }

    private void rafraichir() {
        List<EmployeDto> employes = employeService.listerActifs(session);
        tableEmployes.getItems().setAll(employes);
        nbEmployesLabel.setText(String.valueOf(employes.size()));

        periode = periodePaieService.trouver(periodeId(), session);
        periodeLabel.setText(periode.libelle());
        statutLabel.setText(periode.statut().name());
        calculerButton.setDisable(!periode.statut().accepteCalcul());

        EtatPaieDto etat = paieService.etatPeriode(periodeId(), session);
        nbBulletinsLabel.setText(String.valueOf(etat.nombreBulletins()));
        netTotalLabel.setText(formaterMontant(etat.totalNet()));
    }

    @FXML
    private void onCalculer() {
        messageLabel.setText("");
        try {
            ResultatCalculDto resultat = paieService.calculerPeriode(periodeId(), session);
            periode = periodePaieService.trouver(periodeId(), session);
            rafraichir();

            StringBuilder message = new StringBuilder()
                    .append(resultat.etat().nombreBulletins())
                    .append(" bulletin(s) calcule(s).\nNet total : ")
                    .append(formaterMontant(resultat.etat().totalNet()))
                    .append("\nCout employeur : ")
                    .append(formaterMontant(resultat.etat().totalCoutEmployeur()));
            if (!resultat.avertissements().isEmpty()) {
                message.append("\n\nAvertissements :");
                resultat.avertissements().stream()
                        .limit(5)
                        .forEach(avertissement -> message.append("\n- ").append(avertissement));
            }
            navigation.afficherInfo("Paie calculee", message.toString());
        } catch (RegleMetierException ex) {
            messageLabel.setText(message(ex));
            navigation.afficherErreur("Calcul impossible", message(ex));
        } catch (RuntimeException ex) {
            messageLabel.setText("Erreur inattendue pendant le calcul.");
            navigation.afficherErreur(
                    "Calcul impossible", "Une erreur inattendue est survenue. Consultez le journal de l'application.");
        }
    }

    @FXML
    private void onAjouterEmploye() {
        Optional<NouvelEmployeDto> saisie = EmployeDialog.afficher(navigation.stage());
        if (saisie.isEmpty()) {
            return;
        }
        try {
            EmployeDto employe = employeService.creer(saisie.get(), session);
            rafraichir();
            messageLabel.setText("Employe " + employe.matricule() + " cree.");
        } catch (DonneesInvalidesException | IllegalArgumentException ex) {
            navigation.afficherErreur("Creation impossible", message(ex));
        }
    }

    @FXML
    private void onActualiser() {
        rafraichir();
        messageLabel.setText("Donnees actualisees.");
    }

    @FXML
    private void onEmployes() {
        navigation.afficherInfo(
                "Employes",
                "La fiche complete (adresse, banque, historique contractuel) arrive au prochain increment.\n"
                        + "La liste et la creation rapide sont deja operationnelles sur ce tableau de bord.");
    }

    @FXML
    private void onPaie() {
        navigation.afficherInfo(
                "Saisie des elements",
                "La saisie des primes, indemnites, heures supplementaires et absences "
                        + "sera ajoutee au prochain increment. Le moteur de calcul est deja en place.");
    }

    @FXML
    private void onBulletins() {
        navigation.afficherInfo(
                "Bulletins et exports",
                "La generation PDF (OpenPDF) et l'export Excel (Apache POI) arrivent a l'increment documents.");
    }

    @FXML
    private void onParametres() {
        navigation.afficherInfo(
                "Parametres",
                "L'administration des baremes, des utilisateurs et du journal d'audit "
                        + "sera ajoutee apres le CRUD des employes.");
    }

    @FXML
    private void onDeconnexion() {
        authentificationService.deconnecter(session);
        navigation.afficherConnexion();
    }

    private static String formaterMontant(java.math.BigDecimal montant) {
        return NumberFormat.getInstance(Locale.FRANCE).format(montant) + " FCFA";
    }

    private static String message(Throwable ex) {
        return Objects.requireNonNullElse(ex.getMessage(), ex.getClass().getSimpleName());
    }

    private long periodeId() {
        return Objects.requireNonNull(periode.id(), "Periode de paie sans identifiant.");
    }
}

package cm.paie237.ui.component;

import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.jspecify.annotations.Nullable;

/**
 * Formulaire de creation d'un contrat ou de remplacement du contrat actif.
 *
 * <p>Le formulaire vit dans {@link ModalOverlay}, valide les champs en ligne et conserve
 * la saisie en erreur. En mode changement, il rappelle la date de cloture du contrat
 * actif ; l'atomicite reste garantie par {@code ContratService}.</p>
 */
public final class FormulaireContrat extends VBox {

    /** Mode d'ouverture du formulaire. */
    public enum Mode {
        /** Creation d'un contrat alors qu'aucun contrat n'est actif. */
        CREATION,
        /** Remplacement du contrat actif, conserve dans l'historique. */
        CHANGEMENT
    }

    /** Champ auquel un message metier est rattache. */
    enum ChampContrat {
        TYPE,
        DATE_DEBUT,
        DATE_FIN,
        SALAIRE
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final Mode mode;
    private final @Nullable ContratEmployeDto contratActif;
    private final Clock clock;
    private final VBox messageHost;
    private final List<FormField> champs = new ArrayList<>();

    private final ComboBox<TypeContrat> type = new ComboBox<>();
    private final DatePicker dateDebut = new DatePicker();
    private final DatePicker dateFin = new DatePicker();
    private final TextField salaireBase = new TextField();
    private final TextField poste = new TextField();
    private final TextField service = new TextField();

    private final FormField champType;
    private final FormField champDateDebut;
    private final FormField champDateFin;
    private final FormField champSalaireBase;
    private final @Nullable Banner infoChangement;

    /**
     * Cree le formulaire.
     *
     * @param mode creation ou changement
     * @param employe employe dont le contrat actif sert de reference
     */
    public FormulaireContrat(Mode mode, EmployeDto employe) {
        this(mode, employe, Clock.system(ZoneId.systemDefault()));
    }

    private FormulaireContrat(Mode mode, EmployeDto employe, Clock clock) {
        this.mode = mode;
        this.contratActif = employe.contrat();
        this.clock = clock;
        getStyleClass().add("contrat-form");
        setSpacing(12);

        messageHost = new VBox(8);
        messageHost.getStyleClass().add("form-message-host");
        messageHost.setVisible(false);
        messageHost.setManaged(false);

        salaireBase.setPromptText("350 000");
        poste.setPromptText("Comptable");
        service.setPromptText("Comptabilité");

        configurerDates();
        configurerType();

        champType = nouveauChamp("Type de contrat", type, true, null);
        champDateDebut = nouveauChamp("Date de début", dateDebut, true, null);
        champDateFin = nouveauChamp("Date de fin", dateFin, false, "Sans terme pour un CDI ou un stage.");
        champSalaireBase =
                nouveauChamp("Salaire de base (FCFA)", salaireBase, true, "Montant mensuel brut, arrondi au franc.");
        champSalaireBase.setMontant(true);
        FormField champPoste = nouveauChamp("Poste", poste, false, null);
        FormField champService = nouveauChamp("Service", service, false, null);

        Label titre = new Label("CONTRAT");
        titre.getStyleClass().add("form-section-title");
        VBox section = new VBox(
                10, titre, grille(champType, champDateDebut, champDateFin, champSalaireBase, champPoste, champService));
        section.getStyleClass().add("form-section");

        VBox contenu = new VBox(12, messageHost, section);
        if (mode == Mode.CHANGEMENT && contratActif != null) {
            Banner info = new Banner(Banner.Variante.INFO, resumeChangement(dateDebut.getValue()));
            info.setFermable(false);
            infoChangement = info;
            contenu.getChildren().add(1, info);
        } else {
            infoChangement = null;
        }
        getChildren().add(contenu);

        remplir();
        mettreAJourDateFin();
        mettreAJourResume(dateDebut.getValue());
        dateDebut.valueProperty().addListener((observable, ancienne, nouvelle) -> mettreAJourResume(nouvelle));
    }

    /**
     * Valide la saisie et construit le DTO applicatif.
     *
     * @return contrat saisi, ou vide si un champ est invalide
     */
    @SuppressWarnings("NullAway") // Les nullabilites sont verifiees champ par champ ci-dessous.
    public Optional<NouveauContratDto> contrat() {
        effacerErreurs();
        FormField premierEnErreur = null;

        TypeContrat typeChoisi = type.getValue();
        if (typeChoisi == null) {
            champType.setErreur("Le type de contrat est obligatoire.");
            premierEnErreur = champType;
        }

        LocalDate debut = dateDebut.getValue();
        if (debut == null) {
            champDateDebut.setErreur("La date de début est obligatoire.");
            premierEnErreur = premierEnErreur == null ? champDateDebut : premierEnErreur;
        } else if (mode == Mode.CHANGEMENT && contratActif != null && !debut.isAfter(contratActif.dateDebut())) {
            champDateDebut.setErreur("Le nouveau contrat doit commencer après le "
                    + LibellesEmploye.date(contratActif.dateDebut()) + ".");
            premierEnErreur = premierEnErreur == null ? champDateDebut : premierEnErreur;
        } else if (debut.isAfter(LocalDate.now(clock))) {
            champDateDebut.setErreur("La date de début ne peut pas être postérieure à aujourd'hui.");
            premierEnErreur = premierEnErreur == null ? champDateDebut : premierEnErreur;
        }

        LocalDate fin = dateFin.getValue();
        if (typeChoisi != null && typeChoisi.exigeDateFin() && fin == null) {
            champDateFin.setErreur("Un CDD doit avoir une date de fin.");
            premierEnErreur = premierEnErreur == null ? champDateFin : premierEnErreur;
        }
        if (fin != null && debut != null && fin.isBefore(debut)) {
            champDateFin.setErreur("La date de fin ne peut pas précéder la date de début.");
            premierEnErreur = premierEnErreur == null ? champDateFin : premierEnErreur;
        }

        BigDecimal salaire = montantSaisi();
        if (salaireBase.getText() == null || salaireBase.getText().isBlank()) {
            champSalaireBase.setErreur("Le salaire de base est obligatoire.");
            premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
        } else if (salaire == null) {
            champSalaireBase.setErreur("Le salaire doit être un montant en FCFA.");
            premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
        } else if (salaire.signum() <= 0) {
            champSalaireBase.setErreur("Le salaire doit être strictement positif.");
            premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
        }

        if (premierEnErreur != null) {
            premierEnErreur.demanderFocus();
            return Optional.empty();
        }
        return Optional.of(new NouveauContratDto(
                Objects.requireNonNull(typeChoisi),
                Objects.requireNonNull(debut),
                fin,
                Objects.requireNonNull(salaire),
                texte(poste),
                texte(service),
                null));
    }

    /** Affiche une erreur metier sans effacer les valeurs saisies. */
    public void afficherErreur(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(this::effacerMessage);
        messageHost.getChildren().setAll(banniere);
        messageHost.setVisible(true);
        messageHost.setManaged(true);
        ChampContrat champ = champPourMessage(message);
        if (champ != null) {
            champDe(champ).setErreur(message);
        }
    }

    /**
     * Rattache un message metier au champ concerne.
     *
     * @param message message affiche
     * @return champ cible, ou {@code null} si le message est global
     */
    static @Nullable ChampContrat champPourMessage(String message) {
        String normalisee = message.toLowerCase(Locale.FRANCE);
        if (normalisee.contains("fin")) {
            return ChampContrat.DATE_FIN;
        }
        if (normalisee.contains("salaire")) {
            return ChampContrat.SALAIRE;
        }
        if (normalisee.contains("date")
                || normalisee.contains("commence")
                || normalisee.contains("chevauche")
                || normalisee.contains("posterieure")) {
            return ChampContrat.DATE_DEBUT;
        }
        if (normalisee.contains("type")) {
            return ChampContrat.TYPE;
        }
        return null;
    }

    private FormField champDe(ChampContrat champ) {
        return switch (champ) {
            case TYPE -> champType;
            case DATE_DEBUT -> champDateDebut;
            case DATE_FIN -> champDateFin;
            case SALAIRE -> champSalaireBase;
        };
    }

    /** Efface le bandeau d'erreur global. */
    public void effacerMessage() {
        messageHost.getChildren().clear();
        messageHost.setVisible(false);
        messageHost.setManaged(false);
    }

    /** Donne le focus au premier champ. */
    public void demanderFocus() {
        champType.demanderFocus();
    }

    private void remplir() {
        LocalDate aujourdhui = LocalDate.now(clock);
        if (contratActif != null) {
            type.setValue(contratActif.type());
            dateDebut.setValue(
                    aujourdhui.isAfter(contratActif.dateDebut())
                            ? aujourdhui
                            : contratActif.dateDebut().plusDays(1));
            salaireBase.setText(MoneyCell.formater(contratActif.salaireBase()));
            poste.setText(valeur(contratActif.poste()));
            service.setText(valeur(contratActif.service()));
        } else {
            type.setValue(TypeContrat.CDI);
            dateDebut.setValue(aujourdhui);
        }
    }

    private void configurerDates() {
        configurerDate(dateDebut);
        configurerDate(dateFin);
        dateDebut.setAccessibleText("Date de début du contrat");
        dateFin.setAccessibleText("Date de fin du contrat");
    }

    private static void configurerDate(DatePicker champ) {
        champ.setEditable(false);
        champ.setPromptText("jj/mm/aaaa");
        champ.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable LocalDate date) {
                return date == null ? "" : DATE.format(date);
            }

            @Override
            public @Nullable LocalDate fromString(String texte) {
                return texte == null || texte.isBlank() ? null : LocalDate.parse(texte, DATE);
            }
        });
    }

    private void configurerType() {
        type.getItems().setAll(TypeContrat.values());
        type.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable TypeContrat valeur) {
                return valeur == null ? "" : LibellesEmploye.typeContrat(valeur);
            }

            @Override
            public TypeContrat fromString(String texte) {
                return switch (texte) {
                    case "CDI" -> TypeContrat.CDI;
                    case "CDD" -> TypeContrat.CDD;
                    case "Stage" -> TypeContrat.STAGE;
                    default -> TypeContrat.valueOf(texte);
                };
            }
        });
        type.setAccessibleText("Type du nouveau contrat");
        type.valueProperty().addListener((observable, ancien, nouveau) -> mettreAJourDateFin());
    }

    private void mettreAJourDateFin() {
        boolean cdd = type.getValue() == TypeContrat.CDD;
        dateFin.setDisable(!cdd);
        champDateFin.setRequis(cdd);
        champDateFin.setAide(cdd ? "Obligatoire pour un CDD." : "Sans terme pour un CDI ou un stage.");
        if (!cdd) {
            dateFin.setValue(null);
            champDateFin.setErreur(null);
        }
    }

    private void mettreAJourResume(@Nullable LocalDate debut) {
        Banner info = infoChangement;
        if (info == null) {
            return;
        }
        info.setMessage(resumeChangement(debut));
    }

    private String resumeChangement(@Nullable LocalDate debut) {
        ContratEmployeDto actif = contratActif;
        if (actif == null) {
            return "Le contrat actif sera conservé dans l'historique.";
        }
        if (debut == null) {
            return "Le contrat actif du " + LibellesEmploye.date(actif.dateDebut())
                    + " sera clôturé la veille du nouveau contrat.";
        }
        return "Le contrat actif du " + LibellesEmploye.date(actif.dateDebut()) + " sera clôturé le "
                + LibellesEmploye.date(debut.minusDays(1)) + " et conservé dans l'historique.";
    }

    private FormField nouveauChamp(String libelle, Control controle, boolean requis, @Nullable String aide) {
        FormField champ = new FormField(libelle, controle);
        champ.setRequis(requis);
        champ.setAide(aide);
        champs.add(champ);
        return champ;
    }

    private static GridPane grille(FormField... champsSection) {
        GridPane grille = new GridPane();
        grille.getStyleClass().add("form-grid");
        grille.setHgap(16);
        grille.setVgap(12);
        ColumnConstraints gauche = new ColumnConstraints();
        gauche.setPercentWidth(50);
        gauche.setHgrow(Priority.ALWAYS);
        ColumnConstraints droite = new ColumnConstraints();
        droite.setPercentWidth(50);
        droite.setHgrow(Priority.ALWAYS);
        grille.getColumnConstraints().addAll(gauche, droite);
        for (int index = 0; index < champsSection.length; index++) {
            FormField champ = champsSection[index];
            champ.setMaxWidth(Double.MAX_VALUE);
            grille.add(champ, index % 2, index / 2);
            GridPane.setHgrow(champ, Priority.ALWAYS);
        }
        return grille;
    }

    private void effacerErreurs() {
        effacerMessage();
        champs.forEach(champ -> champ.setErreur(null));
    }

    private @Nullable BigDecimal montantSaisi() {
        String valeur = salaireBase.getText();
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String normalise = valeur.strip()
                .replace(" ", "")
                .replace("\u00A0", "")
                .replace("\u202F", "")
                .replace(',', '.');
        try {
            return new BigDecimal(normalise);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static @Nullable String texte(TextField champ) {
        String valeur = champ.getText();
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static String valeur(@Nullable String valeur) {
        return valeur == null ? "" : valeur;
    }
}

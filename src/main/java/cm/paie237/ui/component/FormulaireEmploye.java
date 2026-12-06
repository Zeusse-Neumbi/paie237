package cm.paie237.ui.component;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.ModifierEmployeDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.jspecify.annotations.Nullable;

/**
 * Formulaire de creation ou de modification d'un employe.
 *
 * <p>Le formulaire est concu pour vivre dans {@link ModalOverlay}. Il valide les
 * champs, conserve la saisie en erreur et retourne un DTO applicatif : aucun acces
 * direct a la base, aucun calcul de paie.</p>
 */
public final class FormulaireEmploye extends VBox {

    /** Mode d'ouverture du formulaire. */
    public enum Mode {
        /** Creation d'un employe et de son contrat initial. */
        CREATION,
        /** Modification de l'identite et des coordonnees administratives. */
        MODIFICATION
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String NON_RENSEIGNE = "Non renseigné";

    private final Mode mode;
    private final VBox messageHost;
    private final List<FormField> champs = new ArrayList<>();

    private final TextField matricule = new TextField();
    private final TextField nom = new TextField();
    private final TextField prenom = new TextField();
    private final DatePicker dateNaissance = new DatePicker();
    private final ComboBox<String> sexe = new ComboBox<>();
    private final ComboBox<String> situationFamiliale = new ComboBox<>();
    private final TextField nombreEnfants = new TextField();
    private final TextField email = new TextField();
    private final TextField telephone = new TextField();
    private final TextField adresse = new TextField();
    private final TextField numCnps = new TextField();
    private final TextField numContribuable = new TextField();
    private final TextField banque = new TextField();
    private final TextField numCompte = new TextField();

    private final DatePicker dateEmbauche = new DatePicker();
    private final ComboBox<TypeContrat> typeContrat = new ComboBox<>();
    private final DatePicker dateFinContrat = new DatePicker();
    private final TextField salaireBase = new TextField();
    private final TextField poste = new TextField();
    private final TextField service = new TextField();

    private final FormField champMatricule;
    private final FormField champDateEmbauche;
    private final FormField champTypeContrat;
    private final FormField champDateFinContrat;
    private final FormField champSalaireBase;

    /**
     * Cree un formulaire.
     *
     * @param mode creation ou modification
     * @param employe employe existant en modification, {@code null} en creation
     */
    @SuppressWarnings("NullAway") // TextFormatter utilise null pour rejeter une saisie.
    public FormulaireEmploye(Mode mode, @Nullable EmployeDto employe) {
        this.mode = mode;
        getStyleClass().add("employe-form");
        setSpacing(12);

        messageHost = new VBox(8);
        messageHost.getStyleClass().add("form-message-host");
        messageHost.setVisible(false);
        messageHost.setManaged(false);

        matricule.setPromptText("MAT-0043");
        nom.setPromptText("NKOU");
        prenom.setPromptText("Paul");
        nombreEnfants.setPromptText("0");
        nombreEnfants.setTextFormatter(new TextFormatter<String>(change ->
                change.isContentChange() && !change.getControlNewText().matches("[0-9]*") ? null : change));
        email.setPromptText("prenom.nom@exemple.cm");
        telephone.setPromptText("699 00 00 00");
        adresse.setPromptText("Bonapriso, Douala");
        numCnps.setPromptText("CNPS-000000");
        numContribuable.setPromptText("M000000000000");
        banque.setPromptText("Afriland First Bank");
        numCompte.setPromptText("00000000000000000000");
        salaireBase.setPromptText("300 000");
        poste.setPromptText("Comptable");
        service.setPromptText("Comptabilité");

        configurerDates();
        configurerSexe();
        configurerSituation();
        configurerTypeContrat();

        champMatricule = nouveauChamp("Matricule", matricule, true, "Identifiant unique de l'employé.");
        FormField champNom = nouveauChamp("Nom", nom, true, null);
        FormField champPrenom = nouveauChamp("Prénom", prenom, true, null);
        FormField champNaissance = nouveauChamp("Date de naissance", dateNaissance, false, null);
        FormField champSexe = nouveauChamp("Sexe", sexe, false, null);
        FormField champSituation = nouveauChamp("Situation familiale", situationFamiliale, false, null);
        FormField champEnfants = nouveauChamp("Enfants", nombreEnfants, false, "Nombre d'enfants à charge.");
        FormField champEmail = nouveauChamp("Email", email, false, null);
        FormField champTelephone = nouveauChamp("Téléphone", telephone, false, null);
        FormField champAdresse = nouveauChamp("Adresse", adresse, false, null);
        FormField champCnps = nouveauChamp("Numéro CNPS", numCnps, false, null);
        FormField champContribuable = nouveauChamp("Numéro contribuable", numContribuable, false, null);
        FormField champBanque = nouveauChamp("Banque", banque, false, null);
        FormField champCompte = nouveauChamp("Numéro de compte", numCompte, false, null);

        champDateEmbauche = nouveauChamp("Date d'embauche", dateEmbauche, true, null);
        champTypeContrat = nouveauChamp("Type de contrat", typeContrat, true, null);
        champDateFinContrat = nouveauChamp("Fin de contrat", dateFinContrat, false, "Obligatoire pour un CDD.");
        champSalaireBase = nouveauChamp("Salaire de base (FCFA)", salaireBase, true, "Montant mensuel brut.");
        champSalaireBase.setMontant(true);
        FormField champPoste = nouveauChamp("Poste", poste, false, null);
        FormField champService = nouveauChamp("Service", service, false, null);

        VBox champsBox = new VBox(20);
        champsBox.getStyleClass().add("form-sections");
        champsBox
                .getChildren()
                .add(section(
                        "Identité",
                        grille(
                                champMatricule,
                                champNom,
                                champPrenom,
                                champNaissance,
                                champSexe,
                                champSituation,
                                champEnfants)));
        champsBox.getChildren().add(section("Contact", grille(champEmail, champTelephone, champAdresse)));
        champsBox.getChildren().add(section("Administration", grille(champCnps, champContribuable)));
        champsBox.getChildren().add(section("Coordonnées bancaires", grille(champBanque, champCompte)));
        if (mode == Mode.CREATION) {
            champsBox
                    .getChildren()
                    .add(section(
                            "Contrat initial",
                            grille(
                                    champTypeContrat,
                                    champDateEmbauche,
                                    champDateFinContrat,
                                    champSalaireBase,
                                    champPoste,
                                    champService)));
        }

        ScrollPane defilement = new ScrollPane(champsBox);
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setMaxHeight(480);
        defilement.setPrefViewportHeight(460);
        defilement.getStyleClass().add("form-scroll");
        VBox.setVgrow(defilement, Priority.ALWAYS);

        getChildren().addAll(messageHost, defilement);

        if (employe != null) {
            remplir(employe);
        }
        typeContrat.valueProperty().addListener((observable, ancien, nouveau) -> mettreAJourDateFin());
        mettreAJourDateFin();
    }

    /** Valide et construit le DTO de creation, ou retourne vide si la saisie est invalide. */
    public Optional<NouvelEmployeDto> nouvelEmploye() {
        if (mode != Mode.CREATION || !validerCommun(true)) {
            return Optional.empty();
        }
        return Optional.of(new NouvelEmployeDto(
                matricule.getText().strip(),
                nom.getText().strip(),
                prenom.getText().strip(),
                dateNaissance.getValue(),
                sexeChoisi(),
                situationChoisie(),
                nombreEnfantsSaisi(),
                texte(adresse),
                texte(telephone),
                texte(email),
                texte(numCnps),
                texte(numContribuable),
                texte(banque),
                texte(numCompte),
                dateEmbauche.getValue(),
                typeContrat.getValue(),
                dateFinContrat.getValue(),
                Objects.requireNonNull(montantSaisi(), "Le salaire de base est obligatoire."),
                texte(poste),
                texte(service)));
    }

    /** Valide et construit le DTO de modification, ou retourne vide si la saisie est invalide. */
    public Optional<ModifierEmployeDto> modification() {
        if (mode != Mode.MODIFICATION || !validerCommun(false)) {
            return Optional.empty();
        }
        return Optional.of(new ModifierEmployeDto(
                matricule.getText().strip(),
                nom.getText().strip(),
                prenom.getText().strip(),
                dateNaissance.getValue(),
                sexeChoisi(),
                situationChoisie(),
                nombreEnfantsSaisi(),
                texte(adresse),
                texte(telephone),
                texte(email),
                texte(numCnps),
                texte(numContribuable),
                texte(banque),
                texte(numCompte)));
    }

    /** Affiche une erreur metier sans effacer les valeurs saisies. */
    public void afficherErreur(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(this::effacerMessage);
        messageHost.getChildren().setAll(banniere);
        messageHost.setVisible(true);
        messageHost.setManaged(true);
        if (message.toLowerCase(Locale.FRANCE).contains("matricule")) {
            champMatricule.setErreur(message);
        }
    }

    /** Efface le bandeau d'erreur global. */
    public void effacerMessage() {
        messageHost.getChildren().clear();
        messageHost.setVisible(false);
        messageHost.setManaged(false);
    }

    /** Donne le focus au premier champ. */
    public void demanderFocus() {
        champMatricule.demanderFocus();
    }

    private boolean validerCommun(boolean creation) {
        effacerErreurs();
        FormField premierEnErreur = null;

        if (matricule.getText() == null || matricule.getText().isBlank()) {
            champMatricule.setErreur("Le matricule est obligatoire.");
            premierEnErreur = premierEnErreur == null ? champMatricule : premierEnErreur;
        }
        if (nom.getText() == null || nom.getText().isBlank()) {
            premierEnErreur = signaler(premierEnErreur, champDe(nom), "Le nom est obligatoire.");
        }
        if (prenom.getText() == null || prenom.getText().isBlank()) {
            premierEnErreur = signaler(premierEnErreur, champDe(prenom), "Le prénom est obligatoire.");
        }
        if (email.getText() != null
                && !email.getText().isBlank()
                && !EMAIL.matcher(email.getText().strip()).matches()) {
            premierEnErreur = signaler(premierEnErreur, champDe(email), "L'adresse email n'est pas valide.");
        }
        if (!nombreEnfants.getText().isBlank() && !nombreEnfants.getText().matches("[0-9]+")) {
            premierEnErreur = signaler(
                    premierEnErreur, champDe(nombreEnfants), "Le nombre d'enfants doit être un entier positif.");
        }

        if (creation) {
            if (dateEmbauche.getValue() == null) {
                champDateEmbauche.setErreur("La date d'embauche est obligatoire.");
                premierEnErreur = premierEnErreur == null ? champDateEmbauche : premierEnErreur;
            }
            if (typeContrat.getValue() == null) {
                champTypeContrat.setErreur("Le type de contrat est obligatoire.");
                premierEnErreur = premierEnErreur == null ? champTypeContrat : premierEnErreur;
            }
            TypeContrat type = typeContrat.getValue();
            if (type != null && type.exigeDateFin() && dateFinContrat.getValue() == null) {
                champDateFinContrat.setErreur("Un CDD doit avoir une date de fin.");
                premierEnErreur = premierEnErreur == null ? champDateFinContrat : premierEnErreur;
            }
            if (dateFinContrat.getValue() != null
                    && dateEmbauche.getValue() != null
                    && dateFinContrat.getValue().isBefore(dateEmbauche.getValue())) {
                champDateFinContrat.setErreur("La date de fin ne peut pas précéder la date d'embauche.");
                premierEnErreur = premierEnErreur == null ? champDateFinContrat : premierEnErreur;
            }
            if (salaireBase.getText() == null || salaireBase.getText().isBlank()) {
                champSalaireBase.setErreur("Le salaire de base est obligatoire.");
                premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
            } else if (montantSaisi() == null) {
                champSalaireBase.setErreur("Le salaire doit être un montant en FCFA.");
                premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
            } else if (montantSaisi().signum() <= 0) {
                champSalaireBase.setErreur("Le salaire doit être strictement positif.");
                premierEnErreur = premierEnErreur == null ? champSalaireBase : premierEnErreur;
            }
            if (dateNaissance.getValue() != null
                    && dateEmbauche.getValue() != null
                    && !dateNaissance.getValue().isBefore(dateEmbauche.getValue())) {
                premierEnErreur = signaler(
                        premierEnErreur,
                        champDe(dateNaissance),
                        "La date de naissance doit précéder la date d'embauche.");
            }
        }

        if (premierEnErreur != null) {
            premierEnErreur.demanderFocus();
            return false;
        }
        return true;
    }

    private static FormField signaler(@Nullable FormField premier, FormField champ, String message) {
        champ.setErreur(message);
        return premier == null ? champ : premier;
    }

    private FormField champDe(TextField controle) {
        for (FormField champ : champs) {
            if (Objects.equals(champ.controle(), controle)) {
                return champ;
            }
        }
        throw new IllegalStateException("Champ de formulaire introuvable.");
    }

    private FormField champDe(DatePicker controle) {
        for (FormField champ : champs) {
            if (Objects.equals(champ.controle(), controle)) {
                return champ;
            }
        }
        throw new IllegalStateException("Champ de formulaire introuvable.");
    }

    private FormField nouveauChamp(
            String libelle, javafx.scene.control.Control controle, boolean requis, @Nullable String aide) {
        FormField champ = new FormField(libelle, controle);
        champ.setRequis(requis);
        champ.setAide(aide);
        champs.add(champ);
        return champ;
    }

    private static VBox section(String titre, GridPane grille) {
        Label libelle = new Label(titre.toUpperCase(Locale.FRANCE));
        libelle.getStyleClass().add("form-section-title");
        VBox section = new VBox(10, libelle, grille);
        section.getStyleClass().add("form-section");
        return section;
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

    private void configurerDates() {
        configurerDate(dateNaissance);
        configurerDate(dateEmbauche);
        configurerDate(dateFinContrat);
        dateEmbauche.setValue(LocalDate.now(ZoneId.systemDefault()));
        dateNaissance.setAccessibleText("Date de naissance de l'employé");
        dateEmbauche.setAccessibleText("Date d'embauche de l'employé");
        dateFinContrat.setAccessibleText("Date de fin du contrat");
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

    private void configurerSexe() {
        sexe.getItems().setAll(NON_RENSEIGNE, "Masculin", "Féminin");
        sexe.setValue(NON_RENSEIGNE);
        sexe.setAccessibleText("Sexe administratif");
    }

    private void configurerSituation() {
        situationFamiliale.getItems().setAll(NON_RENSEIGNE, "Célibataire", "Marié(e)", "Divorcé(e)", "Veuf(ve)");
        situationFamiliale.setValue(NON_RENSEIGNE);
        situationFamiliale.setAccessibleText("Situation familiale");
    }

    private void configurerTypeContrat() {
        typeContrat.getItems().setAll(TypeContrat.values());
        typeContrat.setValue(TypeContrat.CDI);
        typeContrat.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable TypeContrat type) {
                return type == null ? "" : LibellesEmploye.typeContrat(type);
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
        typeContrat.setAccessibleText("Type de contrat");
    }

    private void mettreAJourDateFin() {
        boolean cdd = typeContrat.getValue() == TypeContrat.CDD;
        dateFinContrat.setDisable(!cdd);
        champDateFinContrat.setAide(cdd ? "Obligatoire pour un CDD." : "Sans objet pour ce type de contrat.");
        if (!cdd) {
            dateFinContrat.setValue(null);
            champDateFinContrat.setErreur(null);
        }
    }

    private void remplir(EmployeDto employe) {
        matricule.setText(employe.matricule());
        nom.setText(employe.nom());
        prenom.setText(employe.prenom());
        dateNaissance.setValue(employe.dateNaissance());
        sexe.setValue(LibellesEmploye.sexe(employe.sexe()));
        situationFamiliale.setValue(
                employe.situationFamiliale() == null
                                || employe.situationFamiliale().isBlank()
                        ? NON_RENSEIGNE
                        : employe.situationFamiliale());
        nombreEnfants.setText(String.valueOf(employe.nombreEnfants()));
        email.setText(valeur(employe.email()));
        telephone.setText(valeur(employe.telephone()));
        adresse.setText(valeur(employe.adresse()));
        numCnps.setText(valeur(employe.numCnps()));
        numContribuable.setText(valeur(employe.numContribuable()));
        banque.setText(valeur(employe.banque()));
        numCompte.setText(valeur(employe.numCompte()));
    }

    private void effacerErreurs() {
        effacerMessage();
        champs.forEach(champ -> champ.setErreur(null));
    }

    private @Nullable Sexe sexeChoisi() {
        return switch (sexe.getValue() == null ? NON_RENSEIGNE : sexe.getValue()) {
            case "Masculin" -> Sexe.M;
            case "Féminin" -> Sexe.F;
            default -> null;
        };
    }

    private @Nullable String situationChoisie() {
        String valeur = situationFamiliale.getValue();
        return valeur == null || NON_RENSEIGNE.equals(valeur) ? null : valeur;
    }

    private int nombreEnfantsSaisi() {
        String valeur = nombreEnfants.getText();
        return valeur == null || valeur.isBlank() ? 0 : Integer.parseInt(valeur);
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

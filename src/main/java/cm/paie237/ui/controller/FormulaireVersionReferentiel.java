package cm.paie237.ui.controller;

import cm.paie237.application.dto.NouvelleVersionReferentielDto;
import cm.paie237.application.dto.ParametrePaieDto;
import cm.paie237.application.dto.ParametrePaieSaisieDto;
import cm.paie237.application.dto.TrancheIRPPDto;
import cm.paie237.application.dto.TrancheIRPPSaisieDto;
import cm.paie237.application.dto.VersionReferentielDto;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.FormField;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import javafx.geometry.Pos;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.jspecify.annotations.Nullable;

/**
 * Formulaire de creation d'une nouvelle version datee du referentiel.
 *
 * <p>Les codes et les libelles sont repris de la version source et ne sont pas
 * editables : la nouvelle version est une evolution complete du referentiel, jamais une
 * modification d'une version existante. Seuls les taux, plafonds, bornes et la date
 * d'effet sont saisis. Une saisie invalide est signalee sans effacer les valeurs.</p>
 */
final class FormulaireVersionReferentiel extends VBox {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final LocalDate dateMin;
    private final DatePicker dateEffet = new DatePicker();
    private final FormField champDate = new FormField("Date d'effet", dateEffet);
    private final VBox messageHost = new VBox();
    private final List<LigneParametre> lignesParametres = new ArrayList<>();
    private final List<LigneTranche> lignesTranches = new ArrayList<>();

    FormulaireVersionReferentiel(VersionReferentielDto source, LocalDate dateMin) {
        this.dateMin = dateMin;
        getStyleClass().add("settings-form");
        setSpacing(20);

        Banner rappel = new Banner(
                Banner.Variante.INFO,
                "La version du " + DATE.format(source.dateDebut()) + " reste inchangée. "
                        + "Les bulletins déjà calculés conservent leurs taux figés.");
        rappel.setFermable(false);

        dateEffet.setValue(dateMin);
        dateEffet.setEditable(false);
        dateEffet.setPromptText("jj/mm/aaaa");
        dateEffet.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable LocalDate date) {
                return formaterDate(date);
            }

            @Override
            public @Nullable LocalDate fromString(String texte) {
                return lireDate(texte);
            }
        });
        champDate.setRequis(true);
        champDate.setAide(
                "La nouvelle version s'appliquera à partir de cette date. " + "Elle doit suivre la version existante.");
        messageHost.setSpacing(8);

        getChildren().addAll(rappel, messageHost, champDate);
        getChildren().add(construireSectionParametres(source));
        getChildren().add(construireSectionBareme(source));
    }

    private VBox construireSectionParametres(VersionReferentielDto source) {
        VBox section = new VBox(12);
        section.getStyleClass().add("settings-form-section");
        Label titre = new Label("Paramètres et taux");
        titre.getStyleClass().add("card-title");
        Label aide = new Label("Taux exprimés en pourcentage (4,2 pour 4,20 %). Les codes et assiettes "
                + "sont repris de la version source.");
        aide.getStyleClass().add("text-small");
        aide.setWrapText(true);
        section.getChildren().addAll(titre, aide);

        for (ParametrePaieDto parametre : source.parametres()) {
            VBox ligne = new VBox(6);
            ligne.getStyleClass().add("settings-form-row");

            Label code = new Label(parametre.code());
            code.getStyleClass().add("settings-code");
            Label libelle = new Label(parametre.libelle());
            libelle.getStyleClass().add("text-strong");
            Label assiette = new Label(parametre.assiette().libelle());
            assiette.getStyleClass().addAll("badge", "badge-neutral");
            Region espace = new Region();
            HBox.setHgrow(espace, Priority.ALWAYS);
            HBox entete = new HBox(8, code, libelle, espace, assiette);
            entete.setAlignment(Pos.CENTER_LEFT);

            TextField tauxSalarie = champTaux();
            FormField champSalarie = new FormField("Taux salarié (%)", tauxSalarie);
            champSalarie.setRequis(true);
            champSalarie.setMontant(false);
            champSalarie.setMaxWidth(Double.MAX_VALUE);
            tauxSalarie.setText(formaterTaux(parametre.tauxSalarie()));

            TextField tauxPatronal = champTaux();
            FormField champPatronal = new FormField("Taux patronal (%)", tauxPatronal);
            champPatronal.setRequis(true);
            champPatronal.setMaxWidth(Double.MAX_VALUE);
            tauxPatronal.setText(formaterTaux(parametre.tauxPatronal()));

            TextField plafond = new TextField();
            FormField champPlafond = new FormField("Plafond (FCFA)", plafond);
            champPlafond.setMontant(true);
            champPlafond.setMaxWidth(Double.MAX_VALUE);
            boolean plafondUtilise = parametre.utilisePlafond();
            champPlafond.setRequis(plafondUtilise);
            if (!plafondUtilise) {
                plafond.setDisable(true);
                plafond.clear();
                plafond.setPromptText("Non utilisé");
                champPlafond.setAide("Seul le plafond CNPS pension est appliqué par le moteur.");
            } else if (parametre.plafond() == null) {
                plafond.clear();
                champPlafond.setAide("Plafond obligatoire pour le calcul CNPS.");
            } else {
                plafond.setText(MoneyText.formater(parametre.plafond()));
            }

            HBox champs = new HBox(12, champSalarie, champPatronal, champPlafond);
            HBox.setHgrow(champSalarie, Priority.ALWAYS);
            HBox.setHgrow(champPatronal, Priority.ALWAYS);
            HBox.setHgrow(champPlafond, Priority.ALWAYS);
            ligne.getChildren().addAll(entete, champs);
            section.getChildren().add(ligne);
            lignesParametres.add(new LigneParametre(parametre, champSalarie, champPatronal, champPlafond));
        }
        return section;
    }

    private VBox construireSectionBareme(VersionReferentielDto source) {
        VBox section = new VBox(12);
        section.getStyleClass().add("settings-form-section");
        Label titre = new Label("Barème IRPP");
        titre.getStyleClass().add("card-title");
        Label aide = new Label("Les tranches doivent rester contiguës. Seule la dernière tranche est ouverte.");
        aide.getStyleClass().add("text-small");
        aide.setWrapText(true);
        section.getChildren().addAll(titre, aide);

        List<TrancheIRPPDto> tranches = source.baremeIrpp();
        for (int index = 0; index < tranches.size(); index++) {
            TrancheIRPPDto tranche = tranches.get(index);
            boolean derniere = index == tranches.size() - 1;
            VBox ligne = new VBox(6);
            ligne.getStyleClass().add("settings-form-row");
            Label numero = new Label("Tranche " + (index + 1));
            numero.getStyleClass().add("settings-code");

            TextField borneMin = new TextField();
            FormField champMin = new FormField("Borne min (FCFA)", borneMin);
            champMin.setMontant(true);
            champMin.setRequis(true);
            champMin.setMaxWidth(Double.MAX_VALUE);
            borneMin.setText(MoneyText.formater(tranche.borneMin()));

            TextField borneMax = new TextField();
            FormField champMax = new FormField("Borne max (FCFA)", borneMax);
            champMax.setMontant(true);
            champMax.setRequis(!derniere);
            champMax.setMaxWidth(Double.MAX_VALUE);
            if (derniere) {
                borneMax.setDisable(true);
                borneMax.setPromptText("Ouverte");
                champMax.setAide("Dernière tranche ouverte : aucune borne maximale.");
            } else if (tranche.borneMax() != null) {
                borneMax.setText(MoneyText.formater(tranche.borneMax()));
            }

            TextField taux = champTaux();
            FormField champTaux = new FormField("Taux (%)", taux);
            champTaux.setRequis(true);
            champTaux.setMaxWidth(Double.MAX_VALUE);
            taux.setText(formaterTaux(tranche.taux()));

            HBox champs = new HBox(12, champMin, champMax, champTaux);
            HBox.setHgrow(champMin, Priority.ALWAYS);
            HBox.setHgrow(champMax, Priority.ALWAYS);
            HBox.setHgrow(champTaux, Priority.ALWAYS);
            ligne.getChildren().addAll(numero, champs);
            section.getChildren().add(ligne);
            lignesTranches.add(new LigneTranche(derniere, champMin, champMax, champTaux));
        }
        return section;
    }

    /**
     * Valide la saisie et construit le DTO applicatif.
     *
     * @return version saisie, ou vide si un champ est invalide
     */
    @SuppressWarnings("NullAway") // Les nullabilites sont verifiees champ par champ.
    Optional<NouvelleVersionReferentielDto> dto() {
        effacerErreurs();
        FormField premierEnErreur = null;

        LocalDate date = dateEffet.getValue();
        if (date == null) {
            champDate.setErreur("La date d'effet est obligatoire.");
            premierEnErreur = champDate;
        } else if (date.isBefore(dateMin)) {
            champDate.setErreur("La date d'effet doit être au moins le " + DATE.format(dateMin) + ".");
            premierEnErreur = champDate;
        }

        List<ParametrePaieSaisieDto> parametres = new ArrayList<>();
        for (LigneParametre ligne : lignesParametres) {
            BigDecimal salarie = taux(ligne.champSalarie());
            BigDecimal patronal = taux(ligne.champPatronal());
            BigDecimal plafond = ligne.source().utilisePlafond() ? montant(ligne.champPlafond(), false) : null;
            premierEnErreur = premierErreur(premierEnErreur, ligne.champSalarie());
            premierEnErreur = premierErreur(premierEnErreur, ligne.champPatronal());
            premierEnErreur = premierErreur(premierEnErreur, ligne.champPlafond());
            if (ligne.source().utilisePlafond()
                    && plafond == null
                    && !ligne.champPlafond().estEnErreur()) {
                ligne.champPlafond().setErreur("Le plafond est obligatoire pour le calcul CNPS.");
                premierEnErreur = premierEnErreur == null ? ligne.champPlafond() : premierEnErreur;
            }
            parametres.add(new ParametrePaieSaisieDto(
                    ligne.source().code(),
                    ligne.source().libelle(),
                    ligne.source().assiette(),
                    salarie,
                    patronal,
                    plafond));
        }

        List<TrancheIRPPSaisieDto> tranches = new ArrayList<>();
        for (LigneTranche ligne : lignesTranches) {
            BigDecimal borneMin = montant(ligne.champMin(), true);
            BigDecimal borneMax = ligne.derniere() ? null : montant(ligne.champMax(), true);
            BigDecimal taux = taux(ligne.champTaux());
            premierEnErreur = premierErreur(premierEnErreur, ligne.champMin());
            premierEnErreur = premierErreur(premierEnErreur, ligne.champMax());
            premierEnErreur = premierErreur(premierEnErreur, ligne.champTaux());
            tranches.add(new TrancheIRPPSaisieDto(borneMin, borneMax, taux));
        }

        if (premierEnErreur != null) {
            premierEnErreur.demanderFocus();
            return Optional.empty();
        }
        return Optional.of(new NouvelleVersionReferentielDto(date, parametres, tranches));
    }

    private @Nullable BigDecimal taux(FormField champ) {
        TextField controle = (TextField) champ.controle();
        String texte = controle.getText();
        if (texte == null || texte.isBlank()) {
            champ.setErreur("Le taux est obligatoire.");
            return null;
        }
        try {
            BigDecimal pourcentage = new BigDecimal(texte.strip().replace(',', '.'));
            if (pourcentage.signum() < 0 || pourcentage.compareTo(BigDecimal.valueOf(100)) > 0) {
                champ.setErreur("Le taux doit être compris entre 0 et 100 %.");
                return null;
            }
            return pourcentage
                    .movePointLeft(2)
                    .setScale(6, RoundingMode.HALF_UP)
                    .stripTrailingZeros();
        } catch (NumberFormatException ex) {
            champ.setErreur("Saisissez un taux en pourcentage (ex. 4,2).");
            return null;
        }
    }

    private @Nullable BigDecimal montant(FormField champ, boolean obligatoire) {
        TextField controle = (TextField) champ.controle();
        SaisiePlafond.Resultat resultat = SaisiePlafond.analyser(controle.getText(), obligatoire);
        if (resultat.estEnErreur()) {
            champ.setErreur(resultat.erreur());
        }
        return resultat.valeur();
    }

    private TextField champTaux() {
        TextField champ = new TextField();
        champ.setPromptText("0,0");
        return champ;
    }

    private static @Nullable FormField premierErreur(@Nullable FormField premier, FormField champ) {
        return premier == null && champ.estEnErreur() ? champ : premier;
    }

    void afficherErreur(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(this::effacerMessage);
        messageHost.getChildren().setAll(banniere);
        if (message.toLowerCase(Locale.FRANCE).contains("date")) {
            champDate.setErreur(message);
        }
    }

    void effacerErreurs() {
        effacerMessage();
        champDate.setErreur(null);
        for (LigneParametre ligne : lignesParametres) {
            ligne.champSalarie().setErreur(null);
            ligne.champPatronal().setErreur(null);
            ligne.champPlafond().setErreur(null);
        }
        for (LigneTranche ligne : lignesTranches) {
            ligne.champMin().setErreur(null);
            ligne.champMax().setErreur(null);
            ligne.champTaux().setErreur(null);
        }
    }

    private void effacerMessage() {
        messageHost.getChildren().clear();
    }

    void demanderFocus() {
        dateEffet.requestFocus();
    }

    static String formaterDate(@Nullable LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    static @Nullable LocalDate lireDate(@Nullable String texte) {
        return texte == null || texte.isBlank() ? null : LocalDate.parse(texte, DATE);
    }

    private static String formaterTaux(BigDecimal taux) {
        BigDecimal pourcentage = taux.multiply(BigDecimal.valueOf(100))
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros();
        if (pourcentage.scale() < 2) {
            pourcentage = pourcentage.setScale(2, RoundingMode.HALF_UP);
        }
        return pourcentage.toPlainString().replace('.', ',');
    }

    /** Formatage des montants pour les champs de saisie. */
    private static final class MoneyText {
        private MoneyText() {}

        static String formater(BigDecimal montant) {
            return montant.setScale(0, RoundingMode.HALF_UP).toPlainString();
        }
    }

    private record LigneParametre(
            ParametrePaieDto source, FormField champSalarie, FormField champPatronal, FormField champPlafond) {
        LigneParametre {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(champSalarie, "champSalarie");
            Objects.requireNonNull(champPatronal, "champPatronal");
            Objects.requireNonNull(champPlafond, "champPlafond");
        }
    }

    private record LigneTranche(boolean derniere, FormField champMin, FormField champMax, FormField champTaux) {
        LigneTranche {
            Objects.requireNonNull(champMin, "champMin");
            Objects.requireNonNull(champMax, "champMax");
            Objects.requireNonNull(champTaux, "champTaux");
        }
    }
}

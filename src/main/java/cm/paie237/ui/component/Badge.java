package cm.paie237.ui.component;

import java.util.Locale;
import javafx.scene.control.Label;

/**
 * Badge de statut.
 *
 * <p>Le libelle porte toujours l'information : la couleur ne suffit jamais a
 * distinguer deux etats. Les cinq variantes reprennent les jetons de statut du
 * design system.</p>
 */
public final class Badge extends Label {

    /** Variantes de statut disponibles. */
    public enum Variante {
        /** Succes. */
        SUCCES("success"),
        /** Avertissement. */
        AVERTISSEMENT("warning"),
        /** Erreur ou action destructive. */
        DANGER("danger"),
        /** Etat neutre. */
        NEUTRE("neutral"),
        /** Information. */
        INFO("info");

        private final String classe;

        Variante(String classe) {
            this.classe = classe;
        }

        /**
         * Suffixe de classe CSS de la variante.
         *
         * @return suffixe sans prefixe
         */
        public String classe() {
            return classe;
        }
    }

    private Variante variante;

    /**
     * Cree un badge.
     *
     * @param texte libelle affiche en majuscules
     * @param variante variante de statut
     */
    public Badge(String texte, Variante variante) {
        super(texte.toUpperCase(Locale.FRANCE));
        this.variante = variante;
        getStyleClass().addAll("badge", "badge-" + variante.classe());
        setMinHeight(22);
        setPrefHeight(22);
        setMaxHeight(22);
    }

    /**
     * Change le libelle en conservant la variante.
     *
     * @param texte nouveau libelle
     */
    public void setTexte(String texte) {
        setText(texte.toUpperCase(Locale.FRANCE));
    }

    /**
     * Change la variante de statut.
     *
     * @param variante nouvelle variante
     */
    public void setVariante(Variante variante) {
        getStyleClass().remove("badge-" + this.variante.classe());
        this.variante = variante;
        getStyleClass().add("badge-" + variante.classe());
    }

    /**
     * Variante courante.
     *
     * @return variante
     */
    public Variante variante() {
        return variante;
    }
}

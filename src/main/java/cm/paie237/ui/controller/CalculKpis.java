package cm.paie237.ui.controller;

import cm.paie237.application.dto.EtatPaieVueDto;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Modele d'affichage des KPI du resultat de calcul, sans dependance JavaFX.
 *
 * <p>Le presentateur conserve une generation des valeurs et une colonne courante :
 * une nouvelle valeur force un nouveau rendu meme si la largeur, donc le nombre de
 * colonnes, ne change pas. C'est ce cas qui manquait apres un recalcul a 1280 px.</p>
 */
final class CalculKpis {

    private static final double LARGEUR_QUATRE_COLONNES = 1000;

    private CalculKpis() {}

    record Valeur(String libelle, String valeur, String unite, String indication, boolean accent) {}

    static List<Valeur> valeurs(EtatPaieVueDto vue) {
        return List.of(
                new Valeur("Masse salariale brute", formater(vue.totaux().totalBrut()), "FCFA", "Brut figé", false),
                new Valeur(
                        "Total des retenues",
                        formater(vue.totaux().totalRetenues()),
                        "FCFA",
                        "Cotisations et impôts",
                        false),
                new Valeur(
                        "Net à payer", formater(vue.totaux().totalNet()), "FCFA", "Après retenues et avances", false),
                new Valeur(
                        "Coût employeur",
                        formater(vue.totaux().totalCoutEmployeur()),
                        "FCFA",
                        "Brut et cotisations patronales",
                        true));
    }

    static int colonnes(double largeur) {
        return largeur >= LARGEUR_QUATRE_COLONNES ? 4 : 2;
    }

    static List<List<Valeur>> disposer(List<Valeur> valeurs, int colonnes) {
        List<List<Valeur>> lignes = new ArrayList<>();
        for (int debut = 0; debut < valeurs.size(); debut += colonnes) {
            lignes.add(List.copyOf(valeurs.subList(debut, Math.min(debut + colonnes, valeurs.size()))));
        }
        return List.copyOf(lignes);
    }

    static String formater(BigDecimal montant) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setGroupingUsed(true);
        format.setMaximumFractionDigits(0);
        format.setMinimumFractionDigits(0);
        return format.format(montant).replace('\u00A0', '\u202F');
    }

    /** Presentateur qui force un rendu quand les valeurs changent, meme a largeur egale. */
    static final class Presenter {

        private List<Valeur> valeurs = List.of();
        private long generation;
        private long renduGeneration = -1;
        private int colonnes = -1;

        /** Remplace les valeurs a afficher et incremente la generation. */
        void setValeurs(List<Valeur> nouvelles) {
            valeurs = List.copyOf(nouvelles);
            generation++;
        }

        /** Indique si un nouveau rendu est necessaire pour cette largeur. */
        boolean doitRendre(double largeur) {
            int cible = colonnes(largeur);
            return generation != renduGeneration || cible != colonnes;
        }

        /** Construit les lignes de cartes pour cette largeur. */
        List<List<Valeur>> rendre(double largeur) {
            colonnes = colonnes(largeur);
            renduGeneration = generation;
            return disposer(valeurs, colonnes);
        }
    }
}

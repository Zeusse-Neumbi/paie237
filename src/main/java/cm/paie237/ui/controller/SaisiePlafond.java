package cm.paie237.ui.controller;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Analyse d'un plafond saisi dans le formulaire de version.
 *
 * <p>Un plafond optionnel vide est valide et vaut {@code null}. Un texte non vide doit
 * etre un montant FCFA entier : une saisie ambigue comme {@code 12,5} ou {@code -5} est
 * refusee et doit bloquer l'enregistrement, meme lorsque le champ est optionnel.</p>
 */
final class SaisiePlafond {

    private SaisiePlafond() {}

    /**
     * Resultat d'analyse d'un plafond.
     *
     * @param valeur valeur valide, ou {@code null} si vide
     * @param erreur message d'erreur, ou {@code null} si valide
     */
    record Resultat(@Nullable BigDecimal valeur, @Nullable String erreur) {

        Resultat {
            if (valeur != null && erreur != null) {
                throw new IllegalArgumentException("Un resultat valide ne porte pas d'erreur.");
            }
        }

        boolean estValide() {
            return erreur == null;
        }

        boolean estEnErreur() {
            return erreur != null;
        }
    }

    /**
     * Analyse une saisie de plafond.
     *
     * @param texte texte saisi, ou {@code null}
     * @param obligatoire vrai si le champ est obligatoire
     * @return valeur valide ou erreur explicite
     */
    static Resultat analyser(@Nullable String texte, boolean obligatoire) {
        SaisieNumerique.Resultat resultat = SaisieNumerique.analyser(texte, false);
        if (resultat.etat() == SaisieNumerique.Etat.VIDE) {
            return obligatoire ? new Resultat(null, "Le montant est obligatoire.") : new Resultat(null, null);
        }
        if (resultat.etat() == SaisieNumerique.Etat.INVALIDE) {
            return new Resultat(null, SaisieNumerique.messageFormat(false));
        }
        return new Resultat(Objects.requireNonNull(resultat.valeur()), null);
    }
}

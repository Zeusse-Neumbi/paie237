package cm.paie237.ui.controller;

import javafx.scene.Node;
import javafx.scene.Parent;

/**
 * Pont de developpement entre le harnais de captures et les etats transverses.
 *
 * <p>Classe placee dans les sources de test : elle n'est jamais packagee dans
 * l'application. Elle force un etat reel du controleur pour produire les preuves
 * 1440x1024 et 1280x800 sans ajouter de fausse affordance a l'ecran.</p>
 */
public final class ParametresEtatBridge {

    /** Etat transversal a forcer. */
    public enum Etat {
        CHARGEMENT,
        VIDE,
        AUCUN_RESULTAT,
        ERREUR
    }

    private ParametresEtatBridge() {}

    /**
     * Applique un etat au controleur deja charge.
     *
     * @param racine racine de la page Parametres
     * @param etat etat a afficher
     */
    public static void appliquer(Node racine, Etat etat) {
        ParametresController controleur = controleur(racine);
        switch (etat) {
            case CHARGEMENT -> controleur.afficherChargement();
            case VIDE -> controleur.afficherVide();
            case AUCUN_RESULTAT -> controleur.rechercherVersions("version-introuvable-2026");
            case ERREUR ->
                controleur.afficherErreur(
                        "La base de démonstration n'a pas pu être lue. Vérifiez le fichier puis réessayez.");
        }
        if (racine instanceof Parent parent) {
            parent.applyCss();
            parent.layout();
        }
    }

    private static ParametresController controleur(Node racine) {
        Object valeur = racine.getUserData();
        if (valeur instanceof ParametresController controleur) {
            return controleur;
        }
        throw new IllegalStateException("Controleur Parametres absent de la racine.");
    }
}

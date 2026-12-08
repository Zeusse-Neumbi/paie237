package cm.paie237.ui.maintenance;

/** Resultat du choix d'un fichier dans l'ecran de maintenance. */
public enum EtatSelection {

    /** Un chemin a ete choisi. */
    PRETE,

    /** L'utilisateur a annule le dialogue. */
    ANNULE,

    /** L'utilisateur n'est pas administrateur : le dialogue n'a pas ete ouvert. */
    REFUSE
}

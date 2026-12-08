package cm.paie237.ui.maintenance;

/** Etat final d'une operation de sauvegarde ou de restauration. */
public enum EtatOperation {

    /** L'operation a reussi. */
    SUCCES,

    /** L'utilisateur a annule avant toute operation. */
    ANNULE,

    /** Le role ou la session ne permet pas l'operation. */
    REFUSE,

    /** La session est expiree ou le compte n'est plus valide. */
    SESSION_EXPIREE,

    /** L'operation a echoue ; la base reste dans son etat precedent. */
    ECHEC
}

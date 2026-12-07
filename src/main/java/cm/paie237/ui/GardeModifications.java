package cm.paie237.ui;

/**
 * Contrat optionnel d'un ecran qui conserve des modifications non enregistrees.
 *
 * <p>Le shell interroge la garde avant de changer de route ou de periode. La garde
 * decide elle-meme comment confirmer l'abandon : elle peut annuler l'action ou la
 * reprendre apres confirmation. Un ecran sans modifications repond {@code false} et
 * laisse passer l'action sans confirmation.</p>
 */
public interface GardeModifications {

    /**
     * Indique si l'ecran contient des modifications non enregistrees.
     *
     * @return {@code true} si une confirmation est necessaire
     */
    boolean aDesModifications();

    /**
     * Indique si une operation de sauvegarde est en cours.
     *
     * <p>Une garde occupee ne doit jamais etre remplacee : le shell bloque la
     * navigation, le rafraichissement et la fermeture jusqu'a la fin du lot.</p>
     *
     * @return {@code true} si l'ecran doit rester en place
     */
    default boolean estOccupe() {
        return false;
    }

    /**
     * Demande confirmation avant d'executer l'abandon.
     *
     * @param abandon action a executer si l'utilisateur confirme
     */
    void confirmerAbandon(Runnable abandon);
}

package cm.paie237.ui.controller;

import cm.paie237.ui.GardeModifications;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Decision commune de navigation face a une garde de modifications.
 *
 * <p>Une garde occupee bloque l'action : l'ecran ne doit pas etre remplace pendant un
 * enregistrement. Une garde avec des modifications demande confirmation ; l'action
 * n'est executee que si la garde la reprend. Sans garde, l'action passe directement.</p>
 */
final class NavigationGarde {

    private NavigationGarde() {}

    /**
     * Execute une action selon l'etat de la garde.
     *
     * @param garde garde courante, ou {@code null}
     * @param action action de navigation, d'actualisation ou de deconnexion
     * @param surOccupe action executee si un enregistrement est en cours
     */
    static void executer(@Nullable GardeModifications garde, Runnable action, Runnable surOccupe) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(surOccupe, "surOccupe");
        if (garde == null) {
            action.run();
            return;
        }
        if (garde.estOccupe()) {
            surOccupe.run();
            return;
        }
        if (garde.aDesModifications()) {
            garde.confirmerAbandon(action);
            return;
        }
        action.run();
    }
}

package cm.paie237;

import cm.paie237.config.ModeSmoke;
import javafx.application.Application;

/**
 * Point d'entree executable. Cette classe separee evite l'erreur "JavaFX runtime
 * components are missing" lorsque l'application est lancee depuis un IDE ou un jar.
 *
 * <p>Le mode smoke ({@code --smoke-test} ou {@code PAIE237_SMOKE=true}) initialise et
 * verifie la base avant tout appel a JavaFX, puis rend la main avec un code de sortie
 * exploitable par la CI des paquets natifs.</p>
 */
public final class Launcher {

    private Launcher() {}

    public static void main(String[] args) {
        if (ModeSmoke.estDemande(args)) {
            int code = ModeSmoke.executer();
            if (code != 0) {
                System.exit(code);
            }
            return;
        }
        Application.launch(Paie237Application.class, args);
    }
}

package cm.paie237;

import javafx.application.Application;

/**
 * Point d'entree executable. Cette classe separee evite l'erreur "JavaFX runtime
 * components are missing" lorsque l'application est lancee depuis un IDE ou un jar.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(Paie237Application.class, args);
    }
}

package cm.paie237.config;

import java.nio.file.Path;

/** Emplacements de donnees de l'application. */
public final class AppPaths {

    private AppPaths() {
    }

    public static Path dossierDonnees() {
        String surcharge = System.getenv("PAIE237_HOME");
        if (surcharge != null && !surcharge.isBlank()) {
            return Path.of(surcharge);
        }
        return Path.of(System.getProperty("user.home"), ".paie237");
    }

    public static Path baseDeDonnees() {
        String surcharge = System.getenv("PAIE237_DB");
        if (surcharge != null && !surcharge.isBlank()) {
            return Path.of(surcharge);
        }
        return dossierDonnees().resolve("paie.db");
    }

    public static Path dossierExports() {
        return dossierDonnees().resolve("exports");
    }
}

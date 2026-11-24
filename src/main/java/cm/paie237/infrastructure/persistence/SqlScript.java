package cm.paie237.infrastructure.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Execute les scripts SQL multi-instructions du dossier {@code db}.
 *
 * <p>Le decoupage est volontairement simple : une instruction se termine par un point-virgule
 * en fin de ligne, sauf a l'interieur d'un declencheur SQLite delimite par
 * {@code BEGIN ... END;}. Ce format couvre le schema du projet et evite d'ajouter une
 * dependance de migration pour le squelette.</p>
 */
public final class SqlScript {

    private SqlScript() {
    }

    public static String lireRessource(String chemin) {
        try (InputStream flux = SqlScript.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                throw new IllegalStateException("Ressource SQL introuvable : " + chemin);
            }
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Lecture impossible de la ressource " + chemin, ex);
        }
    }

    public static void executer(Connection connection, String script) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String instruction : decouper(script)) {
                statement.execute(instruction);
            }
        }
    }

    /**
     * Decoupe le script en instructions executables. Les commentaires seuls et les lignes
     * vides sont ignores ; les blocs de declencheurs sont conserves entiers.
     */
    public static List<String> decouper(String script) {
        List<String> instructions = new ArrayList<>();
        StringBuilder courante = new StringBuilder();
        boolean dansTrigger = false;

        for (String ligne : script.split("\\R")) {
            String trim = ligne.strip();
            if (trim.isEmpty()) {
                if (dansTrigger) {
                    courante.append('\n');
                }
                continue;
            }
            if (trim.startsWith("--")) {
                if (dansTrigger) {
                    courante.append(ligne).append('\n');
                }
                continue;
            }

            courante.append(ligne).append('\n');
            String majuscules = trim.toUpperCase(Locale.ROOT);

            if (!dansTrigger && majuscules.startsWith("CREATE TRIGGER")) {
                dansTrigger = true;
            }

            if (dansTrigger) {
                if (majuscules.equals("END;")) {
                    instructions.add(courante.toString().strip());
                    courante.setLength(0);
                    dansTrigger = false;
                }
            } else if (trim.endsWith(";")) {
                instructions.add(courante.toString().strip());
                courante.setLength(0);
            }
        }

        if (!courante.toString().isBlank()) {
            instructions.add(courante.toString().strip());
        }
        return instructions;
    }
}

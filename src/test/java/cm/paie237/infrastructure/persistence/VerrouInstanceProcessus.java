package cm.paie237.infrastructure.persistence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Processus auxiliaire du test de verrou inter-processus.
 *
 * <p>Il acquiert {@link VerrouInstance} puis attend la fermeture de son entree standard.
 * Le test parent verifie qu'une seconde acquisition, dans un autre processus, echoue.</p>
 */
public final class VerrouInstanceProcessus {

    private VerrouInstanceProcessus() {}

    @SuppressWarnings("try")
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage : <base> <fichier-pret>");
        }
        Path base = Path.of(Objects.requireNonNull(args[0], "Base obligatoire."));
        Path pret = Path.of(Objects.requireNonNull(args[1], "Fichier de synchronisation obligatoire."));
        try (VerrouInstance verrou = VerrouInstance.acquerir(base)) {
            Files.writeString(pret, "verrouille");
            System.out.println("VERROUILLE");
            System.out.flush();
            System.in.read();
        }
    }
}

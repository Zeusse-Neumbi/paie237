package cm.paie237.ui.maintenance;

import java.nio.file.Path;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Resultat d'une selection de fichier.
 *
 * @param etat etat de la selection
 * @param chemin chemin choisi uniquement lorsque l'etat est {@link EtatSelection#PRETE}
 */
public record ResultatSelection(
        EtatSelection etat, @Nullable Path chemin) {

    public ResultatSelection {
        Objects.requireNonNull(etat, "L'etat de selection est obligatoire.");
        if (etat == EtatSelection.PRETE && chemin == null) {
            throw new IllegalArgumentException("Un chemin est obligatoire pour une selection prete.");
        }
        if (etat != EtatSelection.PRETE && chemin != null) {
            throw new IllegalArgumentException("Un chemin ne peut pas accompagner une selection annulee ou refusee.");
        }
    }

    public static ResultatSelection prete(Path chemin) {
        return new ResultatSelection(EtatSelection.PRETE, Objects.requireNonNull(chemin, "Le chemin est obligatoire."));
    }

    public static ResultatSelection annulee() {
        return new ResultatSelection(EtatSelection.ANNULE, null);
    }

    public static ResultatSelection refusee() {
        return new ResultatSelection(EtatSelection.REFUSE, null);
    }
}

package cm.paie237.domain.document;

import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import java.util.Objects;

/**
 * Ligne d'un etat des paies : le bulletin fige et le salarie qu'il concerne.
 *
 * <p>Le couple est deja resolu par le cas d'usage ; l'adaptateur de document n'a donc
 * aucune recherche a effectuer et se contente de mettre en forme les donnees figees.</p>
 */
public record LigneEtatPaie(Bulletin bulletin, Employe employe) {

    public LigneEtatPaie {
        Objects.requireNonNull(bulletin, "Le bulletin est obligatoire.");
        Objects.requireNonNull(employe, "L'employe est obligatoire.");
        if (employe.id() != null && !employe.id().equals(bulletin.employeId())) {
            throw new IllegalArgumentException("Le bulletin ne correspond pas a l'employe.");
        }
    }
}

package cm.paie237.domain.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entree du journal d'audit. La table SQLite interdit toute modification et toute
 * suppression : seules les insertions sont autorisees.
 */
public record JournalAudit(
        Long id,
        Long utilisateurId,
        String action,
        String entite,
        Long entiteId,
        String valeurAvant,
        String valeurApres,
        LocalDateTime horodatage,
        String machine,
        String description
) {

    public JournalAudit {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("L'action est obligatoire.");
        }
        if (entite == null || entite.isBlank()) {
            throw new IllegalArgumentException("L'entite est obligatoire.");
        }
        Objects.requireNonNull(horodatage, "L'horodatage est obligatoire.");
    }

    public static JournalAudit maintenant(Long utilisateurId, String action, String entite,
                                          Long entiteId, String avant, String apres, String description) {
        return new JournalAudit(null, utilisateurId, action, entite, entiteId, avant, apres,
                LocalDateTime.now(), System.getProperty("user.name", "poste"), description);
    }
}

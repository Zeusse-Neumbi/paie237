package cm.paie237.domain.model;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Entree du journal d'audit. La table SQLite interdit toute modification et toute
 * suppression : seules les insertions sont autorisees.
 */
public record JournalAudit(
        @Nullable Long id,
        @Nullable Long utilisateurId,
        String action,
        String entite,
        @Nullable Long entiteId,
        @Nullable String valeurAvant,
        @Nullable String valeurApres,
        LocalDateTime horodatage,
        @Nullable String machine,
        @Nullable String description) {

    public JournalAudit {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("L'action est obligatoire.");
        }
        if (entite == null || entite.isBlank()) {
            throw new IllegalArgumentException("L'entite est obligatoire.");
        }
        Objects.requireNonNull(horodatage, "L'horodatage est obligatoire.");
    }

    public static JournalAudit maintenant(
            @Nullable Long utilisateurId,
            String action,
            String entite,
            @Nullable Long entiteId,
            @Nullable String avant,
            @Nullable String apres,
            @Nullable String description) {
        return new JournalAudit(
                null,
                utilisateurId,
                action,
                entite,
                entiteId,
                avant,
                apres,
                LocalDateTime.now(ZoneId.systemDefault()),
                System.getProperty("user.name", "poste"),
                description);
    }
}

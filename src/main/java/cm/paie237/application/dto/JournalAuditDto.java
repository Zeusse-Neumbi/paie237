package cm.paie237.application.dto;

import cm.paie237.domain.model.JournalAudit;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Vue d'une entree du journal d'audit destinee a l'interface d'administration.
 *
 * <p>Le DTO ne transporte que les colonnes du journal et le login courant de l'auteur.
 * Aucun mot de passe, hash ou secret n'est expose.</p>
 */
public record JournalAuditDto(
        @Nullable Long id,
        @Nullable Long utilisateurId,
        @Nullable String utilisateurLogin,
        String action,
        String entite,
        @Nullable Long entiteId,
        @Nullable String valeurAvant,
        @Nullable String valeurApres,
        LocalDateTime horodatage,
        @Nullable String machine,
        @Nullable String description) {

    public static JournalAuditDto depuis(JournalAudit entree, @Nullable String utilisateurLogin) {
        return new JournalAuditDto(
                entree.id(),
                entree.utilisateurId(),
                utilisateurLogin,
                entree.action(),
                entree.entite(),
                entree.entiteId(),
                entree.valeurAvant(),
                entree.valeurApres(),
                entree.horodatage(),
                entree.machine(),
                entree.description());
    }
}

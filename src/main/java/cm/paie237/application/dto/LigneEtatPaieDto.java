package cm.paie237.application.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Ligne de l'etat des paies : un bulletin fige et le service du contrat en vigueur.
 *
 * @param bulletin bulletin fige
 * @param service service du contrat a la fin de la periode, ou {@code null}
 */
public record LigneEtatPaieDto(
        BulletinDto bulletin, @Nullable String service) {

    public LigneEtatPaieDto {
        Objects.requireNonNull(bulletin, "Le bulletin est obligatoire.");
        if (service != null && service.isBlank()) {
            service = null;
        }
    }

    public Long employeId() {
        return bulletin.employeId();
    }

    public String matricule() {
        return bulletin.matricule();
    }

    public String nomComplet() {
        return bulletin.nomComplet();
    }
}

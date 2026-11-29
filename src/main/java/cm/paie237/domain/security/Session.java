package cm.paie237.domain.security;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Session ouverte apres une authentification reussie. */
public record Session(Utilisateur utilisateur, Instant ouverteLe) {

    public Session {
        Objects.requireNonNull(utilisateur, "L'utilisateur est obligatoire.");
        Objects.requireNonNull(ouverteLe, "La date d'ouverture est obligatoire.");
    }

    public @Nullable Long utilisateurId() {
        return utilisateur.id();
    }

    public String nomComplet() {
        return utilisateur.nomComplet();
    }

    public Role role() {
        return utilisateur.role();
    }

    public boolean estAdministrateur() {
        return utilisateur.role().estAdministrateur();
    }
}

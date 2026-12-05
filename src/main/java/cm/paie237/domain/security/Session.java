package cm.paie237.domain.security;

import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Session ouverte apres une authentification reussie.
 *
 * <p>Une session expire au plus tard {@link #DUREE_VIE} apres son ouverture. L'expiration
 * est une premiere barriere : toute operation sensible doit aussi revalider en base que
 * le compte est toujours actif, que son role est inchange et que son mot de passe n'a pas
 * ete reinitialise. Le role porte par la session ne sert qu'a l'affichage.</p>
 */
public record Session(Utilisateur utilisateur, Instant ouverteLe, Instant expireLe) {

    /** Duree de vie maximale d'une session. */
    public static final Duration DUREE_VIE = Duration.ofHours(8);

    public Session {
        Objects.requireNonNull(utilisateur, "L'utilisateur est obligatoire.");
        Objects.requireNonNull(ouverteLe, "La date d'ouverture est obligatoire.");
        Objects.requireNonNull(expireLe, "La date d'expiration est obligatoire.");
        if (!expireLe.isAfter(ouverteLe)) {
            throw new IllegalArgumentException("La date d'expiration doit suivre la date d'ouverture.");
        }
        if (expireLe.isAfter(ouverteLe.plus(DUREE_VIE))) {
            throw new IllegalArgumentException(
                    "La date d'expiration ne peut pas depasser la duree de vie maximale de la session.");
        }
    }

    /** Ouvre une session avec la duree de vie par defaut. */
    public Session(Utilisateur utilisateur, Instant ouverteLe) {
        this(
                utilisateur,
                Objects.requireNonNull(ouverteLe, "La date d'ouverture est obligatoire."),
                Objects.requireNonNull(ouverteLe, "La date d'ouverture est obligatoire.")
                        .plus(DUREE_VIE));
    }

    /** Vrai des l'instant d'expiration inclus. */
    public boolean estExpiree(Instant maintenant) {
        Objects.requireNonNull(maintenant, "La date de reference est obligatoire.");
        return !maintenant.isBefore(expireLe);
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

    /**
     * Indication d'affichage uniquement.
     *
     * <p>Ne jamais l'utiliser pour autoriser une operation sensible : le role doit etre
     * relu en base par le controle de session central.</p>
     */
    public boolean estAdministrateur() {
        return utilisateur.role().estAdministrateur();
    }
}

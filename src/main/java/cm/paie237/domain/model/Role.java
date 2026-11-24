package cm.paie237.domain.model;

/** Profils d'acces prevus par la matrice des permissions. */
public enum Role {
    ADMIN,
    COMPTABLE;

    public boolean estAdministrateur() {
        return this == ADMIN;
    }
}

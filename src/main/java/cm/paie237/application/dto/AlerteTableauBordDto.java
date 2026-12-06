package cm.paie237.application.dto;

import org.jspecify.annotations.Nullable;

/**
 * Alerte calculee du tableau de bord.
 *
 * <p>Aucune alerte n'est fabriquee : chaque instance provient d'un controle reel sur
 * les employes, leurs contrats ou leurs donnees administratives.</p>
 */
public record AlerteTableauBordDto(
        Type type,
        String titre,
        String description,
        @Nullable Long employeId,
        String matricule) {

    /** Nature de l'alerte et gravite associee. */
    public enum Type {
        /** Numero CNPS absent sur une fiche employe active. */
        CNPS_MANQUANT(Gravite.AVERTISSEMENT),
        /** Contrat CDD dont la fin tombe dans les trente prochains jours. */
        CONTRAT_EXPIRE_BIENTOT(Gravite.AVERTISSEMENT),
        /** Employe actif sans contrat en vigueur sur la periode. */
        SANS_CONTRAT_ACTIF(Gravite.DANGER);

        private final Gravite gravite;

        Type(Gravite gravite) {
            this.gravite = gravite;
        }

        public Gravite gravite() {
            return gravite;
        }
    }

    /** Niveau d'attention visuel et textuel. */
    public enum Gravite {
        DANGER,
        AVERTISSEMENT
    }

    /** Gravite derivee du type, pour ne jamais diverger. */
    public Gravite gravite() {
        return type.gravite();
    }
}

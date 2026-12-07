package cm.paie237.application.dto;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Ecart entre le bulletin courant d'un employe et celui de la periode precedente.
 *
 * @param employeId employe concerne
 * @param matricule matricule
 * @param nomComplet nom lisible
 * @param service service du contrat, ou {@code null}
 * @param brutPrecedent brut de la periode precedente, zero si absent
 * @param brutCourant brut de la periode courante, zero si absent
 * @param netPrecedent net de la periode precedente, zero si absent
 * @param netCourant net de la periode courante, zero si absent
 * @param ecartBrut difference de brut
 * @param ecartNet difference de net
 * @param explication cause en langage clair
 * @param nouveau vrai si l'employe n'avait pas de bulletin precedent
 * @param supprime vrai si l'employe n'a pas de bulletin courant
 * @param revue vrai si l'ecart a ete marque revu
 */
public record VariancePaieDto(
        Long employeId,
        String matricule,
        String nomComplet,
        @Nullable String service,
        BigDecimal brutPrecedent,
        BigDecimal brutCourant,
        BigDecimal netPrecedent,
        BigDecimal netCourant,
        BigDecimal ecartBrut,
        BigDecimal ecartNet,
        String explication,
        boolean nouveau,
        boolean supprime,
        boolean revue) {

    public VariancePaieDto {
        Objects.requireNonNull(employeId, "L'employe est obligatoire.");
        Objects.requireNonNull(matricule, "Le matricule est obligatoire.");
        Objects.requireNonNull(nomComplet, "Le nom est obligatoire.");
        Objects.requireNonNull(brutPrecedent, "Le brut precedent est obligatoire.");
        Objects.requireNonNull(brutCourant, "Le brut courant est obligatoire.");
        Objects.requireNonNull(netPrecedent, "Le net precedent est obligatoire.");
        Objects.requireNonNull(netCourant, "Le net courant est obligatoire.");
        Objects.requireNonNull(ecartBrut, "L'ecart de brut est obligatoire.");
        Objects.requireNonNull(ecartNet, "L'ecart de net est obligatoire.");
        explication = obligatoire(explication, "explication");
        if (service != null && service.isBlank()) {
            service = null;
        }
    }

    /** Valeur absolue de l'ecart de net, pour le tri. */
    public BigDecimal ecartNetAbsolu() {
        return ecartNet.abs();
    }

    /** Indique si l'ecart doit etre examine avant validation. */
    public boolean estSignificatif() {
        return nouveau || supprime || ecartNet.signum() != 0;
    }

    private static String obligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le champ " + champ + " de la variance est obligatoire.");
        }
        return valeur.strip();
    }
}

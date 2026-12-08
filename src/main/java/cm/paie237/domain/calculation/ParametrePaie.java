package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Parametre de paie versionne : taux salarie et patronal, assiette et plafond
 * eventuel.
 *
 * <p>Les taux sont des fractions decimales comprises entre 0 et 1 : 0.042 pour
 * 4,20 %. Un plafond est un montant entier en FCFA strictement positif. Une
 * assiette {@link AssiettePaie#BRUT_PLAFONNE} exige un plafond.</p>
 */
public record ParametrePaie(
        String code,
        String libelle,
        AssiettePaie assiette,
        BigDecimal tauxSalarie,
        BigDecimal tauxPatronal,
        @Nullable BigDecimal plafond) {

    public ParametrePaie {
        Objects.requireNonNull(code, "Le code du parametre est obligatoire.");
        Objects.requireNonNull(libelle, "Le libelle du parametre est obligatoire.");
        Objects.requireNonNull(assiette, "L'assiette du parametre est obligatoire.");
        Objects.requireNonNull(tauxSalarie, "Le taux salarie est obligatoire.");
        Objects.requireNonNull(tauxPatronal, "Le taux patronal est obligatoire.");
        code = code.strip();
        libelle = libelle.strip();
        if (code.isEmpty()) {
            throw new IllegalArgumentException("Le code du parametre ne peut pas etre vide.");
        }
        if (libelle.isEmpty()) {
            throw new IllegalArgumentException("Le libelle du parametre ne peut pas etre vide.");
        }
        verifierTaux(tauxSalarie, "salarie", code);
        verifierTaux(tauxPatronal, "patronal", code);
        if (plafond != null) {
            if (plafond.signum() <= 0) {
                throw new IllegalArgumentException("Le plafond de " + code + " doit etre strictement positif.");
            }
            if (plafond.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("Le plafond de " + code + " doit etre un montant entier en FCFA.");
            }
        }
        if (assiette == AssiettePaie.BRUT_PLAFONNE && plafond == null) {
            throw new IllegalArgumentException(
                    "Le plafond de " + code + " est obligatoire pour une assiette plafonnee.");
        }
    }

    private static void verifierTaux(BigDecimal taux, String nature, String code) {
        if (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(
                    "Le taux " + nature + " de " + code + " doit etre compris entre 0 et 1.");
        }
    }
}

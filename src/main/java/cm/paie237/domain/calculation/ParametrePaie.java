package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Parametre de paie versionne : taux salarie et patronal, assiette et plafond
 * eventuel.
 *
 * <p>Les taux sont des fractions decimales comprises entre 0 et 1 : 0.042 pour
 * 4,20 %. Un plafond est un montant entier en FCFA strictement positif. Seul le
 * plafond de {@code CNPS_PENSION} est applique par le moteur : il plafonne la base
 * CNPS commune a la pension, aux prestations familiales et aux accidents du travail.
 * Les autres parametres ne doivent donc pas porter de plafond, meme lorsque leur
 * assiette est {@link AssiettePaie#BRUT_PLAFONNE}.</p>
 */
public record ParametrePaie(
        String code,
        String libelle,
        AssiettePaie assiette,
        BigDecimal tauxSalarie,
        BigDecimal tauxPatronal,
        @Nullable BigDecimal plafond) {

    private static final Set<String> CODES_AVEC_PLAFOND = Set.of("CNPS_PENSION");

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
        if (plafondUtilise(code) && plafond == null) {
            throw new IllegalArgumentException("Le plafond de " + code + " est obligatoire.");
        }
        if (!plafondUtilise(code) && plafond != null) {
            throw new IllegalArgumentException("Le plafond de " + code + " n'est pas utilise par le moteur de paie.");
        }
        if (plafond != null) {
            if (plafond.signum() <= 0) {
                throw new IllegalArgumentException("Le plafond de " + code + " doit etre strictement positif.");
            }
            if (plafond.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("Le plafond de " + code + " doit etre un montant entier en FCFA.");
            }
        }
    }

    /**
     * Indique si le plafond de ce parametre est applique par le moteur.
     *
     * @return vrai pour le seul plafond CNPS pension
     */
    public boolean utilisePlafond() {
        return plafondUtilise(code);
    }

    /**
     * Indique si un code de parametre porte un plafond applique par le moteur.
     *
     * @param code code du parametre
     * @return vrai pour {@code CNPS_PENSION}
     */
    public static boolean plafondUtilise(String code) {
        return CODES_AVEC_PLAFOND.contains(code.strip());
    }

    private static void verifierTaux(BigDecimal taux, String nature, String code) {
        if (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(
                    "Le taux " + nature + " de " + code + " doit etre compris entre 0 et 1.");
        }
    }
}

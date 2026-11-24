package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Referentiel de paie applicable a une date donnee.
 *
 * <p>Les taux sont exprimes en fractions decimales : 0.042 pour 4,20 %. Les valeurs de
 * {@link #reference2026()} correspondent au referentiel initial du rapport ; en
 * production, l'adaptateur SQLite recharge les versions datees de {@code parametre_paie},
 * {@code bareme_irpp} et {@code parametre_app}.</p>
 */
public record ReferentielPaie(
        BigDecimal tauxCnpsPensionSalarie,
        BigDecimal tauxCnpsPensionPatronal,
        BigDecimal tauxPrestationsFamiliales,
        BigDecimal tauxAccidentTravail,
        BigDecimal tauxCfcSalarie,
        BigDecimal tauxCfcPatronal,
        BigDecimal tauxFne,
        BigDecimal tauxCac,
        BigDecimal plafondCnpsMensuel,
        BigDecimal abattementFraisProfessionnels,
        BigDecimal abattementAnnuelIrpp,
        BigDecimal seuilExonerationIrppMensuel,
        int joursOuvrablesMois,
        List<TrancheIRPP> baremeIrpp
) {

    public ReferentielPaie {
        Objects.requireNonNull(tauxCnpsPensionSalarie, "taux CNPS salarie");
        Objects.requireNonNull(tauxCnpsPensionPatronal, "taux CNPS patronal");
        Objects.requireNonNull(tauxPrestationsFamiliales, "taux prestations familiales");
        Objects.requireNonNull(tauxAccidentTravail, "taux accidents du travail");
        Objects.requireNonNull(tauxCfcSalarie, "taux CFC salarie");
        Objects.requireNonNull(tauxCfcPatronal, "taux CFC patronal");
        Objects.requireNonNull(tauxFne, "taux FNE");
        Objects.requireNonNull(tauxCac, "taux CAC");
        Objects.requireNonNull(plafondCnpsMensuel, "plafond CNPS");
        Objects.requireNonNull(abattementFraisProfessionnels, "abattement frais professionnels");
        Objects.requireNonNull(abattementAnnuelIrpp, "abattement annuel IRPP");
        Objects.requireNonNull(seuilExonerationIrppMensuel, "seuil d'exoneration IRPP");
        Objects.requireNonNull(baremeIrpp, "bareme IRPP");
        if (plafondCnpsMensuel.signum() <= 0) {
            throw new IllegalArgumentException("Le plafond CNPS doit etre strictement positif.");
        }
        if (joursOuvrablesMois < 1 || joursOuvrablesMois > 31) {
            throw new IllegalArgumentException("Le nombre de jours ouvrables doit etre compris entre 1 et 31.");
        }
        if (baremeIrpp.isEmpty()) {
            throw new IllegalArgumentException("Le bareme IRPP ne peut pas etre vide.");
        }
        baremeIrpp = List.copyOf(baremeIrpp);
    }

    /** Referentiel initial du rapport : taux et bareme CGI 2026. */
    public static ReferentielPaie reference2026() {
        return new ReferentielPaie(
                new BigDecimal("0.042"),
                new BigDecimal("0.042"),
                new BigDecimal("0.07"),
                new BigDecimal("0.0175"),
                new BigDecimal("0.01"),
                new BigDecimal("0.015"),
                new BigDecimal("0.01"),
                new BigDecimal("0.10"),
                new BigDecimal("750000"),
                new BigDecimal("0.30"),
                new BigDecimal("500000"),
                new BigDecimal("62000"),
                20,
                List.of(
                        new TrancheIRPP(BigDecimal.ZERO, new BigDecimal("2000000"), new BigDecimal("0.10")),
                        new TrancheIRPP(new BigDecimal("2000000"), new BigDecimal("3000000"), new BigDecimal("0.15")),
                        new TrancheIRPP(new BigDecimal("3000000"), new BigDecimal("5000000"), new BigDecimal("0.25")),
                        new TrancheIRPP(new BigDecimal("5000000"), null, new BigDecimal("0.35"))
                )
        );
    }

    /** Impot annuel theorique avant centimes additionnels. */
    public BigDecimal calculerImpotAnnuel(BigDecimal baseAnnuelle) {
        return baremeIrpp.stream()
                .map(tranche -> tranche.impot(baseAnnuelle))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Resultat complet et fige du moteur de paie.
 *
 * <p>{@code netAvantAvances} est le net avant deduction des avances ;
 * {@code netAPayer} est le net effectivement verse. Les avances sont tracees separement
 * car elles ne sont ni imposables ni soumises a cotisations.</p>
 */
public record BulletinCalcule(
        BigDecimal brut,
        BigDecimal brutImposable,
        BigDecimal baseCnps,
        BigDecimal baseCfc,
        BigDecimal cotisationsSalarie,
        BigDecimal cfcSalarie,
        BigDecimal irpp,
        BigDecimal cac,
        BigDecimal autresRetenues,
        BigDecimal avances,
        BigDecimal netAvantAvances,
        BigDecimal netAPayer,
        BigDecimal cotisationsPatronales,
        BigDecimal coutEmployeur,
        List<LigneCalculee> lignes
) {

    public BulletinCalcule {
        brut = nonNegatif(brut, "brut");
        brutImposable = nonNegatif(brutImposable, "brut imposable");
        baseCnps = nonNegatif(baseCnps, "base CNPS");
        baseCfc = nonNegatif(baseCfc, "base CFC");
        cotisationsSalarie = nonNegatif(cotisationsSalarie, "cotisations salarie");
        cfcSalarie = nonNegatif(cfcSalarie, "CFC salarie");
        irpp = nonNegatif(irpp, "IRPP");
        cac = nonNegatif(cac, "CAC");
        autresRetenues = nonNegatif(autresRetenues, "autres retenues");
        avances = nonNegatif(avances, "avances");
        netAvantAvances = nonNegatif(netAvantAvances, "net avant avances");
        netAPayer = nonNegatif(netAPayer, "net a payer");
        cotisationsPatronales = nonNegatif(cotisationsPatronales, "cotisations patronales");
        coutEmployeur = nonNegatif(coutEmployeur, "cout employeur");
        Objects.requireNonNull(lignes, "Les lignes du bulletin sont obligatoires.");
        lignes = List.copyOf(lignes);
    }

    public static BigDecimal nonNegatif(BigDecimal valeur, String champ) {
        Objects.requireNonNull(valeur, "Le champ " + champ + " est obligatoire.");
        if (valeur.signum() < 0) {
            throw new IllegalArgumentException("Le champ " + champ + " ne peut pas etre negatif.");
        }
        return valeur;
    }

    public BigDecimal totalRetenues() {
        return cotisationsSalarie.add(irpp).add(cac).add(autresRetenues).add(avances);
    }
}

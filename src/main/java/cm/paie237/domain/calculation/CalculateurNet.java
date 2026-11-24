package cm.paie237.domain.calculation;

import cm.paie237.domain.exception.RegleMetierException;

import java.math.BigDecimal;

/** Etape 4 du moteur : net a payer et cout employeur. */
public final class CalculateurNet {

    public ResultatNet calculer(BigDecimal brut, BigDecimal cotisationsSalarie,
                                BigDecimal irpp, BigDecimal cac, BigDecimal autresRetenues,
                                BigDecimal avances, BigDecimal cotisationsPatronales) {
        BigDecimal netAvantAvances = brut
                .subtract(cotisationsSalarie)
                .subtract(irpp)
                .subtract(cac)
                .subtract(autresRetenues);

        if (netAvantAvances.signum() < 0) {
            throw new RegleMetierException(
                    "Les retenues depassent le salaire brut : verifiez les elements saisis.");
        }

        BigDecimal netAPayer = netAvantAvances.subtract(avances);
        if (netAPayer.signum() < 0) {
            throw new RegleMetierException(
                    "L'avance sur salaire depasse le net disponible pour la periode.");
        }

        BigDecimal coutEmployeur = brut.add(cotisationsPatronales);
        return new ResultatNet(netAvantAvances, netAPayer, coutEmployeur);
    }

    public record ResultatNet(
            BigDecimal netAvantAvances,
            BigDecimal netAPayer,
            BigDecimal coutEmployeur
    ) {
    }
}

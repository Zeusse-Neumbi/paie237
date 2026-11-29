package cm.paie237.domain.calculation;

import cm.paie237.domain.model.SensLigne;
import java.math.BigDecimal;
import java.util.List;

/**
 * Etape 2 du moteur : cotisations salariales et patronales.
 *
 * <p>Chaque ligne est arrondie au franc avant sommation : le total du bulletin est donc
 * exactement egal a la somme des lignes affichees (exigence T19).</p>
 */
public final class CalculateurCotisations {

    public ResultatCotisations calculer(
            BigDecimal brut, BigDecimal brutSoumisCnps, BigDecimal brutSoumisCfc, ReferentielPaie referentiel) {
        BigDecimal baseCnps = brutSoumisCnps.max(BigDecimal.ZERO).min(referentiel.plafondCnpsMensuel());
        BigDecimal baseCfc = ArrondiMonetaire.auMillierInferieur(brutSoumisCfc.max(BigDecimal.ZERO));

        BigDecimal cnpsSalarie = ArrondiMonetaire.arrondir(
                ArrondiMonetaire.appliquerTaux(baseCnps, referentiel.tauxCnpsPensionSalarie()));
        BigDecimal cfcSalarie =
                ArrondiMonetaire.arrondir(ArrondiMonetaire.appliquerTaux(baseCfc, referentiel.tauxCfcSalarie()));

        BigDecimal cnpsPatronal = ArrondiMonetaire.arrondir(
                ArrondiMonetaire.appliquerTaux(baseCnps, referentiel.tauxCnpsPensionPatronal()));
        BigDecimal prestationsFamiliales = ArrondiMonetaire.arrondir(
                ArrondiMonetaire.appliquerTaux(baseCnps, referentiel.tauxPrestationsFamiliales()));
        BigDecimal accidentsTravail = ArrondiMonetaire.arrondir(
                ArrondiMonetaire.appliquerTaux(brutSoumisCnps.max(BigDecimal.ZERO), referentiel.tauxAccidentTravail()));
        BigDecimal cfcPatronal =
                ArrondiMonetaire.arrondir(ArrondiMonetaire.appliquerTaux(baseCfc, referentiel.tauxCfcPatronal()));
        BigDecimal fne = ArrondiMonetaire.arrondir(
                ArrondiMonetaire.appliquerTaux(brut.max(BigDecimal.ZERO), referentiel.tauxFne()));

        BigDecimal cotisationsSalarie = cnpsSalarie.add(cfcSalarie);
        BigDecimal cotisationsPatronales = cnpsPatronal
                .add(prestationsFamiliales)
                .add(accidentsTravail)
                .add(cfcPatronal)
                .add(fne);

        List<LigneCalculee> lignes = List.of(
                new LigneCalculee(
                        "CNPS_PENSION",
                        "CNPS - pension",
                        SensLigne.RETENUE,
                        baseCnps,
                        referentiel.tauxCnpsPensionSalarie(),
                        cnpsSalarie,
                        70),
                new LigneCalculee(
                        "CFC",
                        "Credit foncier",
                        SensLigne.RETENUE,
                        baseCfc,
                        referentiel.tauxCfcSalarie(),
                        cfcSalarie,
                        80),
                new LigneCalculee(
                        "CNPS_PENSION_PATRONAL",
                        "CNPS - pension (employeur)",
                        SensLigne.INFORMATION,
                        baseCnps,
                        referentiel.tauxCnpsPensionPatronal(),
                        cnpsPatronal,
                        71),
                new LigneCalculee(
                        "CNPS_PF_PATRONAL",
                        "CNPS - prestations familiales (employeur)",
                        SensLigne.INFORMATION,
                        baseCnps,
                        referentiel.tauxPrestationsFamiliales(),
                        prestationsFamiliales,
                        72),
                new LigneCalculee(
                        "CNPS_AT_PATRONAL",
                        "CNPS - accidents du travail (employeur)",
                        SensLigne.INFORMATION,
                        brutSoumisCnps.max(BigDecimal.ZERO),
                        referentiel.tauxAccidentTravail(),
                        accidentsTravail,
                        73),
                new LigneCalculee(
                        "CFC_PATRONAL",
                        "Credit foncier (employeur)",
                        SensLigne.INFORMATION,
                        baseCfc,
                        referentiel.tauxCfcPatronal(),
                        cfcPatronal,
                        81),
                new LigneCalculee(
                        "FNE",
                        "Fonds national de l'emploi (employeur)",
                        SensLigne.INFORMATION,
                        brut.max(BigDecimal.ZERO),
                        referentiel.tauxFne(),
                        fne,
                        84));

        return new ResultatCotisations(
                baseCnps, baseCfc, cnpsSalarie, cfcSalarie, cotisationsSalarie, cotisationsPatronales, lignes);
    }

    public record ResultatCotisations(
            BigDecimal baseCnps,
            BigDecimal baseCfc,
            BigDecimal cnpsSalarie,
            BigDecimal cfcSalarie,
            BigDecimal cotisationsSalarie,
            BigDecimal cotisationsPatronales,
            List<LigneCalculee> lignes) {}
}

package cm.paie237.domain.calculation;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.ValidateurElementsPaie;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Etape 1 du moteur : construit le brut a partir du salaire contractuel et des elements
 * saisis. Les absences reduisent le brut et les assiettes ; les avances sont isolees car
 * elles se deduisent apres le net.
 */
public final class CalculateurBrut {

    private static final Set<String> CODES_CALCULES = Set.of("CNPS_PENSION", "CFC", "IRPP", "CAC");

    public ResultatBrut calculer(ContextePaie contexte) {
        ValidateurElementsPaie.valider(
                contexte.elements(), contexte.employe().id(), contexte.periode().id());

        BigDecimal salaireBase = contexte.contrat().salaireBase();
        BigDecimal brut = salaireBase;
        BigDecimal imposable = salaireBase;
        BigDecimal soumisCnps = salaireBase;
        BigDecimal soumisCfc = salaireBase;
        BigDecimal autresRetenues = BigDecimal.ZERO;
        BigDecimal avances = BigDecimal.ZERO;

        List<LigneCalculee> lignes = new ArrayList<>();
        lignes.add(new LigneCalculee(
                "SALAIRE_BASE", "Salaire de base", SensLigne.GAIN, salaireBase, null, salaireBase, 10));

        List<ElementPaie> elements = contexte.elements().stream()
                .filter(element -> element.rubrique().actif())
                .sorted(Comparator.comparingInt(
                                (ElementPaie element) -> element.rubrique().ordre())
                        .thenComparingInt(ElementPaie::ligneNo))
                .toList();

        for (ElementPaie element : elements) {
            Rubrique rubrique = element.rubrique();
            String code = rubrique.code();

            if ("SALAIRE_BASE".equals(code) || CODES_CALCULES.contains(code)) {
                continue;
            }

            BigDecimal montant = montant(element);
            switch (rubrique.type()) {
                case GAIN -> {
                    lignes.add(new LigneCalculee(
                            code,
                            rubrique.libelle(),
                            SensLigne.GAIN,
                            element.base().signum() > 0 ? element.base() : montant,
                            element.taux(),
                            montant,
                            rubrique.ordre()));
                    brut = brut.add(montant);
                    if (rubrique.imposable()) {
                        imposable = imposable.add(montant);
                    }
                    if (rubrique.soumisCnps()) {
                        soumisCnps = soumisCnps.add(montant);
                    }
                    if (rubrique.soumisCfc()) {
                        soumisCfc = soumisCfc.add(montant);
                    }
                }
                case RETENUE -> {
                    if ("ABSENCE".equals(code)) {
                        BigDecimal baseAbsence = element.base().signum() > 0 ? element.base() : salaireBase;
                        BigDecimal deduction = montantAbsence(
                                element, baseAbsence, contexte.referentiel().joursOuvrablesMois());
                        if (deduction.compareTo(brut) > 0) {
                            throw new RegleMetierException(
                                    "L'absence non payee depasse le salaire brut de la periode.");
                        }
                        lignes.add(new LigneCalculee(
                                code,
                                rubrique.libelle(),
                                SensLigne.RETENUE,
                                baseAbsence,
                                null,
                                deduction,
                                rubrique.ordre()));
                        brut = brut.subtract(deduction);
                        imposable = imposable.subtract(deduction).max(BigDecimal.ZERO);
                        soumisCnps = soumisCnps.subtract(deduction).max(BigDecimal.ZERO);
                        soumisCfc = soumisCfc.subtract(deduction).max(BigDecimal.ZERO);
                    } else if ("AVANCE".equals(code)) {
                        lignes.add(new LigneCalculee(
                                code,
                                rubrique.libelle(),
                                SensLigne.RETENUE,
                                BigDecimal.ZERO,
                                null,
                                montant,
                                rubrique.ordre()));
                        avances = avances.add(montant);
                    } else {
                        lignes.add(new LigneCalculee(
                                code,
                                rubrique.libelle(),
                                SensLigne.RETENUE,
                                element.base(),
                                element.taux(),
                                montant,
                                rubrique.ordre()));
                        autresRetenues = autresRetenues.add(montant);
                    }
                }
                case INFORMATION ->
                    lignes.add(new LigneCalculee(
                            code,
                            rubrique.libelle(),
                            SensLigne.INFORMATION,
                            element.base(),
                            element.taux(),
                            BigDecimal.ZERO,
                            rubrique.ordre()));
            }
        }

        if (brut.signum() < 0) {
            throw new RegleMetierException("Le brut calcule ne peut pas etre negatif.");
        }

        return new ResultatBrut(
                brut,
                imposable.max(BigDecimal.ZERO),
                soumisCnps.max(BigDecimal.ZERO),
                soumisCfc.max(BigDecimal.ZERO),
                autresRetenues,
                avances,
                lignes);
    }

    /**
     * Montant d'une ligne de gain ou de retenue. Les heures supplementaires utilisent
     * quantite x taux ; les primes peuvent etre saisies en montant ou en pourcentage.
     */
    private static BigDecimal montant(ElementPaie element) {
        if (element.montant().signum() > 0) {
            return ArrondiMonetaire.arrondir(element.montant());
        }
        if (element.quantite().signum() > 0
                && element.taux() != null
                && element.taux().signum() > 0) {
            return ArrondiMonetaire.arrondir(element.quantite().multiply(element.taux()));
        }
        if (element.base().signum() > 0
                && element.taux() != null
                && element.taux().signum() > 0) {
            return ArrondiMonetaire.arrondir(element.base().multiply(element.taux()));
        }
        return ArrondiMonetaire.arrondir(element.montant());
    }

    private static BigDecimal montantAbsence(ElementPaie element, BigDecimal base, int joursOuvrables) {
        if (element.montant().signum() > 0) {
            return ArrondiMonetaire.arrondir(element.montant());
        }
        if (element.quantite().compareTo(BigDecimal.valueOf(joursOuvrables)) > 0) {
            throw new RegleMetierException(
                    "Le nombre de jours d'absence ne peut pas depasser " + joursOuvrables + " jours.");
        }
        return base.multiply(element.quantite())
                .divide(BigDecimal.valueOf(joursOuvrables), ArrondiMonetaire.ECHELLE_CALCUL, RoundingMode.HALF_UP)
                .setScale(0, RoundingMode.HALF_UP);
    }

    public record ResultatBrut(
            BigDecimal brut,
            BigDecimal brutImposable,
            BigDecimal brutSoumisCnps,
            BigDecimal brutSoumisCfc,
            BigDecimal autresRetenues,
            BigDecimal avances,
            List<LigneCalculee> lignes) {}
}

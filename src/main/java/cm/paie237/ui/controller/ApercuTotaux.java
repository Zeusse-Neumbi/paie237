package cm.paie237.ui.controller;

import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.domain.model.StatutEmploye;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Apercu des totaux calculables pendant l'edition.
 *
 * <p>Le point de depart est le total persiste du service, deja limite aux employes
 * actifs et aux rubriques actives. Seules les cellules modifiees d'un employe actif
 * sont ajoutees. Une cellule verrouillee (rubrique inactive, plusieurs lignes ou
 * absence explicite) ou invalide ne produit aucun delta.</p>
 */
final class ApercuTotaux {

    /** Totaux calculables apres application des modifications en attente. */
    record Resultat(
            BigDecimal primes,
            BigDecimal heuresSupplementaires,
            BigDecimal absencesJours,
            BigDecimal avances,
            int nombreElements) {}

    private ApercuTotaux() {}

    /**
     * Calcule l'apercu a partir des totaux persistes et des lignes de la grille.
     *
     * @param base totaux persistes du service
     * @param lignes lignes affichees, filtrees ou non
     * @return totaux calculables avec les modifications en attente
     */
    static Resultat calculer(TotauxElementsDto base, List<ElementsController.LigneElement> lignes) {
        BigDecimal primes = base.primes();
        BigDecimal heures = base.heuresSupplementaires();
        BigDecimal absences = base.absencesJours();
        BigDecimal avances = base.avances();
        int elements = base.nombreElements();
        for (ElementsController.LigneElement ligne : lignes) {
            if (ligne.employe().statut() != StatutEmploye.ACTIF) {
                continue;
            }
            for (ElementsController.CelluleSaisie cellule : ligne.cellules().values()) {
                if (cellule.verrouillee() || cellule.invalide() || !cellule.estModifiee()) {
                    continue;
                }
                BigDecimal delta = valeur(cellule.valeur()).subtract(valeur(cellule.valeurInitiale()));
                switch (cellule.code()) {
                    case "PRIME" -> primes = primes.add(delta);
                    case "HEURE_SUP" -> heures = heures.add(delta);
                    case "ABSENCE" -> absences = absences.add(delta);
                    case "AVANCE" -> avances = avances.add(delta);
                    default -> {
                        // Aucune autre colonne n'est editable dans cette grille.
                    }
                }
                elements += cellule.elementsCourants() - cellule.elements().size();
            }
        }
        return new Resultat(primes, heures, absences, avances, Math.max(0, elements));
    }

    private static BigDecimal valeur(@Nullable BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }
}

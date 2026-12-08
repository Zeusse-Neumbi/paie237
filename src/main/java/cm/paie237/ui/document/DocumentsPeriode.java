package cm.paie237.ui.document;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Construit la liste des documents d'une periode a partir des bulletins figes.
 *
 * <p>L'etat des paies est propose en tete, puis un PDF par bulletin trie par nom. Une
 * periode sans bulletin ne produit aucun document : l'ecran affiche alors un etat vide
 * qui renvoie au calcul, sans document factice.</p>
 */
public final class DocumentsPeriode {

    private DocumentsPeriode() {}

    /**
     * Construit les lignes de documents.
     *
     * @param periode periode courante
     * @param bulletins bulletins figes de la periode
     * @return liste immuable, vide si la periode n'a aucun bulletin
     */
    public static List<DocumentLigne> construire(PeriodePaieDto periode, List<BulletinDto> bulletins) {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(bulletins, "Les bulletins sont obligatoires.");
        if (bulletins.isEmpty()) {
            return List.of();
        }
        List<DocumentLigne> documents = new ArrayList<>(bulletins.size() + 1);
        documents.add(DocumentLigne.etatPaie(periode, bulletins.size()));
        bulletins.stream()
                .sorted(Comparator.comparing(BulletinDto::nomComplet, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(BulletinDto::matricule))
                .map(bulletin -> DocumentLigne.bulletin(bulletin, periode))
                .forEach(documents::add);
        return List.copyOf(documents);
    }
}

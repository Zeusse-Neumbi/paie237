package cm.paie237.domain.repository;

import cm.paie237.domain.model.ElementPaie;
import java.util.List;
import java.util.Optional;

/** Port de persistance des elements variables de paie. */
public interface ElementPaieRepository {

    Optional<ElementPaie> findById(long id);

    List<ElementPaie> findByEmployeEtPeriode(long employeId, long periodeId);

    List<ElementPaie> findByPeriode(long periodeId);

    /**
     * Enregistre un element : insertion si son identifiant est nul, mise a jour sinon.
     *
     * <p>L'ecriture n'est acceptee que lorsque la periode concernee est en brouillon. Une
     * mise a jour verifie la periode d'origine et, si elle differe, la periode cible.</p>
     *
     * @throws cm.paie237.domain.exception.RegleMetierException si une periode concernee
     *     n'accepte pas la saisie
     */
    ElementPaie save(ElementPaie element);

    /**
     * Supprime un element si sa periode est en brouillon.
     *
     * @throws cm.paie237.domain.exception.RegleMetierException si la periode n'accepte
     *     pas la saisie
     */
    void supprimer(long id);
}

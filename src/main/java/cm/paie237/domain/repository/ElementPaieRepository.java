package cm.paie237.domain.repository;

import cm.paie237.domain.model.ElementPaie;

import java.util.List;

/** Port de persistance des elements variables de paie. */
public interface ElementPaieRepository {

    List<ElementPaie> findByEmployeEtPeriode(long employeId, long periodeId);

    List<ElementPaie> findByPeriode(long periodeId);

    ElementPaie save(ElementPaie element);

    void supprimer(long id);
}

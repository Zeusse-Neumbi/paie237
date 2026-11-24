package cm.paie237.domain.calculation;

/** Port du moteur de paie, independant de la persistance et de l'interface. */
@FunctionalInterface
public interface MoteurPaie {

    BulletinCalcule calculer(ContextePaie contexte);
}

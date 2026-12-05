package cm.paie237.ui;

import cm.paie237.ui.component.IconName;

/** Routes du shell et statut de livraison de chaque ecran. */
public enum Route {
    TABLEAU_DE_BORD("Tableau de bord", IconName.TABLEAU_DE_BORD, true),
    EMPLOYES("Employés", IconName.EMPLOYES, false),
    ELEMENTS("Éléments de paie", IconName.ELEMENTS, false),
    CALCUL("Calcul de la paie", IconName.CALCUL, false),
    ETAT("État des paies", IconName.ETAT, false),
    FICHES("Fiches de paie", IconName.FICHES, false),
    PARAMETRES("Paramètres", IconName.PARAMETRES, false);

    private final String libelle;
    private final IconName icone;
    private final boolean implemente;

    Route(String libelle, IconName icone, boolean implemente) {
        this.libelle = libelle;
        this.icone = icone;
        this.implemente = implemente;
    }

    public String libelle() {
        return libelle;
    }

    public IconName icone() {
        return icone;
    }

    public boolean estImplemente() {
        return implemente;
    }
}

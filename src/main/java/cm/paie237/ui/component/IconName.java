package cm.paie237.ui.component;

/**
 * Icones Lucide utilisees par l'interface.
 *
 * <p>Les chemins sont dessines dans une grille 24x24, avec un trait de 1,8 px.
 * Aucune dependance externe n'est necessaire : les icones sont des
 * {@code SVGPath} JavaFX.</p>
 */
public enum IconName {

    /** Tableau de bord. */
    TABLEAU_DE_BORD("M5 3 H8 A2 2 0 0 1 10 5 V8 A2 2 0 0 1 8 10 H5 A2 2 0 0 1 3 8 V5 A2 2 0 0 1 5 3 Z "
            + "M16 3 H19 A2 2 0 0 1 21 5 V8 A2 2 0 0 1 19 10 H16 A2 2 0 0 1 14 8 V5 A2 2 0 0 1 16 3 Z "
            + "M5 14 H8 A2 2 0 0 1 10 16 V19 A2 2 0 0 1 8 21 H5 A2 2 0 0 1 3 19 V16 A2 2 0 0 1 5 14 Z "
            + "M16 14 H19 A2 2 0 0 1 21 16 V19 A2 2 0 0 1 19 21 H16 A2 2 0 0 1 14 19 V16 A2 2 0 0 1 16 14 Z"),

    /** Employes. */
    EMPLOYES("M16 21 V19 A4 4 0 0 0 12 15 H6 A4 4 0 0 0 2 19 V21 "
            + "M9 3 A4 4 0 1 0 9 11 A4 4 0 1 0 9 3 Z "
            + "M22 21 V19 A4 4 0 0 0 19 15.13 "
            + "M16 3.13 A4 4 0 0 1 16 10.88"),

    /** Elements de paie. */
    ELEMENTS("M4 21 V14 M4 10 V3 M12 21 V12 M12 8 V3 M20 21 V16 M20 12 V3 " + "M1 14 H7 M9 8 H15 M17 16 H23"),

    /** Calcul de la paie. */
    CALCUL("M6 2 H18 A2 2 0 0 1 20 4 V20 A2 2 0 0 1 18 22 H6 A2 2 0 0 1 4 20 V4 A2 2 0 0 1 6 2 Z "
            + "M8 6 H16 M8 14 H8.01 M12 14 H12.01 M16 14 H16.01 "
            + "M8 18 H8.01 M12 18 H12.01 M16 18 H16.01"),

    /** Etat des paies. */
    ETAT("M5 3 H19 A2 2 0 0 1 21 5 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V5 A2 2 0 0 1 5 3 Z "
            + "M12 3 V21 M3 9 H21 M3 15 H21"),

    /** Fiches de paie. */
    FICHES("M15 2 H6 A2 2 0 0 0 4 4 V20 A2 2 0 0 0 6 22 H18 A2 2 0 0 0 20 20 V7 Z "
            + "M14 2 V6 A2 2 0 0 0 16 8 H20 "
            + "M16 13 H8 M16 17 H8 M10 9 H8"),

    /** Parametres. */
    PARAMETRES("M12 2 L14 4 L17 3 L18 6 L21 7 L20 10 L22 12 L20 14 L21 17 "
            + "L18 18 L17 21 L14 20 L12 22 L10 20 L7 21 L6 18 L3 17 "
            + "L4 14 L2 12 L4 10 L3 7 L6 6 L7 3 L10 4 Z "
            + "M15 12 A3 3 0 1 1 9 12 A3 3 0 1 1 15 12 Z"),

    /** Calendrier. */
    CALENDRIER("M8 2 V6 M16 2 V6 M5 4 H19 A2 2 0 0 1 21 6 V20 A2 2 0 0 1 19 22 H5 "
            + "A2 2 0 0 1 3 20 V6 A2 2 0 0 1 5 4 Z M3 10 H21"),

    /** Cloche de notification. */
    CLOCHE("M10.27 21 A2 2 0 0 0 13.73 21 "
            + "M3.26 15.33 A1 1 0 0 0 4 17 H20 A1 1 0 0 0 20.74 15.33 "
            + "C19.41 13.96 18 12.5 18 8 A6 6 0 0 0 6 8 C6 12.5 4.59 13.96 3.26 15.33 Z"),

    /** Chevron vers le bas. */
    CHEVRON_BAS("M6 9 L12 15 L18 9"),

    /** Chevron vers la droite. */
    CHEVRON_DROITE("M9 18 L15 12 L9 6"),

    /** Chevron vers la gauche. */
    CHEVRON_GAUCHE("M15 18 L9 12 L15 6"),

    /** Fleche vers la droite. */
    FLECHE_DROITE("M5 12 H19 M12 5 L19 12 L12 19"),

    /** Recherche. */
    RECHERCHE("M11 3.5 A7.5 7.5 0 1 0 11 18.5 A7.5 7.5 0 1 0 11 3.5 Z " + "M21 21 L16.7 16.7"),

    /** Ajout. */
    PLUS("M5 12 H19 M12 5 V19"),

    /** Fermeture. */
    FERMER("M18 6 L6 18 M6 6 L18 18"),

    /** Validation. */
    COCHE("M20 6 L9 17 L4 12"),

    /** Validation dans un cercle. */
    COCHE_CERCLE("M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 Z " + "M8.4 12.2 L10.8 14.6 L15.6 9.6"),

    /** Alerte. */
    ALERTE_TRIANGLE("M21.73 18 L13.73 4 A2 2 0 0 0 10.27 4 L2.27 18 "
            + "A2 2 0 0 0 4 21 H20 A2 2 0 0 0 21.73 18 Z "
            + "M12 9 V13 M12 17 H12.01"),

    /** Erreur. */
    ALERTE_CERCLE("M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 Z " + "M12 8 V12 M12 16 H12.01"),

    /** Information. */
    INFO("M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 Z " + "M12 16 V12 M12 8 H12.01"),

    /** Telechargement. */
    TELECHARGER("M21 15 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V15 " + "M7 10 L12 15 L17 10 M12 15 V3"),

    /** Impression. */
    IMPRIMER("M6 18 H4 A2 2 0 0 1 2 16 V11 A2 2 0 0 1 4 9 H20 "
            + "A2 2 0 0 1 22 11 V16 A2 2 0 0 1 20 18 H18 "
            + "M6 9 V2 H18 V9 M6 14 H18 V22 H6 Z"),

    /** Acces verrouille. */
    VERROU("M5 11 H19 A2 2 0 0 1 21 13 V20 A2 2 0 0 1 19 22 H5 "
            + "A2 2 0 0 1 3 20 V13 A2 2 0 0 1 5 11 Z "
            + "M7 11 V7 A5 5 0 0 1 17 7 V11"),

    /** Courriel. */
    EMAIL("M4 4 H20 A2 2 0 0 1 22 6 V18 A2 2 0 0 1 20 20 H4 "
            + "A2 2 0 0 1 2 18 V6 A2 2 0 0 1 4 4 Z "
            + "M22 7 L13.03 12.7 A1.94 1.94 0 0 1 10.97 12.7 L2 7"),

    /** Telephone. */
    TELEPHONE("M22 16.92 V19.92 A2 2 0 0 1 19.82 21.92 A19.79 19.79 0 0 1 11.19 18.85 "
            + "A19.5 19.5 0 0 1 5.19 12.85 A19.79 19.79 0 0 1 2.12 4.18 "
            + "A2 2 0 0 1 4.11 2 H7.11 A2 2 0 0 1 9.11 3.72 "
            + "A12.84 12.84 0 0 0 9.81 6.53 A2 2 0 0 1 9.36 8.64 L8.09 9.91 "
            + "A16 16 0 0 0 14.09 15.91 L15.36 14.64 A2 2 0 0 1 17.47 14.19 "
            + "A12.84 12.84 0 0 0 20.28 14.89 A2 2 0 0 1 22 16.92 Z"),

    /** Localisation. */
    LOCALISATION("M20 10 C20 16 12 22 12 22 C12 22 4 16 4 10 A8 8 0 0 1 20 10 Z "
            + "M15 10 A3 3 0 1 1 9 10 A3 3 0 1 1 15 10 Z"),

    /** Deconnexion. */
    DECONNEXION("M9 21 H5 A2 2 0 0 1 3 19 V5 A2 2 0 0 1 5 3 H9 " + "M16 17 L21 12 L16 7 M21 12 H9"),

    /** Actualisation. */
    ACTUALISER("M3 12 A9 9 0 0 1 12 3 A9.75 9.75 0 0 1 18.74 5.74 L21 8 "
            + "M21 3 V8 H16 "
            + "M21 12 A9 9 0 0 1 12 21 A9.75 9.75 0 0 1 5.26 18.26 L3 16 "
            + "M8 16 H3 V21"),

    /** Afficher. */
    OEIL("M2.06 12.35 A1 1 0 0 1 2.06 11.65 A10.75 10.75 0 0 1 21.94 11.65 "
            + "A1 1 0 0 1 21.94 12.35 A10.75 10.75 0 0 1 2.06 12.35 Z "
            + "M15 12 A3 3 0 1 1 9 12 A3 3 0 1 1 15 12 Z"),

    /** Masquer. */
    OEIL_BARRE("M10.73 5.08 A10.74 10.74 0 0 1 21.94 11.65 A1 1 0 0 1 21.94 12.35 "
            + "A10.75 10.75 0 0 1 20.5 14.84 "
            + "M14.08 14.16 A3 3 0 0 1 9.84 9.92 "
            + "M17.48 17.5 A10.75 10.75 0 0 1 2.06 12.35 "
            + "A1 1 0 0 1 2.06 11.65 A10.75 10.75 0 0 1 6.51 6.51 "
            + "M2 2 L22 22"),

    /** Horloge. */
    HORLOGE("M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 Z " + "M12 7 V12 L15 14"),

    /** Securite. */
    BOUCLIER("M20 13 C20 18 16.5 20.5 12.34 21.95 A1 1 0 0 1 11.67 21.94 "
            + "C7.5 20.5 4 18 4 13 V6 A1 1 0 0 1 5 5 "
            + "C7 5 9.5 3.8 11.24 2.28 A1.17 1.17 0 0 1 12.76 2.28 "
            + "C14.51 3.81 17 5 19 5 A1 1 0 0 1 20 6 Z "
            + "M9 12 L11 14 L15 10"),

    /** Contrat. */
    MALETTE("M4 6 H20 A2 2 0 0 1 22 8 V18 A2 2 0 0 1 20 20 H4 "
            + "A2 2 0 0 1 2 18 V8 A2 2 0 0 1 4 6 Z "
            + "M16 20 V4 A2 2 0 0 0 14 2 H10 A2 2 0 0 0 8 4 V20"),

    /** Recu de paie. */
    RECU("M4 2 V22 L6 21 L8 22 L10 21 L12 22 L14 21 L16 22 L18 21 L20 22 V2 "
            + "L18 3 L16 2 L14 3 L12 2 L10 3 L8 2 L6 3 L4 2 Z "
            + "M8 7 H16 M8 11 H16 M8 15 H13"),

    /** Utilisateur. */
    UTILISATEUR("M12 4 A4 4 0 1 0 12 12 A4 4 0 1 0 12 4 Z " + "M4 21 V20 A6 6 0 0 1 10 14 H14 A6 6 0 0 1 20 20 V21"),

    /** Cible / focus. */
    CIBLE("M12 2 V5 M12 19 V22 M2 12 H5 M19 12 H22 " + "M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 Z"),

    /** Suppression. */
    POUBELLE("M3 6 H21 M8 6 V4 A2 2 0 0 1 10 2 H14 A2 2 0 0 1 16 4 V6 "
            + "M19 6 V20 A2 2 0 0 1 17 22 H7 A2 2 0 0 1 5 20 V6 "
            + "M10 11 V17 M14 11 V17");

    private final String contenu;

    IconName(String contenu) {
        this.contenu = contenu;
    }

    /**
     * Contenu SVG dessine dans la grille 24x24.
     *
     * @return chemin SVG
     */
    public String contenu() {
        return contenu;
    }
}

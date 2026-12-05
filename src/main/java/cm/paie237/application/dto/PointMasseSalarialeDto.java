package cm.paie237.application.dto;

import java.math.BigDecimal;

/** Point mensuel du graphique de masse salariale. */
public record PointMasseSalarialeDto(
        int annee, int mois, String libelle, String abrege, BigDecimal totalBrut, boolean courante) {}

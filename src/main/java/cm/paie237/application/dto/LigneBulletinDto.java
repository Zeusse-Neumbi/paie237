package cm.paie237.application.dto;

import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.SensLigne;

import java.math.BigDecimal;

/** Vue d'une ligne de bulletin. */
public record LigneBulletinDto(
        String code,
        String libelle,
        SensLigne sens,
        BigDecimal base,
        BigDecimal taux,
        BigDecimal montant,
        int ordre
) {

    public static LigneBulletinDto depuis(LigneBulletin ligne) {
        return new LigneBulletinDto(ligne.codeRubrique(), ligne.libelle(), ligne.sens(),
                ligne.base(), ligne.taux(), ligne.montant(), ligne.ordre());
    }
}

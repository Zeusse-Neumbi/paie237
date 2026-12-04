package cm.paie237.application.dto;

import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutBulletin;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Vue complete d'un bulletin pour l'interface et les documents. */
public record BulletinDto(
        @Nullable Long id,
        Long employeId,
        Long periodeId,
        String numero,
        String matricule,
        String nomComplet,
        String periode,
        BigDecimal brut,
        BigDecimal cotisationsSalarie,
        BigDecimal cfcSalarie,
        BigDecimal irpp,
        BigDecimal cac,
        BigDecimal autresRetenues,
        BigDecimal net,
        BigDecimal cotisationsPatronales,
        BigDecimal coutEmployeur,
        StatutBulletin statut,
        List<LigneBulletinDto> lignes) {

    public BulletinDto {
        lignes = List.copyOf(lignes);
    }

    public static BulletinDto depuis(Bulletin bulletin, Employe employe, PeriodePaie periode) {
        return new BulletinDto(
                bulletin.id(),
                bulletin.employeId(),
                bulletin.periodeId(),
                bulletin.numero(),
                employe.matricule(),
                employe.nomComplet(),
                periode.libelle(),
                bulletin.brut(),
                bulletin.cotisationsSalarie(),
                bulletin.cfcSalarie(),
                bulletin.irpp(),
                bulletin.cac(),
                bulletin.autresRetenues(),
                bulletin.net(),
                bulletin.cotisationsPatronales(),
                bulletin.coutEmployeur(),
                bulletin.statut(),
                bulletin.lignes().stream().map(LigneBulletinDto::depuis).toList());
    }
}

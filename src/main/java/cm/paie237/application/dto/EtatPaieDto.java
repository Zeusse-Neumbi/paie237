package cm.paie237.application.dto;

import java.math.BigDecimal;
import java.util.List;

/** Totaux d'une periode pour le tableau de bord et l'etat des paies. */
public record EtatPaieDto(
        int nombreBulletins,
        BigDecimal totalBrut,
        BigDecimal totalRetenues,
        BigDecimal totalNet,
        BigDecimal totalCoutEmployeur
) {

    public static EtatPaieDto depuis(List<BulletinDto> bulletins) {
        BigDecimal brut = BigDecimal.ZERO;
        BigDecimal retenues = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal cout = BigDecimal.ZERO;
        for (BulletinDto bulletin : bulletins) {
            brut = brut.add(bulletin.brut());
            retenues = retenues.add(bulletin.cotisationsSalarie())
                    .add(bulletin.irpp())
                    .add(bulletin.cac())
                    .add(bulletin.autresRetenues());
            net = net.add(bulletin.net());
            cout = cout.add(bulletin.coutEmployeur());
        }
        return new EtatPaieDto(bulletins.size(), brut, retenues, net, cout);
    }
}

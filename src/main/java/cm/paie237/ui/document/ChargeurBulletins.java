package cm.paie237.ui.document;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.domain.security.Session;
import java.util.List;

/** Chargement des bulletins figes d'une periode, sans dependre d'un repository. */
@FunctionalInterface
public interface ChargeurBulletins {

    /**
     * Charge les bulletins figes.
     *
     * @param periodeId identifiant de la periode
     * @param session session ouverte
     * @return bulletins de la periode
     */
    List<BulletinDto> charger(long periodeId, Session session);
}

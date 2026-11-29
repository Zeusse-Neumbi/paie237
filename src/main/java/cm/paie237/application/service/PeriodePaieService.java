package cm.paie237.application.service;

import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;

/** Creation et cycle de vie des periodes de paie. */
public final class PeriodePaieService {

    private final PeriodePaieRepository periodeRepository;
    private final AuditService auditService;
    private final Clock clock;

    public PeriodePaieService(PeriodePaieRepository periodeRepository, AuditService auditService) {
        this(periodeRepository, auditService, Clock.system(ZoneId.systemDefault()));
    }

    public PeriodePaieService(PeriodePaieRepository periodeRepository, AuditService auditService, Clock clock) {
        this.periodeRepository = periodeRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** Retourne la periode du mois courant, en la creant en brouillon si necessaire. */
    public PeriodePaie courante() {
        YearMonth moisCourant = YearMonth.now(clock);
        return periodeRepository
                .findByAnneeMois(moisCourant.getYear(), moisCourant.getMonthValue())
                .orElseGet(() -> periodeRepository.save(new PeriodePaie(
                        null,
                        moisCourant.getYear(),
                        moisCourant.getMonthValue(),
                        moisCourant.atDay(1),
                        moisCourant.atEndOfMonth(),
                        StatutPeriode.BROUILLON)));
    }

    public PeriodePaie trouver(long id) {
        return periodeRepository
                .findById(id)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
    }

    public PeriodePaie changerStatut(long periodeId, StatutPeriode cible, Session session) {
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte.");
        }
        if ((cible == StatutPeriode.VALIDEE || cible == StatutPeriode.CLOTUREE) && !session.estAdministrateur()) {
            throw new AccesRefuseException("Seul un administrateur peut valider ou cloturer une periode.");
        }
        PeriodePaie periode = trouver(periodeId);
        if (periode.estCloturee()) {
            throw new DonneesInvalidesException("Une periode cloturee ne peut plus changer de statut.");
        }
        StatutPeriode actuel = periode.statut();
        boolean autorisee = switch (cible) {
            case BROUILLON -> actuel == StatutPeriode.CALCULEE;
            case CALCULEE -> actuel == StatutPeriode.BROUILLON || actuel == StatutPeriode.CALCULEE;
            case VALIDEE -> actuel == StatutPeriode.CALCULEE;
            case CLOTUREE -> actuel == StatutPeriode.VALIDEE;
        };
        if (!autorisee) {
            throw new DonneesInvalidesException("Transition de periode interdite : " + actuel + " vers " + cible + ".");
        }
        PeriodePaie misAJour = periodeRepository.changerStatut(periodeId, cible);
        auditService.journaliser(
                session,
                "CHANGEMENT_STATUT_PERIODE",
                "PERIODE_PAIE",
                periodeId,
                actuel.name(),
                cible.name(),
                "Periode " + periode.libelle());
        return misAJour;
    }
}

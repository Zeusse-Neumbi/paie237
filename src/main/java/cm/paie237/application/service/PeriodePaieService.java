package cm.paie237.application.service;

import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Creation et cycle de vie des periodes de paie.
 *
 * <p>Chaque changement de statut est verifie par la matrice du domaine
 * ({@link StatutPeriode#peutTransitionnerVers(StatutPeriode)}), controle par role puis
 * journalise une seule fois avec le statut avant et apres.</p>
 */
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

    /**
     * Variante authentifiee de {@link #courante()} utilisee par le shell lorsqu'aucune
     * periode n'existe encore. Aucun ecran ne doit creer une periode sans session.
     *
     * @param session session ouverte
     * @return periode du mois courant
     */
    public PeriodePaie courante(@Nullable Session session) {
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte pour ouvrir la periode courante.");
        }
        return courante();
    }

    public PeriodePaie trouver(long id) {
        return periodeRepository
                .findById(id)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
    }

    /**
     * Liste toutes les periodes, de la plus recente a la plus ancienne.
     *
     * <p>L'ordre est garanti par le service : le selecteur de periode du shell ne
     * depend pas de l'ordre de restitution de l'adaptateur.</p>
     *
     * @return periodes disponibles, vide si aucune n'existe
     */
    public List<PeriodePaieDto> lister() {
        return periodeRepository.findAll().stream()
                .sorted(Comparator.comparingInt(PeriodePaie::annee)
                        .thenComparingInt(PeriodePaie::mois)
                        .reversed())
                .map(PeriodePaieDto::depuis)
                .toList();
    }

    /**
     * Applique une transition du cycle de vie, verifie le role et journalise l'operation.
     *
     * <p>Le calcul d'une periode passe par cette methode avec le statut cible
     * {@link StatutPeriode#CALCULEE} : le recalcul {@code CALCULEE -> CALCULEE} est autorise
     * et produit exactement une entree d'audit.</p>
     */
    public PeriodePaie changerStatut(long periodeId, StatutPeriode cible, @Nullable Session session) {
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte.");
        }
        if (cible.exigeAdministrateur() && !session.estAdministrateur()) {
            throw new AccesRefuseException("Seul un administrateur peut valider ou cloturer une periode.");
        }
        PeriodePaie periode = trouver(periodeId);
        StatutPeriode actuel = periode.statut();
        if (!actuel.peutTransitionnerVers(cible)) {
            throw new DonneesInvalidesException("Transition de periode interdite : " + actuel + " vers " + cible + ".");
        }
        PeriodePaie misAJour = periodeRepository.changerStatut(periodeId, cible, session.utilisateurId());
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

package cm.paie237.application.service;

import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.security.Session;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Creation et cycle de vie des periodes de paie.
 *
 * <p>Chaque changement de statut est verifie par la matrice du domaine
 * ({@link StatutPeriode#peutTransitionnerVers(StatutPeriode)}), revalide la session en
 * base, controle le role courant puis journalise une seule fois avec le statut avant et
 * apres. La revalidation, l'ecriture et l'audit partagent la meme transaction.</p>
 */
public final class PeriodePaieService {

    private final PeriodePaieRepository periodeRepository;
    private final AuditService auditService;
    private final SessionService sessionService;
    private final GestionnaireTransaction gestionnaireTransaction;
    private final Clock clock;

    public PeriodePaieService(
            PeriodePaieRepository periodeRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction) {
        this(
                periodeRepository,
                auditService,
                sessionService,
                gestionnaireTransaction,
                Clock.system(ZoneId.systemDefault()));
    }

    public PeriodePaieService(
            PeriodePaieRepository periodeRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction,
            Clock clock) {
        this.periodeRepository = periodeRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
        this.gestionnaireTransaction = gestionnaireTransaction;
        this.clock = clock;
    }

    /** Retourne la periode du mois courant, en la creant en brouillon si necessaire. */
    public PeriodePaie courante(@Nullable Session session) {
        sessionService.revalider(session);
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

    public PeriodePaie trouver(long id, @Nullable Session session) {
        sessionService.revalider(session);
        return periodeRepository
                .findById(id)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
    }

    /**
     * Liste toutes les periodes, de la plus recente a la plus ancienne, apres revalidation
     * de la session.
     *
     * @param session session ouverte
     * @return periodes disponibles, vide si aucune n'existe
     */
    public List<PeriodePaieDto> lister(@Nullable Session session) {
        sessionService.revalider(session);
        return periodeRepository.findAll().stream()
                .sorted(Comparator.comparingInt(PeriodePaie::annee)
                        .thenComparingInt(PeriodePaie::mois)
                        .reversed())
                .map(PeriodePaieDto::depuis)
                .toList();
    }

    /**
     * Revalide une session sans exigence de role avant une operation de paie.
     *
     * @throws cm.paie237.domain.exception.AccesRefuseException si la session est absente,
     *     expiree ou si le compte n'est plus autorise
     */
    public Utilisateur verifierSession(@Nullable Session session) {
        return sessionService.revalider(session);
    }

    /**
     * Applique une transition du cycle de vie, revalide la session, verifie le role et
     * journalise l'operation.
     *
     * <p>Le calcul d'une periode passe par cette methode avec le statut cible
     * {@link StatutPeriode#CALCULEE} : le recalcul {@code CALCULEE -> CALCULEE} est autorise
     * et produit exactement une entree d'audit.</p>
     */
    public PeriodePaie changerStatut(long periodeId, StatutPeriode cible, @Nullable Session session) {
        sessionService.revalider(session, cible.exigeAdministrateur());
        return gestionnaireTransaction.executer(() -> {
            Utilisateur acteur = sessionService.revalider(session, cible.exigeAdministrateur());
            long acteurId = Objects.requireNonNull(acteur.id(), "Identifiant utilisateur manquant.");
            PeriodePaie periode = trouver(periodeId, session);
            StatutPeriode actuel = periode.statut();
            if (!actuel.peutTransitionnerVers(cible)) {
                throw new DonneesInvalidesException(
                        "Transition de periode interdite : " + actuel + " vers " + cible + ".");
            }
            PeriodePaie misAJour = periodeRepository.changerStatut(periodeId, cible, acteurId);
            auditService.journaliser(
                    session,
                    "CHANGEMENT_STATUT_PERIODE",
                    "PERIODE_PAIE",
                    periodeId,
                    actuel.name(),
                    cible.name(),
                    "Periode " + periode.libelle());
            return misAJour;
        });
    }
}

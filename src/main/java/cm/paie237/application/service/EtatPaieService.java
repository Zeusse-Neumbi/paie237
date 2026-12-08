package cm.paie237.application.service;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ControleCalculDto;
import cm.paie237.application.dto.DiagnosticCalculDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.LigneEtatPaieDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.application.dto.VariancePaieDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Etat des paies, variance et validation d'une periode.
 *
 * <p>Le service lit uniquement les bulletins figes et les employes, construit les
 * totaux, compare avec la periode precedente et produit le recu de validation. La
 * validation revalide un administrateur actif, refuse toute variance non revue et
 * passe par {@link PeriodePaieService#changerStatut}, qui journalise la transition.</p>
 *
 * <p>Les variances revues sont suivies en memoire pour la duree de l'application. Le
 * marquage est invalide automatiquement si le montant de l'ecart change apres un
 * recalcul. Aucune reouverture de periode n'est proposee.</p>
 */
public final class EtatPaieService {

    /** Nombre de jours entre le cutoff affiche et la fin de periode. */
    public static final int JOURS_CUTOFF_AVANT_FIN = 5;

    private final PeriodePaieRepository periodeRepository;
    private final BulletinRepository bulletinRepository;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final ElementPaieRepository elementPaieRepository;
    private final SessionService sessionService;
    private final PeriodePaieService periodePaieService;
    private final ControlePaieService controlePaieService;
    private final JournalAuditRepository journalAuditRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final Clock clock;
    private final Map<Long, Map<Long, BigDecimal>> variancesRevues = new ConcurrentHashMap<>();

    public EtatPaieService(
            PeriodePaieRepository periodeRepository,
            BulletinRepository bulletinRepository,
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            ElementPaieRepository elementPaieRepository,
            SessionService sessionService,
            PeriodePaieService periodePaieService,
            ControlePaieService controlePaieService,
            JournalAuditRepository journalAuditRepository,
            UtilisateurRepository utilisateurRepository) {
        this(
                periodeRepository,
                bulletinRepository,
                employeRepository,
                contratRepository,
                elementPaieRepository,
                sessionService,
                periodePaieService,
                controlePaieService,
                journalAuditRepository,
                utilisateurRepository,
                Clock.system(ZoneId.systemDefault()));
    }

    public EtatPaieService(
            PeriodePaieRepository periodeRepository,
            BulletinRepository bulletinRepository,
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            ElementPaieRepository elementPaieRepository,
            SessionService sessionService,
            PeriodePaieService periodePaieService,
            ControlePaieService controlePaieService,
            JournalAuditRepository journalAuditRepository,
            UtilisateurRepository utilisateurRepository,
            Clock clock) {
        this.periodeRepository = periodeRepository;
        this.bulletinRepository = bulletinRepository;
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.elementPaieRepository = elementPaieRepository;
        this.sessionService = sessionService;
        this.periodePaieService = periodePaieService;
        this.controlePaieService = controlePaieService;
        this.journalAuditRepository = journalAuditRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.clock = clock;
    }

    /**
     * Charge l'etat complet d'une periode.
     *
     * @param periodeId periode consultee
     * @param session session ouverte, revalidee en base
     * @return lignes, totaux, variance et compteur de revues
     */
    public EtatPaieVueDto etat(long periodeId, Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = chargerPeriode(periodeId);
        List<LigneEtatPaieDto> lignes = chargerLignes(periode);
        EtatPaieDto totaux = EtatPaieDto.depuis(
                lignes.stream().map(LigneEtatPaieDto::bulletin).toList());
        Optional<PeriodePaie> precedente = periodePrecedente(periode);
        List<VariancePaieDto> variances = precedente
                .map(previous -> calculerVariances(periode, previous, lignes))
                .orElseGet(List::of);
        int nonRevues =
                (int) variances.stream().filter(variance -> !variance.revue()).count();
        return new EtatPaieVueDto(
                PeriodePaieDto.depuis(periode),
                precedente.map(PeriodePaieDto::depuis).orElse(null),
                lignes,
                variances,
                totaux,
                nonRevues);
    }

    /**
     * Marque une variance comme revue tant que son montant ne change pas.
     *
     * @param periodeId periode concernee
     * @param employeId employe de la variance
     * @param session session ouverte
     */
    public void marquerVarianceRevue(long periodeId, long employeId, Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = chargerPeriode(periodeId);
        PeriodePaie precedente = periodePrecedente(periode)
                .orElseThrow(() -> new RegleMetierException(
                        "Aucune periode precedente calculee : la variance ne peut pas etre marquee revue."));
        List<LigneEtatPaieDto> lignes = chargerLignes(periode);
        VariancePaieDto cible = calculerVariances(periode, precedente, lignes).stream()
                .filter(variance -> variance.employeId() == employeId)
                .findFirst()
                .orElseThrow(() -> new DonneesInvalidesException(
                        "Aucune variance a examiner pour cet employe sur la periode " + periode.libelle() + "."));
        variancesRevues
                .computeIfAbsent(periodeId, cle -> new ConcurrentHashMap<>())
                .put(employeId, cible.ecartNet());
    }

    /**
     * Prepare le recu de validation sans changer le statut.
     *
     * @param periodeId periode concernee
     * @param session session ouverte
     * @return recu complet, avec motif de blocage le cas echeant
     */
    public RecuValidationDto recuValidation(long periodeId, Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = chargerPeriode(periodeId);
        EtatPaieVueDto vue = etat(periodeId, session);
        Utilisateur acteur = sessionService.revalider(session);
        boolean administrateur = acteur.role().estAdministrateur();
        if (periode.statut() == StatutPeriode.VALIDEE || periode.statut() == StatutPeriode.CLOTUREE) {
            ValidationTrace trace = traceValidation(periodeId).orElse(null);
            return construireRecu(
                    periode,
                    vue,
                    acteur,
                    administrateur,
                    true,
                    trace == null ? null : trace.date(),
                    trace == null ? null : trace.nom(),
                    null,
                    0);
        }
        ControleCalculDto controle = controlePaieService.controler(periodeId, session);
        String motif = motifBlocage(periode, vue, administrateur, controle);
        return construireRecu(periode, vue, acteur, administrateur, false, null, null, motif, vue.variancesNonRevues());
    }

    /**
     * Valide la paie d'une periode apres tous les controles.
     *
     * @param periodeId periode concernee
     * @param session session ouverte, administrateur actif exige
     * @return recu valide
     */
    public RecuValidationDto valider(long periodeId, Session session) {
        sessionService.revaliderAdministrateur(session);
        RecuValidationDto recu = recuValidation(periodeId, session);
        if (!recu.peutValider()) {
            throw new RegleMetierException(Objects.requireNonNullElse(
                    recu.motifBlocage(), "La validation de la paie est impossible dans cet etat."));
        }
        PeriodePaie misAJour = periodePaieService.changerStatut(periodeId, StatutPeriode.VALIDEE, session);
        EtatPaieVueDto vue = etat(periodeId, session);
        Utilisateur acteur = sessionService.revalider(session);
        LocalDateTime maintenant = LocalDateTime.now(clock);
        return construireRecu(
                misAJour, vue, acteur, true, true, maintenant, acteur.nomComplet(), null, vue.variancesNonRevues());
    }

    /**
     * Verifie que la periode accepte encore une saisie.
     *
     * @param periodeId periode concernee
     * @param session session ouverte
     */
    public void verifierSaisieAutorisee(long periodeId, Session session) {
        controlePaieService.verifierSaisieAutorisee(periodeId, session);
    }

    private PeriodePaie chargerPeriode(long periodeId) {
        return periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
    }

    private Optional<PeriodePaie> periodePrecedente(PeriodePaie periode) {
        YearMonth moisPrecedent = YearMonth.of(periode.annee(), periode.mois()).minusMonths(1);
        return periodeRepository.findByAnneeMois(moisPrecedent.getYear(), moisPrecedent.getMonthValue());
    }

    private List<LigneEtatPaieDto> chargerLignes(PeriodePaie periode) {
        long periodeId = Objects.requireNonNull(periode.id(), "Periode sans identifiant.");
        List<Bulletin> bulletins = bulletinRepository.findByPeriode(periodeId);
        if (bulletins.isEmpty()) {
            return List.of();
        }
        Map<Long, Employe> employes = indexerEmployes();
        return bulletins.stream()
                .map(bulletin -> {
                    Employe employe = Objects.requireNonNull(
                            employes.get(bulletin.employeId()),
                            "Employe introuvable pour le bulletin " + bulletin.numero());
                    String service = contratRepository
                            .findEnVigueurPour(bulletin.employeId(), periode.dateFin())
                            .map(Contrat::service)
                            .orElse(null);
                    return new LigneEtatPaieDto(BulletinDto.depuis(bulletin, employe, periode), service);
                })
                .sorted(Comparator.comparing(LigneEtatPaieDto::matricule, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Map<Long, Employe> indexerEmployes() {
        Map<Long, Employe> employes = new HashMap<>();
        for (Employe employe : employeRepository.findAll()) {
            employes.put(Objects.requireNonNull(employe.id(), "Employe sans identifiant."), employe);
        }
        return employes;
    }

    private List<VariancePaieDto> calculerVariances(
            PeriodePaie periode, PeriodePaie precedente, List<LigneEtatPaieDto> lignesCourantes) {
        long periodeId = Objects.requireNonNull(periode.id(), "Periode sans identifiant.");
        long precedenteId = Objects.requireNonNull(precedente.id(), "Periode precedente sans identifiant.");
        List<LigneEtatPaieDto> lignesPrecedentes = chargerLignes(precedente);
        if (lignesPrecedentes.isEmpty()) {
            return List.of();
        }

        Map<Long, LigneEtatPaieDto> courantes = indexerLignes(lignesCourantes);
        Map<Long, LigneEtatPaieDto> precedentes = indexerLignes(lignesPrecedentes);
        Map<Long, List<ElementPaie>> elementsCourants = grouperElements(elementPaieRepository.findByPeriode(periodeId));
        Map<Long, List<ElementPaie>> elementsPrecedents =
                grouperElements(elementPaieRepository.findByPeriode(precedenteId));
        Set<Long> employes = new TreeSet<>();
        employes.addAll(courantes.keySet());
        employes.addAll(precedentes.keySet());

        List<VariancePaieDto> variances = new ArrayList<>();
        for (long employeId : employes) {
            LigneEtatPaieDto courant = courantes.get(employeId);
            LigneEtatPaieDto precedent = precedentes.get(employeId);
            LigneEtatPaieDto reference = courant == null ? precedent : courant;
            if (reference == null) {
                continue;
            }
            BigDecimal brutCourant =
                    courant == null ? BigDecimal.ZERO : courant.bulletin().brut();
            BigDecimal netCourant =
                    courant == null ? BigDecimal.ZERO : courant.bulletin().net();
            BigDecimal brutPrecedent =
                    precedent == null ? BigDecimal.ZERO : precedent.bulletin().brut();
            BigDecimal netPrecedent =
                    precedent == null ? BigDecimal.ZERO : precedent.bulletin().net();
            BigDecimal ecartBrut = brutCourant.subtract(brutPrecedent);
            BigDecimal ecartNet = netCourant.subtract(netPrecedent);
            boolean nouveau = courant != null && precedent == null;
            boolean supprime = courant == null && precedent != null;
            if (!nouveau && !supprime && ecartNet.signum() == 0 && ecartBrut.signum() == 0) {
                continue;
            }
            String service = reference.service();
            variances.add(new VariancePaieDto(
                    employeId,
                    reference.matricule(),
                    reference.nomComplet(),
                    service,
                    brutPrecedent,
                    brutCourant,
                    netPrecedent,
                    netCourant,
                    ecartBrut,
                    ecartNet,
                    expliquer(
                            periode,
                            nouveau,
                            supprime,
                            ecartNet,
                            elementsCourants.getOrDefault(employeId, List.of()),
                            elementsPrecedents.getOrDefault(employeId, List.of())),
                    nouveau,
                    supprime,
                    estRevue(periodeId, employeId, ecartNet)));
        }
        variances.sort(Comparator.comparing(VariancePaieDto::ecartNetAbsolu)
                .reversed()
                .thenComparing(VariancePaieDto::matricule, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(variances);
    }

    private static Map<Long, LigneEtatPaieDto> indexerLignes(List<LigneEtatPaieDto> lignes) {
        Map<Long, LigneEtatPaieDto> index = new HashMap<>();
        for (LigneEtatPaieDto ligne : lignes) {
            index.put(ligne.employeId(), ligne);
        }
        return index;
    }

    private static Map<Long, List<ElementPaie>> grouperElements(List<ElementPaie> elements) {
        Map<Long, List<ElementPaie>> groupes = new HashMap<>();
        for (ElementPaie element : elements) {
            groupes.computeIfAbsent(element.employeId(), cle -> new ArrayList<>())
                    .add(element);
        }
        return groupes;
    }

    private boolean estRevue(long periodeId, long employeId, BigDecimal ecartNet) {
        Map<Long, BigDecimal> revues = variancesRevues.get(periodeId);
        if (revues == null) {
            return false;
        }
        BigDecimal memorise = revues.get(employeId);
        return memorise != null && memorise.compareTo(ecartNet) == 0;
    }

    private static String expliquer(
            PeriodePaie periode,
            boolean nouveau,
            boolean supprime,
            BigDecimal ecartNet,
            List<ElementPaie> elementsCourants,
            List<ElementPaie> elementsPrecedents) {
        if (nouveau) {
            return "Nouvel employé : premier bulletin en " + periode.libelle() + ".";
        }
        if (supprime) {
            return "Bulletin supprimé : aucun bulletin en " + periode.libelle() + ".";
        }

        Set<String> causes = new LinkedHashSet<>();
        ajouterCauseGain(causes, "Prime", elementsPrecedents, elementsCourants, "PRIME");
        ajouterCauseGain(causes, "Indemnité", elementsPrecedents, elementsCourants, "INDEMNITE");
        ajouterCauseGain(causes, "Heures supplémentaires", elementsPrecedents, elementsCourants, "HEURE_SUP");
        ajouterCauseRetenue(causes, "Avance sur salaire", elementsPrecedents, elementsCourants, "AVANCE");
        ajouterCauseAbsence(causes, elementsPrecedents, elementsCourants);

        String tendance = ecartNet.signum() > 0
                ? "Le net augmente de " + formaterMontant(ecartNet) + " FCFA"
                : ecartNet.signum() < 0
                        ? "Le net diminue de " + formaterMontant(ecartNet.abs()) + " FCFA"
                        : "Le net reste identique";
        if (causes.isEmpty()) {
            return tendance + ".";
        }
        return String.join(" ; ", causes) + ". " + tendance + ".";
    }

    private static void ajouterCauseGain(
            Set<String> causes, String libelle, List<ElementPaie> precedents, List<ElementPaie> courants, String code) {
        BigDecimal avant = sommeMontants(precedents, code);
        BigDecimal apres = sommeMontants(courants, code);
        if (apres.compareTo(avant) > 0) {
            causes.add(libelle + " ajoutée");
        } else if (apres.compareTo(avant) < 0) {
            causes.add(libelle + " supprimée");
        }
    }

    private static void ajouterCauseRetenue(
            Set<String> causes, String libelle, List<ElementPaie> precedents, List<ElementPaie> courants, String code) {
        BigDecimal avant = sommeMontants(precedents, code);
        BigDecimal apres = sommeMontants(courants, code);
        if (apres.compareTo(avant) > 0) {
            causes.add(libelle + " ajoutée");
        } else if (apres.compareTo(avant) < 0) {
            causes.add(libelle + " supprimée");
        }
    }

    private static void ajouterCauseAbsence(
            Set<String> causes, List<ElementPaie> precedents, List<ElementPaie> courants) {
        BigDecimal avant = sommeQuantites(precedents, "ABSENCE");
        BigDecimal apres = sommeQuantites(courants, "ABSENCE");
        int comparaison = apres.compareTo(avant);
        if (comparaison == 0) {
            return;
        }
        String jours = formaterQuantite(apres.subtract(avant).abs());
        causes.add(jours + (comparaison > 0 ? " jour(s) d'absence non payée en plus" : " jour(s) d'absence en moins"));
    }

    private static BigDecimal sommeMontants(List<ElementPaie> elements, String code) {
        return elements.stream()
                .filter(element -> code.equals(element.rubrique().code()))
                .map(ElementPaie::montant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal sommeQuantites(List<ElementPaie> elements, String code) {
        return elements.stream()
                .filter(element -> code.equals(element.rubrique().code()))
                .map(ElementPaie::quantite)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String formaterMontant(BigDecimal montant) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setGroupingUsed(true);
        format.setMaximumFractionDigits(0);
        format.setMinimumFractionDigits(0);
        return format.format(montant).replace('\u00A0', '\u202F');
    }

    private static String formaterQuantite(BigDecimal quantite) {
        return quantite.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private Optional<ValidationTrace> traceValidation(long periodeId) {
        try {
            FiltreJournalAudit filtre = new FiltreJournalAudit(
                    null, null, "CHANGEMENT_STATUT_PERIODE", "PERIODE_PAIE", periodeId, null, null, 20, 0);
            return journalAuditRepository.rechercher(filtre).stream()
                    .filter(entree -> "VALIDEE".equals(entree.valeurApres()))
                    .findFirst()
                    .map(entree -> new ValidationTrace(entree.horodatage(), nomUtilisateur(entree.utilisateurId())));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    private @Nullable String nomUtilisateur(@Nullable Long utilisateurId) {
        if (utilisateurId == null) {
            return null;
        }
        return utilisateurRepository
                .findById(utilisateurId)
                .map(Utilisateur::nomComplet)
                .orElse(null);
    }

    private @Nullable String motifBlocage(
            PeriodePaie periode, EtatPaieVueDto vue, boolean administrateur, ControleCalculDto controle) {
        if (!administrateur) {
            return "Accès réservé aux administrateurs : la validation de la paie est désactivée.";
        }
        if (periode.statut() == StatutPeriode.VALIDEE) {
            return "La paie de " + periode.libelle() + " est déjà validée et en lecture seule.";
        }
        if (periode.statut() == StatutPeriode.CLOTUREE) {
            return "La paie de " + periode.libelle() + " est clôturée et en lecture seule.";
        }
        if (periode.statut() != StatutPeriode.CALCULEE || !vue.calculee()) {
            return "La paie doit être calculée avant d'être validée.";
        }
        if (!controle.blocages().isEmpty()) {
            DiagnosticCalculDto premier = controle.blocages().getFirst();
            return "Corrigez d'abord : " + premier.detail();
        }
        if (vue.variancesNonRevues() > 0) {
            return vue.variancesNonRevues() + " variance(s) non revue(s) empêchent la validation. "
                    + "Examinez chaque écart puis marquez-le revu.";
        }
        return null;
    }

    private RecuValidationDto construireRecu(
            PeriodePaie periode,
            EtatPaieVueDto vue,
            Utilisateur acteur,
            boolean administrateur,
            boolean valide,
            @Nullable LocalDateTime valideLe,
            @Nullable String validePar,
            @Nullable String motifBlocage,
            int variancesNonRevues) {
        return new RecuValidationDto(
                PeriodePaieDto.depuis(periode),
                vue.lignes().size(),
                vue.totaux().totalBrut(),
                vue.totaux().totalRetenues(),
                vue.totaux().totalNet(),
                vue.totaux().totalCoutEmployeur(),
                datePaiement(periode),
                cutoff(periode),
                variancesNonRevues,
                LocalDateTime.now(clock),
                acteur.nomComplet(),
                administrateur,
                valide,
                valideLe,
                validePar,
                motifBlocage);
    }

    /** Date de paiement affichee : fin de la periode. */
    public static LocalDate datePaiement(PeriodePaie periode) {
        return periode.dateFin();
    }

    /** Cutoff affiche : cinq jours avant la fin de periode. */
    public static LocalDate cutoff(PeriodePaie periode) {
        return periode.dateFin().minusDays(JOURS_CUTOFF_AVANT_FIN);
    }

    private record ValidationTrace(
            LocalDateTime date, @Nullable String nom) {}
}

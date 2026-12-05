package cm.paie237.application.service;

import cm.paie237.application.dto.AlerteTableauBordDto;
import cm.paie237.application.dto.CyclePaieDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.PointMasseSalarialeDto;
import cm.paie237.application.dto.TableauBordDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Agrege les donnees reelles du tableau de bord : effectif, totaux de la periode,
 * evolution sur six mois et alertes calculees.
 *
 * <p>Le service ne fabrique aucun montant : les totaux viennent des bulletins figes
 * en base et les alertes des employes, contrats et donnees administratives charges
 * par les ports du domaine.</p>
 */
public final class TableauBordService {

    /** Nombre de mois affiches par le graphique. */
    public static final int MOIS_GRAPHIQUE = 6;

    /** Fenetre d'alerte avant la fin d'un contrat CDD. */
    public static final int JOURS_ALERTE_CDD = 30;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final BulletinRepository bulletinRepository;
    private final PeriodePaieRepository periodeRepository;
    private final SessionService sessionService;
    private final Clock clock;

    public TableauBordService(
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            BulletinRepository bulletinRepository,
            PeriodePaieRepository periodeRepository,
            SessionService sessionService) {
        this(
                employeRepository,
                contratRepository,
                bulletinRepository,
                periodeRepository,
                sessionService,
                Clock.system(ZoneId.systemDefault()));
    }

    TableauBordService(
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            BulletinRepository bulletinRepository,
            PeriodePaieRepository periodeRepository,
            SessionService sessionService,
            Clock clock) {
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.bulletinRepository = bulletinRepository;
        this.periodeRepository = periodeRepository;
        this.sessionService = sessionService;
        this.clock = clock;
    }

    /**
     * Charge le tableau de bord d'une periode apres revalidation de la session.
     *
     * @param periodeId identifiant de la periode selectionnee
     * @param session session ouverte
     * @return donnees agregees, jamais nulles
     * @throws DonneesInvalidesException si la periode n'existe pas
     * @throws cm.paie237.domain.exception.AccesRefuseException si la session est absente,
     *     expiree ou si le compte n'est plus autorise
     */
    public TableauBordDto charger(long periodeId, @Nullable Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
        List<Employe> employes = employeRepository.findAll();
        List<Employe> actifs = employes.stream().filter(Employe::estActif).toList();
        List<Employe> nonArchives =
                employes.stream().filter(employe -> !employe.archive()).toList();
        int suspendus = (int) employes.stream()
                .filter(employe -> employe.statut() == StatutEmploye.SUSPENDU && !employe.archive())
                .count();
        List<Bulletin> bulletins = bulletinRepository.findByPeriode(periodeId);
        PeriodePaieDto periodeDto = PeriodePaieDto.depuis(periode);
        return new TableauBordDto(
                periodeDto,
                actifs.size(),
                suspendus,
                EtatPaieDto.depuisBulletins(bulletins),
                evolution(periodeDto),
                alertes(periode, nonArchives),
                CyclePaieDto.depuis(periodeDto));
    }

    /** Construit les six derniers points jusqu'a la periode selectionnee incluse. */
    private List<PointMasseSalarialeDto> evolution(PeriodePaieDto courante) {
        YearMonth limite = YearMonth.of(courante.annee(), courante.mois());
        List<PeriodePaie> periodes = new ArrayList<>(periodeRepository.findAll());
        periodes.removeIf(
                periode -> YearMonth.of(periode.annee(), periode.mois()).isAfter(limite));
        periodes.sort(Comparator.comparingInt(PeriodePaie::annee).thenComparingInt(PeriodePaie::mois));
        int debut = Math.max(0, periodes.size() - MOIS_GRAPHIQUE);
        return periodes.subList(debut, periodes.size()).stream()
                .map(periode -> point(periode, Objects.equals(periode.id(), courante.id())))
                .toList();
    }

    private PointMasseSalarialeDto point(PeriodePaie periode, boolean courante) {
        long periodeId = Objects.requireNonNull(periode.id(), "Periode de paie sans identifiant.");
        BigDecimal totalBrut = bulletinRepository.findByPeriode(periodeId).stream()
                .map(Bulletin::brut)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PointMasseSalarialeDto(
                periode.annee(), periode.mois(), periode.libelle(), abregerMois(periode.mois()), totalBrut, courante);
    }

    /** Calcule les alertes reelles, sans alerte fictive. */
    private List<AlerteTableauBordDto> alertes(PeriodePaie periode, List<Employe> nonArchives) {
        LocalDate reference = LocalDate.now(clock);
        List<AlerteTableauBordDto> alertes = new ArrayList<>();
        for (Employe employe : nonArchives) {
            long employeId = Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + employe.matricule());
            if (employe.numCnps() == null || employe.numCnps().isBlank()) {
                alertes.add(new AlerteTableauBordDto(
                        AlerteTableauBordDto.Type.CNPS_MANQUANT,
                        "Numéro CNPS manquant",
                        employe.nomComplet() + " · " + employe.matricule() + " · complétez le dossier",
                        employeId,
                        employe.matricule()));
            }
            Optional<Contrat> contrat = contratRepository.findEnVigueurPour(employeId, periode.dateFin());
            if (contrat.isEmpty()) {
                if (employe.estActif()) {
                    alertes.add(new AlerteTableauBordDto(
                            AlerteTableauBordDto.Type.SANS_CONTRAT_ACTIF,
                            "Aucun contrat en vigueur",
                            employe.nomComplet() + " · " + employe.matricule() + " · " + periode.libelle(),
                            employeId,
                            employe.matricule()));
                }
            } else {
                ajouterAlerteFinCdd(
                        alertes, employe, contrat.get().type(), contrat.get().dateFin(), reference);
            }
        }
        alertes.sort(Comparator.comparing(AlerteTableauBordDto::gravite)
                .thenComparing(AlerteTableauBordDto::titre)
                .thenComparing(AlerteTableauBordDto::matricule));
        return List.copyOf(alertes);
    }

    private void ajouterAlerteFinCdd(
            List<AlerteTableauBordDto> alertes,
            Employe employe,
            TypeContrat type,
            @Nullable LocalDate dateFin,
            LocalDate reference) {
        if (type != TypeContrat.CDD || dateFin == null) {
            return;
        }
        if (dateFin.isBefore(reference) || dateFin.isAfter(reference.plusDays(JOURS_ALERTE_CDD))) {
            return;
        }
        long jours = ChronoUnit.DAYS.between(reference, dateFin);
        alertes.add(new AlerteTableauBordDto(
                AlerteTableauBordDto.Type.CONTRAT_EXPIRE_BIENTOT,
                "Fin de contrat CDD proche",
                employe.nomComplet() + " · " + employe.matricule() + " · fin le " + DATE.format(dateFin) + " (" + jours
                        + " j)",
                employe.id(),
                employe.matricule()));
    }

    static String abregerMois(int mois) {
        return switch (mois) {
            case 1 -> "Janv.";
            case 2 -> "Févr.";
            case 3 -> "Mars";
            case 4 -> "Avr.";
            case 5 -> "Mai";
            case 6 -> "Juin";
            case 7 -> "Juil.";
            case 8 -> "Août";
            case 9 -> "Sept.";
            case 10 -> "Oct.";
            case 11 -> "Nov.";
            case 12 -> "Déc.";
            default -> throw new IllegalArgumentException("Mois invalide : " + mois);
        };
    }
}

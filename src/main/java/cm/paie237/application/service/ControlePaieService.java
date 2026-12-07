package cm.paie237.application.service;

import cm.paie237.application.dto.ControleCalculDto;
import cm.paie237.application.dto.DiagnosticCalculDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.ValidateurElementsPaie;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.ParametreApplicationRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.ReferentielRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Controles de preparation d'une periode de paie.
 *
 * <p>Le service agrege les employes actifs, leurs contrats en vigueur, les elements
 * saisis, le referentiel et les alertes administratives. Un employe actif sans contrat
 * en vigueur ou des elements refuses par {@link ValidateurElementsPaie} produisent un
 * blocage ; un numero CNPS manquant, une fin de contrat proche ou un salaire sous le
 * SMIG configure produisent seulement un avertissement.</p>
 */
public final class ControlePaieService {

    /** Cle de parametre applicatif optionnelle pour le SMIG mensuel en FCFA. */
    public static final String CLE_SMIG_MENSUEL = "SMIG_MENSUEL";

    private static final int JOURS_ALERTE_FIN_CONTRAT = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final PeriodePaieRepository periodeRepository;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final ElementPaieRepository elementRepository;
    private final ReferentielRepository referentielRepository;
    private final ParametreApplicationRepository parametreApplicationRepository;
    private final SessionService sessionService;

    public ControlePaieService(
            PeriodePaieRepository periodeRepository,
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            ElementPaieRepository elementRepository,
            ReferentielRepository referentielRepository,
            ParametreApplicationRepository parametreApplicationRepository,
            SessionService sessionService) {
        this.periodeRepository = periodeRepository;
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.elementRepository = elementRepository;
        this.referentielRepository = referentielRepository;
        this.parametreApplicationRepository = parametreApplicationRepository;
        this.sessionService = sessionService;
    }

    /**
     * Evalue les controles avant calcul.
     *
     * @param periodeId periode concernee
     * @param session session ouverte, revalidee en base
     * @return compteurs et diagnostics
     */
    public ControleCalculDto controler(long periodeId, Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = chargerPeriode(periodeId);
        List<Employe> employes = employeRepository.findActifs();
        List<DiagnosticCalculDto> diagnostics = new ArrayList<>();
        Optional<BigDecimal> smig = lireSmig();
        boolean referentielDisponible = referentielDisponible(periode);

        ajouterControlePeriode(periode, diagnostics);
        if (!referentielDisponible) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.REFERENTIEL_INDISPONIBLE,
                    DiagnosticCalculDto.Gravite.BLOCAGE,
                    "Paramètres de paie indisponibles",
                    "Le référentiel de paie n'a pas pu être chargé pour la fin de la période. "
                            + "Vérifiez les paramètres versionnés avant de calculer.",
                    null,
                    null));
        }
        if (employes.isEmpty()) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.AUCUN_EMPLOYE_ACTIF,
                    DiagnosticCalculDto.Gravite.BLOCAGE,
                    "Aucun employé actif",
                    "Aucune fiche active n'est enregistrée pour cette période. Créez ou réactivez au moins "
                            + "un employé avant de lancer le calcul.",
                    null,
                    null));
        }

        int eligibles = 0;
        int elementsSaisis = 0;
        int employesAvecElements = 0;
        for (Employe employe : employes) {
            long employeId = Objects.requireNonNull(employe.id(), "Employé sans identifiant : " + employe.matricule());
            Optional<Contrat> contrat = contratRepository.findEnVigueurPour(employeId, periode.dateFin());
            if (contrat.isEmpty()) {
                diagnostics.add(new DiagnosticCalculDto(
                        DiagnosticCalculDto.Type.CONTRAT_ABSENT,
                        DiagnosticCalculDto.Gravite.BLOCAGE,
                        "Contrat absent",
                        "Aucun contrat en vigueur au " + DATE.format(periode.dateFin()) + " pour "
                                + employe.nomComplet() + " (" + employe.matricule()
                                + "). Corrigez le contrat depuis le dossier employé.",
                        employeId,
                        employe.matricule()));
            } else {
                eligibles++;
                ajouterAvertissements(employe, contrat.get(), periode, smig, diagnostics);
            }

            List<ElementPaie> elements = elementRepository.findByEmployeEtPeriode(employeId, periodeId);
            elementsSaisis += elements.size();
            if (!elements.isEmpty()) {
                employesAvecElements++;
            }
            try {
                ValidateurElementsPaie.valider(elements, employeId, periodeId);
            } catch (RegleMetierException | IllegalArgumentException ex) {
                diagnostics.add(new DiagnosticCalculDto(
                        DiagnosticCalculDto.Type.ELEMENTS_INVALIDES,
                        DiagnosticCalculDto.Gravite.BLOCAGE,
                        "Éléments de paie invalides",
                        employe.nomComplet() + " (" + employe.matricule() + ") : "
                                + Objects.requireNonNullElse(ex.getMessage(), "saisie refusée.")
                                + " Corrigez la saisie des éléments.",
                        employeId,
                        employe.matricule()));
            }
        }

        diagnostics.sort(Comparator.comparing(DiagnosticCalculDto::estBlocage)
                .reversed()
                .thenComparing(DiagnosticCalculDto::type)
                .thenComparing(diagnostic -> Objects.requireNonNullElse(diagnostic.matricule(), "")));

        return new ControleCalculDto(
                PeriodePaieDto.depuis(periode),
                employes.size(),
                eligibles,
                elementsSaisis,
                employesAvecElements,
                referentielDisponible,
                diagnostics);
    }

    /**
     * Verifie que la periode accepte encore la saisie des elements.
     *
     * @param periodeId periode concernee
     * @param session session ouverte
     * @throws RegleMetierException si la periode est calculee, validee ou cloturee
     */
    public void verifierSaisieAutorisee(long periodeId, Session session) {
        sessionService.revalider(session);
        PeriodePaie periode = chargerPeriode(periodeId);
        if (!periode.statut().accepteSaisie()) {
            throw new RegleMetierException("La période " + periode.libelle() + " est "
                    + libelleStatut(periode.statut()) + " : la saisie est verrouillée. "
                    + "Aucune réouverture n'est disponible dans cette version.");
        }
    }

    private PeriodePaie chargerPeriode(long periodeId) {
        return periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
    }

    private boolean referentielDisponible(PeriodePaie periode) {
        try {
            ReferentielPaie referentiel = referentielRepository.charger(periode.dateFin());
            return referentiel != null;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static void ajouterControlePeriode(PeriodePaie periode, List<DiagnosticCalculDto> diagnostics) {
        if (!periode.statut().accepteCalcul()) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.PERIODE_NON_CALCULABLE,
                    DiagnosticCalculDto.Gravite.BLOCAGE,
                    "Calcul fermé",
                    "La période " + periode.libelle() + " est " + libelleStatut(periode.statut())
                            + " : le calcul est fermé. Aucune réouverture n'est disponible dans cette version.",
                    null,
                    null));
        }
    }

    private static void ajouterAvertissements(
            Employe employe,
            Contrat contrat,
            PeriodePaie periode,
            Optional<BigDecimal> smig,
            List<DiagnosticCalculDto> diagnostics) {
        if (employe.numCnps() == null || employe.numCnps().isBlank()) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.CNPS_MANQUANT,
                    DiagnosticCalculDto.Gravite.AVERTISSEMENT,
                    "Numéro CNPS manquant",
                    "Le numéro CNPS de " + employe.nomComplet() + " (" + employe.matricule()
                            + ") est manquant. Complétez la fiche pour éviter un rejet CNPS.",
                    Objects.requireNonNull(employe.id(), "Employé sans identifiant."),
                    employe.matricule()));
        }

        LocalDate fin = contrat.dateFin();
        if (fin != null
                && !fin.isBefore(periode.dateFin())
                && !fin.isAfter(periode.dateFin().plusDays(JOURS_ALERTE_FIN_CONTRAT))) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.FIN_CONTRAT_PROCHE,
                    DiagnosticCalculDto.Gravite.AVERTISSEMENT,
                    "Fin de contrat proche",
                    "Le contrat de " + employe.nomComplet() + " (" + employe.matricule() + ") se termine le "
                            + DATE.format(fin) + ". Vérifiez le renouvellement avant le paiement.",
                    Objects.requireNonNull(employe.id(), "Employé sans identifiant."),
                    employe.matricule()));
        }

        if (smig.isPresent() && contrat.salaireBase().compareTo(smig.get()) < 0) {
            diagnostics.add(new DiagnosticCalculDto(
                    DiagnosticCalculDto.Type.SALAIRE_SOUS_SMIG,
                    DiagnosticCalculDto.Gravite.AVERTISSEMENT,
                    "Salaire sous le SMIG",
                    "Le salaire de base de " + employe.nomComplet() + " (" + employe.matricule()
                            + ") est inférieur au SMIG configuré ("
                            + smig.get().stripTrailingZeros().toPlainString()
                            + " FCFA).",
                    Objects.requireNonNull(employe.id(), "Employé sans identifiant."),
                    employe.matricule()));
        }
    }

    private Optional<BigDecimal> lireSmig() {
        return parametreApplicationRepository.lire(CLE_SMIG_MENSUEL).flatMap(valeur -> {
            try {
                BigDecimal montant = new BigDecimal(valeur.strip());
                return montant.signum() > 0 ? Optional.of(montant) : Optional.empty();
            } catch (NumberFormatException ex) {
                return Optional.empty();
            }
        });
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "brouillon";
            case CALCULEE -> "calculée";
            case VALIDEE -> "validée";
            case CLOTUREE -> "clôturée";
        };
    }
}

package cm.paie237.application.service;

import cm.paie237.application.dto.NouvelleVersionReferentielDto;
import cm.paie237.application.dto.ParametrePaieSaisieDto;
import cm.paie237.application.dto.TrancheIRPPSaisieDto;
import cm.paie237.application.dto.VersionReferentielDto;
import cm.paie237.domain.calculation.ParametrePaie;
import cm.paie237.domain.calculation.TrancheIRPP;
import cm.paie237.domain.calculation.VersionReferentiel;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.ReferentielAdministrationRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage d'administration du referentiel de paie versionne.
 *
 * <p>La lecture est ouverte a toute session active. La creation d'une version est
 * reservee a un administrateur actif revalide en base. Une version existante n'est
 * jamais modifiee ni supprimee : une evolution cree une nouvelle version dont la date
 * d'effet suit la derniere version et reste posterieure ou egale a aujourd'hui. La
 * mutation, l'audit et la revalidation partagent la meme transaction
 * ({@code BEGIN IMMEDIATE}).</p>
 *
 * <p>Aucun taux n'est code dans ce service : les valeurs viennent de la version source
 * et de la saisie, puis sont relues depuis la base apres insertion.</p>
 */
public final class ReferentielPaieService {

    /** Action d'audit d'une creation de version. */
    public static final String ACTION_CREATION_VERSION = "CREATION_VERSION_REFERENTIEL";

    /** Entite d'audit du referentiel. */
    public static final String ENTITE = "REFERENTIEL_PAIE";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final ReferentielAdministrationRepository referentielRepository;
    private final AuditService auditService;
    private final SessionService sessionService;
    private final GestionnaireTransaction gestionnaireTransaction;
    private final Clock clock;

    public ReferentielPaieService(
            ReferentielAdministrationRepository referentielRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction) {
        this(
                referentielRepository,
                auditService,
                sessionService,
                gestionnaireTransaction,
                Clock.system(ZoneId.systemDefault()));
    }

    /**
     * Variante testable avec une horloge injectee : la date d'effet minimale et la
     * version applicable dependent de l'horloge.
     */
    public ReferentielPaieService(
            ReferentielAdministrationRepository referentielRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction,
            Clock clock) {
        this.referentielRepository = referentielRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
        this.gestionnaireTransaction = gestionnaireTransaction;
        this.clock = clock;
    }

    /**
     * Liste les versions, de la plus recente a la plus ancienne.
     *
     * @param session session active
     * @return versions datees, avec leur intervalle d'effet derive
     */
    public List<VersionReferentielDto> lister(@Nullable Session session) {
        sessionService.revalider(session);
        LocalDate aujourdhui = LocalDate.now(clock);
        return referentielRepository.listerVersions().stream()
                .sorted(Comparator.comparing(VersionReferentiel::dateDebut).reversed())
                .map(version -> VersionReferentielDto.depuis(version, aujourdhui))
                .toList();
    }

    /**
     * Retourne la version applicable a une date.
     *
     * @param date date de reference
     * @param session session active
     * @return version applicable
     * @throws DonneesInvalidesException si aucune version ne couvre la date
     */
    public VersionReferentielDto trouverApplicable(@Nullable LocalDate date, @Nullable Session session) {
        sessionService.revalider(session);
        if (date == null) {
            throw new DonneesInvalidesException("La date de reference est obligatoire.");
        }
        return referentielRepository
                .trouverApplicable(date)
                .map(version -> VersionReferentielDto.depuis(version, LocalDate.now(clock)))
                .orElseThrow(() -> new DonneesInvalidesException(
                        "Aucune version du referentiel ne s'applique au " + DATE.format(date) + "."));
    }

    /**
     * Cree une nouvelle version datee sans modifier l'historique.
     *
     * <p>La date d'effet doit etre aujourd'hui ou posterieure et strictement posterieure
     * a la derniere version. Les codes de parametres reprennent exactement ceux de la
     * derniere version ; les taux, plafonds et bornes sont valides puis inseres avec
     * l'entree d'audit dans la meme transaction.</p>
     *
     * @param dto nouvelle version saisie
     * @param session administrateur actif
     * @return version creee, relue depuis la base
     * @throws AccesRefuseException si la session n'est pas un administrateur actif
     * @throws DonneesInvalidesException si la saisie est incoherente
     */
    public VersionReferentielDto creerVersion(@Nullable NouvelleVersionReferentielDto dto, @Nullable Session session) {
        sessionService.revaliderAdministrateur(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de la nouvelle version sont obligatoires.");
        }
        LocalDate aujourdhui = LocalDate.now(clock);
        LocalDate dateSaisie = dto.dateDebut();
        if (dateSaisie == null) {
            throw new DonneesInvalidesException("La date d'effet est obligatoire.");
        }
        if (dateSaisie.isBefore(aujourdhui)) {
            throw new DonneesInvalidesException("La date d'effet ne peut pas etre anterieure a aujourd'hui.");
        }
        try {
            return gestionnaireTransaction.executer(() -> {
                sessionService.revaliderAdministrateur(session);
                List<VersionReferentiel> versions = referentielRepository.listerVersions();
                VersionReferentiel derniere = versions.stream()
                        .max(Comparator.comparing(VersionReferentiel::dateDebut))
                        .orElse(null);
                VersionReferentiel candidate = construire(dto, derniere);
                VersionReferentiel creee = referentielRepository.creerVersion(candidate);
                auditService.journaliser(
                        session,
                        ACTION_CREATION_VERSION,
                        ENTITE,
                        null,
                        resume(derniere),
                        resume(creee),
                        "Creation de la version du " + DATE.format(creee.dateDebut())
                                + ". Les versions precedentes et les bulletins figes restent inchanges.");
                return VersionReferentielDto.depuis(creee, aujourdhui);
            });
        } catch (AccesRefuseException ex) {
            // L'audit de refus ecrit dans la transaction annulee est rejoue sur une
            // connexion independante pour ne pas disparaitre avec le rollback.
            sessionService.revaliderAdministrateur(session);
            throw ex;
        }
    }

    private VersionReferentiel construire(NouvelleVersionReferentielDto dto, @Nullable VersionReferentiel derniere) {
        LocalDate date = Objects.requireNonNull(dto.dateDebut(), "date d'effet");
        if (derniere != null && !date.isAfter(derniere.dateDebut())) {
            throw new DonneesInvalidesException("La date d'effet doit suivre la version du "
                    + DATE.format(derniere.dateDebut()) + " : une version passee n'est jamais modifiee.");
        }
        List<ParametrePaie> parametres = List.copyOf(validerParametres(dto.parametres(), derniere));
        List<TrancheIRPP> bareme = validerBareme(dto.baremeIrpp());
        try {
            return new VersionReferentiel(
                    date, null, parametres, bareme, derniere == null ? List.of() : derniere.parametresApplication());
        } catch (IllegalArgumentException ex) {
            throw new DonneesInvalidesException(
                    Objects.requireNonNullElse(ex.getMessage(), "La version du referentiel est invalide."));
        }
    }

    private List<ParametrePaie> validerParametres(
            @Nullable List<ParametrePaieSaisieDto> saisies, @Nullable VersionReferentiel derniere) {
        if (saisies == null || saisies.isEmpty()) {
            throw new DonneesInvalidesException("La version doit contenir au moins un parametre de paie.");
        }
        List<ParametrePaie> parametres = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (ParametrePaieSaisieDto saisie : saisies) {
            if (saisie == null) {
                throw new DonneesInvalidesException("Un parametre de paie est vide.");
            }
            String code = saisie.code();
            if (code == null || code.isBlank()) {
                throw new DonneesInvalidesException("Le code d'un parametre de paie est obligatoire.");
            }
            code = code.strip().toUpperCase(Locale.ROOT);
            if (!codes.add(code)) {
                throw new DonneesInvalidesException("Le code de parametre " + code + " est present deux fois.");
            }
            String libelle = saisie.libelle();
            if (libelle == null || libelle.isBlank()) {
                throw new DonneesInvalidesException("Le libelle du parametre " + code + " est obligatoire.");
            }
            if (saisie.assiette() == null) {
                throw new DonneesInvalidesException("L'assiette du parametre " + code + " est obligatoire.");
            }
            if (saisie.tauxSalarie() == null) {
                throw new DonneesInvalidesException("Le taux salarie du parametre " + code + " est obligatoire.");
            }
            if (saisie.tauxPatronal() == null) {
                throw new DonneesInvalidesException("Le taux patronal du parametre " + code + " est obligatoire.");
            }
            try {
                parametres.add(new ParametrePaie(
                        code,
                        libelle,
                        saisie.assiette(),
                        saisie.tauxSalarie(),
                        saisie.tauxPatronal(),
                        saisie.plafond()));
            } catch (IllegalArgumentException ex) {
                throw new DonneesInvalidesException(
                        Objects.requireNonNullElse(ex.getMessage(), "Le parametre " + code + " est invalide."));
            }
        }
        if (derniere != null) {
            Set<String> codesAttendus = new HashSet<>();
            for (ParametrePaie parametre : derniere.parametres()) {
                codesAttendus.add(parametre.code());
            }
            if (!codesAttendus.equals(codes)) {
                throw new DonneesInvalidesException("La nouvelle version doit reprendre exactement les codes de la "
                        + "version du " + DATE.format(derniere.dateDebut()) + ".");
            }
        }
        return parametres;
    }

    private List<TrancheIRPP> validerBareme(@Nullable List<TrancheIRPPSaisieDto> saisies) {
        if (saisies == null || saisies.isEmpty()) {
            throw new DonneesInvalidesException("Le bareme IRPP doit contenir au moins une tranche.");
        }
        List<TrancheIRPP> tranches = new ArrayList<>();
        BigDecimal borneMinPrecedente = null;
        for (int index = 0; index < saisies.size(); index++) {
            TrancheIRPPSaisieDto saisie = saisies.get(index);
            if (saisie == null) {
                throw new DonneesInvalidesException("Une tranche du bareme IRPP est vide.");
            }
            BigDecimal borneMin = saisie.borneMin();
            BigDecimal borneMax = saisie.borneMax();
            BigDecimal taux = saisie.taux();
            if (borneMin == null) {
                throw new DonneesInvalidesException(
                        "La borne minimale de la tranche " + (index + 1) + " est obligatoire.");
            }
            if (taux == null) {
                throw new DonneesInvalidesException("Le taux de la tranche " + (index + 1) + " est obligatoire.");
            }
            verifierMontantEntier(borneMin, "La borne minimale de la tranche " + (index + 1));
            if (borneMax != null) {
                verifierMontantEntier(borneMax, "La borne maximale de la tranche " + (index + 1));
            }
            if (index == 0 && borneMin.signum() != 0) {
                throw new DonneesInvalidesException("La premiere tranche du bareme IRPP doit commencer a zero.");
            }
            if (index > 0) {
                if (borneMinPrecedente == null || borneMin.compareTo(borneMinPrecedente) != 0) {
                    throw new DonneesInvalidesException(
                            "Les tranches du bareme IRPP doivent etre contigues, " + "sans chevauchement ni trou.");
                }
            }
            boolean derniere = index == saisies.size() - 1;
            if (!derniere && borneMax == null) {
                throw new DonneesInvalidesException("Seule la derniere tranche du bareme IRPP peut rester ouverte.");
            }
            if (derniere && borneMax != null) {
                throw new DonneesInvalidesException("La derniere tranche du bareme IRPP doit rester ouverte.");
            }
            try {
                tranches.add(new TrancheIRPP(borneMin, borneMax, taux));
            } catch (IllegalArgumentException ex) {
                throw new DonneesInvalidesException(
                        Objects.requireNonNullElse(ex.getMessage(), "La tranche " + (index + 1) + " est invalide."));
            }
            borneMinPrecedente = borneMax;
        }
        return tranches;
    }

    private static void verifierMontantEntier(BigDecimal montant, String libelle) {
        if (montant.stripTrailingZeros().scale() > 0) {
            throw new DonneesInvalidesException(libelle + " doit etre un montant entier en FCFA.");
        }
    }

    private static @Nullable String resume(@Nullable VersionReferentiel version) {
        if (version == null) {
            return null;
        }
        return "Version du " + DATE.format(version.dateDebut()) + " : "
                + version.parametres().size() + " parametres, "
                + version.baremeIrpp().size() + " tranches IRPP.";
    }
}

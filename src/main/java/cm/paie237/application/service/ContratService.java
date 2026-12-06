package cm.paie237.application.service;

import cm.paie237.application.dto.ContratDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage de gestion des contrats d'un employe.
 *
 * <p>Le contrat courant est remplace, jamais ecrase : le changement cloture le contrat
 * actif la veille du nouveau et cree le suivant dans la meme transaction
 * ({@code BEGIN IMMEDIATE}). L'historique est donc conserve et l'index partiel
 * {@code ux_contrat_actif} reste satisfait. Chaque mutation revalide la session, relit
 * le compte et alimente le journal d'audit dans la meme transaction.</p>
 *
 * <p>La gestion des contrats est ouverte aux profils {@code ADMIN} et {@code COMPTABLE}
 * authentifies. La session reste la seule autorisation : un compte desactive, expire,
 * dont le role a change ou dont le mot de passe a ete reinitialise est refuse par
 * {@link SessionService}.</p>
 */
public final class ContratService {

    private static final String ENTITE = "CONTRAT";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final ContratRepository contratRepository;
    private final EmployeRepository employeRepository;
    private final AuditService auditService;
    private final SessionService sessionService;
    private final GestionnaireTransaction gestionnaireTransaction;
    private final Clock clock;

    public ContratService(
            ContratRepository contratRepository,
            EmployeRepository employeRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction) {
        this(
                contratRepository,
                employeRepository,
                auditService,
                sessionService,
                gestionnaireTransaction,
                Clock.system(ZoneId.systemDefault()));
    }

    /**
     * Variante testable avec une horloge injectee : les dates futures sont refusees par
     * rapport a la date courante de cette horloge.
     */
    public ContratService(
            ContratRepository contratRepository,
            EmployeRepository employeRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction,
            Clock clock) {
        this.contratRepository = contratRepository;
        this.employeRepository = employeRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
        this.gestionnaireTransaction = gestionnaireTransaction;
        this.clock = clock;
    }

    /**
     * Historique complet d'un employe, du contrat le plus recent au plus ancien.
     *
     * @param employeId employe dont on consulte les contrats
     * @param session session ouverte et revalidee
     * @return contrats actifs et clotures, sans perte d'historique
     */
    public List<ContratDto> historique(long employeId, Session session) {
        sessionService.revalider(session);
        chargerEmploye(employeId);
        return contratRepository.findByEmployeId(employeId).stream()
                .map(ContratDto::depuis)
                .sorted(Comparator.comparing(ContratDto::dateDebut).reversed())
                .toList();
    }

    /**
     * Cree un contrat lorsqu'aucun contrat n'est actif. L'operation est atomique avec
     * son entree d'audit.
     *
     * @param employeId employe cible
     * @param dto donnees du contrat
     * @param session session ouverte et revalidee
     * @return contrat cree, actif
     */
    public ContratDto creer(long employeId, @Nullable NouveauContratDto dto, Session session) {
        sessionService.revalider(session);
        NouveauContratDto valide = valider(dto);
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            Employe employe = chargerEmploye(employeId);
            verifierModifiable(employe);
            if (contratRepository.findActif(employeId).isPresent()) {
                throw new DonneesInvalidesException(
                        "Un contrat est deja actif : utilisez le changement de contrat pour conserver l'historique.");
            }
            verifierChevauchement(employeId, null, valide);
            Contrat contrat = construire(employeId, valide);
            Contrat enregistre = contratRepository.save(contrat);
            auditService.journaliser(
                    session,
                    "CREATION_CONTRAT",
                    ENTITE,
                    enregistre.id(),
                    null,
                    resume(enregistre),
                    "Creation du contrat de " + employe.nomComplet() + " : " + resume(enregistre) + ".");
            return ContratDto.depuis(enregistre);
        });
    }

    /**
     * Remplace le contrat actif par un nouveau contrat. Le contrat actif est cloture la
     * veille du nouveau depart, puis le nouveau contrat est cree dans la meme
     * transaction : un echec laisse le contrat actif inchange.
     *
     * @param employeId employe cible
     * @param dto donnees du nouveau contrat
     * @param session session ouverte et revalidee
     * @return nouveau contrat actif
     */
    public ContratDto changer(long employeId, @Nullable NouveauContratDto dto, Session session) {
        sessionService.revalider(session);
        NouveauContratDto valide = valider(dto);
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            Employe employe = chargerEmploye(employeId);
            verifierModifiable(employe);
            Contrat actif = contratRepository
                    .findActif(employeId)
                    .orElseThrow(() -> new DonneesInvalidesException(
                            "Aucun contrat actif : creez un nouveau contrat au lieu de le changer."));
            if (!valide.dateDebut().isAfter(actif.dateDebut())) {
                throw new DonneesInvalidesException(
                        "Le nouveau contrat doit commencer apres le debut du contrat actif ("
                                + DATE.format(actif.dateDebut()) + ").");
            }
            verifierChevauchement(employeId, actif.id(), valide);
            Contrat nouveau = construire(employeId, valide);
            long actifId = Objects.requireNonNull(actif.id(), "Contrat actif sans identifiant.");
            Contrat cloture =
                    contratRepository.cloturer(actifId, valide.dateDebut().minusDays(1));
            Contrat enregistre = contratRepository.save(nouveau);
            auditService.journaliser(
                    session,
                    "CHANGEMENT_CONTRAT",
                    ENTITE,
                    enregistre.id(),
                    resume(cloture),
                    resume(enregistre),
                    "Changement de contrat de " + employe.nomComplet() + " : " + resume(cloture) + " remplace par "
                            + resume(enregistre) + ".");
            return ContratDto.depuis(enregistre);
        });
    }

    /**
     * Cloture le contrat actif a la date demandee. Le contrat reste dans l'historique ;
     * une double cloture est refusee.
     *
     * @param employeId employe cible
     * @param dateFin date de fin, posterieure ou egale au debut du contrat
     * @param session session ouverte et revalidee
     * @return contrat cloture
     */
    public ContratDto cloturer(long employeId, @Nullable LocalDate dateFin, Session session) {
        sessionService.revalider(session);
        if (dateFin == null) {
            throw new DonneesInvalidesException("La date de fin du contrat est obligatoire.");
        }
        if (dateFin.isAfter(LocalDate.now(clock))) {
            throw new DonneesInvalidesException(
                    "La date de fin de cloture ne peut pas etre posterieure a aujourd'hui.");
        }
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            Employe employe = chargerEmploye(employeId);
            verifierModifiable(employe);
            Contrat actif = contratRepository
                    .findActif(employeId)
                    .orElseThrow(
                            () -> new DonneesInvalidesException("Aucun contrat actif a cloturer pour cet employe."));
            if (dateFin.isBefore(actif.dateDebut())) {
                throw new DonneesInvalidesException("La date de fin ne peut pas preceder le debut du contrat ("
                        + DATE.format(actif.dateDebut()) + ").");
            }
            long actifId = Objects.requireNonNull(actif.id(), "Contrat actif sans identifiant.");
            Contrat cloture = contratRepository.cloturer(actifId, dateFin);
            auditService.journaliser(
                    session,
                    "CLOTURE_CONTRAT",
                    ENTITE,
                    cloture.id(),
                    resume(actif),
                    resume(cloture),
                    "Cloture du contrat de " + employe.nomComplet() + " au " + DATE.format(dateFin) + ".");
            return ContratDto.depuis(cloture);
        });
    }

    private NouveauContratDto valider(@Nullable NouveauContratDto dto) {
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees du contrat sont obligatoires.");
        }
        if (dto.type() == null) {
            throw new DonneesInvalidesException("Le type de contrat est obligatoire.");
        }
        if (dto.dateDebut() == null) {
            throw new DonneesInvalidesException("La date de debut est obligatoire.");
        }
        if (dto.salaireBase() == null) {
            throw new DonneesInvalidesException("Le salaire de base est obligatoire.");
        }
        if (dto.dateDebut().isAfter(LocalDate.now(clock))) {
            throw new DonneesInvalidesException("La date de debut ne peut pas etre posterieure a aujourd'hui.");
        }
        if (dto.type().exigeDateFin() && dto.dateFin() == null) {
            throw new DonneesInvalidesException("Un contrat CDD doit avoir une date de fin.");
        }
        if (dto.dateFin() != null && dto.dateFin().isBefore(dto.dateDebut())) {
            throw new DonneesInvalidesException("La date de fin ne peut pas preceder la date de debut.");
        }
        if (dto.salaireBase().signum() <= 0) {
            throw new DonneesInvalidesException("Le salaire de base doit etre strictement positif.");
        }
        return dto;
    }

    private static Contrat construire(long employeId, NouveauContratDto dto) {
        try {
            return new Contrat(
                    null,
                    employeId,
                    dto.type(),
                    dto.dateDebut(),
                    dto.dateFin(),
                    dto.salaireBase(),
                    normaliser(dto.poste()),
                    normaliser(dto.service()),
                    normaliser(dto.categorie()),
                    true);
        } catch (IllegalArgumentException ex) {
            throw new DonneesInvalidesException(
                    Objects.requireNonNullElse(ex.getMessage(), "Les donnees du contrat sont invalides."));
        }
    }

    private void verifierChevauchement(long employeId, @Nullable Long contratExclu, NouveauContratDto dto) {
        for (Contrat existant : contratRepository.findByEmployeId(employeId)) {
            if (contratExclu != null && contratExclu.equals(existant.id())) {
                continue;
            }
            boolean commenceAvantLaFin = dto.dateFin() == null
                    || existant.dateFin() == null
                    || !existant.dateDebut().isAfter(dto.dateFin());
            boolean finitApresLeDebut =
                    existant.dateFin() == null || !existant.dateFin().isBefore(dto.dateDebut());
            if (commenceAvantLaFin && finitApresLeDebut) {
                throw new DonneesInvalidesException("Le contrat chevauche le contrat du "
                        + DATE.format(existant.dateDebut()) + " au " + fin(existant) + ".");
            }
        }
    }

    private static String fin(Contrat contrat) {
        return contrat.dateFin() == null ? "sans terme" : DATE.format(contrat.dateFin());
    }

    private static void verifierModifiable(Employe employe) {
        if (employe.archive()) {
            throw new DonneesInvalidesException(
                    "La fiche de cet employe est archivee : les contrats ne sont plus modifiables.");
        }
    }

    private Employe chargerEmploye(long employeId) {
        return employeRepository
                .findById(employeId)
                .orElseThrow(() -> new DonneesInvalidesException("Employe introuvable."));
    }

    private static String resume(Contrat contrat) {
        BigDecimal salaire = contrat.salaireBase().setScale(0);
        return contrat.type().name() + " du " + DATE.format(contrat.dateDebut()) + " au " + fin(contrat) + " · "
                + salaire.toPlainString() + " FCFA";
    }

    private static @Nullable String normaliser(@Nullable String valeur) {
        if (valeur == null) {
            return null;
        }
        String nettoyee = valeur.strip();
        return nettoyee.isEmpty() ? null : nettoyee;
    }
}

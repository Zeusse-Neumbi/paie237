package cm.paie237.application.service;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.ModifierEmployeDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.security.Session;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage de gestion des employes et de leur contrat actif.
 *
 * <p>Les lectures et mutations revalident la session par {@link SessionService}. La
 * creation, la modification et l'archivage sont transactionnels avec leur entree
 * d'audit ; l'archivage exige un administrateur actif, relu en base.</p>
 */
public final class EmployeService {

    private static final String ENTITE = "EMPLOYE";

    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final AuditService auditService;
    private final SessionService sessionService;
    private final GestionnaireTransaction gestionnaireTransaction;

    public EmployeService(
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction) {
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
        this.gestionnaireTransaction = gestionnaireTransaction;
    }

    /** Liste tous les employes non archives, contrats courants inclus. */
    public List<EmployeDto> lister(Session session) {
        return rechercher(null, null, null, session);
    }

    /** Liste les employes actifs non archives, contrat courant inclus. */
    public List<EmployeDto> listerActifs(Session session) {
        return rechercher(null, StatutEmploye.ACTIF, null, session);
    }

    /** Recherche par matricule, nom ou prenom, sans filtre de statut ni de service. */
    public List<EmployeDto> rechercher(String terme, Session session) {
        return rechercher(terme, null, null, session);
    }

    /**
     * Recherche filtree des employes non archives.
     *
     * @param terme fragment de matricule, nom ou prenom, ou {@code null}
     * @param statut statut administratif exige, ou {@code null}
     * @param service service du contrat courant, ou {@code null}
     * @param session session ouverte
     * @return employes tries par nom puis prenom
     */
    public List<EmployeDto> rechercher(
            @Nullable String terme, @Nullable StatutEmploye statut, @Nullable String service, Session session) {
        sessionService.revalider(session);
        String recherche = normaliser(terme);
        String serviceFiltre = normaliser(service);
        List<Employe> candidats =
                recherche == null ? employeRepository.findAll() : employeRepository.rechercher(recherche);
        return candidats.stream()
                .filter(employe -> !employe.archive())
                .filter(employe -> statut == null || employe.statut() == statut)
                .map(this::versDto)
                .filter(dto -> serviceFiltre == null || serviceCorrespond(dto, serviceFiltre))
                .sorted(Comparator.comparing(EmployeDto::nom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(EmployeDto::prenom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Charge un employe et son contrat courant. */
    public EmployeDto trouver(long employeId, Session session) {
        sessionService.revalider(session);
        return versDto(charger(employeId));
    }

    /** Cree un employe, son premier contrat actif et l'entree d'audit associee. */
    public EmployeDto creer(NouvelEmployeDto dto, Session session) {
        sessionService.revalider(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de l'employe sont obligatoires.");
        }
        String matricule = obligatoire(dto.matricule(), "Le matricule est obligatoire.");
        String nom = obligatoire(dto.nom(), "Le nom est obligatoire.");
        String prenom = obligatoire(dto.prenom(), "Le prenom est obligatoire.");
        if (dto.dateEmbauche() == null) {
            throw new DonneesInvalidesException("La date d'embauche est obligatoire.");
        }
        if (dto.typeContrat() == null) {
            throw new DonneesInvalidesException("Le type de contrat est obligatoire.");
        }
        if (dto.salaireBase() == null) {
            throw new DonneesInvalidesException("Le salaire de base est obligatoire.");
        }
        verifierNombreEnfants(dto.nombreEnfants());

        try {
            return gestionnaireTransaction.executer(() -> {
                sessionService.revalider(session);
                verifierMatriculeDisponible(matricule, null);
                Employe employe = new Employe(
                        null,
                        matricule,
                        nom,
                        prenom,
                        dto.dateNaissance(),
                        dto.sexe(),
                        normaliser(dto.situationFamiliale()),
                        dto.nombreEnfants(),
                        normaliser(dto.adresse()),
                        normaliser(dto.telephone()),
                        normaliser(dto.email()),
                        normaliser(dto.numCnps()),
                        normaliser(dto.numContribuable()),
                        normaliser(dto.banque()),
                        normaliser(dto.numCompte()),
                        dto.dateEmbauche(),
                        StatutEmploye.ACTIF,
                        false);
                Employe enregistre = employeRepository.save(employe);
                long employeId =
                        Objects.requireNonNull(enregistre.id(), "Identifiant employe manquant apres enregistrement.");

                Contrat contrat = new Contrat(
                        null,
                        employeId,
                        dto.typeContrat(),
                        dto.dateEmbauche(),
                        dto.dateFinContrat(),
                        dto.salaireBase(),
                        normaliser(dto.poste()),
                        normaliser(dto.service()),
                        null,
                        true);
                Contrat contratEnregistre = contratRepository.save(contrat);

                auditService.journaliser(
                        session,
                        "CREATION_EMPLOYE",
                        ENTITE,
                        employeId,
                        null,
                        enregistre.matricule(),
                        "Creation de " + enregistre.nomComplet() + ".");
                return EmployeDto.depuis(enregistre, contratEnregistre);
            });
        } catch (IllegalArgumentException ex) {
            throw new DonneesInvalidesException(
                    Objects.requireNonNullElse(ex.getMessage(), "Les donnees de l'employe sont invalides."));
        }
    }

    /** Modifie l'identite et les coordonnees administratives, sans toucher au contrat. */
    public EmployeDto modifier(long employeId, ModifierEmployeDto dto, Session session) {
        sessionService.revalider(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de l'employe sont obligatoires.");
        }
        String matricule = obligatoire(dto.matricule(), "Le matricule est obligatoire.");
        String nom = obligatoire(dto.nom(), "Le nom est obligatoire.");
        String prenom = obligatoire(dto.prenom(), "Le prenom est obligatoire.");
        verifierNombreEnfants(dto.nombreEnfants());

        try {
            return gestionnaireTransaction.executer(() -> {
                sessionService.revalider(session);
                Employe existant = charger(employeId);
                if (existant.archive()) {
                    throw new DonneesInvalidesException("Une fiche archivee ne peut plus etre modifiee.");
                }
                verifierMatriculeDisponible(matricule, employeId);
                Employe modifie = new Employe(
                        employeId,
                        matricule,
                        nom,
                        prenom,
                        dto.dateNaissance(),
                        dto.sexe(),
                        normaliser(dto.situationFamiliale()),
                        dto.nombreEnfants(),
                        normaliser(dto.adresse()),
                        normaliser(dto.telephone()),
                        normaliser(dto.email()),
                        normaliser(dto.numCnps()),
                        normaliser(dto.numContribuable()),
                        normaliser(dto.banque()),
                        normaliser(dto.numCompte()),
                        existant.dateEmbauche(),
                        existant.statut(),
                        existant.archive());
                Employe enregistre = employeRepository.save(modifie);
                Contrat contrat = contratRepository.findActif(employeId).orElse(null);
                auditService.journaliser(
                        session,
                        "MODIFICATION_EMPLOYE",
                        ENTITE,
                        employeId,
                        existant.matricule() + " / " + existant.nomComplet(),
                        enregistre.matricule() + " / " + enregistre.nomComplet(),
                        "Modification de " + enregistre.nomComplet() + ".");
                return EmployeDto.depuis(enregistre, contrat);
            });
        } catch (IllegalArgumentException ex) {
            throw new DonneesInvalidesException(
                    Objects.requireNonNullElse(ex.getMessage(), "Les donnees de l'employe sont invalides."));
        }
    }

    /**
     * Archive une fiche : statut {@code SORTI}, drapeau {@code archive} et audit.
     * L'operation est reservee a un administrateur actif.
     */
    public void archiver(long employeId, Session session) {
        sessionService.revaliderAdministrateur(session);
        gestionnaireTransaction.executer(() -> {
            sessionService.revaliderAdministrateur(session);
            Employe employe = charger(employeId);
            if (employe.archive()) {
                throw new DonneesInvalidesException("Cette fiche est deja archivee.");
            }
            Employe archive = employe.archiver();
            employeRepository.save(archive);
            auditService.journaliser(
                    session,
                    "ARCHIVAGE_EMPLOYE",
                    ENTITE,
                    employeId,
                    employe.statut().name(),
                    archive.statut().name(),
                    "Archivage de " + employe.nomComplet() + ".");
            return Boolean.TRUE;
        });
    }

    private EmployeDto versDto(Employe employe) {
        Long employeId = Objects.requireNonNull(employe.id(), "Employe sans identifiant.");
        Contrat contrat = contratRepository.findActif(employeId).orElse(null);
        return EmployeDto.depuis(employe, contrat);
    }

    private Employe charger(long employeId) {
        return employeRepository
                .findById(employeId)
                .orElseThrow(() -> new DonneesInvalidesException("Employe introuvable."));
    }

    private void verifierMatriculeDisponible(String matricule, @Nullable Long employeId) {
        employeRepository.findByMatricule(matricule).ifPresent(existant -> {
            if (employeId == null || !Objects.equals(existant.id(), employeId)) {
                throw new DonneesInvalidesException("Le matricule " + matricule + " est deja utilise.");
            }
        });
    }

    private static boolean serviceCorrespond(EmployeDto dto, String serviceFiltre) {
        String service = dto.contrat() == null ? null : dto.contrat().service();
        return service != null && service.equalsIgnoreCase(serviceFiltre);
    }

    private static void verifierNombreEnfants(int nombreEnfants) {
        if (nombreEnfants < 0) {
            throw new DonneesInvalidesException("Le nombre d'enfants ne peut pas etre negatif.");
        }
    }

    private static String obligatoire(@Nullable String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new DonneesInvalidesException(message);
        }
        return valeur.strip();
    }

    private static @Nullable String normaliser(@Nullable String valeur) {
        if (valeur == null) {
            return null;
        }
        String nettoyee = valeur.strip();
        return nettoyee.isEmpty() ? null : nettoyee;
    }
}

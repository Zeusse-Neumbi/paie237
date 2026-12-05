package cm.paie237.application.service;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.security.Session;
import java.util.List;
import java.util.Objects;

/** Cas d'usage de gestion des employes et de leur contrat actif. */
public final class EmployeService {

    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final AuditService auditService;
    private final SessionService sessionService;

    public EmployeService(
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            AuditService auditService,
            SessionService sessionService) {
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
    }

    public List<EmployeDto> listerActifs(Session session) {
        sessionService.revalider(session);
        return employeRepository.findActifs().stream().map(EmployeDto::depuis).toList();
    }

    public List<EmployeDto> rechercher(String terme, Session session) {
        sessionService.revalider(session);
        if (terme == null || terme.isBlank()) {
            return listerActifs(session);
        }
        return employeRepository.rechercher(terme.trim()).stream()
                .map(EmployeDto::depuis)
                .toList();
    }

    public EmployeDto creer(NouvelEmployeDto dto, Session session) {
        sessionService.revalider(session);
        if (dto == null) {
            throw new DonneesInvalidesException("Les donnees de l'employe sont obligatoires.");
        }
        if (dto.typeContrat() == null) {
            throw new DonneesInvalidesException("Le type de contrat est obligatoire.");
        }
        if (dto.salaireBase() == null) {
            throw new DonneesInvalidesException("Le salaire de base est obligatoire.");
        }
        if (employeRepository.findByMatricule(dto.matricule()).isPresent()) {
            throw new DonneesInvalidesException("Le matricule " + dto.matricule() + " est deja utilise.");
        }

        Employe employe = new Employe(
                null,
                dto.matricule(),
                dto.nom(),
                dto.prenom(),
                dto.dateNaissance(),
                null,
                null,
                0,
                null,
                dto.telephone(),
                dto.email(),
                dto.numCnps(),
                null,
                null,
                null,
                dto.dateEmbauche(),
                StatutEmploye.ACTIF,
                false);
        Employe enregistre = employeRepository.save(employe);
        long employeId = Objects.requireNonNull(enregistre.id(), "Identifiant employe manquant apres enregistrement.");

        Contrat contrat = new Contrat(
                null,
                employeId,
                dto.typeContrat(),
                dto.dateEmbauche(),
                dto.dateFinContrat(),
                dto.salaireBase(),
                dto.poste(),
                dto.service(),
                null,
                true);
        contratRepository.save(contrat);

        auditService.journaliser(
                session,
                "CREATION_EMPLOYE",
                "EMPLOYE",
                employeId,
                null,
                enregistre.matricule(),
                "Creation de " + enregistre.nomComplet());
        return EmployeDto.depuis(enregistre);
    }

    public void archiver(long employeId, Session session) {
        sessionService.revalider(session);
        Employe employe = employeRepository
                .findById(employeId)
                .orElseThrow(() -> new DonneesInvalidesException("Employe introuvable."));
        Employe archive = employe.archiver();
        employeRepository.save(archive);
        auditService.journaliser(
                session,
                "ARCHIVAGE_EMPLOYE",
                "EMPLOYE",
                employeId,
                employe.statut().name(),
                archive.statut().name(),
                "Archivage de " + employe.nomComplet());
    }
}

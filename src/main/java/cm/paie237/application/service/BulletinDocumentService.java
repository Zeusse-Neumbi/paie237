package cm.paie237.application.service;

import cm.paie237.domain.document.GenerateurBulletinPdf;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.EntrepriseRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.security.Session;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Cas d'usage de generation d'un bulletin PDF : charge le bulletin fige, son employe,
 * sa periode et l'employeur, puis delegue le rendu au port de document.
 *
 * <p>Le service ne choisit ni le nom ni le chemin du fichier : l'appelant fournit le
 * flux de destination. La generation est tracee dans le journal d'audit.</p>
 */
public final class BulletinDocumentService {

    public static final String ACTION_AUDIT = "GENERATION_BULLETIN_PDF";

    private final BulletinRepository bulletinRepository;
    private final EmployeRepository employeRepository;
    private final PeriodePaieRepository periodeRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final GenerateurBulletinPdf generateur;
    private final AuditService auditService;

    public BulletinDocumentService(
            BulletinRepository bulletinRepository,
            EmployeRepository employeRepository,
            PeriodePaieRepository periodeRepository,
            EntrepriseRepository entrepriseRepository,
            GenerateurBulletinPdf generateur,
            AuditService auditService) {
        this.bulletinRepository = bulletinRepository;
        this.employeRepository = employeRepository;
        this.periodeRepository = periodeRepository;
        this.entrepriseRepository = entrepriseRepository;
        this.generateur = generateur;
        this.auditService = auditService;
    }

    /**
     * Genere le PDF d'un bulletin deja calcule.
     *
     * @param employeId identifiant du salarie
     * @param periodeId identifiant de la periode
     * @param session session ouverte, obligatoire
     * @param sortie flux de destination, non ferme par le service
     */
    public void genererPdf(long employeId, long periodeId, Session session, OutputStream sortie) {
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte pour generer un bulletin.");
        }
        Bulletin bulletin = bulletinRepository
                .findByEmployeEtPeriode(employeId, periodeId)
                .orElseThrow(() ->
                        new DonneesInvalidesException("Aucun bulletin calcule pour cet employe et cette periode."));
        Employe employe = employeRepository
                .findById(employeId)
                .orElseThrow(() -> new DonneesInvalidesException("Employe introuvable pour le bulletin."));
        PeriodePaie periode = periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable pour le bulletin."));
        Entreprise entreprise = entrepriseRepository
                .charger()
                .orElseThrow(() -> new DonneesInvalidesException("Entreprise de paie introuvable."));

        try {
            generateur.generer(bulletin, employe, periode, entreprise, sortie);
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible de generer le PDF du bulletin " + bulletin.numero() + ".", ex);
        }

        auditService.journaliser(
                session,
                ACTION_AUDIT,
                "BULLETIN",
                bulletin.id(),
                null,
                null,
                "PDF du bulletin " + bulletin.numero() + " genere pour " + employe.matricule() + " ("
                        + periode.libelle() + ").");
    }
}

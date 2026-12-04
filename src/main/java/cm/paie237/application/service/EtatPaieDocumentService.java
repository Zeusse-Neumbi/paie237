package cm.paie237.application.service;

import cm.paie237.domain.document.GenerateurEtatPaieExcel;
import cm.paie237.domain.document.LigneEtatPaie;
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
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage d'export Excel de l'etat des paies : charge la periode, les bulletins
 * figes, leurs employes et l'employeur, puis delegue l'ecriture au port de document.
 *
 * <p>Le service ne choisit ni le nom ni le chemin du fichier : l'appelant fournit le
 * flux de destination. L'export est trace dans le journal d'audit. Aucun total n'est
 * calcule ici : l'adaptateur additionne les montants figes des bulletins.</p>
 */
public final class EtatPaieDocumentService {

    public static final String ACTION_AUDIT = "EXPORT_ETAT_PAIE_EXCEL";

    private final PeriodePaieRepository periodeRepository;
    private final BulletinRepository bulletinRepository;
    private final EmployeRepository employeRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final GenerateurEtatPaieExcel generateur;
    private final AuditService auditService;

    public EtatPaieDocumentService(
            PeriodePaieRepository periodeRepository,
            BulletinRepository bulletinRepository,
            EmployeRepository employeRepository,
            EntrepriseRepository entrepriseRepository,
            GenerateurEtatPaieExcel generateur,
            AuditService auditService) {
        this.periodeRepository = periodeRepository;
        this.bulletinRepository = bulletinRepository;
        this.employeRepository = employeRepository;
        this.entrepriseRepository = entrepriseRepository;
        this.generateur = generateur;
        this.auditService = auditService;
    }

    /**
     * Exporte l'etat des paies d'une periode deja calculee.
     *
     * @param periodeId identifiant de la periode
     * @param session session ouverte, obligatoire
     * @param sortie flux de destination, non ferme par le service
     */
    public void exporterExcel(long periodeId, @Nullable Session session, OutputStream sortie) {
        Objects.requireNonNull(sortie, "Le flux de sortie est obligatoire.");
        if (session == null) {
            throw new AccesRefuseException("Vous devez etre connecte pour exporter l'etat des paies.");
        }
        PeriodePaie periode = periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
        List<Bulletin> bulletins = bulletinRepository.findByPeriode(periodeId);
        if (bulletins.isEmpty()) {
            throw new DonneesInvalidesException("Aucun bulletin calcule pour la periode " + periode.libelle() + ".");
        }

        List<LigneEtatPaie> lignes = construireLignes(bulletins);
        Entreprise entreprise = entrepriseRepository
                .charger()
                .orElseThrow(() -> new DonneesInvalidesException("Entreprise de paie introuvable."));

        try {
            generateur.generer(periode, entreprise, lignes, sortie);
        } catch (IOException ex) {
            throw new RegleMetierException(
                    "Impossible de generer l'export Excel de l'etat des paies " + periode.libelle() + ".", ex);
        }

        auditService.journaliser(
                session,
                ACTION_AUDIT,
                "PERIODE_PAIE",
                periodeId,
                null,
                null,
                "Export Excel de l'etat des paies " + periode.libelle() + " : " + nombreBulletins(lignes.size())
                        + ", net total " + totalNet(lignes).toPlainString() + " FCFA.");
    }

    private List<LigneEtatPaie> construireLignes(List<Bulletin> bulletins) {
        Map<Long, Employe> employesParId = new HashMap<>();
        for (Employe employe : employeRepository.findAll()) {
            employesParId.put(
                    Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + employe.matricule()), employe);
        }

        List<LigneEtatPaie> lignes = new ArrayList<>(bulletins.size());
        for (Bulletin bulletin : bulletins) {
            Employe employe = employesParId.get(bulletin.employeId());
            if (employe == null) {
                throw new RegleMetierException("Employe introuvable pour le bulletin " + bulletin.numero() + ".");
            }
            lignes.add(new LigneEtatPaie(bulletin, employe));
        }
        lignes.sort(Comparator.comparing(ligne -> ligne.employe().matricule()));
        return List.copyOf(lignes);
    }

    private static BigDecimal totalNet(List<LigneEtatPaie> lignes) {
        return lignes.stream().map(ligne -> ligne.bulletin().net()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String nombreBulletins(int nombre) {
        return nombre + (nombre == 1 ? " bulletin" : " bulletins");
    }
}

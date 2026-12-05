package cm.paie237.application.service;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.domain.calculation.BulletinCalcule;
import cm.paie237.domain.calculation.ContextePaie;
import cm.paie237.domain.calculation.LigneCalculee;
import cm.paie237.domain.calculation.MoteurPaie;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.ContratRepository;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.ReferentielRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Cas d'usage de calcul d'une periode : charge les employes, contrats, elements et
 * referentiel, execute le moteur pur, puis fige les bulletins dans une transaction.
 */
public final class PaieService {

    private final PeriodePaieRepository periodeRepository;
    private final PeriodePaieService periodePaieService;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final ElementPaieRepository elementRepository;
    private final BulletinRepository bulletinRepository;
    private final ReferentielRepository referentielRepository;
    private final MoteurPaie moteurPaie;
    private final GestionnaireTransaction gestionnaireTransaction;

    public PaieService(
            PeriodePaieRepository periodeRepository,
            PeriodePaieService periodePaieService,
            EmployeRepository employeRepository,
            ContratRepository contratRepository,
            ElementPaieRepository elementRepository,
            BulletinRepository bulletinRepository,
            ReferentielRepository referentielRepository,
            MoteurPaie moteurPaie,
            GestionnaireTransaction gestionnaireTransaction) {
        this.periodeRepository = periodeRepository;
        this.periodePaieService = periodePaieService;
        this.employeRepository = employeRepository;
        this.contratRepository = contratRepository;
        this.elementRepository = elementRepository;
        this.bulletinRepository = bulletinRepository;
        this.referentielRepository = referentielRepository;
        this.moteurPaie = moteurPaie;
        this.gestionnaireTransaction = gestionnaireTransaction;
    }

    public ResultatCalculDto calculerPeriode(long periodeId, Session session) {
        periodePaieService.verifierSession(session);
        try {
            return gestionnaireTransaction.executer(() -> calculerPeriodeDansTransaction(periodeId, session));
        } catch (AccesRefuseException ex) {
            // La transaction a ete annulee : l'audit de refus est rejoue sur une connexion
            // independante pour ne pas disparaitre avec le rollback.
            periodePaieService.verifierSession(session);
            throw ex;
        }
    }

    private ResultatCalculDto calculerPeriodeDansTransaction(long periodeId, Session session) {
        periodePaieService.verifierSession(session);
        PeriodePaie periode = periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
        if (!periode.statut().accepteCalcul()) {
            throw new RegleMetierException("La periode " + periode.libelle() + " est "
                    + periode.statut().name().toLowerCase(Locale.ROOT) + " et ne peut plus etre calculee.");
        }

        List<Employe> employes = employeRepository.findActifs();
        if (employes.isEmpty()) {
            throw new RegleMetierException("Aucun employe actif : impossible de calculer la paie.");
        }

        ReferentielPaie referentiel = referentielRepository.charger(periode.dateFin());
        List<String> avertissements = new ArrayList<>();
        List<Bulletin> bulletins = new ArrayList<>();

        for (Employe employe : employes) {
            long employeId = idEmploye(employe);
            Optional<Contrat> contrat = contratRepository.findEnVigueurPour(employeId, periode.dateFin());
            if (contrat.isEmpty()) {
                avertissements.add("Aucun contrat en vigueur pour " + employe.matricule() + " a la date du "
                        + periode.dateFin() + " : employe ignore.");
                continue;
            }
            if (employe.numCnps() == null || employe.numCnps().isBlank()) {
                avertissements.add("Numero CNPS manquant pour " + employe.matricule() + ".");
            }

            List<ElementPaie> elements = elementRepository.findByEmployeEtPeriode(employeId, periodeId);
            ContextePaie contexte = new ContextePaie(employe, contrat.get(), periode, elements, referentiel);
            BulletinCalcule calcule = moteurPaie.calculer(contexte);

            List<LigneBulletin> lignes = calcule.lignes().stream()
                    .filter(ligne -> ligne.sens() != SensLigne.INFORMATION)
                    .map(PaieService::versLigneBulletin)
                    .toList();

            BigDecimal autresRetenues = calcule.autresRetenues().add(calcule.avances());
            Bulletin bulletin = new Bulletin(
                    null,
                    employeId,
                    periodeId,
                    numeroBulletin(periode, employe),
                    calcule.brut(),
                    calcule.cotisationsSalarie(),
                    calcule.cfcSalarie(),
                    calcule.irpp(),
                    calcule.cac(),
                    autresRetenues,
                    calcule.netAPayer(),
                    calcule.cotisationsPatronales(),
                    calcule.coutEmployeur(),
                    StatutBulletin.CALCULE,
                    lignes);
            bulletins.add(bulletin);
        }

        if (bulletins.isEmpty()) {
            throw new RegleMetierException("Aucun bulletin n'a pu etre calcule : verifiez les contrats en vigueur.");
        }

        List<Bulletin> enregistres = bulletinRepository.remplacerPourPeriode(periodeId, bulletins);
        PeriodePaie periodeCalculee = periodePaieService.changerStatut(periodeId, StatutPeriode.CALCULEE, session);

        Map<Long, Employe> employesParId = new HashMap<>();
        employes.forEach(employe -> employesParId.put(idEmploye(employe), employe));
        List<BulletinDto> dtos = enregistres.stream()
                .map(bulletin -> BulletinDto.depuis(
                        bulletin,
                        Objects.requireNonNull(
                                employesParId.get(bulletin.employeId()),
                                "Employe introuvable pour le bulletin " + bulletin.numero()),
                        periodeCalculee))
                .toList();

        return new ResultatCalculDto(dtos, avertissements);
    }

    public List<BulletinDto> bulletinsPeriode(long periodeId, Session session) {
        periodePaieService.verifierSession(session);
        PeriodePaie periode = periodeRepository
                .findById(periodeId)
                .orElseThrow(() -> new DonneesInvalidesException("Periode de paie introuvable."));
        return construireDtos(bulletinRepository.findByPeriode(periodeId), periode);
    }

    public EtatPaieDto etatPeriode(long periodeId, Session session) {
        return EtatPaieDto.depuis(bulletinsPeriode(periodeId, session));
    }

    private List<BulletinDto> construireDtos(List<Bulletin> bulletins, PeriodePaie periode) {
        Map<Long, Employe> employesParId = new HashMap<>();
        employeRepository.findAll().forEach(employe -> employesParId.put(idEmploye(employe), employe));
        return bulletins.stream()
                .map(bulletin -> {
                    Employe employe = employesParId.get(bulletin.employeId());
                    if (employe == null) {
                        throw new RegleMetierException(
                                "Employe introuvable pour le bulletin " + bulletin.numero() + ".");
                    }
                    return BulletinDto.depuis(bulletin, employe, periode);
                })
                .toList();
    }

    private static LigneBulletin versLigneBulletin(LigneCalculee ligne) {
        return new LigneBulletin(
                ligne.code(),
                ligne.libelle(),
                ligne.sens(),
                ligne.base() == null ? BigDecimal.ZERO : ligne.base(),
                ligne.taux(),
                ligne.montant(),
                ligne.ordre());
    }

    private static String numeroBulletin(PeriodePaie periode, Employe employe) {
        return String.format(Locale.ROOT, "PAIE-%04d%02d-%s", periode.annee(), periode.mois(), employe.matricule());
    }

    private static long idEmploye(Employe employe) {
        return Objects.requireNonNull(employe.id(), "Employe sans identifiant : " + employe.matricule());
    }
}

package cm.paie237.application.service;

import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RubriqueDto;
import cm.paie237.application.dto.SaisieElementPaieDto;
import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.domain.calculation.ArrondiMonetaire;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.CommentaireElement;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeRubrique;
import cm.paie237.domain.model.ValidateurElementsPaie;
import cm.paie237.domain.repository.ElementPaieRepository;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.repository.RubriqueRepository;
import cm.paie237.domain.security.Session;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage de saisie des elements variables d'une periode.
 *
 * <p>Chaque lecture ou mutation revalide la session. Les mutations sont
 * transactionnelles avec exactement une entree d'audit par creation, modification ou
 * suppression. Le statut de la periode est relu en base dans la transaction : une
 * periode qui n'est plus en brouillon refuse toute ecriture, meme si l'ecran affichait
 * encore un etat editable.</p>
 *
 * <p>Le lot projete est valide par {@link ValidateurElementsPaie} avant insertion :
 * une rubrique non multiple ne peut etre saisie qu'une seule fois pour un employe et
 * une periode. Le numero de ligne est calcule de maniere deterministe par rubrique.</p>
 */
public final class ElementPaieService {

    /** Action d'audit d'une creation. */
    public static final String ACTION_CREATION = "CREATION_ELEMENT_PAIE";

    /** Action d'audit d'une modification. */
    public static final String ACTION_MODIFICATION = "MODIFICATION_ELEMENT_PAIE";

    /** Action d'audit d'une suppression. */
    public static final String ACTION_SUPPRESSION = "SUPPRESSION_ELEMENT_PAIE";

    private static final String ENTITE = "ELEMENT_PAIE";
    private static final String CODE_HEURE_SUP = "HEURE_SUP";
    private static final String CODE_ABSENCE = "ABSENCE";
    private static final String CODE_AVANCE = "AVANCE";
    private static final String CODE_SALAIRE_BASE = "SALAIRE_BASE";

    private final ElementPaieRepository elementRepository;
    private final RubriqueRepository rubriqueRepository;
    private final EmployeService employeService;
    private final PeriodePaieService periodePaieService;
    private final AuditService auditService;
    private final SessionService sessionService;
    private final GestionnaireTransaction gestionnaireTransaction;

    public ElementPaieService(
            ElementPaieRepository elementRepository,
            RubriqueRepository rubriqueRepository,
            EmployeService employeService,
            PeriodePaieService periodePaieService,
            AuditService auditService,
            SessionService sessionService,
            GestionnaireTransaction gestionnaireTransaction) {
        this.elementRepository = elementRepository;
        this.rubriqueRepository = rubriqueRepository;
        this.employeService = employeService;
        this.periodePaieService = periodePaieService;
        this.auditService = auditService;
        this.sessionService = sessionService;
        this.gestionnaireTransaction = gestionnaireTransaction;
    }

    /**
     * Liste les rubriques actives dans l'ordre d'affichage du referentiel.
     *
     * @param session session ouverte
     * @return rubriques actives triees par ordre
     */
    public List<RubriqueDto> rubriques(Session session) {
        sessionService.revalider(session);
        return rubriqueRepository.findAllActives().stream()
                .map(RubriqueDto::depuis)
                .toList();
    }

    /**
     * Relit l'etat courant d'une periode.
     *
     * <p>L'ecran de saisie utilise cette methode avant d'afficher ou d'enregistrer une
     * grille : le statut affiche ne vient jamais d'un DTO perime.</p>
     *
     * @param periodeId periode de paie
     * @param session session ouverte
     * @return etat frais de la periode
     */
    public PeriodePaieDto periode(long periodeId, Session session) {
        sessionService.revalider(session);
        return PeriodePaieDto.depuis(chargerPeriode(periodeId, session));
    }

    /**
     * Liste les elements d'une periode.
     *
     * @param periodeId periode de paie
     * @param session session ouverte
     * @return elements tries par employe, rubrique et numero de ligne
     */
    public List<ElementPaieDto> lister(long periodeId, Session session) {
        sessionService.revalider(session);
        chargerPeriode(periodeId, session);
        return elementRepository.findByPeriode(periodeId).stream()
                .map(ElementPaieDto::depuis)
                .toList();
    }

    /**
     * Calcule les totaux et le compteur d'une periode sur le perimetre calculable :
     * employes actifs non archives et rubriques actives, comme le moteur de paie.
     *
     * @param periodeId periode de paie
     * @param session session ouverte
     * @return totaux des primes, heures supplementaires, absences et avances
     */
    public TotauxElementsDto totaux(long periodeId, Session session) {
        sessionService.revalider(session);
        chargerPeriode(periodeId, session);
        Set<Long> employesActifs = new HashSet<>();
        for (EmployeDto employe : employeService.listerActifs(session)) {
            Long employeId = employe.id();
            if (employeId != null) {
                employesActifs.add(employeId);
            }
        }
        return calculerTotaux(elementRepository.findByPeriode(periodeId), employesActifs);
    }

    /**
     * Cree un element apres validation du lot projete.
     *
     * @param saisie donnees de la ligne, sans identifiant
     * @param session session ouverte
     * @return ligne creee
     */
    public ElementPaieDto creer(SaisieElementPaieDto saisie, Session session) {
        Objects.requireNonNull(saisie, "saisie");
        if (saisie.elementId() != null) {
            throw new DonneesInvalidesException("Une creation d'element ne peut pas porter un identifiant.");
        }
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            return ElementPaieDto.depuis(enregistrerSaisie(saisie, session));
        });
    }

    /**
     * Modifie un element existant. L'employe, la periode et la rubrique ne peuvent pas
     * etre changes par cette operation.
     *
     * @param elementId identifiant de la ligne
     * @param saisie nouvelles valeurs
     * @param session session ouverte
     * @return ligne mise a jour
     */
    public ElementPaieDto modifier(long elementId, SaisieElementPaieDto saisie, Session session) {
        Objects.requireNonNull(saisie, "saisie");
        if (saisie.elementId() == null || saisie.elementId() != elementId) {
            throw new DonneesInvalidesException("La ligne a modifier doit porter son identifiant.");
        }
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            return ElementPaieDto.depuis(enregistrerSaisie(saisie, session));
        });
    }

    /**
     * Modifie uniquement le commentaire d'un element existant, sans toucher aux montants.
     *
     * <p>Le commentaire est facultatif : une valeur nulle, vide ou blanche efface le
     * commentaire existant. La mutation produit exactement une entree d'audit dont le
     * contenu ne reprend jamais le texte du commentaire.</p>
     *
     * @param elementId identifiant de la ligne
     * @param commentaire nouveau commentaire, ou {@code null} pour l'effacer
     * @param session session ouverte
     * @return ligne mise a jour
     */
    public ElementPaieDto modifierCommentaire(long elementId, @Nullable String commentaire, Session session) {
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            ElementPaie existant = elementRepository
                    .findById(elementId)
                    .orElseThrow(() -> new DonneesInvalidesException("Element de paie introuvable."));
            PeriodePaie periode = exigerPeriodeModifiable(existant.periodeId(), session);
            var employe = employeService.trouver(existant.employeId(), session);
            ElementPaie enregistre = elementRepository.save(existant.avecCommentaire(commentaireValide(commentaire)));
            journaliser(
                    session,
                    ACTION_MODIFICATION,
                    enregistre,
                    resume(existant),
                    resume(enregistre),
                    "Modification du commentaire de l'element "
                            + existant.rubrique().code() + " de " + employe.nomComplet() + " (" + employe.matricule()
                            + ") pour " + periode.libelle() + ".");
            return ElementPaieDto.depuis(enregistre);
        });
    }

    /**
     * Supprime un element apres relecture du statut de sa periode.
     *
     * @param elementId identifiant de la ligne
     * @param session session ouverte
     */
    public void supprimer(long elementId, Session session) {
        gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            supprimerInterne(elementId, session);
            return Boolean.TRUE;
        });
    }

    /**
     * Enregistre un lot de creations, modifications et suppressions dans une seule
     * transaction. Chaque mutation produit exactement une entree d'audit ; un echec
     * annule tout le lot.
     *
     * @param saisies creations (identifiant nul) et modifications (identifiant renseigne)
     * @param suppressions identifiants a supprimer
     * @param session session ouverte
     * @return lignes creees ou mises a jour
     */
    public List<ElementPaieDto> enregistrer(
            List<SaisieElementPaieDto> saisies, List<Long> suppressions, Session session) {
        Objects.requireNonNull(saisies, "saisies");
        Objects.requireNonNull(suppressions, "suppressions");
        return gestionnaireTransaction.executer(() -> {
            sessionService.revalider(session);
            Set<Long> aSupprimer = new LinkedHashSet<>(suppressions);
            Set<Long> modifies = new HashSet<>();
            for (SaisieElementPaieDto saisie : saisies) {
                Long identifiant = saisie.elementId();
                if (identifiant != null) {
                    modifies.add(identifiant);
                }
            }
            for (Long identifiant : aSupprimer) {
                if (modifies.contains(identifiant)) {
                    throw new DonneesInvalidesException(
                            "Une ligne ne peut pas etre modifiee et supprimee dans le meme enregistrement.");
                }
            }
            List<ElementPaieDto> resultats = new ArrayList<>(saisies.size());
            for (SaisieElementPaieDto saisie : saisies) {
                resultats.add(ElementPaieDto.depuis(enregistrerSaisie(saisie, session)));
            }
            for (Long identifiant : aSupprimer) {
                supprimerInterne(identifiant, session);
            }
            return List.copyOf(resultats);
        });
    }

    private ElementPaie enregistrerSaisie(SaisieElementPaieDto saisie, Session session) {
        PeriodePaie periode = exigerPeriodeModifiable(saisie.periodeId(), session);
        var employe = employeService.trouver(saisie.employeId(), session);
        if (employe.archive()) {
            throw new DonneesInvalidesException("Une fiche archivee n'accepte plus de saisie d'elements.");
        }
        Rubrique rubrique = rubriqueRepository
                .findByCode(saisie.codeRubrique())
                .orElseThrow(() ->
                        new DonneesInvalidesException("Rubrique de paie introuvable : " + saisie.codeRubrique() + "."));

        @Nullable ElementPaie existant = null;
        if (saisie.elementId() != null) {
            existant = elementRepository
                    .findById(saisie.elementId())
                    .orElseThrow(() -> new DonneesInvalidesException("Element de paie introuvable."));
            verifierRattachement(existant, saisie, rubrique);
        }

        List<ElementPaie> existants = elementRepository.findByEmployeEtPeriode(saisie.employeId(), saisie.periodeId());
        int ligneNo = existant == null ? prochainLigneNo(existants, rubrique.code()) : existant.ligneNo();
        ElementPaie candidat = new ElementPaie(
                existant == null ? null : existant.id(),
                saisie.employeId(),
                saisie.periodeId(),
                rubrique,
                ligneNo,
                arrondir(saisie.base(), "La base"),
                exigerPositifOuNul(saisie.quantite(), "La quantite"),
                saisie.taux() == null ? null : exigerPositifOuNul(saisie.taux(), "Le taux"),
                arrondir(saisie.montant(), "Le montant"),
                commentaireEnregistre(saisie.commentaire(), existant));
        validerLot(existants, candidat);

        ElementPaie enregistre = elementRepository.save(candidat);
        if (existant == null) {
            journaliser(
                    session,
                    ACTION_CREATION,
                    enregistre,
                    null,
                    resume(enregistre),
                    "Creation de l'element " + rubrique.code() + " de " + employe.nomComplet() + " ("
                            + employe.matricule() + ") pour " + periode.libelle() + ".");
        } else {
            journaliser(
                    session,
                    ACTION_MODIFICATION,
                    enregistre,
                    resume(existant),
                    resume(enregistre),
                    "Modification de l'element " + rubrique.code() + " de " + employe.nomComplet() + " ("
                            + employe.matricule() + ") pour " + periode.libelle() + ".");
        }
        return enregistre;
    }

    private void supprimerInterne(long elementId, Session session) {
        ElementPaie existant = elementRepository
                .findById(elementId)
                .orElseThrow(() -> new DonneesInvalidesException("Element de paie introuvable."));
        PeriodePaie periode = exigerPeriodeModifiable(existant.periodeId(), session);
        var employe = employeService.trouver(existant.employeId(), session);
        elementRepository.supprimer(elementId);
        journaliser(
                session,
                ACTION_SUPPRESSION,
                existant,
                resume(existant),
                null,
                "Suppression de l'element " + existant.rubrique().code() + " de " + employe.nomComplet() + " ("
                        + employe.matricule() + ") pour " + periode.libelle() + ".");
    }

    private PeriodePaie exigerPeriodeModifiable(long periodeId, Session session) {
        PeriodePaie periode = chargerPeriode(periodeId, session);
        if (!periode.statut().accepteSaisie()) {
            throw new RegleMetierException("La periode " + periode.libelle() + " est "
                    + libelleStatut(periode.statut())
                    + " : ses elements ne sont plus modifiables. Repassez-la en brouillon.");
        }
        return periode;
    }

    private PeriodePaie chargerPeriode(long periodeId, Session session) {
        return periodePaieService.trouver(periodeId, session);
    }

    private void verifierRattachement(ElementPaie existant, SaisieElementPaieDto saisie, Rubrique rubrique) {
        if (existant.employeId() != saisie.employeId()) {
            throw new DonneesInvalidesException("L'element de paie n'appartient pas a cet employe.");
        }
        if (existant.periodeId() != saisie.periodeId()) {
            throw new DonneesInvalidesException("L'element de paie n'appartient pas a cette periode.");
        }
        if (!existant.rubrique().code().equals(rubrique.code())) {
            throw new DonneesInvalidesException("La rubrique d'une ligne existante ne peut pas etre modifiee.");
        }
    }

    private static int prochainLigneNo(List<ElementPaie> existants, String codeRubrique) {
        return existants.stream()
                        .filter(element -> element.rubrique().code().equals(codeRubrique))
                        .mapToInt(ElementPaie::ligneNo)
                        .max()
                        .orElse(0)
                + 1;
    }

    private static void validerLot(List<ElementPaie> existants, ElementPaie candidat) {
        List<ElementPaie> lot = new ArrayList<>(existants.size() + 1);
        boolean remplace = false;
        Long candidatId = candidat.id();
        for (ElementPaie existant : existants) {
            if (candidatId != null && candidatId.equals(existant.id())) {
                lot.add(candidat);
                remplace = true;
            } else {
                lot.add(existant);
            }
        }
        if (!remplace) {
            lot.add(candidat);
        }
        ValidateurElementsPaie.valider(lot, candidat.employeId(), candidat.periodeId());
    }

    private void journaliser(
            Session session,
            String action,
            ElementPaie element,
            @Nullable String avant,
            @Nullable String apres,
            String description) {
        auditService.journaliser(session, action, ENTITE, element.id(), avant, apres, description);
    }

    private static String resume(ElementPaie element) {
        StringBuilder resume = new StringBuilder()
                .append(element.rubrique().code())
                .append(" ligne ")
                .append(element.ligneNo())
                .append(" : montant ")
                .append(element.montant().toPlainString())
                .append(", quantite ")
                .append(element.quantite().toPlainString())
                .append(", base ")
                .append(element.base().toPlainString());
        if (element.taux() != null) {
            resume.append(", taux ").append(element.taux().toPlainString());
        }
        return resume.toString();
    }

    private static TotauxElementsDto calculerTotaux(List<ElementPaie> elements, Set<Long> employesActifs) {
        BigDecimal primes = BigDecimal.ZERO;
        BigDecimal heuresSupplementaires = BigDecimal.ZERO;
        BigDecimal absencesJours = BigDecimal.ZERO;
        BigDecimal avances = BigDecimal.ZERO;
        Set<Long> employes = new HashSet<>();
        int nombreElements = 0;
        for (ElementPaie element : elements) {
            if (!element.rubrique().actif() || !employesActifs.contains(element.employeId())) {
                continue;
            }
            employes.add(element.employeId());
            nombreElements++;
            String code = element.rubrique().code();
            if (CODE_AVANCE.equals(code)) {
                avances = avances.add(element.montant());
            } else if (CODE_ABSENCE.equals(code)) {
                absencesJours = absencesJours.add(element.quantite());
            } else if (CODE_HEURE_SUP.equals(code)) {
                heuresSupplementaires = heuresSupplementaires.add(element.montant());
            } else if (element.rubrique().type() == TypeRubrique.GAIN && !CODE_SALAIRE_BASE.equals(code)) {
                primes = primes.add(element.montant());
            }
        }
        return new TotauxElementsDto(
                employes.size(),
                nombreElements,
                ArrondiMonetaire.arrondir(primes),
                ArrondiMonetaire.arrondir(heuresSupplementaires),
                absencesJours,
                ArrondiMonetaire.arrondir(avances));
    }

    private static BigDecimal arrondir(BigDecimal valeur, String libelle) {
        return ArrondiMonetaire.arrondir(exigerPositifOuNul(valeur, libelle));
    }

    private static BigDecimal exigerPositifOuNul(BigDecimal valeur, String libelle) {
        Objects.requireNonNull(valeur, libelle + " est obligatoire.");
        if (valeur.signum() < 0) {
            throw new DonneesInvalidesException(libelle + " doit etre positif ou nul.");
        }
        return valeur;
    }

    private static @Nullable String commentaireValide(@Nullable String commentaire) {
        try {
            return CommentaireElement.normaliser(commentaire);
        } catch (IllegalArgumentException ex) {
            throw new DonneesInvalidesException(Objects.requireNonNullElse(ex.getMessage(), "Commentaire invalide."));
        }
    }

    /**
     * Conserve un commentaire historique trop long lorsqu'une mise a jour ne le change
     * pas : une modification de montant ne doit pas perdre ni reecrire cette valeur.
     * Toute nouvelle valeur reste soumise a la limite d'ecriture.
     */
    private static @Nullable String commentaireEnregistre(
            @Nullable String commentaire, @Nullable ElementPaie existant) {
        if (existant != null
                && CommentaireElement.estTropLong(existant.commentaire())
                && Objects.equals(commentaire, existant.commentaire())) {
            return existant.commentaire();
        }
        return commentaireValide(commentaire);
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "brouillon";
            case CALCULEE -> "calculee";
            case VALIDEE -> "validee";
            case CLOTUREE -> "cloturee";
        };
    }
}

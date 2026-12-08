package cm.paie237.ui.document;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.service.ApercuDocumentService;
import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.security.Session;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Atelier des documents de paie : liste, apercu, enregistrement et ouverture.
 *
 * <p>L'atelier ne lit ni repository ni base : il recoit les bulletins par un chargeur
 * applicatif et delegue la generation aux cas d'usage documentaires. Les fichiers sont
 * ecrits dans un temporaire du dossier de destination puis renommes, afin qu'un echec
 * de generation ne laisse jamais un document partiel. La session est revalidee par les
 * services appelants.</p>
 */
public final class AtelierDocuments {

    private static final Logger LOG = LoggerFactory.getLogger(AtelierDocuments.class);
    private static final String PREFIXE_TEMPORAIRE = "paie237-document-";
    private static final String SUFFIXE_PARTIEL = ".part";

    private final ChargeurBulletins chargeur;
    private final GenerateurDocuments generateur;
    private final ApercuDocumentService apercuService;
    private final SelecteurFichier selecteur;
    private final OuvreurDocument ouvreur;
    private final @Nullable Path dossierTemporaire;

    public AtelierDocuments(
            ChargeurBulletins chargeur,
            GenerateurDocuments generateur,
            ApercuDocumentService apercuService,
            SelecteurFichier selecteur,
            OuvreurDocument ouvreur) {
        this(chargeur, generateur, apercuService, selecteur, ouvreur, null);
    }

    AtelierDocuments(
            ChargeurBulletins chargeur,
            GenerateurDocuments generateur,
            ApercuDocumentService apercuService,
            SelecteurFichier selecteur,
            OuvreurDocument ouvreur,
            @Nullable Path dossierTemporaire) {
        this.chargeur = Objects.requireNonNull(chargeur, "Le chargeur de bulletins est obligatoire.");
        this.generateur = Objects.requireNonNull(generateur, "Le generateur de documents est obligatoire.");
        this.apercuService = Objects.requireNonNull(apercuService, "Le service d'apercu est obligatoire.");
        this.selecteur = Objects.requireNonNull(selecteur, "Le selecteur de fichier est obligatoire.");
        this.ouvreur = Objects.requireNonNull(ouvreur, "L'ouvreur de document est obligatoire.");
        this.dossierTemporaire = dossierTemporaire;
    }

    /**
     * Liste les documents disponibles pour une periode.
     *
     * @param periode periode courante
     * @param session session ouverte
     * @return etat des paies puis un PDF par bulletin, vide sans bulletin
     */
    public List<DocumentLigne> lister(PeriodePaieDto periode, Session session) {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(session, "La session est obligatoire.");
        List<BulletinDto> bulletins = chargeur.charger(periode.id(), session);
        return DocumentsPeriode.construire(periode, bulletins);
    }

    /**
     * Genere le document dans un fichier temporaire et lit son apercu.
     *
     * @param document document a preparer
     * @param session session ouverte
     * @return apercu et fichier temporaire conserve pour l'action Ouvrir
     */
    public ApercuPrepare preparerApercu(DocumentLigne document, Session session) {
        Objects.requireNonNull(document, "Le document est obligatoire.");
        Objects.requireNonNull(session, "La session est obligatoire.");
        Path temporaire = creerFichierTemporaire(document.type());
        try (OutputStream sortie = Files.newOutputStream(temporaire, StandardOpenOption.TRUNCATE_EXISTING)) {
            generateur.generer(document, session, sortie);
            ApercuDocument apercu =
                    apercuService.apercu(temporaire, document.type().format(), session);
            return new ApercuPrepare(temporaire, apercu);
        } catch (IOException ex) {
            supprimer(temporaire);
            throw new RegleMetierException("Impossible de preparer l'aperçu du document.", ex);
        } catch (RuntimeException ex) {
            supprimer(temporaire);
            throw ex;
        }
    }

    /**
     * Demande le chemin de destination et enregistre le document.
     *
     * @param document document a enregistrer
     * @param session session ouverte
     * @return chemin enregistre, ou vide si l'utilisateur annule
     */
    public Optional<Path> telecharger(DocumentLigne document, Session session) {
        Objects.requireNonNull(document, "Le document est obligatoire.");
        Objects.requireNonNull(session, "La session est obligatoire.");
        Optional<Path> destination = choisirDestination(document);
        if (destination.isEmpty()) {
            return Optional.empty();
        }
        enregistrer(document, session, destination.get());
        return destination;
    }

    /**
     * Demande le chemin de destination, sans encore generer le document.
     *
     * <p>Le selecteur JavaFX doit etre ouvert sur le fil de l'interface ; la generation
     * peut ensuite etre executee hors du fil JavaFX.</p>
     *
     * @param document document a enregistrer
     * @return chemin cible avec l'extension attendue, ou vide si l'utilisateur annule
     */
    public Optional<Path> choisirDestination(DocumentLigne document) {
        Objects.requireNonNull(document, "Le document est obligatoire.");
        Path destination = selecteur.choisirDestination(document.titre(), document.nomFichier(), document.type());
        if (destination == null) {
            return Optional.empty();
        }
        if (Files.isDirectory(destination)) {
            throw new RegleMetierException("Le chemin choisi est un dossier. Choisissez un nom de fichier.");
        }
        return Optional.of(NomsDocuments.avecExtension(destination, document.type())
                .toAbsolutePath()
                .normalize());
    }

    /**
     * Enregistre le document dans un chemin deja choisi.
     *
     * @param document document a enregistrer
     * @param session session ouverte
     * @param cible chemin de destination
     */
    public void enregistrer(DocumentLigne document, Session session, Path cible) {
        Objects.requireNonNull(document, "Le document est obligatoire.");
        Objects.requireNonNull(session, "La session est obligatoire.");
        Objects.requireNonNull(cible, "Le chemin de destination est obligatoire.");
        Path fichier = NomsDocuments.avecExtension(cible, document.type())
                .toAbsolutePath()
                .normalize();
        enregistrerAtomiquement(fichier, document, session);
    }

    /** Ouvre un document deja genere avec l'application associee. */
    public void ouvrir(Path fichier) {
        ouvreur.ouvrir(fichier);
    }

    /** Supprime un apercu temporaire, sans faire echouer l'ecran. */
    public void supprimerApercu(@Nullable Path fichier) {
        if (fichier != null) {
            supprimer(fichier);
        }
    }

    private void enregistrerAtomiquement(Path cible, DocumentLigne document, Session session) {
        Path parent = cible.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            throw new RegleMetierException("Le dossier de destination n'existe pas.");
        }
        if (Files.isDirectory(cible)) {
            throw new RegleMetierException("Le chemin choisi est un dossier. Choisissez un nom de fichier.");
        }
        Path temporaire;
        try {
            temporaire = Files.createTempFile(parent, PREFIXE_TEMPORAIRE, SUFFIXE_PARTIEL);
        } catch (IOException ex) {
            throw new RegleMetierException("Le dossier de destination n'est pas accessible en ecriture.", ex);
        }
        try {
            try (OutputStream sortie = Files.newOutputStream(temporaire, StandardOpenOption.TRUNCATE_EXISTING)) {
                generateur.generer(document, session, sortie);
            }
            deplacer(temporaire, cible);
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible d'enregistrer le document dans ce dossier.", ex);
        } finally {
            supprimer(temporaire);
        }
    }

    private static void deplacer(Path temporaire, Path cible) throws IOException {
        try {
            Files.move(temporaire, cible, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private Path creerFichierTemporaire(TypeDocument type) {
        try {
            Path repertoire = dossierTemporaire;
            Path fichier = repertoire == null
                    ? Files.createTempFile(PREFIXE_TEMPORAIRE, type.extension())
                    : Files.createTempFile(repertoire, PREFIXE_TEMPORAIRE, type.extension());
            fichier.toFile().deleteOnExit();
            return fichier;
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible de creer le fichier temporaire de l'aperçu.", ex);
        }
    }

    private static void supprimer(Path fichier) {
        try {
            Files.deleteIfExists(fichier);
        } catch (IOException ex) {
            LOG.warn("Suppression du fichier temporaire de document impossible.", ex);
        }
    }
}

package cm.paie237.application.service;

import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireSauvegarde;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage de sauvegarde et de restauration de la base SQLite.
 *
 * <p>Les deux operations sont reservees a un administrateur actif revalide en base.
 * Le service ne manipule ni SQL ni connexion : il valide les chemins fournis par
 * l'appelant, delegue la copie au port {@link GestionnaireSauvegarde} et journalise
 * le succes comme l'echec. Le fichier de sauvegarde contient l'ensemble des donnees de
 * paie : il ne doit jamais etre journalise ni expose comme un secret, et son chemin
 * reste le seul element trace.</p>
 *
 * <p>Aucune interface graphique n'est fournie dans cet increment : un futur ecran de
 * maintenance peut appeler directement ce service.</p>
 */
public final class SauvegardeService {

    public static final String ACTION_SAUVEGARDE = "SAUVEGARDE_BASE";
    public static final String ACTION_SAUVEGARDE_ECHEC = "SAUVEGARDE_BASE_ECHEC";
    public static final String ACTION_RESTAURATION = "RESTAURATION_BASE";
    public static final String ACTION_RESTAURATION_ECHEC = "RESTAURATION_BASE_ECHEC";
    public static final String ENTITE = "BASE_DONNEES";

    private static final long TAILLE_MINIMALE = 512L;
    private static final int LONGUEUR_DESCRIPTION = 300;

    private final GestionnaireSauvegarde gestionnaire;
    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;
    private final SessionService sessionService;

    public SauvegardeService(
            GestionnaireSauvegarde gestionnaire,
            UtilisateurRepository utilisateurRepository,
            AuditService auditService,
            SessionService sessionService) {
        this.gestionnaire = gestionnaire;
        this.utilisateurRepository = utilisateurRepository;
        this.auditService = auditService;
        this.sessionService = sessionService;
    }

    /**
     * Cree une sauvegarde de la base vive.
     *
     * @return le chemin absolu normalise de la sauvegarde
     * @throws cm.paie237.domain.exception.AccesRefuseException si la session n'est pas
     *     celle d'un administrateur actif
     * @throws DonneesInvalidesException si le chemin est inutilisable
     */
    public Path sauvegarder(@Nullable Session session, Path destination) {
        Utilisateur acteur = sessionService.revaliderAdministrateur(session);
        boolean sauvegardee = false;
        try {
            Path cible = validerDestination(destination);
            gestionnaire.sauvegarder(cible);
            sauvegardee = true;
            auditService.journaliser(
                    acteur.id(),
                    ACTION_SAUVEGARDE,
                    ENTITE,
                    null,
                    null,
                    null,
                    "Sauvegarde de la base vers " + cible + ".");
            return cible;
        } catch (RuntimeException ex) {
            if (!sauvegardee) {
                auditerEchec(
                        acteur.id(),
                        ACTION_SAUVEGARDE_ECHEC,
                        "Echec de sauvegarde vers " + normaliser(destination) + " : " + resume(ex),
                        ex);
            }
            throw ex;
        }
    }

    /**
     * Restaure la base a partir d'une sauvegarde verifiee.
     *
     * <p>La base d'origine est sauvegardee dans un dossier {@code sauvegardes} voisin de
     * la base vive avant tout remplacement. Un echec avant la bascule laisse la base
     * vive intacte.</p>
     *
     * @throws cm.paie237.domain.exception.AccesRefuseException si la session n'est pas
     *     celle d'un administrateur actif
     * @throws DonneesInvalidesException si le fichier candidat est inutilisable
     * @throws RuntimeException si la restauration echoue apres validation
     */
    public ResultatRestauration restaurer(@Nullable Session session, Path source) {
        Utilisateur acteur = sessionService.revaliderAdministrateur(session);
        boolean restauree = false;
        try {
            Path candidat = validerSource(source);
            ResultatRestauration resultat = gestionnaire.restaurer(candidat, dossierSauvegardes());
            restauree = true;
            auditService.journaliser(
                    acteurRestaure(acteur),
                    ACTION_RESTAURATION,
                    ENTITE,
                    null,
                    null,
                    null,
                    "Restauration de la base depuis " + candidat + " (version de schema "
                            + resultat.versionSource() + ") ; sauvegarde de securite "
                            + resultat.sauvegardeSecurite() + ".");
            return resultat;
        } catch (RuntimeException ex) {
            if (!restauree) {
                auditerEchec(
                        acteur.id(),
                        ACTION_RESTAURATION_ECHEC,
                        "Echec de restauration depuis " + normaliser(source) + " : " + resume(ex),
                        ex);
            }
            throw ex;
        }
    }

    private Path validerDestination(Path destination) {
        Path cible = normaliser(destination);
        Path base = normaliser(gestionnaire.fichierBase());
        verifierPasLaBaseVive(cible, base, "La sauvegarde ne peut pas remplacer la base active.");
        Path parent = cible.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            throw new DonneesInvalidesException("Le dossier de destination n'existe pas : " + parent);
        }
        if (Files.isDirectory(cible)) {
            throw new DonneesInvalidesException("La destination doit etre un fichier, pas un dossier : " + cible);
        }
        if (Files.exists(cible)) {
            throw new DonneesInvalidesException(
                    "Le fichier de sauvegarde existe deja. Choisissez un autre emplacement : " + cible);
        }
        if (!Files.isWritable(parent)) {
            throw new DonneesInvalidesException(
                    "Le dossier de destination n'est pas accessible en ecriture : " + parent);
        }
        return cible;
    }

    private Path validerSource(Path source) {
        Path fichier = normaliser(source);
        Path base = normaliser(gestionnaire.fichierBase());
        verifierPasLaBaseVive(fichier, base, "La base active ne peut pas etre restauree sur elle-meme.");
        if (!Files.exists(fichier)) {
            throw new DonneesInvalidesException("Fichier de sauvegarde introuvable : " + fichier);
        }
        if (Files.isDirectory(fichier)) {
            throw new DonneesInvalidesException("La source doit etre un fichier, pas un dossier : " + fichier);
        }
        if (!Files.isRegularFile(fichier)) {
            throw new DonneesInvalidesException("La source doit etre un fichier regulier : " + fichier);
        }
        if (!Files.isReadable(fichier)) {
            throw new DonneesInvalidesException("Le fichier de sauvegarde n'est pas lisible : " + fichier);
        }
        try {
            if (Files.size(fichier) < TAILLE_MINIMALE) {
                throw new DonneesInvalidesException("Fichier de sauvegarde vide ou tronque : " + fichier);
            }
        } catch (IOException ex) {
            throw new DonneesInvalidesException("Taille de la sauvegarde illisible : " + fichier);
        }
        return fichier;
    }

    private static void verifierPasLaBaseVive(Path candidat, Path base, String message) {
        if (candidat.equals(base) || memeFichier(candidat, base)) {
            throw new DonneesInvalidesException(message);
        }
        String nom = base.toString();
        if (candidat.equals(Path.of(nom + "-wal")) || candidat.equals(Path.of(nom + "-shm"))) {
            throw new DonneesInvalidesException("Les fichiers de travail SQLite ne sont pas des sauvegardes.");
        }
    }

    private Path dossierSauvegardes() {
        Path base = normaliser(gestionnaire.fichierBase());
        Path parent = base.getParent();
        if (parent == null) {
            throw new RegleMetierException("Emplacement de la base introuvable : " + base);
        }
        return parent.resolve("sauvegardes");
    }

    /**
     * Apres une restauration, le compte acteur peut ne pas exister dans la base
     * restauree. L'audit reste ecrit, sans identifiant si le compte a disparu, pour ne
     * jamais perdre la trace de l'operation sur une violation de cle etrangere.
     */
    private @Nullable Long acteurRestaure(Utilisateur acteur) {
        Long id = acteur.id();
        if (id == null) {
            return null;
        }
        return utilisateurRepository
                        .findById(id)
                        .filter(courant -> courant.login().equals(acteur.login())
                                && courant.motDePasseHash().equals(acteur.motDePasseHash())
                                && courant.role() == acteur.role()
                                && courant.actif())
                        .isPresent()
                ? id
                : null;
    }

    private void auditerEchec(@Nullable Long utilisateurId, String action, String description, RuntimeException cause) {
        try {
            auditService.journaliser(utilisateurId, action, ENTITE, null, null, null, description);
        } catch (RuntimeException audit) {
            cause.addSuppressed(audit);
        }
    }

    private static Path normaliser(Path chemin) {
        return Objects.requireNonNull(chemin, "Le chemin est obligatoire.")
                .toAbsolutePath()
                .normalize();
    }

    private static boolean memeFichier(Path premier, Path second) {
        try {
            return Files.exists(premier) && Files.exists(second) && Files.isSameFile(premier, second);
        } catch (IOException ex) {
            return false;
        }
    }

    private static String resume(Throwable ex) {
        String message = ex.getMessage();
        String texte = message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
        return texte.length() <= LONGUEUR_DESCRIPTION ? texte : texte.substring(0, LONGUEUR_DESCRIPTION);
    }
}

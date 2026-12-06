package cm.paie237.infrastructure.persistence;

import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.repository.GestionnaireSauvegarde;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.DosFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteConfig;

/**
 * Adaptateur SQLite de sauvegarde et de restauration.
 *
 * <p>La sauvegarde utilise {@code VACUUM INTO} : SQLite ecrit une copie coherente et
 * compacte dans un fichier temporaire, verifiee avant son renommage atomique. Une
 * restauration valide le candidat, ecrit une sauvegarde de securite, verifie le journal
 * WAL, remplace la base par un renommage atomique puis rejoue les migrations. Un
 * {@link VerrouInstance} inter-processus couvre toute la section critique.</p>
 */
public final class SauvegardeSqlite implements GestionnaireSauvegarde {

    private static final Logger LOG = LoggerFactory.getLogger(SauvegardeSqlite.class);
    private static final byte[] ENTETE_SQLITE = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
    private static final long TAILLE_MINIMALE = 512L;
    private static final String PREFIXE_SAUVEGARDE_SECURITE = "sauvegarde-avant-restauration-";
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final List<String> TABLES_OBLIGATOIRES = List.of(
            "entreprise",
            "utilisateur",
            "employe",
            "contrat",
            "rubrique",
            "periode_paie",
            "element_paie",
            "bulletin",
            "ligne_bulletin",
            "parametre_paie",
            "bareme_irpp",
            "journal_audit",
            "parametre_app");
    private static final List<String> TRIGGERS_OBLIGATOIRES = List.of("trg_audit_no_update", "trg_audit_no_delete");
    private static final List<String> INDEX_OBLIGATOIRES = List.of("ux_contrat_actif");
    private static final List<String> VUES_OBLIGATOIRES = List.of("vue_etat_paie");
    private static final Map<String, List<String>> COLONNES_OBLIGATOIRES = Map.ofEntries(
            Map.entry("entreprise", List.of("id", "nom")),
            Map.entry("utilisateur", List.of("id", "login", "mot_de_passe_hash", "role", "actif")),
            Map.entry("employe", List.of("id", "matricule", "nom", "prenom", "date_embauche", "statut", "archive")),
            Map.entry("contrat", List.of("id", "employe_id", "type", "date_debut", "salaire_base", "actif")),
            Map.entry("rubrique", List.of("id", "code", "libelle", "type", "imposable", "soumis_cnps", "soumis_cfc")),
            Map.entry("periode_paie", List.of("id", "annee", "mois", "date_debut", "date_fin", "statut")),
            Map.entry("element_paie", List.of("id", "employe_id", "periode_id", "rubrique_id", "montant")),
            Map.entry(
                    "bulletin",
                    List.of("id", "employe_id", "periode_id", "numero", "brut", "net", "cout_employeur", "statut")),
            Map.entry("ligne_bulletin", List.of("id", "bulletin_id", "code_rubrique", "sens", "montant")),
            Map.entry(
                    "parametre_paie", List.of("id", "code", "taux_salarie", "taux_patronal", "plafond", "date_debut")),
            Map.entry("bareme_irpp", List.of("id", "borne_min", "borne_max", "taux", "date_debut")),
            Map.entry("journal_audit", List.of("id", "utilisateur_id", "action", "entite", "entite_id", "horodatage")),
            Map.entry("parametre_app", List.of("cle", "valeur")));

    private final Database database;
    private final Runnable controlePostBascule;
    private final boolean forcerBasculeNonAtomique;
    private final Nettoyage nettoyage;

    public SauvegardeSqlite(Database database) {
        this(database, () -> {}, false, RestaurationInterrompue::nettoyer);
    }

    /** Variante de test permettant d'injecter un echec controle apres la bascule. */
    SauvegardeSqlite(Database database, Runnable controlePostBascule) {
        this(database, controlePostBascule, false, RestaurationInterrompue::nettoyer);
    }

    /**
     * Variante de test forcant la bascule non atomique et permettant d'injecter un
     * echec de nettoyage apres la bascule.
     */
    SauvegardeSqlite(
            Database database, Runnable controlePostBascule, boolean forcerBasculeNonAtomique, Nettoyage nettoyage) {
        this.database = database;
        this.controlePostBascule = controlePostBascule;
        this.forcerBasculeNonAtomique = forcerBasculeNonAtomique;
        this.nettoyage = nettoyage;
    }

    /** Etape de nettoyage post-bascule, injectable pour verifier la fenetre de retour arriere. */
    @FunctionalInterface
    interface Nettoyage {
        void executer(Path base) throws IOException;
    }

    @Override
    public Path fichierBase() {
        return database.fichier();
    }

    @Override
    public void sauvegarder(Path destination) {
        Path cible = destination.toAbsolutePath().normalize();
        Path parent = cible.getParent();
        Path nom = cible.getFileName();
        if (parent == null || nom == null) {
            throw new DataAccessException("Destination de sauvegarde invalide : " + destination);
        }
        if (cible.equals(database.fichier()) || estFichierDeTravail(cible)) {
            throw new DataAccessException("La sauvegarde ne peut pas ecraser la base vive ou ses fichiers WAL.");
        }
        Path temporaire = parent.resolve("." + nom + ".tmp-" + UUID.randomUUID() + ".db");
        try {
            Files.createDirectories(parent);
            if (Files.exists(cible)) {
                throw new DataAccessException("Le fichier de sauvegarde existe deja : " + cible);
            }
            database.avecConnexion(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("VACUUM INTO ?")) {
                    statement.setString(1, temporaire.toString());
                    statement.execute();
                }
                return Boolean.TRUE;
            });
            verifier(temporaire);
            deplacerAtomiquement(temporaire, cible);
            LOG.info("Sauvegarde SQLite creee : {}", cible);
        } catch (IOException ex) {
            throw new DataAccessException("Creation de la sauvegarde impossible : " + cible, ex);
        } finally {
            supprimerSilencieusement(temporaire);
        }
    }

    @Override
    public int verifier(Path candidat) {
        Path fichier = candidat.toAbsolutePath().normalize();
        try {
            if (!Files.exists(fichier)) {
                throw new DataAccessException("Fichier de sauvegarde introuvable : " + fichier);
            }
            if (Files.isDirectory(fichier)) {
                throw new DataAccessException("La sauvegarde doit etre un fichier, pas un dossier : " + fichier);
            }
            if (!Files.isRegularFile(fichier)) {
                throw new DataAccessException("La sauvegarde doit etre un fichier regulier : " + fichier);
            }
            if (Files.size(fichier) < TAILLE_MINIMALE) {
                throw new DataAccessException("Fichier de sauvegarde vide ou tronque : " + fichier);
            }
            Path wal = Path.of(fichier + "-wal");
            if (Files.exists(wal) && Files.size(wal) > 0) {
                throw new DataAccessException("Sauvegarde incomplete : un fichier WAL non integre accompagne " + fichier
                        + ". Utilisez une sauvegarde creee par l'application.");
            }
            refuserJournalNonVide(fichier);
            verifierEntete(fichier);
            return verifierBase(fichier);
        } catch (IOException ex) {
            throw new DataAccessException("Verification de la sauvegarde impossible : " + fichier, ex);
        }
    }

    @Override
    @SuppressWarnings("try")
    public ResultatRestauration restaurer(Path candidat, Path dossierSauvegardes) {
        Path source = Objects.requireNonNull(candidat, "Le fichier de sauvegarde est obligatoire.")
                .toAbsolutePath()
                .normalize();
        Path dossier = Objects.requireNonNull(
                        dossierSauvegardes, "Le dossier de sauvegarde de securite est obligatoire.")
                .toAbsolutePath()
                .normalize();
        return database.enExclusivite(() -> {
            Path base = database.fichier();
            try (VerrouInstance verrou = VerrouInstance.acquerir(base)) {
                return restaurerSousVerrou(source, dossier);
            } catch (IOException ex) {
                throw new DataAccessException("Restauration impossible : verrou inter-processus indisponible.", ex);
            }
        });
    }

    private ResultatRestauration restaurerSousVerrou(Path source, Path dossier) {
        Path base = database.fichier();
        Path parent = base.getParent();
        Path nom = base.getFileName();
        if (parent == null || nom == null) {
            throw new DataAccessException("Emplacement de la base vive invalide : " + base);
        }
        if (source.equals(base) || estFichierDeTravail(source) || memeFichier(source, base)) {
            throw new DataAccessException("La base vive ne peut pas etre restauree sur elle-meme.");
        }

        String identifiant = UUID.randomUUID().toString();
        Path copie = parent.resolve("." + nom + ".restauration-" + identifiant + ".tmp");
        try {
            RestaurationInterrompue.reparer(base);
            int versionSource = verifier(source);
            refuserJournalNonVide(base);
            Files.copy(source, copie, StandardCopyOption.REPLACE_EXISTING);
            rendreInscriptible(copie);
            verifier(copie);
            Files.createDirectories(dossier);
            Path securite = dossier.resolve(PREFIXE_SAUVEGARDE_SECURITE
                    + LocalDateTime.now(ZoneOffset.UTC).format(HORODATAGE) + "-" + identifiant + ".db");
            sauvegarder(securite);
            preparerFichiersTravail(base);
            try {
                basculer(copie, base, base, forcerBasculeNonAtomique);
                nettoyage.executer(base);
                RestaurationInterrompue.exigerAucunMarqueur(base);
                database.initialiserSansReprise();
                controlePostBascule.run();
                verifierBaseRestauree(base);
            } catch (IOException | RuntimeException ex) {
                remonterDepuisSauvegarde(base, securite, ex);
                throw ex;
            }
            LOG.info(
                    "Base SQLite restauree depuis {} (version {}) ; sauvegarde de securite {}",
                    source,
                    versionSource,
                    securite);
            return new ResultatRestauration(securite, versionSource);
        } catch (IOException ex) {
            throw new DataAccessException("Restauration de la base impossible : " + source, ex);
        } finally {
            supprimerSilencieusement(copie);
        }
    }

    /**
     * Verifie que le journal WAL est vide, puis supprime les fichiers annexes. Cette
     * etape a lieu apres la sauvegarde de securite et juste avant la bascule : toute
     * connexion ouverte auparavant aurait pu recreer des fichiers WAL applicables au
     * fichier restaure.
     */
    private void preparerFichiersTravail(Path base) {
        try {
            refuserJournalNonVide(base);
            int busy = database.avecConnexion(connection -> {
                try (Statement statement = connection.createStatement();
                        ResultSet resultSet = statement.executeQuery("PRAGMA wal_checkpoint(TRUNCATE)")) {
                    return resultSet.next() ? resultSet.getInt(1) : 0;
                }
            });
            if (busy != 0) {
                throw new DataAccessException(
                        "La base est utilisee par un autre processus : restauration refusee pour eviter une perte de donnees.");
            }
            refuserJournalNonVide(base);
            RestaurationInterrompue.supprimerFichiersTravail(base);
        } catch (IOException ex) {
            throw new DataAccessException("Preparation des fichiers SQLite impossible : " + base, ex);
        }
    }

    /**
     * Remplace la base par {@code nouveau}. Le chemin nominal est un renommage atomique
     * unique ; si le systeme de fichiers ne le supporte pas, le protocole marqueur de
     * {@link RestaurationInterrompue} permet de restaurer {@code etatARestaurer} au
     * prochain demarrage. Le nettoyage du marqueur reste a la charge de l'appelant afin
     * qu'un echec de suppression soit couvert par la fenetre de retour arriere.
     */
    private static void basculer(Path nouveau, Path base, Path etatARestaurer, boolean forcerNonAtomique)
            throws IOException {
        if (!forcerNonAtomique) {
            try {
                Files.move(nouveau, base, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (AtomicMoveNotSupportedException | FileAlreadyExistsException ex) {
                LOG.warn("ATOMIC_MOVE indisponible pour {} : bascule avec marqueur de recuperation.", base);
            }
        }

        Path sauvegarde = RestaurationInterrompue.sauvegarde(base);
        Path marqueur = RestaurationInterrompue.marqueur(base);
        Files.copy(etatARestaurer, sauvegarde, StandardCopyOption.REPLACE_EXISTING);
        rendreInscriptible(sauvegarde);
        forcer(sauvegarde);
        ecrireMarqueur(marqueur);
        Files.move(nouveau, base, StandardCopyOption.REPLACE_EXISTING);
    }

    private void remonterDepuisSauvegarde(Path base, Path securite, Exception cause) {
        Path temporaire = Path.of(base + ".rollback-" + UUID.randomUUID() + ".tmp");
        try {
            Files.copy(securite, temporaire, StandardCopyOption.REPLACE_EXISTING);
            rendreInscriptible(temporaire);
            verifier(temporaire);
            RestaurationInterrompue.supprimerFichiersTravail(base);
            basculer(temporaire, base, securite, forcerBasculeNonAtomique);
            RestaurationInterrompue.nettoyer(base);
            RestaurationInterrompue.exigerAucunMarqueur(base);
            database.initialiserSansReprise();
            LOG.warn("Restauration annulee : la base d'origine a ete remise en place.");
        } catch (IOException | RuntimeException rollback) {
            cause.addSuppressed(rollback);
            throw new DataAccessException(
                    "Restauration echouee et base d'origine non remise en place. Sauvegarde de securite conservee : "
                            + securite,
                    cause);
        } finally {
            supprimerSilencieusement(temporaire);
        }
    }

    /**
     * Ecrit le marqueur de bascule non atomique. Un marqueur residuel est tronque et
     * remplace : la section critique est deja couverte par le verrou d'instance, et un
     * marqueur perime ne doit pas faire echouer la bascule avant le retour arriere.
     */
    static void ecrireMarqueur(Path marqueur) throws IOException {
        try (FileChannel canal = FileChannel.open(
                marqueur, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            canal.write(ByteBuffer.wrap("restauration SQLite en cours".getBytes(StandardCharsets.US_ASCII)));
            canal.force(true);
        }
    }

    private static void forcer(Path fichier) throws IOException {
        try (FileChannel canal = FileChannel.open(fichier, StandardOpenOption.WRITE)) {
            canal.force(true);
        }
    }

    /**
     * Les copies de fichiers conservent parfois le mode lecture seule. SQLite doit
     * pouvoir ouvrir la base restauree en lecture-ecriture pour appliquer le WAL.
     */
    private static void rendreInscriptible(Path fichier) throws IOException {
        if (Files.getFileStore(fichier).supportsFileAttributeView("posix")) {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(fichier);
            if (permissions.add(PosixFilePermission.OWNER_WRITE)) {
                Files.setPosixFilePermissions(fichier, permissions);
            }
        }
        if (Files.getFileStore(fichier).supportsFileAttributeView("dos")) {
            DosFileAttributeView dos = Files.getFileAttributeView(fichier, DosFileAttributeView.class);
            if (dos != null) {
                dos.setReadOnly(false);
            }
        }
    }

    private static void refuserJournalNonVide(Path base) throws IOException {
        Path journal = Path.of(base + "-journal");
        if (Files.exists(journal) && Files.size(journal) > 0) {
            throw new DataAccessException("Un journal SQLite non vide accompagne " + base + " : restauration refusee.");
        }
    }

    private static void verifierBaseRestauree(Path base) {
        int version = verifierBase(base);
        if (version != Database.VERSION_SCHEMA) {
            throw new DataAccessException("Version de schema inattendue apres restauration : " + version
                    + " au lieu de " + Database.VERSION_SCHEMA + ".");
        }
    }

    private static int verifierBase(Path fichier) {
        SQLiteConfig configuration = new SQLiteConfig();
        configuration.setReadOnly(true);
        try (Connection connection =
                DriverManager.getConnection("jdbc:sqlite:" + fichier, configuration.toProperties())) {
            String integrite = lireIntegrite(connection);
            if (!"ok".equals(integrite)) {
                throw new DataAccessException("La base de sauvegarde est corrompue : " + integrite);
            }
            int version = lireVersion(connection);
            if (version < 1) {
                throw new DataAccessException("Le fichier n'est pas une base PAIE 237 : version de schema absente.");
            }
            if (version > Database.VERSION_SCHEMA) {
                throw new DataAccessException("Version de schema " + version + " plus recente que l'application ("
                        + Database.VERSION_SCHEMA + ") : mettez l'application a jour.");
            }
            verifierObjets(connection);
            return version;
        } catch (SQLException ex) {
            throw new DataAccessException("Lecture de la sauvegarde impossible : " + fichier, ex);
        }
    }

    private static String lireIntegrite(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA integrity_check")) {
            if (!resultSet.next()) {
                return "aucun resultat";
            }
            String premier = resultSet.getString(1);
            while (resultSet.next()) {
                String suivant = resultSet.getString(1);
                if (!"ok".equals(suivant)) {
                    return suivant == null ? "illisible" : suivant;
                }
            }
            return premier == null ? "illisible" : premier;
        }
    }

    private static int lireVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("PRAGMA user_version")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        }
    }

    private static void verifierObjets(Connection connection) throws SQLException {
        Set<String> objets = new HashSet<>();
        try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT type, name FROM sqlite_master WHERE type IN ('table', 'trigger', 'index', 'view')");
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String type = resultSet.getString(1);
                String nom = resultSet.getString(2);
                if (type != null && nom != null) {
                    objets.add(type + ":" + nom);
                }
            }
        }
        verifierObjets(objets, "table", TABLES_OBLIGATOIRES);
        verifierObjets(objets, "trigger", TRIGGERS_OBLIGATOIRES);
        verifierObjets(objets, "index", INDEX_OBLIGATOIRES);
        verifierObjets(objets, "view", VUES_OBLIGATOIRES);
        verifierColonnes(connection);
        verifierTriggers(connection);
        verifierIndexContrat(connection);
    }

    private static void verifierObjets(Set<String> objets, String type, List<String> obligatoires) {
        for (String nom : obligatoires) {
            if (!objets.contains(type + ":" + nom)) {
                throw new DataAccessException("Base PAIE 237 incomplete : " + type + " " + nom + " absent.");
            }
        }
    }

    private static void verifierColonnes(Connection connection) throws SQLException {
        for (Map.Entry<String, List<String>> entree : COLONNES_OBLIGATOIRES.entrySet()) {
            Set<String> colonnes = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement("SELECT name FROM pragma_table_info(?)")) {
                statement.setString(1, entree.getKey());
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        String nom = resultSet.getString(1);
                        if (nom != null) {
                            colonnes.add(nom);
                        }
                    }
                }
            }
            for (String colonne : entree.getValue()) {
                if (!colonnes.contains(colonne)) {
                    throw new DataAccessException(
                            "Base PAIE 237 incomplete : colonne " + colonne + " absente de " + entree.getKey() + ".");
                }
            }
        }
    }

    private static void verifierTriggers(Connection connection) throws SQLException {
        verifierTrigger(connection, "trg_audit_no_update", "BEFORE UPDATE ON JOURNAL_AUDIT", "RAISE(ABORT");
        verifierTrigger(connection, "trg_audit_no_delete", "BEFORE DELETE ON JOURNAL_AUDIT", "RAISE(ABORT");
    }

    private static void verifierTrigger(Connection connection, String nom, String... fragments) throws SQLException {
        String definition = "";
        boolean trouve = false;
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT sql FROM sqlite_master WHERE type = 'trigger' AND name = ?")) {
            statement.setString(1, nom);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    trouve = true;
                    String sql = resultSet.getString(1);
                    if (sql != null) {
                        definition = sql;
                    }
                }
            }
        }
        if (!trouve) {
            throw new DataAccessException("Base PAIE 237 incomplete : trigger " + nom + " absent.");
        }
        String normalisee = definition.replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        for (String fragment : fragments) {
            if (!normalisee.contains(fragment)) {
                throw new DataAccessException("Base PAIE 237 incomplete : definition du trigger " + nom + " invalide.");
            }
        }
    }

    private static void verifierIndexContrat(Connection connection) throws SQLException {
        boolean trouve = false;
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT \"unique\", partial FROM pragma_index_list(?) WHERE name = ?")) {
            statement.setString(1, "contrat");
            statement.setString(2, "ux_contrat_actif");
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    trouve = true;
                    if (resultSet.getInt(1) != 1 || resultSet.getInt(2) != 1) {
                        throw new DataAccessException(
                                "Base PAIE 237 incomplete : l'index ux_contrat_actif doit etre unique et partiel.");
                    }
                }
            }
        }
        if (!trouve) {
            throw new DataAccessException("Base PAIE 237 incomplete : index ux_contrat_actif absent.");
        }

        Set<String> colonnes = new HashSet<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT name FROM pragma_index_info(?)")) {
            statement.setString(1, "ux_contrat_actif");
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String nom = resultSet.getString(1);
                    if (nom != null) {
                        colonnes.add(nom);
                    }
                }
            }
        }
        if (!colonnes.equals(Set.of("employe_id"))) {
            throw new DataAccessException(
                    "Base PAIE 237 incomplete : l'index ux_contrat_actif doit porter sur employe_id.");
        }

        String definition = "";
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT sql FROM sqlite_master WHERE type = 'index' AND name = ?")) {
            statement.setString(1, "ux_contrat_actif");
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    String sql = resultSet.getString(1);
                    if (sql != null) {
                        definition = sql;
                    }
                }
            }
        }
        if (!definition.replaceAll("\\s+", " ").toUpperCase(Locale.ROOT).contains("WHERE ACTIF = 1")) {
            throw new DataAccessException(
                    "Base PAIE 237 incomplete : l'index ux_contrat_actif doit filtrer actif = 1.");
        }
    }

    private static void verifierEntete(Path fichier) throws IOException {
        byte[] entete = new byte[ENTETE_SQLITE.length];
        try (InputStream flux = Files.newInputStream(fichier, StandardOpenOption.READ)) {
            int lus = flux.readNBytes(entete, 0, entete.length);
            if (lus < entete.length || !Arrays.equals(entete, ENTETE_SQLITE)) {
                throw new DataAccessException("Le fichier n'est pas une base SQLite : " + fichier);
            }
        }
    }

    private static void deplacerAtomiquement(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, destination);
        }
    }

    private static boolean memeFichier(Path premier, Path second) {
        try {
            return Files.exists(premier) && Files.exists(second) && Files.isSameFile(premier, second);
        } catch (IOException ex) {
            return false;
        }
    }

    private boolean estFichierDeTravail(Path chemin) {
        Path base = database.fichier();
        return chemin.equals(Path.of(base + "-wal")) || chemin.equals(Path.of(base + "-shm"));
    }

    private static void supprimerSilencieusement(Path... chemins) {
        for (Path chemin : chemins) {
            try {
                Files.deleteIfExists(chemin);
            } catch (IOException ex) {
                LOG.warn("Suppression impossible : {}", chemin, ex);
            }
        }
    }
}

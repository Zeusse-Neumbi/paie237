package cm.paie237.infrastructure.miseajour;

import cm.paie237.domain.exception.MiseAJourIndisponibleException;
import cm.paie237.domain.miseajour.CanalMiseAJour;
import cm.paie237.domain.miseajour.PublicationMiseAJour;
import cm.paie237.domain.miseajour.VersionSemantique;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import org.jspecify.annotations.Nullable;

/**
 * Lit le manifeste de mise a jour publie avec chaque GitHub Release.
 *
 * <p>Le manifeste est un fichier {@code .properties} attache a la release et servi a
 * l'URL stable
 * {@code https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties}.
 * Il ne contient aucun secret et ne declenche aucune installation. Le contenu est
 * valide avant usage : format, version SemVer, tag coherent, page et liens HTTPS.</p>
 *
 * <p>Le client HTTP a un delai court et suit les redirections GitHub. Toute panne est
 * traduite en {@link MiseAJourIndisponibleException} : l'application reste hors ligne
 * sans bloquer la paie.</p>
 */
public final class CanalMiseAJourGithub implements CanalMiseAJour {

    /** URL publique stable du manifeste, servie par la derniere release GitHub. */
    public static final String URL_MANIFESTE =
            "https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties";

    /** Format de manifeste compris par cette version de l'application. */
    public static final String FORMAT_MANIFESTE = "1";

    private static final Duration DELAI_CONNEXION = Duration.ofSeconds(5);
    private static final Duration DELAI_REQUETE = Duration.ofSeconds(8);
    private static final String PREFIXE_LIEN = "asset.";
    private static final String SUFFIXE_LIEN = ".url";

    private final URI manifeste;
    private final HttpClient client;

    /** Cree le canal officiel PAIE 237. */
    public CanalMiseAJourGithub() {
        this(URI.create(URL_MANIFESTE));
    }

    /**
     * Cree un canal vers un manifeste explicite.
     *
     * @param manifeste URL HTTPS du manifeste ; HTTP n'est tolere que sur la boucle locale
     *     pour les tests
     */
    public CanalMiseAJourGithub(URI manifeste) {
        this(
                manifeste,
                HttpClient.newBuilder()
                        .connectTimeout(DELAI_CONNEXION)
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build());
    }

    CanalMiseAJourGithub(URI manifeste, HttpClient client) {
        this.manifeste = verifierManifeste(manifeste);
        this.client = Objects.requireNonNull(client, "Le client HTTP est obligatoire.");
    }

    @Override
    public PublicationMiseAJour dernierePublication() {
        HttpRequest requete = HttpRequest.newBuilder(manifeste)
                .timeout(DELAI_REQUETE)
                .header("Accept", "text/plain")
                .header("User-Agent", "PAIE237")
                .GET()
                .build();
        try {
            HttpResponse<String> reponse =
                    client.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (reponse.statusCode() != 200) {
                throw new MiseAJourIndisponibleException(
                        "Le canal de mise a jour a repondu " + reponse.statusCode() + ".");
            }
            return lire(reponse.body());
        } catch (IOException ex) {
            throw new MiseAJourIndisponibleException("Impossible de joindre le canal de mise a jour.", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new MiseAJourIndisponibleException("Verification de mise a jour interrompue.", ex);
        }
    }

    /** Analyse et valide un manifeste deja telecharge. */
    static PublicationMiseAJour lire(String contenu) {
        Properties proprietes = new Properties();
        try (Reader lecteur = new StringReader(contenu)) {
            proprietes.load(lecteur);
        } catch (IOException | IllegalArgumentException ex) {
            throw new MiseAJourIndisponibleException("Manifeste de mise a jour illisible.", ex);
        }
        if (!FORMAT_MANIFESTE.equals(exiger(proprietes, "format"))) {
            throw new MiseAJourIndisponibleException(
                    "Format de manifeste non pris en charge : " + proprietes.getProperty("format") + ".");
        }
        VersionSemantique version;
        try {
            version = VersionSemantique.analyser(exiger(proprietes, "version"));
        } catch (IllegalArgumentException ex) {
            throw new MiseAJourIndisponibleException("Version publiee invalide dans le manifeste.", ex);
        }
        String tag = exiger(proprietes, "tag");
        if (!tag.equals(version.texte()) && !tag.equals("v" + version.texte())) {
            throw new MiseAJourIndisponibleException(
                    "Le tag " + tag + " ne correspond pas a la version " + version.texte() + ".");
        }
        Map<String, URI> liens = new LinkedHashMap<>();
        for (String cle : proprietes.stringPropertyNames()) {
            if (cle.startsWith(PREFIXE_LIEN) && cle.endsWith(SUFFIXE_LIEN)) {
                String plateforme = cle.substring(PREFIXE_LIEN.length(), cle.length() - SUFFIXE_LIEN.length());
                if (plateforme.isBlank()) {
                    throw new MiseAJourIndisponibleException("Cle de telechargement vide dans le manifeste.");
                }
                liens.put(plateforme, uri(proprietes, cle));
            }
        }
        if (liens.isEmpty()) {
            throw new MiseAJourIndisponibleException("Le manifeste ne contient aucun lien de telechargement.");
        }
        try {
            return new PublicationMiseAJour(version, tag, uri(proprietes, "release.url"), liens);
        } catch (IllegalArgumentException ex) {
            throw new MiseAJourIndisponibleException("Manifeste de mise a jour invalide.", ex);
        }
    }

    private static String exiger(Properties proprietes, String cle) {
        String valeur = proprietes.getProperty(cle);
        if (valeur == null || valeur.isBlank()) {
            throw new MiseAJourIndisponibleException("Le manifeste de mise a jour ne contient pas " + cle + ".");
        }
        return valeur.trim();
    }

    private static URI uri(Properties proprietes, String cle) {
        String valeur = exiger(proprietes, cle);
        try {
            return URI.create(valeur);
        } catch (IllegalArgumentException ex) {
            throw new MiseAJourIndisponibleException("URL invalide dans le manifeste : " + cle + ".", ex);
        }
    }

    private static URI verifierManifeste(URI manifeste) {
        Objects.requireNonNull(manifeste, "L'URL du manifeste est obligatoire.");
        String schema = manifeste.getScheme();
        boolean https = "https".equalsIgnoreCase(schema);
        boolean boucleLocale = "http".equalsIgnoreCase(schema) && estBoucleLocale(manifeste.getHost());
        if (!manifeste.isAbsolute() || !(https || boucleLocale)) {
            throw new IllegalArgumentException("Le manifeste de mise a jour doit utiliser HTTPS : " + manifeste);
        }
        return manifeste;
    }

    private static boolean estBoucleLocale(@Nullable String hote) {
        return hote != null && ("localhost".equalsIgnoreCase(hote) || "127.0.0.1".equals(hote) || "::1".equals(hote));
    }
}

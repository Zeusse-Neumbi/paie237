package cm.paie237.application.service;

import cm.paie237.application.dto.MiseAJourDto;
import cm.paie237.domain.exception.MiseAJourIndisponibleException;
import cm.paie237.domain.miseajour.CanalMiseAJour;
import cm.paie237.domain.miseajour.PublicationMiseAJour;
import cm.paie237.domain.miseajour.VersionSemantique;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Verifie si une version plus recente est publiee.
 *
 * <p>Le service compare la version courante a la derniere publication du port
 * {@link CanalMiseAJour}. Il ne telecharge ni n'installe aucun binaire : il retourne
 * seulement la version publiee, la page de release et les liens de telechargement.
 * Un canal hors ligne produit un etat {@link MiseAJourDto.EtatMiseAJour#INDISPONIBLE}
 * et ne remonte pas d'exception : la paie reste utilisable sans reseau.</p>
 *
 * <p>Aucune interface graphique n'est livree dans cet increment : un futur ecran
 * « A propos » pourra appeler {@link #verifier()} et ouvrir le lien dans le navigateur
 * apres accord explicite de l'utilisateur.</p>
 */
public final class MiseAJourService {

    /** Version de repli lorsque le manifeste du jar n'est pas disponible (tests, IDE). */
    public static final String VERSION_PAR_DEFAUT = "0.0.0";

    private final CanalMiseAJour canal;
    private final VersionSemantique versionActuelle;

    /** Construit le service avec la version lue dans le manifeste du jar. */
    public MiseAJourService(CanalMiseAJour canal) {
        this(canal, versionDuManifeste());
    }

    /**
     * Construit le service avec une version explicite.
     *
     * @param canal lecture de la derniere publication
     * @param versionActuelle version de l'application, par exemple {@code 0.2.0}
     * @throws IllegalArgumentException si la version n'est pas une version SemVer a trois nombres
     */
    public MiseAJourService(CanalMiseAJour canal, String versionActuelle) {
        this.canal = Objects.requireNonNull(canal, "Le canal de mise a jour est obligatoire.");
        this.versionActuelle = VersionSemantique.analyser(
                Objects.requireNonNull(versionActuelle, "La version actuelle est obligatoire."));
    }

    /**
     * Interroge le canal et compare les versions.
     *
     * @return resultat non nul ; jamais d'exception pour une panne reseau ou un manifeste invalide
     */
    public MiseAJourDto verifier() {
        try {
            PublicationMiseAJour publication = canal.dernierePublication();
            if (publication.version().compareTo(versionActuelle) <= 0) {
                return MiseAJourDto.aJour(versionActuelle.texte());
            }
            Map<String, String> liens = new LinkedHashMap<>();
            publication.telechargements().forEach((cle, uri) -> liens.put(cle, uri.toString()));
            return MiseAJourDto.disponible(
                    versionActuelle.texte(),
                    publication.version().texte(),
                    publication.page().toString(),
                    liens);
        } catch (MiseAJourIndisponibleException ex) {
            return MiseAJourDto.indisponible(
                    versionActuelle.texte(),
                    "Verification de mise a jour impossible : "
                            + Objects.requireNonNullElse(ex.getMessage(), "canal indisponible."));
        }
    }

    /** Version courante normalisee, utile pour l'affichage. */
    public VersionSemantique versionActuelle() {
        return versionActuelle;
    }

    /**
     * Lit {@code Implementation-Version} du manifeste produit par Maven.
     *
     * <p>Cette valeur vient de {@code pom.xml} via {@code addDefaultImplementationEntries} :
     * il n'existe pas de version codee en dur dans l'application.</p>
     */
    static String versionDuManifeste() {
        @Nullable Package paquet = MiseAJourService.class.getPackage();
        @Nullable String version = paquet == null ? null : paquet.getImplementationVersion();
        return version == null || version.isBlank() ? VERSION_PAR_DEFAUT : version;
    }
}

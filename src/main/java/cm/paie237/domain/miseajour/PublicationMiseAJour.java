package cm.paie237.domain.miseajour;

import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Derniere publication connue du canal de mise a jour.
 *
 * <p>La publication ne declenche aucune installation : elle expose la version, la page
 * de release et des liens de telechargement verifies (HTTPS). L'application reste
 * maitresse de l'affichage et de l'ouverture du navigateur.</p>
 */
public record PublicationMiseAJour(VersionSemantique version, String tag, URI page, Map<String, URI> telechargements) {

    public PublicationMiseAJour {
        Objects.requireNonNull(version, "La version publiee est obligatoire.");
        Objects.requireNonNull(tag, "Le tag publie est obligatoire.");
        Objects.requireNonNull(page, "La page de release est obligatoire.");
        Objects.requireNonNull(telechargements, "Les liens de telechargement sont obligatoires.");
        if (tag.isBlank()) {
            throw new IllegalArgumentException("Le tag publie ne peut pas etre vide.");
        }
        exigerHttps(page, "page de release");
        telechargements = Map.copyOf(telechargements);
        telechargements.forEach((cle, uri) -> {
            if (cle.isBlank() || !cle.matches("[a-z0-9]+(?:[.-][a-z0-9]+)*")) {
                throw new IllegalArgumentException("Cle de telechargement invalide : " + cle);
            }
            exigerHttps(uri, "lien " + cle);
        });
    }

    /** Lien de telechargement d'une plateforme, s'il est publie. */
    public Optional<URI> telechargement(String cle) {
        return Optional.ofNullable(telechargements.get(cle));
    }

    private static void exigerHttps(URI uri, String libelle) {
        if (!uri.isAbsolute() || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Le " + libelle + " doit etre une URL HTTPS absolue : " + uri);
        }
    }
}

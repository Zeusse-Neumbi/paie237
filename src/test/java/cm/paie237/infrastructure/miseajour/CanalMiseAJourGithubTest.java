package cm.paie237.infrastructure.miseajour;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.MiseAJourIndisponibleException;
import cm.paie237.domain.miseajour.PublicationMiseAJour;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CanalMiseAJourGithubTest {

    private static final String MANIFESTE_VALIDE = """
            format=1
            version=0.2.0
            tag=v0.2.0
            release.url=https://github.com/Zeusse-Neumbi/paie237/releases/tag/v0.2.0
            asset.linux.deb.url=https://github.com/Zeusse-Neumbi/paie237/releases/download/v0.2.0/paie237-linux.deb
            asset.linux.deb.sha256=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
            asset.macos.dmg.url=https://github.com/Zeusse-Neumbi/paie237/releases/download/v0.2.0/paie237-macos.dmg
            asset.macos.dmg.sha256=fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210
            """;

    @Test
    void litUnManifesteValide() {
        PublicationMiseAJour publication = CanalMiseAJourGithub.lire(MANIFESTE_VALIDE);

        assertThat(publication.version().texte()).isEqualTo("0.2.0");
        assertThat(publication.tag()).isEqualTo("v0.2.0");
        assertThat(publication.page())
                .isEqualTo(URI.create("https://github.com/Zeusse-Neumbi/paie237/releases/tag/v0.2.0"));
        assertThat(publication.telechargements()).containsOnlyKeys("linux.deb", "macos.dmg");
        assertThat(publication.telechargement("linux.deb"))
                .contains(URI.create(
                        "https://github.com/Zeusse-Neumbi/paie237/releases/download/v0.2.0/paie237-linux.deb"));
    }

    @Test
    void refuseUnFormatInconnu() {
        String manifeste = MANIFESTE_VALIDE.replace("format=1", "format=2");

        assertThatThrownBy(() -> CanalMiseAJourGithub.lire(manifeste))
                .isInstanceOf(MiseAJourIndisponibleException.class)
                .hasMessageContaining("Format");
    }

    @Test
    void refuseUnTagIncoherent() {
        String manifeste = MANIFESTE_VALIDE.replace("tag=v0.2.0", "tag=v0.3.0");

        assertThatThrownBy(() -> CanalMiseAJourGithub.lire(manifeste))
                .isInstanceOf(MiseAJourIndisponibleException.class)
                .hasMessageContaining("tag");
    }

    @Test
    void refuseUnManifesteSansLien() {
        String manifeste = MANIFESTE_VALIDE
                .lines()
                .filter(ligne -> !ligne.startsWith("asset."))
                .reduce("", (gauche, droite) -> gauche + droite + "\n");

        assertThatThrownBy(() -> CanalMiseAJourGithub.lire(manifeste))
                .isInstanceOf(MiseAJourIndisponibleException.class)
                .hasMessageContaining("aucun lien");
    }

    @Test
    void refuseUnePageNonHttps() {
        String manifeste = MANIFESTE_VALIDE.replace(
                "release.url=https://github.com/Zeusse-Neumbi/paie237/releases/tag/v0.2.0",
                "release.url=http://example.com/paie237");

        assertThatThrownBy(() -> CanalMiseAJourGithub.lire(manifeste))
                .isInstanceOf(MiseAJourIndisponibleException.class)
                .hasMessageContaining("invalide");
    }

    @Test
    void telechargeLeManifestePublie() throws IOException {
        HttpServer serveur = serveur(200, MANIFESTE_VALIDE);
        try {
            CanalMiseAJourGithub canal = new CanalMiseAJourGithub(uriLocale(serveur));

            PublicationMiseAJour publication = canal.dernierePublication();

            assertThat(publication.version().texte()).isEqualTo("0.2.0");
        } finally {
            serveur.stop(0);
        }
    }

    @Test
    void traduitUneErreurHttpEnIndisponibilite() throws IOException {
        HttpServer serveur = serveur(500, "erreur");
        try {
            CanalMiseAJourGithub canal = new CanalMiseAJourGithub(uriLocale(serveur));

            assertThatThrownBy(canal::dernierePublication)
                    .isInstanceOf(MiseAJourIndisponibleException.class)
                    .hasMessageContaining("500");
        } finally {
            serveur.stop(0);
        }
    }

    @Test
    void traduitUnePanneReseauEnIndisponibilite() throws IOException {
        HttpServer serveur = serveur(200, MANIFESTE_VALIDE);
        URI uri = uriLocale(serveur);
        serveur.stop(0);

        CanalMiseAJourGithub canal = new CanalMiseAJourGithub(uri);

        assertThatThrownBy(canal::dernierePublication)
                .isInstanceOf(MiseAJourIndisponibleException.class)
                .hasMessageContaining("joindre");
    }

    @Test
    void refuseUnManifesteHttpHorsBoucleLocale() {
        assertThatThrownBy(() -> new CanalMiseAJourGithub(URI.create("http://example.com/mise-a-jour.properties")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("HTTPS");
    }

    private static HttpServer serveur(int statut, String corps) throws IOException {
        HttpServer serveur =
                HttpServer.create(new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 0), 0);
        serveur.createContext("/mise-a-jour.properties", echange -> {
            byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
            echange.sendResponseHeaders(statut, octets.length);
            try (OutputStream sortie = echange.getResponseBody()) {
                sortie.write(octets);
            }
        });
        serveur.start();
        return serveur;
    }

    private static URI uriLocale(HttpServer serveur) {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/mise-a-jour.properties");
    }
}

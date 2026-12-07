package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.MiseAJourDto;
import cm.paie237.domain.exception.MiseAJourIndisponibleException;
import cm.paie237.domain.miseajour.CanalMiseAJour;
import cm.paie237.domain.miseajour.PublicationMiseAJour;
import cm.paie237.domain.miseajour.VersionSemantique;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MiseAJourServiceTest {

    @Test
    void proposeUneVersionPlusRecenteEtSesLiens() {
        MiseAJourService service = new MiseAJourService(() -> publication("v0.3.0", "0.3.0"), "0.2.0");

        MiseAJourDto resultat = service.verifier();

        assertThat(resultat.etat()).isEqualTo(MiseAJourDto.EtatMiseAJour.DISPONIBLE);
        assertThat(resultat.versionActuelle()).isEqualTo("0.2.0");
        assertThat(resultat.versionDisponible()).isEqualTo("0.3.0");
        assertThat(resultat.urlRelease()).isEqualTo("https://github.com/Zeusse-Neumbi/paie237/releases/tag/v0.3.0");
        assertThat(resultat.telechargements())
                .containsEntry(
                        "linux.deb",
                        "https://github.com/Zeusse-Neumbi/paie237/releases/download/v0.3.0/paie237-linux.deb");
    }

    @Test
    void resteAJourQuandLaVersionPublieeEstIdentiqueOuAncienne() {
        MiseAJourService identique = new MiseAJourService(() -> publication("v0.2.0", "0.2.0"), "0.2.0");
        MiseAJourService ancienne = new MiseAJourService(() -> publication("v0.1.9", "0.1.9"), "0.2.0");

        assertThat(identique.verifier().etat()).isEqualTo(MiseAJourDto.EtatMiseAJour.A_JOUR);
        assertThat(ancienne.verifier().etat()).isEqualTo(MiseAJourDto.EtatMiseAJour.A_JOUR);
        assertThat(ancienne.verifier().telechargements()).isEmpty();
    }

    @Test
    void uneVersionStableRemplaceUneVersionDeDeveloppement() {
        MiseAJourService service = new MiseAJourService(() -> publication("v0.2.0", "0.2.0"), "0.2.0-SNAPSHOT");

        assertThat(service.verifier().etat()).isEqualTo(MiseAJourDto.EtatMiseAJour.DISPONIBLE);
    }

    @Test
    void unCanalHorsLigneNeLevePasEtNeConclutPas() {
        CanalMiseAJour canal = () -> {
            throw new MiseAJourIndisponibleException("reseau indisponible");
        };
        MiseAJourService service = new MiseAJourService(canal, "0.2.0");

        MiseAJourDto resultat = service.verifier();

        assertThat(resultat.etat()).isEqualTo(MiseAJourDto.EtatMiseAJour.INDISPONIBLE);
        assertThat(resultat.versionActuelle()).isEqualTo("0.2.0");
        assertThat(resultat.versionDisponible()).isNull();
        assertThat(resultat.telechargements()).isEmpty();
        assertThat(resultat.message()).contains("reseau indisponible");
    }

    @Test
    void refuseUneVersionCouranteInvalide() {
        CanalMiseAJour canal = () -> publication("v0.2.0", "0.2.0");

        assertThatThrownBy(() -> new MiseAJourService(canal, "0.2")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void litLaVersionDuManifesteOuUtiliseLeRepli() {
        assertThat(MiseAJourService.versionDuManifeste()).isNotBlank();
    }

    private static PublicationMiseAJour publication(String tag, String version) {
        return new PublicationMiseAJour(
                VersionSemantique.analyser(version),
                tag,
                URI.create("https://github.com/Zeusse-Neumbi/paie237/releases/tag/" + tag),
                Map.of(
                        "linux.deb",
                        URI.create("https://github.com/Zeusse-Neumbi/paie237/releases/download/" + tag
                                + "/paie237-linux.deb")));
    }
}

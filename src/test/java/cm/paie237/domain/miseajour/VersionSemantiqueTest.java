package cm.paie237.domain.miseajour;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class VersionSemantiqueTest {

    @Test
    void analyseUnTagEtUneVersionSimple() {
        VersionSemantique version = VersionSemantique.analyser("v0.2.0");

        assertThat(version).isEqualTo(new VersionSemantique(0, 2, 0, ""));
        assertThat(version.texte()).isEqualTo("0.2.0");
        assertThat(version.estPreversion()).isFalse();
    }

    @Test
    void ignoreLesMetadonneesDeBuild() {
        assertThat(VersionSemantique.analyser("1.2.3+build.5").texte()).isEqualTo("1.2.3");
    }

    @Test
    void compareLeNoyauNumerique() {
        assertThat(VersionSemantique.analyser("0.1.0")).isLessThan(VersionSemantique.analyser("0.2.0"));
        assertThat(VersionSemantique.analyser("1.0.0")).isGreaterThan(VersionSemantique.analyser("0.9.9"));
        assertThat(VersionSemantique.analyser("1.02.0")).isEqualTo(VersionSemantique.analyser("1.2.0"));
    }

    @Test
    void uneVersionStableEstPlusRecenteQueSaPreversion() {
        assertThat(VersionSemantique.analyser("1.0.0")).isGreaterThan(VersionSemantique.analyser("1.0.0-rc.1"));
        assertThat(VersionSemantique.analyser("0.2.0-SNAPSHOT")).isLessThan(VersionSemantique.analyser("0.2.0"));
        assertThat(VersionSemantique.analyser("1.0.0-rc.1")).isLessThan(VersionSemantique.analyser("1.0.0-rc.2"));
        assertThat(VersionSemantique.analyser("1.0.0-1")).isLessThan(VersionSemantique.analyser("1.0.0-alpha"));
        assertThat(VersionSemantique.analyser("1.0.0-Alpha")).isLessThan(VersionSemantique.analyser("1.0.0-alpha"));
    }

    @Test
    void refuseUneVersionInvalide() {
        assertThatThrownBy(() -> VersionSemantique.analyser("1.2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalide");
        assertThatThrownBy(() -> VersionSemantique.analyser("1.2.3.4")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VersionSemantique.analyser("1.0.0-rc..1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(VersionSemantique.essayer("pas-une-version")).isEmpty();
    }
}

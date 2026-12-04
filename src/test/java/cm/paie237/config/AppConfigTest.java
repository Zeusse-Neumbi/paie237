package cm.paie237.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Verifie que le jeu de demonstration reste opt-in. */
class AppConfigTest {

    @Test
    void laDemoEstDesactiveeParDefaut() {
        assertThat(AppConfig.demoActivee(null)).isFalse();
        assertThat(AppConfig.demoActivee("")).isFalse();
        assertThat(AppConfig.demoActivee("false")).isFalse();
        assertThat(AppConfig.demoActivee("0")).isFalse();
    }

    @Test
    void laDemoEstActiveeUniquementSurTrue() {
        assertThat(AppConfig.demoActivee("true")).isTrue();
        assertThat(AppConfig.demoActivee("TRUE")).isTrue();
    }
}

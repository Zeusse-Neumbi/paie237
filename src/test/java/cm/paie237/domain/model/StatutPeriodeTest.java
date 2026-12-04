package cm.paie237.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Matrice des transitions et des roles du cycle de vie d'une periode. */
class StatutPeriodeTest {

    @ParameterizedTest
    @MethodSource("transitionsAutorisees")
    void accepteLesTransitionsDuCycle(StatutPeriode source, StatutPeriode cible) {
        assertThat(source.peutTransitionnerVers(cible)).isTrue();
    }

    @ParameterizedTest
    @MethodSource("transitionsRefusees")
    void refuseLesAutresTransitions(StatutPeriode source, StatutPeriode cible) {
        assertThat(source.peutTransitionnerVers(cible)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(
            value = StatutPeriode.class,
            names = {"VALIDEE", "CLOTUREE"})
    void validationEtClotureExigentAdministrateur(StatutPeriode statut) {
        assertThat(statut.exigeAdministrateur()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(
            value = StatutPeriode.class,
            names = {"BROUILLON", "CALCULEE"})
    void calculEtCorrectionRestentOuvertsAuxComptables(StatutPeriode statut) {
        assertThat(statut.exigeAdministrateur()).isFalse();
    }

    static Stream<Arguments> transitionsAutorisees() {
        return Stream.of(
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.CALCULEE, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.CALCULEE, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.CALCULEE, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.CLOTUREE));
    }

    static Stream<Arguments> transitionsRefusees() {
        return Stream.of(
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.BROUILLON, StatutPeriode.CLOTUREE),
                Arguments.of(StatutPeriode.CALCULEE, StatutPeriode.CLOTUREE),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.VALIDEE, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.BROUILLON),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.CALCULEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.VALIDEE),
                Arguments.of(StatutPeriode.CLOTUREE, StatutPeriode.CLOTUREE));
    }
}

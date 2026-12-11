package es.ull.simulation.hta.osdi.decisiontree;

import java.util.stream.Stream;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Extreme value verification (ADR-021) of every case of {@link DecisionTreeCatalog}, with the known findings of
 * {@link TestExtremeValueVerification#KNOWN_FINDINGS}. It takes more than a minute, so it runs with the validation suite:
 * {@code mvn -pl jades-hta -am test -Pvalidation}.
 */
@OSDiTest
@Tag("validation")
class TestExtremeValueCatalog {
    static Stream<Arguments> cases() {
        return DecisionTreeCatalog.allCases().stream().map(tc -> Arguments.of(tc.ontology(), tc.experiment()));
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("cases")
    void passesEveryScenario(String ontology, String experiment) throws Exception {
        TestExtremeValueVerification.verify(ontology, experiment);
    }
}

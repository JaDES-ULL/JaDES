package es.ull.simulation.hta.osdi.decisiontree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import es.ull.simulation.hta.osdi.LogCapture;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.decisiontree.DecisionTreeCatalog.TreeCase;

/**
 * Checks the structure of the decision trees generated from OSDi, without generating the Excel file. The test does not depend on
 * the order in which the tree branches: each arm must contain exactly one leaf for every feasible combination of developments and
 * manifestations, with the right probability.
 */
@OSDiTest
@DisplayName("Structure of the decision trees generated from OSDi")
public class TestDecisionTreeStructure {

    static Stream<TreeCase> cases() {
        return DecisionTreeCatalog.structureCases();
    }

    static Stream<TreeCase> knownIssues() {
        return DecisionTreeCatalog.structureKnownIssues();
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("cases")
    @DisplayName("Each arm has one leaf for every combination of progressions")
    void generatesExpectedLeaves(TreeCase tc) throws Exception {
        checkLeaves(tc);
    }

    /**
     * Cases that are not expected to pass until the corresponding issue of the generator is fixed
     */
    @ParameterizedTest(name = "[{index}] {0}", allowZeroInvocations = true)
    @MethodSource("knownIssues")
    @Tag("known-issue")
    @DisplayName("Each arm has one leaf for every combination of progressions (known issues of the generator)")
    void generatesExpectedLeavesKnownIssues(TreeCase tc) throws Exception {
        checkLeaves(tc);
    }

    private void checkLeaves(TreeCase tc) throws Exception {
        final ArrayList<BranchDestinationNode> interventions;
        // The generators build part of the tree once per arm, but each warning about the model is logged once
        try (LogCapture log = LogCapture.start()) {
            interventions = DecisionTreeTestSupport.loadModel(tc.ontology(), tc.experiment()).getTree().getSuccessors();
            final Map<String, Long> warnings = log.getMessages().stream().filter(message -> message.startsWith("WARN "))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
            warnings.forEach((message, count) -> assertEquals(1L, count, "Repeated warning: " + message));
        }
        assertEquals(2, interventions.size(), "The tree must have one branch per intervention");
        final String hint = (tc.structureIssue() == null) ? "" : " [Known issue: " + tc.structureIssue().getDescription() + "]";

        // Each arm is checked against its expected leaves: those of the case, or those declared for the assessed intervention when they differ
        // (e.g., when it replaces a strategy with outcomes). The probabilities are the expected values of the parameters of the branches, without
        // the effects of the interventions, which the tests of the outcomes check
        for (int i = 0; i < interventions.size(); i++) {
            final String arm = interventions.get(i).name();
            final Map<String, Double> leaves = DecisionTreeTestSupport.readLeaves(interventions.get(i));
            final Map<String, Double> expectedLeaves = (i == DecisionTreeTestSupport.COMPARATOR || tc.assessedLeaves() == null) ? tc.leaves() : tc.assessedLeaves();
            assertEquals(expectedLeaves.keySet(), leaves.keySet(), "Unexpected leaves in the arm " + arm + hint);
            final double sum = leaves.values().stream().mapToDouble(value -> value == null ? Double.NaN : value).sum();
            assertTrue(DecisionTreeTestSupport.close(1.0, sum), "The probabilities of the leaves of the arm " + arm + " sum " + sum + hint);
            for (Map.Entry<String, Double> expected : expectedLeaves.entrySet()) {
                final double actual = leaves.get(expected.getKey());
                assertTrue(DecisionTreeTestSupport.close(expected.getValue(), actual), "Probability of the leaf '" + expected.getKey()
                    + "' in the arm " + arm + ". Expected " + expected.getValue() + " but found " + actual + hint);
            }
        }
    }
}

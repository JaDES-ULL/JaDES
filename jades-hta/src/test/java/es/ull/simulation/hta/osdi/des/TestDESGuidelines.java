package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.ToDoubleFunction;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the guidelines of the health technologies of the strategies in the discrete event simulation (P-21; ontology OSDi_test_des.ttl). As in
 * decision trees, the guideline of a health technology (or, if it has none, that of its strategy) makes its cost a cost per application c: with a
 * frequency, an annual cost r * c within the window of the guideline; without it, N * c once, at its start. The window starts with the strategy, plus
 * its start offset and not before its minimum application age, and ends at the earliest of its maximum application age, its duration, its count and
 * the end of the strategy. Both arms of every case are equal, so each patient must have the same costs in both (common random numbers). The cost of
 * each patient is checked against the formula of its window. Every case has a population of 20 years old, no discount and a time horizon of 5 years.
 * <ul>
 * <li>D15: a strategy with a guideline but without health technologies: its own cost (100 once) is an ordinary one.</li>
 * <li>D51: FollowUp (5 per year) uses TechA (10 per application, 2 per year during 3 years) and TechB (50 per application, 2 applications at the
 * start, with the guideline of the strategy).</li>
 * <li>D52: ManE (always present, lasts 1 year) is treated with TreatE, which uses Tech (10 per application, once every 730 hours from 0.25 years).</li>
 * <li>D53: a sequential composite guideline: Tech (1 per application) 10 times per year until 22 years of age, and then 100 times per year during
 * 1 year.</li>
 * <li>D54: TreatA uses TechA (10 per application, 12 per year) and TechL (500, once at 2 years) until its outcome at 1 year, followed by MaintB,
 * which uses TechM (7, once at 0.5 years from its start).</li>
 * <li>D55: an episode of the acute manifestation AcuteA at the start, treated with Drug, which uses Tech (10 per application) 4 times per year during
 * 2 years.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Guidelines of the strategies in the discrete event simulation (P-21)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESGuidelines {
    private static final double TOLERANCE = 1e-6;

    private Run d15;
    private Run d51;
    private Run d52;
    private Run d53;
    private Run d54;
    private Run d55;

    @BeforeAll
    public void setUp() throws Exception {
        d15 = DESTestSupport.run("D15");
        d51 = DESTestSupport.run("D51");
        d52 = DESTestSupport.run("D52");
        d53 = DESTestSupport.run("D53");
        d54 = DESTestSupport.run("D54");
        d55 = DESTestSupport.run("D55");
    }

    /**
     * Checks that each patient has the same cost in both arms, and the expected cost for the years it lived
     */
    private static void assertCosts(Run run, ToDoubleFunction<Double> expected) {
        for (Patient pat : run.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(run.model(), pat);
            final double cost = run.costs()[run.comparator().ordinal()][pat.getIdentifier()];
            assertEquals(cost, run.costs()[run.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " in both arms");
            assertEquals(expected.applyAsDouble(years), cost, TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + years + " years)");
        }
    }

    private static double clip(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    @Test
    @DisplayName("D15. A guideline only applies to the costs of the health technologies: the own costs of the strategy are ordinary ones")
    public void guidelineWithoutHealthTechnologies() {
        assertCosts(d15, years -> 100.0);
    }

    @Test
    @DisplayName("D51. The guideline of a health technology, or that of its strategy, makes its cost a cost per application")
    public void guidelinesOfTechnologyAndStrategy() {
        assertCosts(d51, years -> 5 * years + 2 * 10 * Math.min(years, 3.0) + 2 * 50);
    }

    @Test
    @DisplayName("D52. The window of a guideline starts at its offset, with a frequency per period in hours, and ends with its health condition")
    public void windowEndsWithTheHealthCondition() {
        assertCosts(d52, years -> 12 * 10 * clip(Math.min(years, 1.0) - 0.25, 0.0, 1.0));
    }

    @Test
    @DisplayName("D53. Each sub-guideline of a sequential composite guideline starts when the previous one ends, at its maximum application age")
    public void sequentialCompositeGuideline() {
        assertCosts(d53, years -> 10 * Math.min(years, 2.0) + 100 * clip(years - 2.0, 0.0, 1.0));
    }

    @Test
    @DisplayName("D54. The guidelines of a strategy with outcomes stop with it, and its applications after that never happen")
    public void guidelinesStopWithTheStrategy() {
        int withMaintenance = 0;
        for (Patient pat : d54.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d54.model(), pat);
            final double cost = d54.costs()[d54.comparator().ordinal()][pat.getIdentifier()];
            assertEquals(cost, d54.costs()[d54.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " in both arms");
            final double treatment = 12 * 10 * Math.min(years, 1.0);
            // TechM applies at 1.5 years if the patient is alive (rounded to days around that moment); TechL never applies
            if (Math.abs(years - 1.5) < 0.01) {
                assertTrue(Math.abs(treatment - cost) < TOLERANCE || Math.abs(treatment + 7 - cost) < TOLERANCE, "Cost of patient " + pat.getIdentifier() + ": " + cost);
            }
            else {
                assertEquals(treatment + ((years > 1.5) ? 7 : 0), cost, TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + years + " years)");
            }
            if (years > 1.5) {
                withMaintenance++;
            }
        }
        assertTrue(withMaintenance > 0, "Some patients must live after the application of TechM");
    }

    @Test
    @DisplayName("D55. A guideline of a strategy of an acute manifestation does not stop with the episode")
    public void guidelineOfAcuteManifestation() {
        assertCosts(d55, years -> 4 * 10 * Math.min(years, 2.0));
    }
}

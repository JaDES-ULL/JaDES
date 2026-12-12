package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the probabilistic analysis (PSA) of a discrete event simulation (ontology OSDi_test_des.ttl). D19 is D03 without discount: a disease
 * without progressions, and an assessed intervention with a one-time cost and a one-time disutility, applied once when the patient starts the
 * simulation. Both are second-order uncertain parameters: the cost follows a gamma distribution (alpha 25, theta 20: mean 500, standard
 * deviation 100), and the disutility a beta distribution (alpha 5, beta 95: mean 0.05, standard deviation 0.0217). The experiment has 300
 * probabilistic runs of 50 patients.
 * <p>
 * The base case (simulation 0) uses the expected values. Each probabilistic run draws one value of each second-order parameter, which every
 * patient of both arms shares; across the runs, the values follow their distributions. With 300 runs, the sample mean deviates from the mean
 * by more than 4 standard errors with a probability below 1e-4, and the sample standard deviation from the standard deviation by more than
 * 20% (about 5 standard errors) with a similar probability. The seed is fixed, so the results are reproducible.
 */
@OSDiTest
@DisplayName("Probabilistic analysis in the discrete event simulation")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESProbabilisticAnalysis {
    private static final double TOLERANCE = 1e-9;
    private static final long SEED = 1234L;
    private static final int N_RUNS = 300;
    private static final double COST_MEAN = 500.0;
    private static final double COST_SD = 100.0;
    private static final double DISUTILITY_MEAN = 0.05;
    private static final double DISUTILITY_SD = Math.sqrt(5.0 * 95.0 / (100.0 * 100.0 * 101.0));

    private List<Run> runs;
    /** The cost of the intervention in each simulation (0: base case) */
    private double[] costs;
    /** The disutility of the intervention in each simulation (0: base case) */
    private double[] disutilities;

    @BeforeAll
    public void setUp() throws Exception {
        runs = DESTestSupport.runProbabilistic("D19", SEED);
        costs = new double[runs.size()];
        disutilities = new double[runs.size()];
        for (int id = 0; id < runs.size(); id++) {
            costs[id] = assessedCost(runs.get(id), 0);
            disutilities[id] = qalyLoss(runs.get(id), 0);
        }
    }

    private static double assessedCost(Run run, int patient) {
        return run.costs()[run.assessed().ordinal()][patient];
    }

    private static double qalyLoss(Run run, int patient) {
        return run.qalys()[run.comparator().ordinal()][patient] - run.qalys()[run.assessed().ordinal()][patient];
    }

    @Test
    @DisplayName("D19. The experiment launches the base case and the number of probabilistic runs of the ontology")
    public void launchesTheRuns() {
        assertEquals(N_RUNS + 1, runs.size());
    }

    @Test
    @DisplayName("D19. The base case uses the expected values of the second-order parameters")
    public void baseCaseUsesExpectedValues() {
        assertAll(
            () -> assertEquals(COST_MEAN, costs[0], TOLERANCE),
            () -> assertEquals(DISUTILITY_MEAN, disutilities[0], TOLERANCE));
    }

    @Test
    @DisplayName("D19. Each probabilistic run draws one value of each parameter, shared by every patient of both arms")
    public void eachRunSharesItsValues() {
        for (int id = 1; id < runs.size(); id++) {
            final Run run = runs.get(id);
            for (int patient = 0; patient < run.comparatorPatients().length; patient++) {
                assertEquals(0.0, run.costs()[run.comparator().ordinal()][patient], TOLERANCE, "Run " + id + ": the comparator has no costs");
                assertEquals(costs[id], assessedCost(run, patient), TOLERANCE, "Run " + id + ", patient " + patient + ": cost");
                assertEquals(disutilities[id], qalyLoss(run, patient), TOLERANCE, "Run " + id + ", patient " + patient + ": disutility");
            }
            assertTrue(costs[id] > 0.0, "Run " + id + ": a gamma value is positive");
            assertTrue(disutilities[id] > 0.0 && disutilities[id] < 1.0, "Run " + id + ": a beta value is in (0, 1)");
        }
    }

    @Test
    @DisplayName("D19. The values of the probabilistic runs follow the distributions of the parameters")
    public void valuesFollowTheDistributions() {
        assertAll(
            () -> assertMeanAndSD("cost", costs, COST_MEAN, COST_SD),
            () -> assertMeanAndSD("disutility", disutilities, DISUTILITY_MEAN, DISUTILITY_SD));
    }

    @Test
    @DisplayName("D19. The same seed gives the same probabilistic runs")
    public void sameSeedSameRuns() throws Exception {
        final List<Run> again = DESTestSupport.runProbabilistic("D19", SEED);
        for (int id = 0; id < runs.size(); id++) {
            assertEquals(costs[id], assessedCost(again.get(id), 0), TOLERANCE, "Run " + id + ": cost");
            assertEquals(disutilities[id], qalyLoss(again.get(id), 0), TOLERANCE, "Run " + id + ": disutility");
        }
    }

    /**
     * Checks the sample mean and standard deviation of the values of the probabilistic runs (from index 1)
     */
    private static void assertMeanAndSD(String name, double[] values, double mean, double sd) {
        final int n = values.length - 1;
        double sum = 0.0;
        for (int id = 1; id <= n; id++) {
            sum += values[id];
        }
        final double sampleMean = sum / n;
        double squares = 0.0;
        for (int id = 1; id <= n; id++) {
            squares += (values[id] - sampleMean) * (values[id] - sampleMean);
        }
        final double sampleSD = Math.sqrt(squares / (n - 1));
        assertEquals(mean, sampleMean, 4.0 * sd / Math.sqrt(n), name + ": mean");
        assertEquals(sd, sampleSD, 0.2 * sd, name + ": standard deviation");
    }
}

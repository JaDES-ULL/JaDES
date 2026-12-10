package es.ull.simulation.examples.icu;

import org.junit.jupiter.api.Test;

import es.ull.simulation.experiment.CommonArguments;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke test for the Intensive Care Unit example.
 *
 * <p>Verifies that one (or several) replications of the 7-day ICU model run
 * to completion without exceptions.  Event-driven simulation is much faster
 * than wall-clock time, so even the 7-day horizon (10 080 simulation minutes)
 * completes in milliseconds.
 */
class ICUTest {

    /**
     * Runs one replication of the ICU model (7 days = 10 080 min).
     * No output is printed (quiet mode).
     */
    @Test
    void shouldRunWithoutErrors() {
        final CommonArguments args = new CommonArguments();
        args.nRuns  = 1;

        assertDoesNotThrow(() -> new ICUMain(args).run(),
                "ICUMain.run() must not throw any exception");
    }

    /**
     * Runs three replications to verify that multi-replication aggregation works.
     */
    @Test
    void shouldRunMultipleReplications() {
        final CommonArguments args = new CommonArguments();
        args.nRuns  = 3;

        assertDoesNotThrow(() -> new ICUMain(args).run(),
                "ICUMain.run() must not throw any exception with 3 replications");
    }

    /**
     * Checks that the patients are actually served and that the statistics are consistent.
     */
    @Test
    void shouldServePatients() {
        final ICUModel model = new ICUModel(0);
        final ICUStatsListener stats = new ICUStatsListener(
                new String[] { ICUModel.ACT_ADMISSION, ICUModel.ACT_TREATMENT_ROUND },
                new String[] { ICUModel.RT_INTENSIVIST, ICUModel.RT_NURSE, ICUModel.RT_LAB_TECH });
        model.registerListener(stats);
        model.run(0, ICUModel.HORIZON_MIN);

        assertTrue(stats.getElementCount() > 0, "Some patients must be discharged");
        assertTrue(stats.getAverageTreatmentRoundsPerPatient() >= 1.0,
                "Every discharged patient has at least one treatment round");
        assertTrue(stats.getUtilization(ICUModel.RT_LAB_TECH) > 0.0, "The lab technician must work");
    }
}

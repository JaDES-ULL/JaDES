package es.ull.simulation.examples.emergency;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import es.ull.simulation.experiment.CommonArguments;
import es.ull.simulation.experiment.IExperiment;
import es.ull.simulation.info.ElementActionInfo;
import es.ull.simulation.info.ElementInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.inforeceiver.BasicListener;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke test for the Emergency Department example.
 *
 * <p>Verifies that a single replication of the 8-hour emergency-department
 * model starts, runs to completion, and produces statistics without throwing
 * any exception.  The test is intentionally shallow — it checks integration,
 * not numeric correctness — so it stays fast and stable in CI.
 */
class EmergencyDeptTest {

    /**
     * Runs one replication of the Emergency Department model (8 h = 480 min).
     * No output is printed (quiet mode).
     */
    @Test
    void shouldRunWithoutErrors() {
        final CommonArguments args = new CommonArguments();
        args.nRuns  = 1;

        assertDoesNotThrow(() -> new EmergencyDeptMain(args).run(),
                "EmergencyDeptMain.run() must not throw any exception");
    }

    /**
     * Runs three replications to verify that multi-run mode also works.
     */
    @Test
    void shouldRunMultipleReplications() {
        final CommonArguments args = new CommonArguments();
        args.nRuns  = 3;

        assertDoesNotThrow(() -> new EmergencyDeptMain(args).run(),
                "EmergencyDeptMain.run() must not throw any exception with 3 replications");
    }

    /** Counts the resource acquisitions of each activity and the patients that finish. */
    private static final class Counter extends BasicListener {
        final Map<String, Integer> acquisitions = new HashMap<>();
        int finished = 0;

        Counter() {
            super("Counter");
            addTargetInformation(ElementActionInfo.class);
            addTargetInformation(ElementInfo.class);
        }

        @Override
        public void infoEmited(IPieceOfInformation info) {
            if (info instanceof ElementActionInfo eai && eai.getType() == ElementActionInfo.Type.ACQ) {
                acquisitions.merge(eai.getActivity().getDescription(), 1, Integer::sum);
            } else if (info instanceof ElementInfo ei && ei.getType() == ElementInfo.Type.FINISH) {
                finished++;
            }
        }
    }

    /**
     * Checks that the patients are actually served: with one arrival every 5 minutes
     * during the 480-minute shift, the 96 patients go through triage and nearly all of them
     * start their consultation before the end of the shift.
     */
    @Test
    void shouldServeEveryPatient() {
        final EmergencyDeptModel model = new EmergencyDeptModel(0);
        final Counter counter = new Counter();
        model.registerListener(counter);
        model.run(0, EmergencyDeptModel.SHIFT_DURATION_MIN);

        assertEquals(96, counter.acquisitions.get(EmergencyDeptModel.ACT_TRIAGE));
        // The consultations of the last patients may not start before the end of the shift
        final int consultations = counter.acquisitions.get(EmergencyDeptModel.ACT_CONSULT);
        assertTrue(consultations >= 90 && consultations <= 96, "Consultations: " + consultations);
        final int diagnostics = counter.acquisitions.getOrDefault(EmergencyDeptModel.ACT_DIAG, 0);
        assertTrue(diagnostics > 0 && diagnostics < 96, "About 20 % of the patients need tests: " + diagnostics);
        assertTrue(counter.finished > 80, "Most patients must leave before the end of the shift: " + counter.finished);
    }

    /**
     * Runs one replication after setting the seed of the experiment.
     * @param seed The seed of the experiment
     * @return The resource acquisitions of each activity, plus the patients that finish under the key "finished"
     */
    private static Map<String, Integer> runWithSeed(long seed) {
        final long originalSeed = IExperiment.getSeed();
        try {
            IExperiment.setSeed(seed);
            final EmergencyDeptModel model = new EmergencyDeptModel(0);
            final Counter counter = new Counter();
            model.registerListener(counter);
            model.run(0, EmergencyDeptModel.SHIFT_DURATION_MIN);
            final Map<String, Integer> results = new HashMap<>(counter.acquisitions);
            results.put("finished", counter.finished);
            return results;
        } finally {
            IExperiment.setSeed(originalSeed);
        }
    }

    /** Checks that the results depend only on the seed of the experiment (P-64). */
    @Test
    void shouldBeReproducibleWithTheSameSeed() {
        final Map<String, Integer> first = runWithSeed(12345);
        assertEquals(first, runWithSeed(12345));
        assertNotEquals(first, runWithSeed(54321));
    }
}

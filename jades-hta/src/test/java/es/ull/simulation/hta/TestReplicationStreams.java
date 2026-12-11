package es.ull.simulation.hta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import simkit.random.RandomVariateFactory;

/**
 * Checks that each replication of an HTA experiment draws the random numbers of the patients (first order) and the default ones (second
 * order) from streams of its own, whatever the thread that runs it (ADR-022).
 */
class TestReplicationStreams {

    /** The first numbers that a replication draws, first order and default, after its streams are assigned */
    private static List<Double> drawsOf(BasicDiseaseExperiment experiment, int index) {
        experiment.assignStreams(index);
        return List.of(PatientCommonRandomNumbers.getRNG().draw(), PatientCommonRandomNumbers.getRNG().draw(),
            RandomVariateFactory.getDefaultRandomNumber().draw(), RandomVariateFactory.getDefaultRandomNumber().draw());
    }

    @Test
    @DisplayName("A replication draws the same numbers in any thread")
    void replicationsDrawFromTheirOwnStreams() throws Exception {
        final BasicDiseaseExperiment experiment = new BasicDiseaseExperiment(new BasicDiseaseExperiment.TestArgumentsProvider(BasicDiseaseExperiment.TESTS.ONE_CHRONIC));
        final List<Double> here = drawsOf(experiment, 2);
        final AtomicReference<List<Double>> there = new AtomicReference<>();
        final Thread other = new Thread(() -> there.set(drawsOf(experiment, 2)));
        other.start();
        other.join();
        assertEquals(here, there.get());
        assertNotEquals(here, drawsOf(experiment, 3), "Another replication draws other numbers");
        assertNotEquals(here.get(0), here.get(2), "The first order and the default streams differ");
    }
}

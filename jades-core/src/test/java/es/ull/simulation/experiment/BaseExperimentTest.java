package es.ull.simulation.experiment;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BaseExperimentTest {

    private TestExperiment experiment;
    private CommonArguments arguments;

    @BeforeEach
    void setUp() {
        arguments = new CommonArguments();
        arguments.nRuns = 5;
        arguments.seed = 42L;
        arguments.parallel = false;
        arguments.nThreads = 1;
        experiment = new TestExperiment("Test Experiment", arguments);
    }

    @Test
    void shouldCreateBaseExperiment_withValidArguments() {
        assertNotNull(experiment);
        assertEquals("Test Experiment", experiment.getDescription());
        assertEquals(5, experiment.getNExperiments());
        assertEquals(arguments, experiment.getConfigProvider());
    }

    @Test
    void shouldGetDescription() {
        String description = experiment.getDescription();

        assertEquals("Test Experiment", description);
        assertNotNull(description);
    }

    @Test
    void shouldGetNExperiments() {
        int nExperiments = experiment.getNExperiments();

        assertEquals(5, nExperiments);
        assertTrue(nExperiments > 0);
    }

    @Test
    void shouldGetArguments() {
        CommonArguments args = (CommonArguments) experiment.getConfigProvider();

        assertNotNull(args);
        assertEquals(5, args.nRuns);
        assertEquals(42L, args.seed);
        assertFalse(args.parallel);
        assertEquals(1, args.nThreads);
    }

    @Test
    void shouldCreateBaseExperiment_withZeroExperiments() {
        CommonArguments zeroArgs = new CommonArguments();
        zeroArgs.nRuns = 0;
        TestExperiment zeroExperiment = new TestExperiment("Zero Experiment", zeroArgs);

        assertEquals(0, zeroExperiment.getNExperiments());
    }

    @Test
    void shouldCreateBaseExperiment_withParallelFlag() {
        CommonArguments parallelArgs = new CommonArguments();
        parallelArgs.nRuns = 10;
        parallelArgs.parallel = true;
        parallelArgs.nThreads = 4;
        TestExperiment parallelExperiment = new TestExperiment("Parallel Experiment", parallelArgs);

        assertTrue(((CommonArguments) parallelExperiment.getConfigProvider()).parallel);
        assertEquals(4, ((CommonArguments) parallelExperiment.getConfigProvider()).nThreads);
    }

    @Test
    void shouldCreateBaseExperiment_withDifferentSeeds() {
        CommonArguments args1 = new CommonArguments();
        args1.nRuns = 2;
        args1.seed = 100L;
        CommonArguments args2 = new CommonArguments();
        args2.nRuns = 2;
        args2.seed = 200L;

        TestExperiment exp1 = new TestExperiment("Exp1", args1);
        TestExperiment exp2 = new TestExperiment("Exp2", args2);

        assertEquals(100L, ((CommonArguments) exp1.getConfigProvider()).seed);
        assertEquals(200L, ((CommonArguments) exp2.getConfigProvider()).seed);
    }

    @Test
    void shouldCreateBaseExperiment_withMultipleThreads() {
        CommonArguments multiThreadArgs = new CommonArguments();
        multiThreadArgs.nRuns = 20;
        multiThreadArgs.parallel = true;
        multiThreadArgs.nThreads = 8;
        TestExperiment multiThreadExperiment = new TestExperiment("Multi-thread Experiment", multiThreadArgs);

        assertEquals(8, ((CommonArguments) multiThreadExperiment.getConfigProvider()).nThreads);
        assertTrue(((CommonArguments) multiThreadExperiment.getConfigProvider()).parallel);
    }

    @Test
    void shouldCreateMultipleBaseExperiments() {
        CommonArguments args1 = new CommonArguments();
        args1.nRuns = 1;
        CommonArguments args2 = new CommonArguments();
        args2.nRuns = 2;
        CommonArguments args3 = new CommonArguments();
        args3.nRuns = 3;

        TestExperiment exp1 = new TestExperiment("Experiment 1", args1);
        TestExperiment exp2 = new TestExperiment("Experiment 2", args2);
        TestExperiment exp3 = new TestExperiment("Experiment 3", args3);

        assertEquals(1, exp1.getNExperiments());
        assertEquals(2, exp2.getNExperiments());
        assertEquals(3, exp3.getNExperiments());
    }

    @Test
    void shouldRunExperimentsSequentially() {
        CommonArguments args = new CommonArguments();
        args.nRuns = 3;
        args.parallel = false;

        TrackingExperiment tracking = new TrackingExperiment("Seq", args);
        tracking.run();

        assertEquals(3, tracking.executed.size());
        assertEquals(1, tracking.beforeCalls);
        assertEquals(1, tracking.afterCalls);
    }

    @Test
    void shouldRunExperimentsInParallel() {
        CommonArguments args = new CommonArguments();
        args.nRuns = 2;
        args.parallel = true;
        args.nThreads = 1;

        TrackingExperiment tracking = new TrackingExperiment("Par", args);
        tracking.run();

        assertEquals(2, tracking.executed.size());
        assertEquals(1, tracking.beforeCalls);
        assertEquals(1, tracking.afterCalls);
    }

    @Test
    void shouldRunEveryReplicationInParallel_whenTheyDoNotDivideAmongTheThreads() {
        for (int[] runsAndThreads : new int[][] { {10, 3}, {2, 4}, {7, 7}, {1, 8} }) {
            CommonArguments args = new CommonArguments();
            args.nRuns = runsAndThreads[0];
            args.parallel = true;
            args.nThreads = runsAndThreads[1];

            TrackingExperiment tracking = new TrackingExperiment("Par", args);
            tracking.run();

            final java.util.List<Integer> expected = java.util.stream.IntStream.range(0, runsAndThreads[0]).boxed().toList();
            assertEquals(expected, tracking.executed.stream().sorted().toList(), runsAndThreads[0] + " replications in " + runsAndThreads[1] + " threads");
        }
    }

    /** Runs an experiment that draws three numbers in each replication, and returns them by replication */
    private static java.util.Map<Integer, java.util.List<Double>> draws(int nRuns, boolean parallel, int nThreads) {
        CommonArguments args = new CommonArguments();
        args.nRuns = nRuns;
        args.seed = 12345L;
        args.parallel = parallel;
        args.nThreads = nThreads;
        DrawingExperiment experiment = new DrawingExperiment(args);
        experiment.run();
        return experiment.draws;
    }

    @Test
    void shouldDrawTheSameNumbersInEachReplication_sequentiallyOrInParallel() {
        final java.util.Map<Integer, java.util.List<Double>> sequential = draws(6, false, 1);
        assertEquals(sequential, draws(6, true, 3), "Parallel replications must draw what they draw sequentially");
        assertEquals(sequential, draws(6, true, 4));
        // A replication does not depend on how many come after it
        assertEquals(sequential.get(1), draws(2, false, 1).get(1));
        assertNotEquals(sequential.get(0), sequential.get(1), "Each replication has its own stream");
    }

    // Concrete implementation for testing
    private static class TestExperiment extends BaseExperiment {

        public TestExperiment(String description, CommonArguments arguments) {
            super(description, arguments);
        }

        @Override
        public void beforeStart() {
            // Test implementation
        }

        @Override
        public void afterFinalize() {
            // Test implementation
        }

        @Override
        public void runExperiment(int ind) {
            // Test implementation
        }
    }

    private static class DrawingExperiment extends BaseExperiment {
        private final java.util.Map<Integer, java.util.List<Double>> draws = new java.util.concurrent.ConcurrentHashMap<>();

        public DrawingExperiment(CommonArguments arguments) {
            super("Drawing", arguments);
        }

        @Override
        public void beforeStart() {
            // Nothing to prepare
        }

        @Override
        public void afterFinalize() {
            // Nothing to close
        }

        @Override
        public void runExperiment(int ind) {
            final simkit.random.RandomNumber rng = simkit.random.RandomVariateFactory.getDefaultRandomNumber();
            draws.put(ind, java.util.List.of(rng.draw(), rng.draw(), rng.draw()));
        }
    }

    private static class TrackingExperiment extends BaseExperiment {
        private int beforeCalls = 0;
        private int afterCalls = 0;
        private final java.util.List<Integer> executed = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

        public TrackingExperiment(String description, CommonArguments arguments) {
            super(description, arguments);
        }

        @Override
        public void beforeStart() {
            beforeCalls++;
        }

        @Override
        public void afterFinalize() {
            afterCalls++;
        }

        @Override
        public void runExperiment(int ind) {
            executed.add(ind);
        }
    }
}

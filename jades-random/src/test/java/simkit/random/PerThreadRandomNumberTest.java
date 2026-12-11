package simkit.random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class PerThreadRandomNumberTest {

    private static double[] drawSeeded(RandomNumber rng, long seed) {
        rng.setSeed(seed);
        return new double[] { rng.draw(), rng.draw(), rng.draw() };
    }

    @Test
    void eachThreadDrawsFromItsOwnStream() throws InterruptedException {
        final PerThreadRandomNumber rng = new PerThreadRandomNumber();
        final double[] here = drawSeeded(rng, 12345);
        // Another thread seeded the same way draws the same numbers, and does not move the stream of this thread
        rng.setSeed(12345);
        rng.draw();
        final AtomicReference<double[]> there = new AtomicReference<>();
        final Thread other = new Thread(() -> there.set(drawSeeded(rng, 12345)));
        other.start();
        other.join();
        assertArrayEquals(here, there.get());
        assertEquals(here[1], rng.draw(), "The stream of this thread goes on where it was");
    }

    @Test
    void seedsOfStreamsDependOnTheExperimentTheIndexAndTheKind() {
        final long seed = RandomStreams.seedOf(12345, 3, RandomStreams.DEFAULT_STREAM);
        assertEquals(seed, RandomStreams.seedOf(12345, 3, RandomStreams.DEFAULT_STREAM));
        assertNotEquals(seed, RandomStreams.seedOf(12346, 3, RandomStreams.DEFAULT_STREAM));
        assertNotEquals(seed, RandomStreams.seedOf(12345, 4, RandomStreams.DEFAULT_STREAM));
        assertNotEquals(seed, RandomStreams.seedOf(12345, 3, 1));
        for (int index = -1; index < 1000; index++) {
            final long s = RandomStreams.seedOf(0, index, RandomStreams.DEFAULT_STREAM);
            assertNotEquals(0, s);
            assertEquals((int) s, s, "The seed fits in 32 bits");
        }
    }

    @Test
    void variatesCreatedWithoutTheFactoryUseTheDefaultGenerator() {
        assertEquals(RandomVariateFactory.getDefaultRandomNumber(), new NormalVariate().getRandomNumber());
    }
}

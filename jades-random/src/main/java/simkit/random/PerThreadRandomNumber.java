package simkit.random;

/**
 * A random number generator that draws from a stream of its own in each thread (ADR-022). The variates and functions that keep a reference
 * to it draw from the stream of the thread that runs them, so that the replications of an experiment that run in parallel neither share
 * a generator nor depend on the order of the threads. Every method acts on the stream of the current thread: e.g., {@link #setSeed(long)}
 * seeds only that stream. A thread starts with a new instance of the default generator of {@link RandomNumberFactory}.
 */
public class PerThreadRandomNumber implements RandomNumber {
    /** The stream of each thread */
    private final ThreadLocal<RandomNumber> stream = ThreadLocal.withInitial(RandomNumberFactory::getInstance);

    /**
     * Creates a generator with a stream of its own in each thread
     */
    public PerThreadRandomNumber() {
        // Each thread creates its stream when it first draws
    }

    /**
     * Returns the stream of the current thread
     * @return The stream of the current thread
     */
    public RandomNumber getStream() {
        return stream.get();
    }

    /**
     * Replaces the stream of the current thread
     * @param rng The new stream of the current thread
     */
    public void setStream(RandomNumber rng) {
        stream.set(rng);
    }

    @Override
    public void setSeed(long seed) {
        stream.get().setSeed(seed);
    }

    @Override
    public long getSeed() {
        return stream.get().getSeed();
    }

    @Override
    public void resetSeed() {
        stream.get().resetSeed();
    }

    @Override
    public void setSeeds(long[] seeds) {
        stream.get().setSeeds(seeds);
    }

    @Override
    public long[] getSeeds() {
        return stream.get().getSeeds();
    }

    @Override
    public double draw() {
        return stream.get().draw();
    }

    @Override
    public long drawLong() {
        return stream.get().drawLong();
    }

    @Override
    public double getMultiplier() {
        return stream.get().getMultiplier();
    }
}

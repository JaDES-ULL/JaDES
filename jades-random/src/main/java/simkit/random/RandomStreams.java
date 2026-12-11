package simkit.random;

/**
 * Seeds of the streams of random numbers of an experiment (ADR-022). Each stream is identified by the seed of the experiment, the index
 * of a replication and the kind of stream, so that a replication draws the same numbers whether it runs alone, after others or in
 * parallel.
 */
public final class RandomStreams {
    /** The kind of the stream of the default generator ({@link RandomVariateFactory#getDefaultRandomNumber()}) */
    public static final int DEFAULT_STREAM = 0;

    private RandomStreams() {
    }

    /**
     * Returns the seed of a stream. The seed of the experiment, the index and the kind are mixed with SplitMix64, so that the seeds of
     * consecutive replications are far apart. The seed fits in 32 bits and is never 0, since {@link MersenneTwister} truncates its seed
     * and rejects 0.
     * @param experimentSeed The seed of the experiment
     * @param index The index of the replication
     * @param kind The kind of stream (e.g., {@link #DEFAULT_STREAM})
     * @return The seed of the stream
     */
    public static long seedOf(long experimentSeed, int index, int kind) {
        long z = experimentSeed + 0x9E3779B97F4A7C15L * (index + 1L) + 0xD1B54A32D192ED03L * (kind + 1L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        final int seed = (int) (z ^ (z >>> 32));
        return (seed == 0) ? 1 : seed;
    }
}

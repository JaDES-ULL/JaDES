package simkit.random;

/**
 * Generates random variates from a Poisson distribution of mean {@code lambda}.
 *
 * <p>Parameters: {@code lambda} (double, &ge; 0)</p>
 *
 * <p>Each value is obtained by inversion: the smallest k such that P(X &le; k) &ge; u, for a uniform u, so that it uses a single random
 * number (as the Excel formula of the decision trees). The probabilities are computed from e<sup>-lambda</sup>, which loses precision
 * for large means: a mean above {@value #MAX_PART} is split into parts of at most {@value #MAX_PART}, and the value is the sum of a
 * Poisson value for each part, one random number per part.</p>
 *
 * @author JaDES Team
 */
public class PoissonVariate extends RandomVariateBase implements DiscreteRandomVariate {
    /** The largest mean generated with a single random number */
    static final double MAX_PART = 500.0;

    private double lambda = 1.0;

    public PoissonVariate() {}

    @Override
    public int generateInt() {
        int value = 0;
        double remaining = lambda;
        while (remaining > MAX_PART) {
            value += invert(rng.draw(), MAX_PART);
            remaining -= MAX_PART;
        }
        return value + invert(rng.draw(), remaining);
    }

    /**
     * Returns the smallest k such that P(X &le; k) &ge; u, for X Poisson of mean {@code mean}
     * @param u A uniform value in [0, 1)
     * @param mean The mean, in [0, {@value #MAX_PART}]
     * @return The quantile u of the Poisson distribution
     */
    static int invert(double u, double mean) {
        double probability = Math.exp(-mean);
        double cumulative = probability;
        int k = 0;
        // The cumulative probability may stay slightly below a u close to 1 because of rounding: the probabilities of further values are
        // then 0, and the search stops
        while (cumulative < u && probability > 0.0) {
            k++;
            probability *= mean / k;
            cumulative += probability;
        }
        return k;
    }

    @Override
    public double generate() {
        return generateInt();
    }

    @Override
    public void setParameters(Object... params) {
        if (params == null || params.length < 1) {
            throw new IllegalArgumentException("PoissonVariate requires 1 parameter (lambda), received 0");
        }
        setLambda(((Number) params[0]).doubleValue());
    }

    @Override
    public Object[] getParameters() {
        return new Object[]{lambda};
    }

    public void setLambda(double lambda) {
        if (!(lambda >= 0.0) || Double.isInfinite(lambda)) {
            throw new IllegalArgumentException("lambda must be finite and >= 0, got " + lambda);
        }
        this.lambda = lambda;
    }

    public double getLambda() { return lambda; }

    @Override
    public String toString() {
        return "Poisson(" + lambda + ")";
    }
}

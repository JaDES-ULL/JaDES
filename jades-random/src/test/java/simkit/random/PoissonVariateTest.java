package simkit.random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PoissonVariateTest {

    @Test
    void shouldInvertTheCumulativeProbability() {
        // Poisson(0.5): P(X <= 0) = 0.6065, P(X <= 1) = 0.9098, P(X <= 2) = 0.9856, P(X <= 3) = 0.99825, P(X <= 4) = 0.99986
        assertEquals(0, PoissonVariate.invert(0.0, 0.5));
        assertEquals(0, PoissonVariate.invert(0.6, 0.5));
        assertEquals(1, PoissonVariate.invert(0.61, 0.5));
        assertEquals(2, PoissonVariate.invert(0.95, 0.5));
        assertEquals(4, PoissonVariate.invert(0.999, 0.5));
        // A mean of 0 always gives 0
        assertEquals(0, PoissonVariate.invert(0.999, 0.0));
    }

    @Test
    void shouldHaveTheMeanAndVarianceOfThePoissonDistribution() {
        for (double lambda : new double[] {0.5, 3.0, 20.0, 1234.5}) {
            final PoissonVariate variate = new PoissonVariate();
            final RandomNumber rng = new MersenneTwister();
            rng.setSeed(12345L);
            variate.setRandomNumber(rng);
            variate.setLambda(lambda);
            final int n = 100_000;
            double sum = 0.0;
            double sumOfSquares = 0.0;
            for (int i = 0; i < n; i++) {
                final int value = variate.generateInt();
                sum += value;
                sumOfSquares += (double) value * value;
            }
            final double mean = sum / n;
            final double variance = sumOfSquares / n - mean * mean;
            // About 5 standard errors of the mean and of the variance
            assertEquals(lambda, mean, 5 * Math.sqrt(lambda / n), "Mean of Poisson(" + lambda + ")");
            assertEquals(lambda, variance, 5 * Math.sqrt((lambda + 2 * lambda * lambda) / n), "Variance of Poisson(" + lambda + ")");
        }
    }

    @Test
    void shouldBeCreatedByTheFactory() {
        final RandomVariate variate = RandomVariateFactory.getInstance("PoissonVariate", 4.0);
        assertInstanceOf(PoissonVariate.class, variate);
        assertEquals(4.0, ((PoissonVariate) variate).getLambda());
        assertEquals("Poisson(4.0)", variate.toString());
    }

    @Test
    void shouldRejectInvalidMeans() {
        final PoissonVariate variate = new PoissonVariate();
        assertThrows(IllegalArgumentException.class, () -> variate.setLambda(-1.0));
        assertThrows(IllegalArgumentException.class, () -> variate.setLambda(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> variate.setLambda(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> variate.setParameters());
    }
}

package es.ull.simulation.hta.outcomes;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.params.Discount;

/**
 * One-time costs and QALYs of a patient that a {@link es.ull.simulation.hta.PatientProcess} values on its own, e.g., when their value depends on
 * what happens after the moment they apply (the outcomes of the strategies that treat an episode). The values are already discounted to the moment
 * when each payoff applies, so the listeners add them as they are.
 */
public interface OneTimePayoff {
	/** No payoffs */
	OneTimePayoff NONE = new OneTimePayoff() {
		@Override
		public double getCost(Patient pat, Discount discountRate) {
			return 0.0;
		}

		@Override
		public double getQALYs(Patient pat, Discount discountRate) {
			return 0.0;
		}
	};

	/**
	 * Returns the discounted cost
	 * @param pat The patient
	 * @param discountRate The discount rate of the costs
	 * @return the discounted cost
	 */
	double getCost(Patient pat, Discount discountRate);

	/**
	 * Returns the discounted QALYs (negative for a loss)
	 * @param pat The patient
	 * @param discountRate The discount rate of the effects
	 * @return the discounted QALYs
	 */
	double getQALYs(Patient pat, Discount discountRate);
}

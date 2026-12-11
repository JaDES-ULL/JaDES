package es.ull.simulation.condition;

import simkit.random.RandomVariateFactory;

/**
 * Defines a {@link AbstractCondition} which is satisfied according to a specified percentage
 * of success.
 * @author Yeray Callero
 *
 */
public final class PercentageCondition<E> extends AbstractCondition<E> {
	/** Probability of success */
	final private double percentage;
	
	/**
	 * Creates a new PercentageCondition.
	 * @param percentage Percentage of success
	 */
	public PercentageCondition (double percentage) {
		this.percentage = percentage / 100;
	}
	
	/**
	 * Draws a random number in [0, 1) from the default random number generator, so that the result depends on the seed of the experiment. If that number is
	 * If that number is lower than the probability of success, returns {@code true}.
	 * @param fe Element used to check the condition (useless in this case).
	 * @return {@code true} if success, {@code false} otherwise 
	 */
	public boolean check(E fe) {
		double randomProb = RandomVariateFactory.getDefaultRandomNumber().draw();
		if (randomProb < percentage)
			return true;
		return false;
	}

}

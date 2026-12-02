package es.ull.simulation.hta.progression;

/**
 * The state of a pathway of a patient when the progression is scheduled by cumulative hazard (see {@link Disease#usesCumulativeHazard()}). Each
 * attempt of the pathway has a threshold E = -ln(u), with u a common random number of the patient for the pathway and the attempt (so it is the
 * same in every arm of the experiment, and independent among pathways and attempts). While the pathway applies, its hazard accumulates; the
 * event happens when the accumulated hazard reaches the threshold: at t + (E - H) / hazard, if the hazard is constant from t on. When the
 * pathway happens, a new attempt starts (e.g., the next episode of an acute manifestation).
 * <p>
 * The pathways whose time is not based on a hazard keep the time drawn for the attempt while they apply.
 * </p>
 * @author Iván Castilla Rodríguez
 */
public final class CumulativeHazard {
	/** The number of the current attempt (0 for the first one) */
	private int attempt;
	/** The threshold of the current attempt */
	private double threshold;
	/** The hazard accumulated since the start of the attempt */
	private double accumulated;
	/** The moment (in simulation units) of the last update of the accumulated hazard */
	private long lastTs;
	/** The hazard (events per year) since the last update */
	private double hazard;
	/** The time of the event drawn for the attempt, for the pathways whose time is not based on a hazard; null if it has not been drawn */
	private Long fixedTime;

	/**
	 * Creates the state of the first attempt of a pathway
	 * @param threshold The threshold of the first attempt
	 * @param ts The current moment, in simulation units
	 */
	public CumulativeHazard(double threshold, long ts) {
		this.attempt = 0;
		this.threshold = threshold;
		this.accumulated = 0.0;
		this.lastTs = ts;
		this.hazard = 0.0;
		this.fixedTime = null;
	}

	/**
	 * Accumulates the hazard since the last update, with the hazard that applied since then
	 * @param ts The current moment, in simulation units
	 * @param unitsPerYear The number of simulation units in a year
	 */
	public void accumulate(long ts, double unitsPerYear) {
		accumulated += hazard * (ts - lastTs) / unitsPerYear;
		lastTs = ts;
	}

	/**
	 * Sets the hazard from now on and returns the moment of the event if it stays constant
	 * @param hazard The hazard (events per year) from now on
	 * @param unitsPerYear The number of simulation units in a year
	 * @return The moment of the event (in simulation units), or Long.MAX_VALUE if the hazard is 0
	 */
	public long schedule(double hazard, double unitsPerYear) {
		this.hazard = hazard;
		if (hazard <= 0.0) {
			return Long.MAX_VALUE;
		}
		final double remaining = Math.max(0.0, threshold - accumulated) / hazard;
		final double ts = lastTs + remaining * unitsPerYear;
		return (ts >= Long.MAX_VALUE) ? Long.MAX_VALUE : Math.round(ts);
	}

	/**
	 * Starts a new attempt, after the pathway happened
	 * @param threshold The threshold of the new attempt
	 * @param ts The current moment, in simulation units
	 */
	public void restart(double threshold, long ts) {
		attempt++;
		this.threshold = threshold;
		this.accumulated = 0.0;
		this.lastTs = ts;
		this.fixedTime = null;
	}

	/**
	 * Returns the number of the current attempt
	 * @return the number of the current attempt (0 for the first one)
	 */
	public int getAttempt() {
		return attempt;
	}

	/**
	 * Returns the hazard accumulated since the start of the attempt, at the last update
	 * @return the hazard accumulated since the start of the attempt
	 */
	public double getAccumulated() {
		return accumulated;
	}

	/**
	 * Returns the time of the event drawn for the attempt, for the pathways whose time is not based on a hazard
	 * @return the time of the event drawn for the attempt, or null if it has not been drawn
	 */
	public Long getFixedTime() {
		return fixedTime;
	}

	/**
	 * Sets the time of the event drawn for the attempt, for the pathways whose time is not based on a hazard
	 * @param fixedTime the time of the event drawn for the attempt
	 */
	public void setFixedTime(long fixedTime) {
		this.fixedTime = fixedTime;
	}
}

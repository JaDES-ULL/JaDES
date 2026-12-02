package es.ull.simulation.hta.progression.calculator;

import es.ull.simulation.hta.Patient;

/**
 * A calculator of the time to an event that happens with a hazard (an annual rate), which may change during the simulation. A disease that
 * schedules its progression by cumulative hazard (see {@link es.ull.simulation.hta.progression.Disease#usesCumulativeHazard()}) asks for the
 * hazard instead of a time: the event happens when the hazard accumulated since the start of the attempt reaches a threshold drawn for the
 * attempt (see {@link es.ull.simulation.hta.progression.CumulativeHazard}). This is exact for hazards that are constant between recalculations,
 * whether they increase or decrease.
 * @author Iván Castilla Rodríguez
 */
public interface HazardBasedTimeToEventCalculator extends TimeToEventCalculator {
	/**
	 * Returns the current hazard (events per year) for a patient
	 * @param pat A patient
	 * @return the current hazard (events per year) for the patient; 0 if the event cannot happen
	 */
	double getHazard(Patient pat);

	/**
	 * Returns the age from which the hazard applies
	 * @param pat A patient
	 * @return the age from which the hazard applies (negative infinity if it applies from the start)
	 */
	default double getOnsetAge(Patient pat) {
		return Double.NEGATIVE_INFINITY;
	}

	/**
	 * Returns the age until which the hazard applies
	 * @param pat A patient
	 * @return the age until which the hazard applies (positive infinity if it applies until death)
	 */
	default double getEndAge(Patient pat) {
		return Double.POSITIVE_INFINITY;
	}
}

package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;
import es.ull.simulation.model.TimeUnit;

/**
 * The time to a pathway that happens after a time in its origin (hasDuration, phase 8.3 of docs/archive/osdi-1.4-transitions-plan.md): the duration
 * minus the time since the patient entered the origin. It is deterministic, so it is not based on a hazard: the scheduling by cumulative hazard
 * keeps the time drawn while the pathway applies, and draws it again when the patient enters the origin again.
 * @author Iván Castilla Rodríguez
 */
public class DurationTimeToEventCalculator implements TimeToEventCalculator {
	private final DiseaseProgression origin;
	private final String duration;

	/**
	 * Creates the time to a pathway that happens after a time in its origin
	 * @param origin The origin of the pathway
	 * @param duration The name of the parameter of the duration, in years
	 */
	public DurationTimeToEventCalculator(DiseaseProgression origin, String duration) {
		this.origin = origin;
		this.duration = duration;
	}

	@Override
	public TimeUnit getTimeUnit() {
		return TimeUnit.YEAR;
	}

	@Override
	public double getTimeToEvent(Patient pat) {
		final double unitsPerYear = pat.getSimulation().getTimeUnit().getConversionFactor(TimeUnit.YEAR);
		final long entered = pat.getTimeToDiseaseProgression(origin);
		final double elapsed = (entered == Long.MAX_VALUE) ? 0.0 : (pat.getTs() - entered) / unitsPerYear;
		return Math.max(0.0, origin.getModel().getParameterValue(duration, pat) - elapsed);
	}
}

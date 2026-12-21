package es.ull.simulation.hta.progression;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

/**
 * A transition out of a progression without a new one (an ExitTransition of OSDi, phase 8.3 of docs/archive/osdi-1.4-transitions-plan.md): when it
 * happens, its origin and the progressions it ends leave the state of the patient. It is only scheduled by diseases that schedule their
 * progression by cumulative hazard (see {@link Disease#usesCumulativeHazard()}).
 * @author Iván Castilla Rodríguez
 */
public class DiseaseProgressionExit extends DiseaseProgressionPathway {

	/**
	 * Creates a transition out of a progression
	 * @param model The model
	 * @param name The name of the transition
	 * @param description The description of the transition
	 * @param origin The progression that the transition ends
	 * @param tteCalculator The calculator of the time to the transition
	 * @param condition The condition of the transition
	 */
	public DiseaseProgressionExit(HTAModel model, String name, String description, DiseaseProgression origin, TimeToEventCalculator tteCalculator,
		AbstractCondition<ConditionInformation> condition) {
		super(model, name, description, origin, tteCalculator, condition, false);
		addEndedProgression(origin);
		origin.getDisease().addExit(this);
		this.death = false;
	}

	/** True if the transition is a death transition: the patient dies when it happens */
	private final boolean death;
	/** The one-time payoffs that apply when the patient dies from the transition */
	private OneTimePayoff deathPayoff = OneTimePayoff.NONE;

	/**
	 * Creates a death transition of a disease (a DeathTransition of OSDi, phase 8.5): the patient dies when it happens
	 * @param model The model
	 * @param name The name of the transition
	 * @param description The description of the transition
	 * @param disease The disease
	 * @param tteCalculator The calculator of the time to the transition
	 * @param condition The condition of the transition
	 */
	public DiseaseProgressionExit(HTAModel model, String name, String description, Disease disease, TimeToEventCalculator tteCalculator,
		AbstractCondition<ConditionInformation> condition) {
		super(model, name, description, null, tteCalculator, condition, false);
		disease.addExit(this);
		this.death = true;
	}

	/**
	 * Returns true if the transition is a death transition: the patient dies when it happens
	 * @return true if the transition is a death transition
	 */
	public boolean isDeath() {
		return death;
	}

	/**
	 * Returns the one-time payoffs that apply when the patient dies from the transition
	 * @return the payoffs of the death ({@link OneTimePayoff#NONE} by default)
	 */
	public OneTimePayoff getDeathPayoff() {
		return deathPayoff;
	}

	/**
	 * Sets the one-time payoffs that apply when the patient dies from the transition, valued at that moment. Only for death transitions
	 * @param deathPayoff The payoffs of the death
	 */
	public void setDeathPayoff(OneTimePayoff deathPayoff) {
		if (!death) {
			throw new IllegalStateException("The transition " + name() + " is not a death transition.");
		}
		this.deathPayoff = deathPayoff;
	}

	/**
	 * Returns the progression that the transition ends
	 * @return the progression that the transition ends
	 */
	public DiseaseProgression getOrigin() {
		return getNextProgression();
	}
}

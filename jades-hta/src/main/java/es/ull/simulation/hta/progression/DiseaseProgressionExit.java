package es.ull.simulation.hta.progression;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

/**
 * A transition out of a progression without a new one (an ExitTransition of OSDi, phase 8.3 of docs/plan_OSDi_1.4_transiciones.md): when it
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
	}

	/**
	 * Returns the progression that the transition ends
	 * @return the progression that the transition ends
	 */
	public DiseaseProgression getOrigin() {
		return getNextProgression();
	}
}

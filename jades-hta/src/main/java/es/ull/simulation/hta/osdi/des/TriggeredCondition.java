package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of a pathway triggered by an event (isTriggeredBy) in a discrete event simulation model (phase 8.5 of
 * docs/archive/osdi-1.4-transitions-plan.md, decision C5): at the moment of each episode (or onset) of the element that triggers it, if the other
 * conditions of the pathway hold, it happens with its probability per event, which is decided with a common random number of the patient for the
 * pathway and the episode. The pathway happens at that moment (it has an infinite hazard). A destination that has already happened since that
 * episode does not happen again.
 * @author Iván Castilla Rodríguez
 */
public class TriggeredCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	private final String name;
	private final DiseaseProgression trigger;
	private final DiseaseProgression destination;
	private final String probability;
	private final CanonicalPathwayCondition conditions;

	/**
	 * Creates the condition of a triggered pathway
	 * @param name The name of the pathway
	 * @param trigger The element whose episodes (or onset) trigger the pathway
	 * @param destination The destination of the pathway, or null for a death transition
	 * @param probability The name of the parameter of the probability per event
	 * @param conditions The other conditions of the pathway
	 */
	public TriggeredCondition(String name, DiseaseProgression trigger, DiseaseProgression destination, String probability, CanonicalPathwayCondition conditions) {
		this.name = name;
		this.trigger = trigger;
		this.destination = destination;
		this.probability = probability;
		this.conditions = conditions;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		final Patient pat = info.getPatient();
		final int episodes = pat.getNDiseaseProgressions(trigger);
		if (episodes == 0 || pat.getTimeToDiseaseProgression(trigger) != pat.getTs()) {
			return false;
		}
		if (destination != null && pat.getNDiseaseProgressions(destination) > 0 && pat.getTimeToDiseaseProgression(destination) >= pat.getTs()) {
			return false;
		}
		if (!conditions.check(info)) {
			return false;
		}
		return pat.getRandomNumber("TRIGGER_" + name + "_" + episodes) < trigger.getModel().getParameterValue(probability, pat);
	}
}

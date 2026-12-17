package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of the death caused by an instant death effect of an intervention whose target is not an acute manifestation, in a discrete event
 * simulation model (P-19): the patients of the arm of the intervention die with the probability of the effect when the intervention is applied,
 * i.e., at the start of the simulation, at the same moment as the one-time payoffs of the intervention. The death is decided with a common random
 * number of the patient for the effect. With an acute target, the death happens with each episode of the target instead (see {@link TriggeredCondition}).
 * @author Iván Castilla Rodríguez
 */
public class InterventionDeathCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	private final String name;
	private final Intervention intervention;
	private final String probability;

	/**
	 * Creates the condition of the death caused by an instant death effect of an intervention
	 * @param name The name of the effect
	 * @param intervention The intervention
	 * @param probability The name of the parameter of the probability of death
	 */
	public InterventionDeathCondition(String name, Intervention intervention, String probability) {
		this.name = name;
		this.intervention = intervention;
		this.probability = probability;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		final Patient pat = info.getPatient();
		if (!intervention.equals(pat.getIntervention()) || pat.getTs() != pat.getStartTs()) {
			return false;
		}
		// The effects of a screening intervention only apply to its true positives (P-22)
		if (intervention instanceof OSDiIntervention osdiIntervention && !osdiIntervention.appliesEffectsTo(pat)) {
			return false;
		}
		return pat.getRandomNumber("INTERVENTION_DEATH_" + name) < intervention.getModel().getParameterValue(probability, pat);
	}
}

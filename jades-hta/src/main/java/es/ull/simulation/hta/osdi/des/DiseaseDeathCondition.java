package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of the death caused by an instant death effect of the disease, in a discrete event simulation model (P-77): the patients with
 * the disease die with the probability of the effect at time 0, when they enter the simulation with the disease, as in decision trees. The
 * death is decided with a common random number of the patient for the effect, so it is the same in every arm.
 */
public class DiseaseDeathCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	private final String name;
	private final Disease disease;
	private final String probability;

	/**
	 * Creates the condition of the death caused by an instant death effect of the disease
	 * @param name The name of the effect
	 * @param disease The disease
	 * @param probability The name of the parameter of the probability of death
	 */
	public DiseaseDeathCondition(String name, Disease disease, String probability) {
		this.name = name;
		this.disease = disease;
		this.probability = probability;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		final Patient pat = info.getPatient();
		if (!disease.equals(pat.getDisease()) || pat.getTs() != pat.getStartTs()) {
			return false;
		}
		return pat.getRandomNumber("DISEASE_DEATH_" + name) < disease.getModel().getParameterValue(probability, pat);
	}
}

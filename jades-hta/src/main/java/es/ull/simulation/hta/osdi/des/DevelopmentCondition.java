package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of a pathway towards a development with a risk in a discrete event simulation model (OSDi-A22). A development is a form of
 * presentation of the disease, without temporal component: its risk is the proportion of the individuals of its context that present it. The
 * pathway happens as soon as its conditions hold (the context, i.e., the disease or the parent development, and the other developments it
 * depends on), if the patient presents the development, which is decided once with a common random number of the patient for the pathway, so
 * that it is the same in every arm of the experiment. A development appears once for each patient. The initial proportion of a sub-development is
 * also such a pathway, whose condition is the presence of any of its parents (P-73).
 * @author Iván Castilla Rodríguez
 */
public class DevelopmentCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	private final String name;
	private final DiseaseProgression development;
	private final String proportion;
	private final AbstractCondition<DiseaseProgressionPathway.ConditionInformation> conditions;

	/**
	 * Creates the condition of a pathway towards a development
	 * @param name The name of the pathway
	 * @param development The development
	 * @param proportion The name of the parameter of the proportion of the context that presents the development
	 * @param conditions The other conditions of the pathway
	 */
	public DevelopmentCondition(String name, DiseaseProgression development, String proportion, AbstractCondition<DiseaseProgressionPathway.ConditionInformation> conditions) {
		this.name = name;
		this.development = development;
		this.proportion = proportion;
		this.conditions = conditions;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		final Patient pat = info.getPatient();
		if (pat.getNDiseaseProgressions(development) > 0 || !conditions.check(info)) {
			return false;
		}
		return pat.getRandomNumber("DEVELOPMENT_" + name) < development.getModel().getParameterValue(proportion, pat);
	}
}

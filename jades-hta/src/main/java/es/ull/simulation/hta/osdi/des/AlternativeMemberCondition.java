package es.ull.simulation.hta.osdi.des;

import java.util.List;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of the pathway towards a member of an alternative combination rule in a discrete event simulation model (phase 8.4 of
 * docs/archive/osdi-1.4-transitions-plan.md): the member appears as soon as the patient is in the context of the rule (its parent, or the disease) if
 * it is the member chosen for the patient. The choice follows the proportions of the members within the rule (hasProportionWithinGroup); the
 * member without proportion, or the null progression, takes the rest. It uses a common random number of the patient for the rule, so the choice
 * is the same in every arm of the experiment. A member appears once for each patient.
 * @author Iván Castilla Rodríguez
 */
public class AlternativeMemberCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	/**
	 * The members of an alternative combination rule and how one of them is chosen
	 * @param rule The name of the rule
	 * @param members The members of the rule
	 * @param proportions The names of the parameters of the proportions of the members, or null for the member that takes the rest
	 */
	public record Choice(String rule, List<DiseaseProgression> members, List<String> proportions) {

		/**
		 * Returns the member chosen for a patient, or null if the patient has none (the null progression)
		 * @param pat A patient
		 * @return the member chosen for the patient, or null
		 */
		public DiseaseProgression choose(Patient pat) {
			final double rnd = pat.getRandomNumber("ALTERNATIVE_" + rule);
			double cumulative = 0.0;
			DiseaseProgression rest = null;
			for (int i = 0; i < members.size(); i++) {
				if (proportions.get(i) == null) {
					rest = members.get(i);
					continue;
				}
				cumulative += members.get(i).getModel().getParameterValue(proportions.get(i), pat);
				if (rnd < cumulative) {
					return members.get(i);
				}
			}
			return rest;
		}
	}

	private final DiseaseProgression context;
	private final DiseaseProgression member;
	private final Choice choice;

	/**
	 * Creates the condition of the pathway towards a member of an alternative combination rule
	 * @param context The parent of the members, or null if their context is the disease
	 * @param member The member
	 * @param choice How the member of the rule is chosen
	 */
	public AlternativeMemberCondition(DiseaseProgression context, DiseaseProgression member, Choice choice) {
		this.context = context;
		this.member = member;
		this.choice = choice;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		final Patient pat = info.getPatient();
		return (context == null || pat.getState().contains(context)) && pat.getNDiseaseProgressions(member) == 0 && member.equals(choice.choose(pat));
	}
}

package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * The condition of a canonical pathway of OSDi in a discrete event simulation model (phase 8.1 of docs/archive/osdi-1.4-transitions-plan.md). All the
 * conditions must hold at the same time:
 * <ul>
 * <li>the progressions it requires (requires, hasOrigin) are in the state of the patient;</li>
 * <li>the patient has had the progressions whose history it requires (requiresHistoryOf, or the acute manifestation that triggers it);</li>
 * <li>the progressions whose absence it requires (requiresAbsenceOf) are not in the state of the patient;</li>
 * <li>the patient has never had the progressions whose lack of history it requires (requiresNoHistoryOf);</li>
 * <li>the patient receives every intervention it requires (logical AND, decision C1);</li>
 * <li>no pathway that overrides it applies (overridesPathway, decision C3).</li>
 * </ul>
 * @author Iván Castilla Rodríguez
 */
public class CanonicalPathwayCondition extends AbstractCondition<DiseaseProgressionPathway.ConditionInformation> {
	private final OSDiDESModel model;
	private final Set<DiseaseProgression> presences;
	private final Set<DiseaseProgression> histories;
	private final Set<DiseaseProgression> absences;
	private final Set<DiseaseProgression> noHistories;
	private final Set<String> interventions;
	/**
	 * The own conditions of the pathways that override this one, which are set once all the pathways have been created. They are the canonical
	 * conditions, not those of the pathways, which may wrap them (e.g., a development or a triggered pathway, whose condition also draws a random number)
	 */
	private final List<CanonicalPathwayCondition> overriders = new ArrayList<>();

	/**
	 * Creates the condition of a canonical pathway
	 * @param model The model
	 * @param presences The progressions that must be in the state of the patient
	 * @param histories The progressions that the patient must have had
	 * @param absences The progressions that must not be in the state of the patient
	 * @param noHistories The progressions that the patient must never have had
	 * @param interventions The names of the interventions that the patient must receive
	 */
	public CanonicalPathwayCondition(OSDiDESModel model, Set<DiseaseProgression> presences, Set<DiseaseProgression> histories, Set<DiseaseProgression> absences,
		Set<DiseaseProgression> noHistories, Set<String> interventions) {
		this.model = model;
		this.presences = presences;
		this.histories = histories;
		this.absences = absences;
		this.noHistories = noHistories;
		this.interventions = interventions;
	}

	/**
	 * Adds the own conditions of a pathway that overrides this one: while they hold, this pathway does not apply
	 * @param overrider The own conditions of a pathway that overrides this one
	 */
	public void addOverrider(CanonicalPathwayCondition overrider) {
		overriders.add(overrider);
	}

	/**
	 * Returns true if the own conditions of the pathway hold, without taking into account the pathways that override it
	 * @param pat A patient
	 * @return true if the own conditions of the pathway hold
	 */
	boolean ownConditionsHold(Patient pat) {
		for (DiseaseProgression progression : presences) {
			if (!pat.getState().contains(progression)) {
				return false;
			}
		}
		for (DiseaseProgression progression : histories) {
			if (pat.getNDiseaseProgressions(progression) == 0) {
				return false;
			}
		}
		for (DiseaseProgression progression : absences) {
			if (pat.getState().contains(progression)) {
				return false;
			}
		}
		for (DiseaseProgression progression : noHistories) {
			if (pat.getNDiseaseProgressions(progression) > 0) {
				return false;
			}
		}
		for (String intervention : interventions) {
			if (!pat.getIntervention().equals(model.getIntervention(intervention))) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean check(DiseaseProgressionPathway.ConditionInformation info) {
		if (!ownConditionsHold(info.getPatient())) {
			return false;
		}
		for (CanonicalPathwayCondition overrider : overriders) {
			if (overrider.ownConditionsHold(info.getPatient())) {
				return false;
			}
		}
		return true;
	}
}

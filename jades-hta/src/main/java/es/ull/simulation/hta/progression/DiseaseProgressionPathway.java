/**
 * 
 */
package es.ull.simulation.hta.progression;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.condition.TrueCondition;
import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.HTAModelComponent;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

/**
 * A "pathway" to a manifestation. Pathways consists of a {@link AbstractCondition condition} that must be met by the patient and a way of computing the 
 * @link {@link TimeToEventParameter time to the event}. 
 * @author Iván Castilla Rodríguez
 */
public class DiseaseProgressionPathway extends HTAModelComponent {
	/** Resulting manifestation */
	private final DiseaseProgression nextProgression;
	/** AbstractCondition that must be met progress to a manifestation */
	private final AbstractCondition<ConditionInformation> condition;
	/** Calculator of the time to event if the condition is met */
	private final TimeToEventCalculator tteCalculator;

	/**
	 * Creates a new pathway to a manifestation
	 * @param secParams Repository for common parameters
	 * @param nextProgression Resulting progression of the disease
	 * @param tteCalculator A way of computing the time that will take the patient to progress in case the condition is met 
	 * @param condition A condition that the patient must met before he/she can progress to the manifestation
	 */
	public DiseaseProgressionPathway(HTAModel model, String name, String description, DiseaseProgression nextProgression, TimeToEventCalculator tteCalculator, AbstractCondition<ConditionInformation> condition) {
		this(model, name, description, nextProgression, tteCalculator, condition, true);
	}

	/**
	 * Creates a pathway, which is registered as a pathway towards its next progression only if required (an exit is not, see
	 * {@link DiseaseProgressionExit})
	 */
	protected DiseaseProgressionPathway(HTAModel model, String name, String description, DiseaseProgression nextProgression, TimeToEventCalculator tteCalculator,
		AbstractCondition<ConditionInformation> condition, boolean register) {
		super(model, name, description);
		this.nextProgression = nextProgression;
		this.condition = condition;
		this.tteCalculator = tteCalculator;
		if (register) {
			nextProgression.addPathway(this);
		}
		registerUsedParameter(StandardParameter.TIME_TO_EVENT);
	}

	/** The progressions that leave the state of the patient when this pathway happens (e.g., its origin) */
	private final java.util.TreeSet<DiseaseProgression> endedProgressions = new java.util.TreeSet<>();

	/**
	 * Returns the progressions that leave the state of the patient when this pathway happens: its origin and the progressions it ends (phase 8.3
	 * of docs/archive/osdi-1.4-transitions-plan.md). Only used by diseases that schedule their progression by cumulative hazard
	 * @return the progressions that leave the state of the patient when this pathway happens
	 */
	public java.util.TreeSet<DiseaseProgression> getEndedProgressions() {
		return endedProgressions;
	}

	/**
	 * Adds a progression that leaves the state of the patient when this pathway happens
	 * @param progression A progression
	 */
	public void addEndedProgression(DiseaseProgression progression) {
		endedProgressions.add(progression);
	}

	/**
	 * Creates a new pathway to a manifestation with no previous condition, i.e., this pathway is always suitable independently of the patient's state.
	 * @param secParams Repository for common parameters
	 * @param nextProgression Resulting progression of the disease
	 * @param tteCalculator A way of computing the time that will take the patient to progress in case the condition is met 
	 */
	public DiseaseProgressionPathway(HTAModel model, String name, String description, DiseaseProgression nextProgression, TimeToEventCalculator tteCalculator) {
		this(model, name, description, nextProgression, tteCalculator, new TrueCondition<ConditionInformation>());
	}
	
	
	/**
	 * Returns the time to event for a patient if he/she meets certain condition
	 * @param pat A patient
	 * @param limit The upper limit for the occurrence of the event. If the computed time to event is higher or equal 
	 * than the limit, returns Long.MAX_VALUE
	 * @return The time to event for the patient; Long.MAX_VALUE if the event will never happen.
	 */
	public long getTimeToEvent(Patient pat, long limit) {
		if (condition.check(new ConditionInformation(pat, nextProgression))) {
			final double time = tteCalculator.getTimeToEvent(pat);
			if(Double.isNaN(time))
				return Long.MAX_VALUE;
			final long ts = pat.getSimulation().getTimeUnit().convert(time, tteCalculator.getTimeUnit());
			return (ts >= limit) ? Long.MAX_VALUE : pat.getTs() + ts;
		}
		return Long.MAX_VALUE;
	}

	/**
	 * Returns the condition that a patient must meet to be able to progress 
	 * @return The condition that a patient must meet to be able to progress
	 */
	public AbstractCondition<ConditionInformation> getCondition() {
		return condition;
	}

	/**
	 * Returns the calculator of the time to the event of this pathway
	 * @return the calculator of the time to the event of this pathway
	 */
	public TimeToEventCalculator getTimeToEventCalculator() {
		return tteCalculator;
	}

	/**
	 * Returns true if the condition of this pathway holds for a patient
	 * @param pat A patient
	 * @return true if the condition of this pathway holds for the patient
	 */
	public boolean applies(Patient pat) {
		return condition.check(new ConditionInformation(pat, nextProgression));
	}


	/**
	 * @return the resulting disease progression
	 */
	public DiseaseProgression getNextProgression() {
		return nextProgression;
	}
	
	public static class ConditionInformation {
		final private Patient patient;
		final private DiseaseProgression progression;
		/**
		 * @param patient
		 * @param progression
		 */
		public ConditionInformation(Patient patient, DiseaseProgression progression) {
			super();
			this.patient = patient;
			this.progression = progression;
		}
		/**
		 * @return the patient
		 */
		public Patient getPatient() {
			return patient;
		}
		/**
		 * @return the progression
		 */
		public DiseaseProgression getProgression() {
			return progression;
		}
	}
}

package es.ull.simulation.hta;

import java.util.Collection;
import java.util.List;

import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * A process that a model attaches to each patient (see {@link HTAModel#createPatientProcess(Patient)}), e.g., the courses of the strategies that
 * treat the health conditions of the patient in an OSDi model. The patient informs it of its main changes, and it may schedule its own events,
 * change the state of the patient (see {@link Patient#endProgressions(Collection)} and {@link Patient#cure()}), and add payoffs: annual ones,
 * which the listeners add to those of the disease and the intervention, and one-time ones (see {@link Patient#addPayoff(OneTimePayoff)}).
 */
public interface PatientProcess {
	/** A process that does nothing, for the models that do not attach any process to their patients */
	PatientProcess NONE = new PatientProcess() {};

	/**
	 * Informs that the patient starts the simulation, once its initial state is assigned
	 * @param pat The patient
	 */
	default void patientStarted(Patient pat) {
	}

	/**
	 * Informs that a progression starts (a chronic one enters the state of the patient; an acute one has an episode)
	 * @param pat The patient
	 * @param progression The progression
	 */
	default void progressionStarted(Patient pat, DiseaseProgression progression) {
	}

	/**
	 * Informs that a chronic progression leaves the state of the patient
	 * @param pat The patient
	 * @param progression The progression
	 */
	default void progressionEnded(Patient pat, DiseaseProgression progression) {
	}

	/**
	 * Informs that the patient is about to die, before the death is notified
	 * @param pat The patient
	 */
	default void beforeDeath(Patient pat) {
	}

	/**
	 * Returns the one-time payoffs that are still pending of valuation when the simulation ends, which the listeners add to the patient
	 * @param pat The patient
	 * @return the one-time payoffs still pending of valuation
	 */
	default Collection<OneTimePayoff> getPendingPayoffs(Patient pat) {
		return List.of();
	}

	/**
	 * Returns the annual cost of the process within a period
	 * @param pat The patient
	 * @param initYear Start of the period, in years
	 * @param endYear End of the period, in years
	 * @param discountRate The discount rate
	 * @return the annual cost of the process within the period
	 */
	default double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return 0.0;
	}

	/**
	 * Returns the current annual disutility of the process
	 * @param pat The patient
	 * @return the current annual disutility of the process
	 */
	default double getAnnualDisutility(Patient pat) {
		return 0.0;
	}
}

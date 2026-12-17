package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.PatientProcess;
import es.ull.simulation.hta.outcomes.ActiveItemsCombiner;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Several processes of a patient, which receive every notification in order and add their payoffs (e.g., the detection of the disease and the
 * courses of the strategies, see {@link OSDiDESModel#createPatientProcess(Patient)})
 * @param processes The processes, in the order in which they are notified
 */
record CompositePatientProcess(List<PatientProcess> processes) implements PatientProcess {

	@Override
	public void patientStarted(Patient pat) {
		processes.forEach(process -> process.patientStarted(pat));
	}

	@Override
	public void progressionStarted(Patient pat, DiseaseProgression progression) {
		processes.forEach(process -> process.progressionStarted(pat, progression));
	}

	@Override
	public void progressionEnded(Patient pat, DiseaseProgression progression) {
		processes.forEach(process -> process.progressionEnded(pat, progression));
	}

	@Override
	public void beforeDeath(Patient pat) {
		processes.forEach(process -> process.beforeDeath(pat));
	}

	@Override
	public Collection<OneTimePayoff> getPendingPayoffs(Patient pat) {
		final List<OneTimePayoff> pending = new ArrayList<>();
		processes.forEach(process -> pending.addAll(process.getPendingPayoffs(pat)));
		return pending;
	}

	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		double cost = 0.0;
		for (PatientProcess process : processes) {
			cost += process.getCostWithinPeriod(pat, initYear, endYear, discountRate);
		}
		return cost;
	}

	@Override
	public void addMortalityModifiers(Patient pat, ActiveItemsCombiner<String> increasedMortalityRates, ActiveItemsCombiner<String> lifeExpectancyReductions) {
		processes.forEach(process -> process.addMortalityModifiers(pat, increasedMortalityRates, lifeExpectancyReductions));
	}

	@Override
	public double getAnnualDisutility(Patient pat) {
		double disutility = 0.0;
		for (PatientProcess process : processes) {
			disutility += process.getAnnualDisutility(pat);
		}
		return disutility;
	}
}

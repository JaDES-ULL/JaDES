package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.DiseaseProgressionSimulation;
import es.ull.simulation.hta.Named;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.PatientProcess;
import es.ull.simulation.hta.info.PatientInfo;
import es.ull.simulation.hta.interventions.DetectionTestResult;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.model.TimeUnit;

/**
 * The detection of the disease of a patient of a newborn screening model (P-22, see {@link DESDetection}). When the patient starts the simulation, a
 * screening arm tests the patient through its chain of detection strategies (SCREEN, see {@link DESDetectionChain}): the patient pays each test
 * after the first one and the one-time payoffs of each explicit outcome, when reached; a true positive is diagnosed, and a false positive pays the
 * confirmation without being diagnosed. A diseased
 * patient that is not diagnosed then is diagnosed at time 0 if the disease has its own diagnosis strategy, or clinically, at the onset of a
 * manifestation that diagnoses the disease, otherwise. Each diagnosis is notified (DIAGNOSIS), so the core charges the own diagnosis costs of the
 * disease, and the process pays at once (PAYOFF) the one-time costs of the detection strategy and the one-time payoffs of the strategies of the
 * disease and of the developments in the state, which apply from the diagnosis. The strategies of a health condition with a course are paid by
 * the course instead, which starts at the diagnosis (see {@link OSDiPatientProcess#diagnosed()}). The annual costs of the detection strategies apply
 * from the detection.
 */
final class DESDetectionProcess implements PatientProcess {
	private final OSDiDESModel model;
	private final DESDetection detection;
	private final Patient pat;
	private final Intervention arm;
	/** Called when the patient is diagnosed, to start the courses of the strategies that apply from the diagnosis */
	private final Runnable onDiagnosis;
	/** The annual costs of the detections of the patient, from the moment of each detection */
	private final List<AnnualCosts> annual = new ArrayList<>();

	/**
	 * The annual costs of a detection, from its moment
	 */
	private record AnnualCosts(DESDetection.DetectionCosts costs, double from) {
	}

	/**
	 * The one-time payoffs of a diagnosis: the one-time costs of the detection strategy, and the one-time payoffs of the strategies of the disease and
	 * its developments that apply from the diagnosis
	 */
	private record DiagnosisPayoff(DESDetection.DetectionCosts costs, List<DESStrategyPayoffs.Payoffs> strategies, double time) implements OneTimePayoff {
		@Override
		public double getCost(Patient pat, Discount discountRate) {
			double cost = costs.getStartingCost(pat, time, discountRate);
			for (DESStrategyPayoffs.Payoffs payoffs : strategies) {
				cost += payoffs.getStartingCost(pat, time, discountRate);
			}
			return cost;
		}

		@Override
		public double getQALYs(Patient pat, Discount discountRate) {
			double qalys = 0.0;
			for (DESStrategyPayoffs.Payoffs payoffs : strategies) {
				qalys -= discountRate.applyPunctualDiscount(payoffs.getStartingDisutility(pat), time);
			}
			return qalys;
		}
	}

	/**
	 * Creates the detection process of a patient
	 * @param model The model, which is a newborn screening model
	 * @param pat The patient
	 * @param onDiagnosis Called when the patient is diagnosed, after paying the diagnosis
	 */
	DESDetectionProcess(OSDiDESModel model, Patient pat, Runnable onDiagnosis) {
		this.model = model;
		this.detection = model.getDetection();
		this.pat = pat;
		this.arm = pat.getIntervention();
		this.onDiagnosis = onDiagnosis;
	}

	private double now() {
		return model.simulationTimeToYears(TimeUnit.DAY.convert(pat.getTs(), pat.getSimulation().getTimeUnit()));
	}

	private boolean isDiseased() {
		return !model.HEALTHY.equals(pat.getDisease());
	}

	@Override
	public void patientStarted(Patient pat) {
		final DiseaseProgressionSimulation simul = pat.getSimulation();
		if (detection.isScreeningArm(arm)) {
			final DESDetectionChain.Path path = DESDetection.getPath(pat);
			simul.notifyInfo(new PatientInfo(simul, pat, PatientInfo.Type.SCREEN, path.result(), pat.getTs()));
			// The whole arm pays the first test with the screening intervention; the following tests, and the explicit outcomes, are paid when reached
			for (int i = 0; i < path.steps().size(); i++) {
				final DESDetectionChain.Step step = path.steps().get(i);
				final DESDetection.DetectionCosts costs = (i == 0) ? DESDetection.DetectionCosts.NONE : step.test().costs();
				final DESStrategyPayoffs.Payoffs outcome = step.result().payoffs();
				if (!DESDetection.DetectionCosts.NONE.equals(costs) || !DESStrategyPayoffs.Payoffs.NONE.equals(outcome)) {
					pay(costs, DESStrategyPayoffs.Payoffs.NONE.equals(outcome) ? List.of() : List.of(outcome));
				}
			}
			if (DetectionTestResult.TP.equals(path.result())) {
				diagnose(arm, path.confirmation().get().costs());
			}
			else if (DetectionTestResult.FP.equals(path.result())) {
				// A false positive pays the confirmation that discards the disease, but it is not diagnosed
				simul.notifyInfo(new PatientInfo(simul, pat, PatientInfo.Type.DIAGNOSIS, arm, pat.getTs()));
				pay(path.confirmation().get().costs(), List.of());
			}
		}
		final Optional<DESDetection.DetectionCosts> atStart = detection.getDiagnosisAtStart(arm);
		if (isDiseased() && !pat.isDiagnosed() && atStart.isPresent()) {
			diagnose(arm, atStart.get());
		}
		// The progressions that the patient presents at the start were notified before the process was created
		for (DiseaseProgression progression : new ArrayList<>(pat.getState())) {
			progressionStarted(pat, progression);
		}
	}

	/**
	 * Diagnoses the patient clinically at the onset of a manifestation whose strategies include a diagnosis strategy of the disease, with the
	 * probability of that strategy. Each onset of the manifestation has its own common random number.
	 */
	@Override
	public void progressionStarted(Patient pat, DiseaseProgression progression) {
		if (pat.isDiagnosed() || !isDiseased()) {
			return;
		}
		final Optional<DESDetection.ClinicalDiagnosis> clinical = detection.getClinicalDiagnosis(arm, progression);
		if (clinical.isPresent()) {
			final String key = "CLINICAL_DIAGNOSIS_" + progression.name() + "_" + pat.getNDiseaseProgressions(progression);
			if (pat.getRandomNumber(key) < clinical.get().getProbability(pat)) {
				diagnose(progression, clinical.get().costs());
			}
		}
	}

	/**
	 * Diagnoses the patient: notifies the diagnosis, pays the detection strategy and the one-time payoffs of the strategies of the disease and its
	 * developments in the state, which apply from now on (except those of a health condition with a course, which its course pays), and starts the
	 * courses
	 * @param cause The cause of the diagnosis: the intervention of the arm, or the manifestation that diagnoses the disease
	 * @param costs The costs of the detection strategy that diagnoses the disease
	 */
	private void diagnose(Named cause, DESDetection.DetectionCosts costs) {
		final DiseaseProgressionSimulation simul = pat.getSimulation();
		pat.setDiagnosed(true);
		simul.notifyInfo(new PatientInfo(simul, pat, PatientInfo.Type.DIAGNOSIS, cause, pat.getTs()));
		final DESStrategyPayoffs payoffs = model.getStrategyPayoffs();
		final List<DESStrategyPayoffs.Payoffs> strategies = new ArrayList<>();
		final IRI diseaseIRI = ((OSDiDisease) pat.getDisease()).getDiseaseWrapper().getIndividualIRI();
		if (!payoffs.defersOneTimePayoffs(arm, diseaseIRI)) {
			strategies.add(payoffs.get(arm, diseaseIRI));
		}
		for (DiseaseProgression progression : pat.getState()) {
			if (progression instanceof OSDiDiseaseProgression osdiProgression
					&& ClinicalProgressionType.DEVELOPMENT.equals(osdiProgression.getProgressionWrapper().getClinicalProgressionType())
					&& !payoffs.defersOneTimePayoffs(arm, osdiProgression.getProgressionWrapper().getIndividualIRI())) {
				strategies.add(payoffs.get(arm, osdiProgression.getProgressionWrapper().getIndividualIRI()));
			}
		}
		pay(costs, strategies);
		onDiagnosis.run();
		// The effects of the strategies that start now change the risks of the patient (P-40, OSDi-D16)
		if (payoffs.hasStrategyEffects()) {
			pat.recomputeProgression();
			pat.readjustDeath();
		}
	}

	/**
	 * Pays the one-time costs of a detection and some one-time payoffs of strategies now, and the annual costs of the detection from now on
	 */
	private void pay(DESDetection.DetectionCosts costs, List<DESStrategyPayoffs.Payoffs> strategies) {
		final DiseaseProgressionSimulation simul = pat.getSimulation();
		final double now = now();
		simul.notifyInfo(new PatientInfo(simul, pat, new DiagnosisPayoff(costs, List.copyOf(strategies), now), pat.getTs()));
		if (!costs.annualCosts().isEmpty()) {
			annual.add(new AnnualCosts(costs, now));
		}
	}

	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		double cost = 0.0;
		for (AnnualCosts item : annual) {
			final double start = Math.max(initYear, item.from());
			if (endYear > start) {
				cost += item.costs().getCostWithinPeriod(pat, start, endYear, discountRate);
			}
		}
		return cost;
	}
}

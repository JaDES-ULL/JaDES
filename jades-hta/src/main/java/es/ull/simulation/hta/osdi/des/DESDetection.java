package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.DetectionTestResult;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionType;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyReplacements;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * The detection of the disease in a newborn screening model of the discrete event simulation (P-22, OSDi-D15), with the semantics of newborn
 * screening decision trees (see docs/generators/decision-tree.md). A model is a newborn screening model if it has a screening intervention; otherwise
 * there is no detection, and every strategy applies from the start (decision D9 does not change).
 * <ul>
 * <li>The disease and its developments are latent: the follow-up and treatment strategies of the disease and its developments only apply once the
 * patient is diagnosed (their one-time payoffs, at the diagnosis or, for a development that appears later, at its onset). Every patient starts
 * undiagnosed. The manifestations are visible: their strategies apply from their onset.</li>
 * <li>Screening arm: every patient is tested at time 0 with the sensitivity and specificity of the screening strategy of the arm (see
 * {@link OSDiDetectionIntervention}). The test pays the own costs of the screening intervention (classified by {@link
 * es.ull.simulation.hta.osdi.ontology.ScreeningInterventionCosts}) plus the costs of the screening strategy. True and false positives pay the
 * diagnosis: the own costs of the disease with DiagnosisCat (through the core, see {@link OSDiDisease}) plus the costs of the diagnosis strategy of
 * the arm. Only the true positives are diagnosed.</li>
 * <li>False negatives, and the diseased patients of the arm without screening, are diagnosed at time 0 if the disease has its own diagnosis strategy
 * (in the screening arm, the one of the disease without the replacements of the arm; in the other arm, the one of the arm), and pay it. Otherwise,
 * they are only diagnosed clinically: at each onset of a manifestation whose strategies (in the arm) include a DiagnosisStrategy that detects the
 * disease, with the probability given by the sensitivity of that strategy (1 if it does not define it). OSDi 1.4 has no property for the probability
 * of diagnosis of a manifestation, so the sensitivity of its diagnosis strategy is used (P-80). They pay then the own diagnosis costs of the disease
 * and the costs of that strategy.</li>
 * <li>The effects of the screening intervention only apply to the true positives (see {@link OSDiIntervention#appliesEffectsTo(Patient)}); those of
 * the intervention of the arm without screening, to the whole arm.</li>
 * </ul>
 * The costs of a detection strategy are its own costs and those of its health technologies (see {@link StrategyCosts}): the one-time costs apply at
 * the detection, and the annual ones from then on. A guideline without frequency applies N * c at the detection; other features of the guidelines of
 * the detection strategies are not supported yet. The utilities of the detection strategies are not used, as in decision trees.
 */
public final class DESDetection {
	private final static OSDiLogger log = OSDiLogger.getLogger(DESDetection.class);

	/** No detection: the model is not a newborn screening model */
	public static final DESDetection NONE = new DESDetection(Map.of());

	/**
	 * The applications of a health technology that follows a guideline without frequency: N * c at the detection
	 * @param unitCost The cost per application (c)
	 * @param count The number of applications (N), 1 if missing
	 */
	public record Applications(ParameterWrapper unitCost, Optional<ParameterWrapper> count) {
	}

	/**
	 * The costs of a detection: one-time costs at the detection, annual costs from then on, and the applications of the health technologies that
	 * follow a guideline without frequency
	 * @param oneTimeCosts The one-time costs
	 * @param annualCosts The annual costs
	 * @param applications The applications of the health technologies with a guideline
	 */
	public record DetectionCosts(List<ParameterWrapper> oneTimeCosts, List<ParameterWrapper> annualCosts, List<Applications> applications) {
		/** No costs */
		public static final DetectionCosts NONE = new DetectionCosts(List.of(), List.of(), List.of());

		/**
		 * Returns the one-time cost of the detection at a moment, discounted
		 */
		public double getStartingCost(Patient pat, double time, Discount discountRate) {
			double cost = 0.0;
			for (ParameterWrapper param : oneTimeCosts) {
				cost += discountRate.applyPunctualDiscount(getValue(pat, param), time);
			}
			for (Applications applications : applications) {
				final double count = applications.count().isPresent() ? getValue(pat, applications.count().get()) : 1.0;
				cost += discountRate.applyPunctualDiscount(count * getValue(pat, applications.unitCost()), time);
			}
			return cost;
		}

		/**
		 * Returns the annual cost of the detection during a period, discounted
		 */
		public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
			double cost = 0.0;
			for (ParameterWrapper param : annualCosts) {
				cost += discountRate.applyDiscount(getValue(pat, param), initYear, endYear);
			}
			return cost;
		}

		/**
		 * Returns the annual cost of the detection during a period, discounted and broken down by year
		 */
		public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate, double[] previous) {
			final double[] result = previous.clone();
			for (ParameterWrapper param : annualCosts) {
				final double[] values = discountRate.applyAnnualDiscount(getValue(pat, param), initYear, endYear);
				for (int i = 0; i < Math.min(result.length, values.length); i++) {
					result[i] += values[i];
				}
			}
			return result;
		}

		private static double getValue(Patient pat, ParameterWrapper param) {
			return pat.getSimulation().getModel().getParameterValue(param.getShortName(), pat);
		}
	}

	/**
	 * The clinical diagnosis of the disease at the onset of a manifestation
	 * @param strategy The diagnosis strategy of the manifestation that detects the disease
	 * @param sensitivity The probability of diagnosis (the sensitivity of the strategy), if defined; 1 otherwise
	 * @param costs The costs of the strategy
	 */
	public record ClinicalDiagnosis(DetectionStrategyWrapper strategy, Optional<ParameterWrapper> sensitivity, DetectionCosts costs) {
		/**
		 * Returns the probability that the onset of the manifestation diagnoses the disease
		 */
		public double getProbability(Patient pat) {
			return sensitivity.isPresent() ? pat.getSimulation().getModel().getParameterValue(sensitivity.get().getShortName(), pat) : 1.0;
		}
	}

	/**
	 * The detection in an arm
	 * @param screening True if the intervention of the arm is a screening intervention, which tests every patient at time 0
	 * @param screeningCosts The costs of the screening strategy of the arm, paid with the test
	 * @param positiveDiagnosis The costs of the diagnosis strategy of the arm, paid by the true and false positives
	 * @param diagnosisAtStart The costs of the diagnosis at time 0 of the diseased patients that the screening does not detect, if the disease has
	 * its own diagnosis strategy
	 * @param clinical The clinical diagnosis at the onset of each manifestation that diagnoses the disease
	 */
	private record Arm(boolean screening, DetectionCosts screeningCosts, DetectionCosts positiveDiagnosis, Optional<DetectionCosts> diagnosisAtStart,
		Map<DiseaseProgression, ClinicalDiagnosis> clinical) {
	}

	/** The detection in each arm; empty if the model is not a newborn screening model */
	private final Map<Intervention, Arm> arms;

	private DESDetection(Map<Intervention, Arm> arms) {
		this.arms = arms;
	}

	/**
	 * Returns true if a model is a newborn screening model, i.e., if it has a screening intervention
	 * @param modelWrapper The model
	 * @return true if the model has a screening intervention
	 */
	public static boolean isNewbornScreening(ModelWrapper modelWrapper) {
		for (InterventionWrapper intervention : modelWrapper.getInterventionIndividuals()) {
			if (InterventionType.SCREENING.equals(intervention.getInterventionType())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Returns true if the model is a newborn screening model, so the disease must be detected
	 * @return true if the model is a newborn screening model
	 */
	public boolean isActive() {
		return !arms.isEmpty();
	}

	/**
	 * Returns true if the follow-up and treatment strategies of the disease and its developments do not apply to a patient yet, since the disease is
	 * latent and the patient has not been diagnosed
	 * @param pat A patient
	 * @return true if the strategies of the disease and its developments do not apply to the patient yet
	 */
	public boolean defersLatentStrategies(Patient pat) {
		return isActive() && !pat.isDiagnosed();
	}

	/**
	 * Returns true if the intervention of an arm is a screening intervention, which tests every patient at time 0
	 * @param arm The intervention of the arm
	 * @return true if the arm tests its patients
	 */
	public boolean isScreeningArm(Intervention arm) {
		final Arm detection = arms.get(arm);
		return detection != null && detection.screening();
	}

	/**
	 * Returns the costs of the screening strategy of an arm, paid with the test
	 * @param arm The intervention of the arm
	 * @return The costs of the screening strategy of the arm
	 */
	public DetectionCosts getScreeningCosts(Intervention arm) {
		final Arm detection = arms.get(arm);
		return detection == null ? DetectionCosts.NONE : detection.screeningCosts();
	}

	/**
	 * Returns the costs of the diagnosis of the positive results of the screening in an arm
	 * @param arm The intervention of the arm
	 * @return The costs of the diagnosis strategy of the arm
	 */
	public DetectionCosts getPositiveDiagnosis(Intervention arm) {
		return arms.get(arm).positiveDiagnosis();
	}

	/**
	 * Returns the costs of the diagnosis at time 0 of the diseased patients of an arm that the screening does not detect, if they are diagnosed then
	 * @param arm The intervention of the arm
	 * @return The costs of the diagnosis at time 0, if the disease has its own diagnosis strategy
	 */
	public Optional<DetectionCosts> getDiagnosisAtStart(Intervention arm) {
		return arms.get(arm).diagnosisAtStart();
	}

	/**
	 * Returns the clinical diagnosis at the onset of a progression in an arm, if the progression is a manifestation that diagnoses the disease
	 * @param arm The intervention of the arm
	 * @param progression The progression
	 * @return The clinical diagnosis at the onset of the progression, if any
	 */
	public Optional<ClinicalDiagnosis> getClinicalDiagnosis(Intervention arm, DiseaseProgression progression) {
		return Optional.ofNullable(arms.get(arm).clinical().get(progression));
	}

	/**
	 * Returns the result of the screening test of a patient of a screening arm. The random number of the test is a common random number of the
	 * patient, so the result is the same whenever it is asked for (e.g., to decide whether the effects of the intervention apply to the patient
	 * before the test is notified)
	 * @param pat A patient of a screening arm
	 * @return The result of the test
	 */
	public static DetectionTestResult getTestResult(Patient pat) {
		final Intervention intervention = pat.getIntervention();
		final double rnd = pat.getRandomNumber("SCREENING_TEST_" + intervention.name());
		if (pat.getInitialDisease().equals(pat.getSimulation().getModel().HEALTHY)) {
			return (rnd >= intervention.getUsedParameterValue(StandardParameter.SPECIFICITY, pat)) ? DetectionTestResult.FP : DetectionTestResult.TN;
		}
		return (rnd >= intervention.getUsedParameterValue(StandardParameter.SENSITIVITY, pat)) ? DetectionTestResult.FN : DetectionTestResult.TP;
	}

	/**
	 * Builds the detection of a model: none if it is not a newborn screening model
	 * @param model The model, whose interventions and payoffs of the strategies are already created
	 * @param disease The disease of the model
	 * @return The detection of the model
	 * @throws MalformedOSDiModelException If the detection strategies of an arm are malformed
	 * @throws UnsupportedOSDiFeatureException If the model uses features of the detection that are not supported yet
	 */
	public static DESDetection build(OSDiDESModel model, DiseaseWrapper disease) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		if (!isNewbornScreening(model.getModelWrapper())) {
			return NONE;
		}
		// TODO(P-22): support a target other than the disease in newborn screening models
		if (model.getTarget().isPresent()) {
			throw new UnsupportedOSDiFeatureException("The interventions of the newborn screening model target " + model.getTarget().get().getShortName()
				+ ", but newborn screening models only accept the disease as the target of the interventions.");
		}
		final List<HealthConditionWrapper> latent = new ArrayList<>();
		latent.add(disease);
		latent.addAll(disease.getDevelopments());
		final Map<Intervention, Arm> arms = new HashMap<>();
		for (Intervention intervention : model.getRegisteredInterventions()) {
			final InterventionWrapper wrapper = ((OSDiIntervention) intervention).getInterventionWrapper();
			// TODO(P-22): support the courses of the strategies of the disease and its developments (outcomes, adverse events, guidelines, rules of
			// alternative strategies), which apply from the diagnosis, in newborn screening models
			for (HealthConditionWrapper healthCondition : latent) {
				if (!model.getStrategyPayoffs().getCourse(intervention, healthCondition.getIndividualIRI()).isEmpty()) {
					throw new UnsupportedOSDiFeatureException("The strategies of " + healthCondition.getShortName() + " in the arm of " + wrapper.getShortName()
						+ " apply from the diagnosis in newborn screening models, but they have outcomes, adverse events, guidelines or rules of alternative strategies, "
						+ "which are not supported yet then.");
				}
			}
			final Map<org.semanticweb.owlapi.model.IRI, Set<StrategyWrapper>> replacements = StrategyReplacements.of(wrapper);
			final Set<StrategyWrapper> strategies = StrategyReplacements.replaceByType(disease.getStrategies(), replacements.get(disease.getIndividualIRI()));
			final Optional<DetectionStrategyWrapper> screeningStrategy = getDetectionStrategy(wrapper, disease, strategies, StrategyType.SCREENING_STRATEGY);
			final Optional<DetectionStrategyWrapper> diagnosisStrategy = getDetectionStrategy(wrapper, disease, strategies, StrategyType.DIAGNOSIS_STRATEGY);
			final boolean screening = InterventionType.SCREENING.equals(wrapper.getInterventionType());
			if (screeningStrategy.isPresent() && !screening) {
				throw new MalformedOSDiModelException("The arm of the intervention " + wrapper.getShortName() + " uses the screening strategy " + screeningStrategy.get().getShortName()
					+ ", but it is not a screening intervention.");
			}
			final DetectionCosts screeningCosts = screeningStrategy.isPresent() ? getCosts(model, screeningStrategy.get()) : DetectionCosts.NONE;
			final DetectionCosts positiveDiagnosis = diagnosisStrategy.isPresent() ? getCosts(model, diagnosisStrategy.get()) : DetectionCosts.NONE;
			// The false negatives are diagnosed as in the arm without screening: with the own diagnosis strategy of the disease, if any
			final Optional<DetectionStrategyWrapper> atStart = screening ? getDetectionStrategy(wrapper, disease, disease.getStrategies(), StrategyType.DIAGNOSIS_STRATEGY) : diagnosisStrategy;
			final Optional<DetectionCosts> diagnosisAtStart = atStart.isPresent() ? Optional.of(getCosts(model, atStart.get())) : Optional.empty();
			final Map<DiseaseProgression, ClinicalDiagnosis> clinical = new HashMap<>();
			for (ClinicalProgressionWrapper manifestation : disease.getManifestations()) {
				final DiseaseProgression progression = model.getDiseaseProgression(manifestation.getShortName());
				if (progression == null) {
					continue;
				}
				final Optional<DetectionStrategyWrapper> clinicalStrategy = getClinicalDiagnosis(disease, manifestation,
					StrategyReplacements.replaceByType(manifestation.getStrategiesTogether(), replacements.get(manifestation.getIndividualIRI())));
				if (clinicalStrategy.isPresent()) {
					clinical.put(progression, new ClinicalDiagnosis(clinicalStrategy.get(), clinicalStrategy.get().getSensitivityParameter(), getCosts(model, clinicalStrategy.get())));
				}
			}
			arms.put(intervention, new Arm(screening, screeningCosts, positiveDiagnosis, diagnosisAtStart, clinical));
		}
		return new DESDetection(arms);
	}

	/**
	 * Returns the only detection strategy of a type among the strategies of the disease in an arm, if any, and checks that it is supported
	 */
	private static Optional<DetectionStrategyWrapper> getDetectionStrategy(InterventionWrapper intervention, DiseaseWrapper disease, Set<StrategyWrapper> strategies, StrategyType type)
			throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<StrategyWrapper> found = strategies.stream().filter(strategy -> type.equals(strategy.getStrategyType())).toList();
		if (found.isEmpty()) {
			return Optional.empty();
		}
		if (found.size() > 1) {
			throw new UnsupportedOSDiFeatureException("The arm of the detection intervention " + intervention.getShortName() + " has " + found.size() + " "
				+ (StrategyType.SCREENING_STRATEGY.equals(type) ? "screening" : "diagnosis") + " strategies (" + found
				+ "). Only one screening strategy and one diagnosis strategy per arm are supported.");
		}
		final DetectionStrategyWrapper strategy = (DetectionStrategyWrapper) found.get(0);
		if (strategy.getDetectedDisease().isPresent() && !strategy.getDetectedDisease().get().getIndividualIRI().equals(disease.getIndividualIRI())) {
			throw new MalformedOSDiModelException("The detection strategy " + strategy.getShortName() + " of the arm of the intervention " + intervention.getShortName()
				+ " detects " + strategy.getDetectedDisease().get().getShortName() + ", which is not the disease of the model (" + disease.getShortName() + ").");
		}
		checkSupported(strategy);
		return Optional.of(strategy);
	}

	/**
	 * Returns the diagnosis strategy of a manifestation that detects the disease (or does not declare the disease it detects), if any
	 */
	private static Optional<DetectionStrategyWrapper> getClinicalDiagnosis(DiseaseWrapper disease, ClinicalProgressionWrapper manifestation, Set<StrategyWrapper> strategies)
			throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<DetectionStrategyWrapper> found = new ArrayList<>();
		for (StrategyWrapper strategy : strategies) {
			if (StrategyType.DIAGNOSIS_STRATEGY.equals(strategy.getStrategyType()) && strategy instanceof DetectionStrategyWrapper detection
					&& (detection.getDetectedDisease().isEmpty() || detection.getDetectedDisease().get().getIndividualIRI().equals(disease.getIndividualIRI()))) {
				found.add(detection);
			}
		}
		if (found.isEmpty()) {
			return Optional.empty();
		}
		if (found.size() > 1) {
			throw new UnsupportedOSDiFeatureException("The manifestation " + manifestation.getShortName() + " has several strategies that diagnose " + disease.getShortName()
				+ " (" + found + "). Only one clinical diagnosis per manifestation is supported.");
		}
		checkSupported(found.get(0));
		return Optional.of(found.get(0));
	}

	/**
	 * Checks that a detection strategy of a newborn screening model is supported: the explicit outcomes of a screening strategy are rejected by
	 * {@link OSDiDetectionIntervention}
	 */
	private static void checkSupported(DetectionStrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		// TODO(P-22): support the explicit outcomes of the diagnosis strategies (the diagnosis is assumed to be perfect)
		if (StrategyType.DIAGNOSIS_STRATEGY.equals(strategy.getStrategyType()) && strategy.hasExplicitOutcomes()) {
			throw new UnsupportedOSDiFeatureException("The diagnosis strategy " + strategy.getShortName() + " defines explicit outcomes. The diagnosis is assumed to be perfect "
				+ "in newborn screening models, so diagnosis strategies with outcomes are not supported yet.");
		}
		// TODO(P-22): support the chains of detection strategies (e.g., a retest of the positive results before the confirmation), as decision trees do
		if (!strategy.getModelWrapper().getWrappersForProperty(strategy.getIndividualIRI(), OSDiObjectProperty.FOLLOWED_BY_STRATEGY).isEmpty()) {
			throw new UnsupportedOSDiFeatureException("The detection strategy " + strategy.getShortName() + " is followed by another strategy (followedByStrategy). Chains of detection "
				+ "strategies are not supported yet in newborn screening models of the DES: only the sensitivity, specificity and costs of the first strategy would apply.");
		}
		// TODO(P-22): support the adverse events of the detection strategies (e.g., the complications of an invasive test)
		if (strategy.hasAdverseEvents()) {
			throw new UnsupportedOSDiFeatureException("The detection strategy " + strategy.getShortName() + " defines adverse events, which are not supported yet in newborn screening models.");
		}
	}

	/**
	 * Returns the costs of a detection strategy: its own costs and those of its health technologies
	 */
	private static DetectionCosts getCosts(OSDiDESModel model, DetectionStrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<ParameterWrapper> costs = new ArrayList<>();
		final List<GuidelineCost> guidelineCosts = new ArrayList<>();
		StrategyCosts.collect(strategy, costs, guidelineCosts);
		final List<ParameterWrapper> oneTime = new ArrayList<>();
		final List<ParameterWrapper> annual = new ArrayList<>();
		for (ParameterWrapper cost : costs) {
			(DESStrategyPayoffs.appliesOneTime(model.getModelWrapper(), cost) ? oneTime : annual).add(cost);
		}
		final List<Applications> applications = new ArrayList<>();
		for (GuidelineCost cost : guidelineCosts) {
			// TODO(P-22): support guidelines with frequency, start offset, application ages or sub-guidelines in the detection strategies
			if (cost.frequency().isPresent() || cost.startOffset().isPresent() || cost.minAge().isPresent() || cost.maxAge().isPresent() || cost.previous().isPresent()) {
				throw new UnsupportedOSDiFeatureException("The cost " + cost.unitCost().getShortName() + " of the detection strategy " + strategy.getShortName() + " follows the guideline "
					+ cost.guidelineName() + ", which defines a frequency, a start offset, application ages or sub-guidelines. Only guidelines without them (N applications "
					+ "at the detection) are supported yet in the detection strategies of discrete event simulation models.");
			}
			if (cost.period().isPresent() || cost.duration().isPresent()) {
				log.warn("The guideline " + cost.guidelineName() + " of the detection strategy " + strategy.getShortName() + " defines a period or a duration without frequency, "
					+ "which is ignored: its applications are applied at the detection.");
			}
			applications.add(new Applications(cost.unitCost(), cost.count()));
		}
		if (oneTime.isEmpty() && annual.isEmpty() && applications.isEmpty()) {
			return DetectionCosts.NONE;
		}
		return new DetectionCosts(List.copyOf(oneTime), List.copyOf(annual), List.copyOf(applications));
	}
}

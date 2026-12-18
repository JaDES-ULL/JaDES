package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.DetectionTestResult;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper.DetectionOutcome;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyOutcomeWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyOutcomeWrapper.DetectionResult;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.params.StandardParameter;

/**
 * The chain of detection strategies of a screening arm of a newborn screening model of the DES (P-22, OSDi-D15), with the semantics of newborn
 * screening decision trees (see docs/generators/decision-tree.md). The whole chain happens at time 0.
 * <ul>
 * <li>Each test draws its result with a common random number of its own, from the risks of its results for the status of the patient (with or
 * without the disease): the short form (positive with the sensitivity if diseased, negative with the specificity if not; 1 if missing, with a
 * warning) or the explicit outcomes of the strategy (hasRiskIfDiseased and hasRiskIfNotDiseased; the outcome without risk for a status takes the
 * rest). The first test is the screening strategy of the arm, with the sensitivity and specificity of the screening intervention, and the same random
 * number as a screening without chain.</li>
 * <li>A positive result without next strategy is confirmed by the diagnosis strategy of the arm. A result followed by a diagnosis strategy is a
 * perfect confirmation with that strategy: true positives are diagnosed and false positives are discarded, and both pay it. A result followed by
 * another detection strategy pays its costs and draws its result. A negative result ends the chain (its next strategy is ignored, with a warning).
 * An inconclusive result must be followed by a detection strategy.</li>
 * <li>The one-time costs and utilities of an explicit outcome are paid when it happens; its annual ones and its evaluation time are ignored, with a
 * warning. Its effects on parameters apply for life to the patients whose chain goes through it, as in the branch of the outcome of a decision tree.
 * Its effects on mortality and its instant deaths are not supported yet.</li>
 * <li>Cycles in the chain are not supported, as in decision trees.</li>
 * </ul>
 */
final class DESDetectionChain {
	private final static OSDiLogger log = OSDiLogger.getLogger(DESDetectionChain.class);

	/** A node of the chain: a test, the confirmation of a positive result, or the end of the detection after a negative result */
	sealed interface Node permits Test, Confirmation, Negative {
	}

	/**
	 * A test of the chain
	 * @param key The key of the common random number of the test
	 * @param costs The costs of the strategy of the test, paid when the patient reaches it
	 * @param ifDiseased The results for the patients with the disease
	 * @param ifNotDiseased The results for the patients without the disease
	 */
	record Test(String key, DESDetection.DetectionCosts costs, List<Result> ifDiseased, List<Result> ifNotDiseased) implements Node {
		/**
		 * Draws the result of the test for a patient: the first result whose cumulative risk exceeds the random number, or the result without risk
		 */
		Result draw(Patient pat, boolean diseased) {
			final List<Result> results = diseased ? ifDiseased : ifNotDiseased;
			final double rnd = pat.getRandomNumber(key);
			double cumulative = 0.0;
			Result rest = null;
			for (Result result : results) {
				if (result.risk().isEmpty()) {
					rest = result;
					continue;
				}
				cumulative += result.risk().get().applyAsDouble(pat);
				if (rnd < cumulative) {
					return result;
				}
			}
			return (rest == null) ? results.get(results.size() - 1) : rest;
		}
	}

	/**
	 * The perfect confirmation of a positive result by a diagnosis strategy
	 * @param costs The costs of the diagnosis strategy, paid by the true and false positives
	 */
	record Confirmation(DESDetection.DetectionCosts costs) implements Node {
	}

	/** The end of the detection after a negative result */
	record Negative() implements Node {
	}

	/**
	 * A result of a test for a status
	 * @param risk The risk of the result; empty for the result that takes the rest
	 * @param next What follows the result
	 * @param outcome The explicit outcome of the result, if any
	 * @param payoffs The one-time payoffs of the explicit outcome
	 */
	record Result(Optional<ToDoubleFunction<Patient>> risk, Node next, Optional<IRI> outcome, DESStrategyPayoffs.Payoffs payoffs) {
	}

	/**
	 * A step of the path of a patient through the chain: a test and its result
	 */
	record Step(Test test, Result result) {
	}

	/**
	 * The path of a patient through the chain
	 * @param result The final result of the detection: true or false positive (confirmed), true or false negative
	 * @param steps The tests of the patient and their results, in order
	 * @param confirmation The confirmation of a positive result, if any
	 */
	record Path(DetectionTestResult result, List<Step> steps, Optional<Confirmation> confirmation) {
		/**
		 * Returns true if the path goes through one of some explicit outcomes
		 */
		boolean goesThrough(Set<IRI> outcomes) {
			for (Step step : steps) {
				if (step.result().outcome().isPresent() && outcomes.contains(step.result().outcome().get())) {
					return true;
				}
			}
			return false;
		}
	}

	/** The first test, with the screening strategy of the arm */
	private final Test first;

	private DESDetectionChain(Test first) {
		this.first = first;
	}

	/**
	 * Returns the costs of the first test, which the whole arm pays with the screening intervention
	 */
	DESDetection.DetectionCosts getFirstCosts() {
		return first.costs();
	}

	/**
	 * Returns the path of a patient through the chain. The results are drawn with common random numbers of the patient, so the path is the same
	 * whenever it is asked for
	 * @param pat A patient of the arm
	 * @param diseased True if the patient has the disease
	 * @return The path of the patient
	 */
	Path getPath(Patient pat, boolean diseased) {
		final List<Step> steps = new ArrayList<>();
		Node node = first;
		while (node instanceof Test test) {
			final Result result = test.draw(pat, diseased);
			steps.add(new Step(test, result));
			node = result.next();
		}
		if (node instanceof Confirmation confirmation) {
			return new Path(diseased ? DetectionTestResult.TP : DetectionTestResult.FP, List.copyOf(steps), Optional.of(confirmation));
		}
		return new Path(diseased ? DetectionTestResult.FN : DetectionTestResult.TN, List.copyOf(steps), Optional.empty());
	}

	/**
	 * Builds the chain of a screening arm
	 * @param model The model
	 * @param intervention The screening intervention of the arm, whose sensitivity and specificity are those of the first test
	 * @param screeningStrategy The screening strategy of the arm, if any (a perfect test without costs otherwise)
	 * @param diagnosisStrategy The diagnosis strategy of the arm, if any, which confirms the positive results without next strategy
	 * @param positiveDiagnosis The costs of the diagnosis strategy of the arm
	 * @param outcomeEffects Where the effects of the explicit outcomes are collected, with the outcomes that cause them
	 * @return The chain of the arm
	 * @throws MalformedOSDiModelException If the chain is malformed
	 * @throws UnsupportedOSDiFeatureException If the chain uses features that are not supported yet
	 */
	static DESDetectionChain build(OSDiDESModel model, Intervention intervention, Optional<DetectionStrategyWrapper> screeningStrategy,
			Optional<DetectionStrategyWrapper> diagnosisStrategy, DESDetection.DetectionCosts positiveDiagnosis, Map<EffectWrapper, Set<IRI>> outcomeEffects)
			throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Builder builder = new Builder(model, intervention, diagnosisStrategy, positiveDiagnosis, outcomeEffects);
		return new DESDetectionChain(builder.first(screeningStrategy));
	}

	private static final class Builder {
		private final OSDiDESModel model;
		private final ModelWrapper modelWrapper;
		private final Intervention intervention;
		private final Optional<DetectionStrategyWrapper> diagnosisStrategy;
		private final DESDetection.DetectionCosts positiveDiagnosis;
		private final Map<EffectWrapper, Set<IRI>> outcomeEffects;
		/** The names of the parameters that decide the results of the tests, which the effects of the outcomes must not modify */
		private final Set<String> riskParameters = new HashSet<>();
		/** The effects of the explicit outcomes of this chain */
		private final Set<EffectWrapper> effects = new HashSet<>();

		Builder(OSDiDESModel model, Intervention intervention, Optional<DetectionStrategyWrapper> diagnosisStrategy, DESDetection.DetectionCosts positiveDiagnosis,
				Map<EffectWrapper, Set<IRI>> outcomeEffects) {
			this.model = model;
			this.modelWrapper = model.getModelWrapper();
			this.intervention = intervention;
			this.diagnosisStrategy = diagnosisStrategy;
			this.positiveDiagnosis = positiveDiagnosis;
			this.outcomeEffects = outcomeEffects;
		}

		/**
		 * Builds the first test: the screening strategy of the arm, with the sensitivity and specificity of the intervention if it uses the short
		 * form, and the random number of a screening without chain
		 */
		Test first(Optional<DetectionStrategyWrapper> screeningStrategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final String key = "SCREENING_TEST_" + intervention.name();
			final Set<IRI> chain = new HashSet<>();
			final Test test;
			if (screeningStrategy.isEmpty()) {
				test = shortForm(key, DESDetection.DetectionCosts.NONE, interventionValue(StandardParameter.SENSITIVITY), interventionValue(StandardParameter.SPECIFICITY),
					Optional.empty(), chain);
			}
			else {
				final DetectionStrategyWrapper strategy = screeningStrategy.get();
				chain.add(strategy.getIndividualIRI());
				if (strategy.hasExplicitOutcomes()) {
					test = explicit(key, strategy, chain);
				}
				else {
					strategy.getSensitivityParameter().ifPresent(param -> riskParameters.add(param.getShortName()));
					strategy.getSpecificityParameter().ifPresent(param -> riskParameters.add(param.getShortName()));
					test = shortForm(key, DESDetection.getCosts(model, strategy), interventionValue(StandardParameter.SENSITIVITY), interventionValue(StandardParameter.SPECIFICITY),
						nextOf(strategy), chain);
				}
			}
			checkEffects();
			return test;
		}

		private ToDoubleFunction<Patient> interventionValue(StandardParameter param) {
			return pat -> intervention.getUsedParameterValue(param, pat);
		}

		private ToDoubleFunction<Patient> parameterValue(ParameterWrapper param) {
			riskParameters.add(param.getShortName());
			final String name = param.getShortName();
			return pat -> pat.getSimulation().getModel().getParameterValue(name, pat);
		}

		private Optional<StrategyWrapper> nextOf(DetectionStrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			return DetectionStrategyWrapper.requireSingle(NextStrategy.read(modelWrapper, strategy.getIndividualIRI(), OSDiObjectProperty.FOLLOWED_BY_STRATEGY), strategy.getShortName());
		}

		/**
		 * Builds a test with the short form: for the diseased, a positive result with the sensitivity and a negative one with the rest; for the
		 * others, a negative result with the specificity and a positive one with the rest
		 */
		private Test shortForm(String key, DESDetection.DetectionCosts costs, ToDoubleFunction<Patient> sensitivity, ToDoubleFunction<Patient> specificity,
				Optional<StrategyWrapper> next, Set<IRI> chain) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final Node positive = resolve(DetectionResult.POSITIVE, null, next, chain);
			final Node negative = new Negative();
			final List<Result> ifDiseased = List.of(new Result(Optional.of(sensitivity), positive, Optional.empty(), DESStrategyPayoffs.Payoffs.NONE),
				new Result(Optional.empty(), negative, Optional.empty(), DESStrategyPayoffs.Payoffs.NONE));
			final List<Result> ifNotDiseased = List.of(new Result(Optional.of(specificity), negative, Optional.empty(), DESStrategyPayoffs.Payoffs.NONE),
				new Result(Optional.empty(), positive, Optional.empty(), DESStrategyPayoffs.Payoffs.NONE));
			return new Test(key, costs, ifDiseased, ifNotDiseased);
		}

		/**
		 * Builds a test with the explicit outcomes of a detection strategy, in the order of their names
		 */
		private Test explicit(String key, DetectionStrategyWrapper strategy, Set<IRI> chain) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final List<DetectionOutcome> outcomes = new ArrayList<>(strategy.getDetectionOutcomes());
			outcomes.sort(Comparator.comparing(DetectionOutcome::name));
			final List<Result> ifDiseased = new ArrayList<>();
			final List<Result> ifNotDiseased = new ArrayList<>();
			for (DetectionOutcome outcome : outcomes) {
				final Node next = resolve(outcome.result(), outcome.name(), outcome.nextStrategy(), chain);
				final IRI outcomeIRI = outcome.wrapper().getIndividualIRI();
				final DESStrategyPayoffs.Payoffs payoffs = getPayoffs(outcome.wrapper());
				addEffects(outcome.wrapper());
				ifDiseased.add(new Result(outcome.riskIfDiseased().map(this::parameterValue), next, Optional.of(outcomeIRI), payoffs));
				ifNotDiseased.add(new Result(outcome.riskIfNotDiseased().map(this::parameterValue), next, Optional.of(outcomeIRI), payoffs));
			}
			return new Test(key, DESDetection.getCosts(model, strategy), List.copyOf(ifDiseased), List.copyOf(ifNotDiseased));
		}

		/**
		 * Returns what follows a result: the end of the detection for a negative result, the confirmation by a diagnosis strategy, or another test
		 */
		private Node resolve(DetectionResult result, String name, Optional<StrategyWrapper> next, Set<IRI> chain) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final String outcomeName = (name == null) ? "" : name + " ";
			if (DetectionResult.NEGATIVE.equals(result)) {
				if (next.isPresent()) {
					log.warn("The negative outcome " + outcomeName + "is followed by the strategy " + next.get().getShortName()
						+ ", which is ignored: a negative result ends the detection in newborn screening models.");
				}
				return new Negative();
			}
			if (next.isEmpty()) {
				if (DetectionResult.INCONCLUSIVE.equals(result)) {
					throw new MalformedOSDiModelException("The inconclusive outcome " + outcomeName + "is not followed by a strategy. An inconclusive result must be followed by a detection strategy (a test or a diagnosis).");
				}
				return new Confirmation(positiveDiagnosis);
			}
			if (!(next.get() instanceof DetectionStrategyWrapper detection)) {
				throw new MalformedOSDiModelException("The " + result.toString().toLowerCase() + " outcome " + outcomeName + "is followed by the strategy " + next.get().getShortName()
					+ ", which is not a detection strategy. Positive and inconclusive results must be followed by a detection strategy (a test or a diagnosis).");
			}
			DESDetection.checkSupported(detection);
			if (StrategyType.DIAGNOSIS_STRATEGY.equals(detection.getStrategyType())) {
				if (diagnosisStrategy.isPresent() && diagnosisStrategy.get().getIndividualIRI().equals(detection.getIndividualIRI())) {
					return new Confirmation(positiveDiagnosis);
				}
				return new Confirmation(DESDetection.getCosts(model, detection));
			}
			if (chain.contains(detection.getIndividualIRI())) {
				throw new UnsupportedOSDiFeatureException("The chain of detection strategies that follows the outcome " + outcomeName + "goes back to the strategy " + detection.getShortName()
					+ ". Cycles are not supported in newborn screening models: a repetition of a test must be modeled as another strategy.");
			}
			final Set<IRI> newChain = new HashSet<>(chain);
			newChain.add(detection.getIndividualIRI());
			final String key = "SCREENING_TEST_" + intervention.name() + "_" + detection.getShortName();
			if (detection.hasExplicitOutcomes()) {
				return explicit(key, detection, newChain);
			}
			final ToDoubleFunction<Patient> sensitivity = getShortFormValue(detection, detection.getSensitivityParameter(), "sensitivity");
			final ToDoubleFunction<Patient> specificity = getShortFormValue(detection, detection.getSpecificityParameter(), "specificity");
			return shortForm(key, DESDetection.getCosts(model, detection), sensitivity, specificity, nextOf(detection), newChain);
		}

		private ToDoubleFunction<Patient> getShortFormValue(DetectionStrategyWrapper strategy, Optional<ParameterWrapper> param, String what) {
			if (param.isPresent()) {
				return parameterValue(param.get());
			}
			log.warn("No " + what + " defined for the detection strategy " + strategy.getShortName() + ". Assuming a perfect " + what + " = 1.0.");
			return pat -> 1.0;
		}

		/**
		 * Returns the one-time payoffs of an explicit outcome; its annual payoffs and evaluation time are ignored, with a warning
		 */
		private DESStrategyPayoffs.Payoffs getPayoffs(StrategyOutcomeWrapper outcome) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			if (outcome.getEvaluationTime().isPresent()) {
				log.warn("The evaluation time of the detection outcome " + outcome.getShortName() + " is ignored: the screening happens at the start of the simulation in newborn screening models.");
			}
			final List<ParameterWrapper> costs = new ArrayList<>();
			final List<ParameterWrapper> utilities = new ArrayList<>();
			final List<ParameterWrapper> ignored = new ArrayList<>();
			for (ParameterWrapper cost : outcome.getCosts()) {
				(DESStrategyPayoffs.appliesOneTime(modelWrapper, cost) ? costs : ignored).add(cost);
			}
			for (ParameterWrapper utility : outcome.getUtilities()) {
				(DESStrategyPayoffs.appliesOneTime(modelWrapper, utility) ? utilities : ignored).add(utility);
			}
			if (!ignored.isEmpty()) {
				log.warn("The detection outcome " + outcome.getShortName() + " defines annual costs or utilities (" + ignored
					+ "), which are ignored: the payoffs of a detection outcome apply once in newborn screening models.");
			}
			if (costs.isEmpty() && utilities.isEmpty()) {
				return DESStrategyPayoffs.Payoffs.NONE;
			}
			return new DESStrategyPayoffs.Payoffs(List.copyOf(costs), List.of(), List.copyOf(utilities), List.of());
		}

		/**
		 * Collects the effects of an explicit outcome: only those on parameters are supported yet
		 */
		private void addEffects(StrategyOutcomeWrapper outcome) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			for (EffectWrapper effect : outcome.getEffects()) {
				// TODO(P-22): support the effects of the detection outcomes on mortality and their instant deaths
				if (!EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
					throw new UnsupportedOSDiFeatureException("The detection outcome " + outcome.getShortName() + " has the effect " + effect.getShortName() + " (" + effect.getEffectType()
						+ "). Only the effects of the detection outcomes on parameters are supported yet in newborn screening models of the DES.");
				}
				outcomeEffects.computeIfAbsent(effect, e -> new TreeSet<>()).add(outcome.getIndividualIRI());
				effects.add(effect);
			}
		}

		/**
		 * Checks that the effects of the outcomes do not modify the parameters that decide the results of the tests, which would make the path of a
		 * patient depend on itself
		 */
		private void checkEffects() throws UnsupportedOSDiFeatureException {
			for (EffectWrapper effect : effects) {
				for (IModelItemWrapper modified : effect.getModifiedItems()) {
					if (riskParameters.contains(modified.getShortName())) {
						throw new UnsupportedOSDiFeatureException("The effect " + effect.getShortName() + " of a detection outcome modifies " + modified.getShortName()
							+ ", which decides the result of a test of the chain of detection strategies. This is not supported in newborn screening models of the DES.");
					}
				}
			}
		}
	}
}

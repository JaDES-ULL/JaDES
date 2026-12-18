package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.DetectionTestResult;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.DetectionInterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ScreeningInterventionCosts;
import es.ull.simulation.hta.osdi.ontology.StrategyReplacements;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.StandardParameter;

/**
 * A detection intervention (screening or diagnosis) in the discrete-event simulation. Its sensitivity and specificity are those of the detection
 * strategy of its arm (decision D2 of docs/archive/osdi-1.3-design.md): the screening strategy for a screening intervention, or the diagnosis strategy for a
 * diagnosis intervention. The strategies of the arm are those of the disease after the strategy replacements of the intervention, by type, as in
 * decision trees. More than one strategy of the type in the arm is not supported. If there is none, or it does not define them, they are assumed to
 * be perfect (1).
 * <p>
 * In a newborn screening model (a model with a screening intervention, P-22, see {@link DESDetection}), a screening intervention tests every patient
 * of its arm at time 0 (see {@link DESDetectionProcess}). Its own costs follow their category (see {@link ScreeningInterventionCosts}): those of the
 * screening (ScreeningCat or uncategorized) and the rest (ordinary costs of the intervention) are paid with the test, at time 0, together with the
 * one-time costs of the screening strategy of the arm; its diagnosis costs (DiagnosisCat) are ignored. The annual costs of the intervention and of
 * the screening strategy apply from time 0. Its effects only apply to the true positives (see {@link #appliesEffectsTo(Patient)}). A diagnosis
 * intervention (the arm without screening) does not test: its payoffs are those of any other intervention, and its effects apply to the whole arm.
 * Outside newborn screening models, detection interventions do not test, and their one-time payoffs are not applied.
 * </p>
 */
public class OSDiDetectionIntervention extends OSDiIntervention {
	private final static OSDiLogger log = OSDiLogger.getLogger(OSDiDetectionIntervention.class);
	/**
	 * The detection strategy of the arm of this intervention, if any.
	 */
	private final Optional<DetectionStrategyWrapper> detectionStrategy;

	public OSDiDetectionIntervention(OSDiDESModel model, DetectionInterventionWrapper interventionWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(model, interventionWrapper, getOwnCosts(model, interventionWrapper));
		// The sensitivity and specificity must be registered, so that the values assumed if the strategy does not define them are added to the model
		// (see createParameters)
		registerUsedParameter(StandardParameter.SENSITIVITY);
		registerUsedParameter(StandardParameter.SPECIFICITY);
		this.detectionStrategy = findDetectionStrategy(interventionWrapper);
		// The explicit outcomes of a screening strategy are read by the chain of detection strategies of the arm (see DESDetectionChain)
		// TODO(P-22): support explicit detection outcomes outside newborn screening models (see docs/generators/des.md)
		if (detectionStrategy.isPresent() && detectionStrategy.get().hasExplicitOutcomes() && !InterventionType.SCREENING.equals(interventionWrapper.getInterventionType())) {
			throw new UnsupportedOSDiFeatureException("The detection strategy " + detectionStrategy.get().getShortName() + " of the arm of " + interventionWrapper.getShortName()
				+ " defines explicit outcomes, which are only supported in the screening strategies of newborn screening models of the DES. Use the short form (sensitivity and specificity).");
		}
	}

	/**
	 * Returns the own costs of a detection intervention: those of a screening intervention by their category, without its diagnosis costs (P-25)
	 */
	private static Set<ParameterWrapper> getOwnCosts(OSDiDESModel model, DetectionInterventionWrapper interventionWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		if (!InterventionType.SCREENING.equals(interventionWrapper.getInterventionType())) {
			return interventionWrapper.getCosts();
		}
		final ScreeningInterventionCosts costs = ScreeningInterventionCosts.of(model.getOwlWrapper(), interventionWrapper, log);
		final Set<ParameterWrapper> ownCosts = new LinkedHashSet<>(costs.screening());
		ownCosts.addAll(costs.other());
		return ownCosts;
	}

	/**
	 * Finds the detection strategy of the arm of a detection intervention: among the strategies of the disease after the strategy replacements of
	 * the intervention, by type (see {@link StrategyReplacements#replaceByType}), the screening strategy for a screening intervention or the diagnosis
	 * strategy for a diagnosis intervention.
	 * @param interventionWrapper The detection intervention
	 * @return The detection strategy of the arm, if any
	 * @throws MalformedOSDiModelException If the ontology is malformed
	 * @throws UnsupportedOSDiFeatureException If the arm has more than one detection strategy of the type
	 */
	private static Optional<DetectionStrategyWrapper> findDetectionStrategy(DetectionInterventionWrapper interventionWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final StrategyType type = InterventionType.SCREENING.equals(interventionWrapper.getInterventionType()) ? StrategyType.SCREENING_STRATEGY : StrategyType.DIAGNOSIS_STRATEGY;
		// The DES uses a single disease (see OSDiDESModel)
		final DiseaseWrapper disease = interventionWrapper.getModelWrapper().getDiseaseIndividuals().iterator().next();
		final Set<StrategyWrapper> armStrategies = StrategyReplacements.replaceByType(disease.getStrategies(),
			StrategyReplacements.of(interventionWrapper).get(disease.getIndividualIRI()));
		final List<DetectionStrategyWrapper> found = new ArrayList<>();
		for (StrategyWrapper strategy : armStrategies) {
			if (type.equals(strategy.getStrategyType()) && strategy instanceof DetectionStrategyWrapper detection) {
				found.add(detection);
			}
		}
		if (found.size() > 1) {
			final String typeName = StrategyType.SCREENING_STRATEGY.equals(type) ? "screening" : "diagnosis";
			throw new UnsupportedOSDiFeatureException("The arm of the detection intervention " + interventionWrapper.getShortName() + " has " + found.size() + " " + typeName
				+ " strategies (" + found + "). Only one screening strategy and one diagnosis strategy per arm are supported.");
		}
		return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
	}

	/**
	 * Returns true if this is a screening intervention of a newborn screening model, which tests the patients of its arm
	 */
	private boolean tests() {
		return getModel().getDetection().isScreeningArm(this);
	}

	/**
	 * The one-time payoffs (cost and disutility) of a screening intervention are applied with the test (SCREEN), not when the patient starts the
	 * simulation. A diagnosis intervention of a newborn screening model does not test, so it applies them at the start, as any other intervention.
	 * TODO(P-22): outside newborn screening models, detection interventions do not test, so their one-time payoffs are never applied.
	 */
	@Override
	public boolean appliesOneTimePayoffsAtStart() {
		return getModel().getDetection().isActive() && !tests();
	}

	/**
	 * Adds the one-time costs of the screening strategy of the arm, which are paid with the test (P-22)
	 */
	@Override
	public double getStartingCost(Patient pat, double time, Discount discountRate) {
		return super.getStartingCost(pat, time, discountRate) + getModel().getDetection().getScreeningCosts(this).getStartingCost(pat, time, discountRate);
	}

	/**
	 * Adds the annual costs of the screening strategy of the arm, from the test at time 0 (P-22)
	 */
	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return super.getCostWithinPeriod(pat, initYear, endYear, discountRate) + getModel().getDetection().getScreeningCosts(this).getCostWithinPeriod(pat, initYear, endYear, discountRate);
	}

	@Override
	public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return getModel().getDetection().getScreeningCosts(this).getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate,
			super.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate));
	}

	/**
	 * The effects of a screening intervention of a newborn screening model only apply to its true positives (confirmed at the end of the chain of
	 * detection strategies), as in decision trees (P-22). The results of the tests are common random numbers of the patient, so they are known before
	 * the test is notified.
	 */
	@Override
	public boolean appliesEffectsTo(Patient pat) {
		return !tests() || DetectionTestResult.TP.equals(DESDetection.getTestResult(pat));
	}

	public OSDiDESModel getModel() {
		return (OSDiDESModel) super.getModel();
	}

	@Override
	public void createParameters() {
		super.createParameters();
		final Optional<ParameterWrapper> sensitivity = detectionStrategy.isPresent() ? detectionStrategy.get().getSensitivityParameter() : Optional.empty();
		final Optional<ParameterWrapper> specificity = detectionStrategy.isPresent() ? detectionStrategy.get().getSpecificityParameter() : Optional.empty();
		if (detectionStrategy.isPresent() && detectionStrategy.get().hasExplicitOutcomes()) {
			// The results of the test are those of its explicit outcomes (see DESDetectionChain): the sensitivity and specificity are not used
			addUsedParameter(StandardParameter.SENSITIVITY, "Not used: explicit outcomes", "Assumption", 1.0);
			addUsedParameter(StandardParameter.SPECIFICITY, "Not used: explicit outcomes", "Assumption", 1.0);
			return;
		}
		if (sensitivity.isEmpty()) {
			log.warn("No sensitivity defined for the detection strategy of the arm of " + getInterventionWrapper().getShortName() + ". Assuming perfect sensitivity = 1.0.");
			addUsedParameter(StandardParameter.SENSITIVITY, "Assumed sensitivity", "Assumption", 1.0);
		}
		else
			addUsedParameter(StandardParameter.SENSITIVITY, ParameterFactory.getParameterInstance(getModel(), sensitivity.get(), StandardParameter.SENSITIVITY.getGroup()));
		if (specificity.isEmpty()) {
			log.warn("No specificity defined for the detection strategy of the arm of " + getInterventionWrapper().getShortName() + ". Assuming perfect specificity = 1.0.");
			addUsedParameter(StandardParameter.SPECIFICITY, "Assumed specificity", "Assumption", 1.0);
		}
		else
			addUsedParameter(StandardParameter.SPECIFICITY, ParameterFactory.getParameterInstance(getModel(), specificity.get(), StandardParameter.SPECIFICITY.getGroup()));
	}

}

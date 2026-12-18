package es.ull.simulation.hta.osdi.des;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.factories.CostParametersHandler;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.des.factories.UtilityParametersHandler;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.PopulationWrapper;
import es.ull.simulation.hta.osdi.ontology.TemporalConstraint;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.ParameterTemplate;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * A disease progression in the OSDi DES model. This class extends the generic DiseaseProgression class to represent the specific characteristics of a disease progression 
 * as defined in the OSDi ontology. 
 */
public class OSDiDiseaseProgression extends DiseaseProgression {
	private final static OSDiLogger log = OSDiLogger.getLogger(OSDiDiseaseProgression.class);

	private final Map<ParameterTemplate, ParameterWrapper> paramMapping;
	private final CostParametersHandler	costParametersHandler;
	private final UtilityParametersHandler utilityHandler;
	private final ClinicalProgressionWrapper progressionWrapper;
	/** The costs and utilities of the progression beyond the first one of each type, which are added to it (P-18) */
	private final DESStrategyPayoffs.Payoffs ownPayoffs;
	/**
	 * The initial proportion of a sub-development (OSDi-A22, P-73): a proportion within its parents, its context, so it is not a proportion of the
	 * population at time 0 but a pathway that applies when the patient enters the context (see {@link es.ull.simulation.hta.osdi.des.factories.DiseaseFactory})
	 */
	private ParameterWrapper contextualInitialProportion = null;
	
	public OSDiDiseaseProgression(OSDiDESModel model, ClinicalProgressionWrapper progressionWrapper, Disease disease, PopulationWrapper populationWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(model, progressionWrapper.getShortName(), progressionWrapper.getDescription().orElse(""), disease, getTypeFromWrapper(progressionWrapper));
		paramMapping = new TreeMap<>();
		this.progressionWrapper = progressionWrapper;
		this.costParametersHandler = new CostParametersHandler(progressionWrapper.getCosts());
		this.utilityHandler = new UtilityParametersHandler(progressionWrapper.getUtilities());
		// Gets the one-time and annual cost parameters defined in the ontology for that disease progression
		final Set<ParameterWrapper> oneTimeCostParams = costParametersHandler.getCostParametersByApplication(true);
		final Set<ParameterWrapper> annualCostParams = costParametersHandler.getCostParametersByApplication(false);
		final Set<ParameterWrapper> oneTimeUtilityParams = utilityHandler.getUtilityParametersByApplication(true);
		final Set<ParameterWrapper> annualUtilityParams = utilityHandler.getUtilityParametersByApplication(false);
		// The first cost and utility of each type are the standard parameters of the core, and the rest are added to them (P-18), as in decision trees
		if (DiseaseProgression.Type.ACUTE_MANIFESTATION.equals(getType())) {
			if (!oneTimeCostParams.isEmpty()) {
				paramMapping.put(StandardParameter.ONSET_COST, oneTimeCostParams.iterator().next());
			}
			if (!annualCostParams.isEmpty()) {
				log.warn("Annual cost parameters defined for acute manifestation "+ name() +". The following parameters were found: " + annualCostParams + ". These parameters will be ignored.");
			}
			if (!oneTimeUtilityParams.isEmpty()) {
				ParameterWrapper utilityParam = oneTimeUtilityParams.iterator().next();
				boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
				paramMapping.put(isDisutility ? StandardParameter.ONSET_DISUTILITY : StandardParameter.ONSET_UTILITY, utilityParam);
			}
			if (!annualUtilityParams.isEmpty()) {
				log.warn("Annual utility parameters defined for acute manifestation "+ name() +". The following parameters were found: " + annualUtilityParams + ". These parameters will be ignored.");
			}
			this.ownPayoffs = DESStrategyPayoffs.Payoffs.beyondTheFirst(oneTimeCostParams, Set.of(), oneTimeUtilityParams, Set.of());
		}
		else {
			if (!oneTimeCostParams.isEmpty()) {
				paramMapping.put(StandardParameter.ONSET_COST, oneTimeCostParams.iterator().next());
			}
			if (!annualCostParams.isEmpty()) {
				paramMapping.put(StandardParameter.ANNUAL_COST, annualCostParams.iterator().next());
			}
			if (!oneTimeUtilityParams.isEmpty()) {
				ParameterWrapper utilityParam = oneTimeUtilityParams.iterator().next();
				boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
				paramMapping.put(isDisutility ? StandardParameter.ONSET_DISUTILITY : StandardParameter.ONSET_UTILITY, utilityParam);
			}
			if (!annualUtilityParams.isEmpty()) {
				ParameterWrapper utilityParam = annualUtilityParams.iterator().next();
				boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
				paramMapping.put(isDisutility ? StandardParameter.ANNUAL_DISUTILITY : StandardParameter.ANNUAL_UTILITY, utilityParam);
			}
			this.ownPayoffs = DESStrategyPayoffs.Payoffs.beyondTheFirst(oneTimeCostParams, annualCostParams, oneTimeUtilityParams, annualUtilityParams);
		}
		// The general effects of the progression are conditional modifiers of the model (DESStateEffects, P-20)
		// The clinical diagnosis at the onset of a manifestation is decided by the detection of the disease (DESDetection, P-22): OSDi 1.4 has no
		// property for its probability of diagnosis, so the sensitivity of the diagnosis strategy of the manifestation is used (P-80)
		if (progressionWrapper.getTemporalConstraintForProgression().isPresent()) {
			TemporalConstraint temporalConstraint = progressionWrapper.getTemporalConstraintForProgression().get();
			if (temporalConstraint.startTime().isPresent()) {
				paramMapping.put(StandardParameter.DISEASE_PROGRESSION_ONSET_AGE, temporalConstraint.startTime().get());
			}
			if (temporalConstraint.endTime().isPresent()) {
				paramMapping.put(StandardParameter.DISEASE_PROGRESSION_END_AGE, temporalConstraint.endTime().get());
			}
		}

		initializeMortalityEffects();
		if (!DiseaseProgression.Type.ACUTE_MANIFESTATION.equals(getType())) {
			createInitialProportionParam(populationWrapper);
		}
	}

	/**
	 * Reads the effects of the progression on the mortality (phase 8.7 of docs/archive/osdi-1.4-transitions-plan.md): an increased mortality rate effect
	 * is the increased mortality rate of the progression, and a life expectancy reduction effect, its reduction of the life expectancy. While the
	 * progression is in the state of the patient, the death submodel combines them with those of the other progressions (according to the methods
	 * of the experiment) and with the modifications of the intervention. An instant death effect is a death transition (A6, phase 8.5). An acute
	 * manifestation is not in the state of the patient, so its effects on the mortality are ignored with a warning; with more than one effect of the
	 * same type, the first one is used, with a warning.
	 * @throws MalformedOSDiModelException If the effects cannot be read
	 * @throws UnsupportedOSDiFeatureException If the effects cannot be read
	 */
	private void initializeMortalityEffects() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Map<StandardParameter, java.util.List<EffectWrapper>> byType = new TreeMap<>();
		for (EffectWrapper effect : progressionWrapper.getEffects()) {
			if (EffectType.MORTALITY_RATE_EFFECT.equals(effect.getEffectType())) {
				byType.computeIfAbsent(StandardParameter.INCREASED_MORTALITY_RATE, k -> new java.util.ArrayList<>()).add(effect);
			}
			else if (EffectType.LIFE_EXPECTANCY_REDUCTION_EFFECT.equals(effect.getEffectType())) {
				byType.computeIfAbsent(StandardParameter.LIFE_EXPECTANCY_REDUCTION, k -> new java.util.ArrayList<>()).add(effect);
			}
		}
		for (Map.Entry<StandardParameter, java.util.List<EffectWrapper>> entry : byType.entrySet()) {
			final java.util.List<EffectWrapper> effects = entry.getValue();
			if (DiseaseProgression.Type.ACUTE_MANIFESTATION.equals(getType())) {
				log.warn("The acute manifestation " + name() + " defines effects on the mortality (" + effects + "), which are ignored: an acute manifestation is not in the state of the patient.");
				continue;
			}
			if (effects.size() > 1) {
				log.warn("More than one effect of the same type on the mortality defined for disease progression " + name() + " (" + effects + "). Only the first will be used.");
			}
			paramMapping.put(entry.getKey(), effects.get(0).getEffectMagnitude());
		}
	}

	private static final DiseaseProgression.Type getTypeFromWrapper(ClinicalProgressionWrapper progressionWrapper) {
		ClinicalProgressionType progressionType = progressionWrapper.getClinicalProgressionType();
		switch (progressionType) {
			case DEVELOPMENT:
				return DiseaseProgression.Type.DEVELOPMENT;
			case STAGE:
				return DiseaseProgression.Type.STAGE;
			case ACUTE_MANIFESTATION:
				return DiseaseProgression.Type.ACUTE_MANIFESTATION;
			case CHRONIC_MANIFESTATION:
				return DiseaseProgression.Type.CHRONIC_MANIFESTATION;
			default:
				break;
		}
		return null;
	}

	public OSDiDESModel getModel() {
		return (OSDiDESModel) super.getModel();
	}
	
	public ClinicalProgressionWrapper getProgressionWrapper() {
		return progressionWrapper;
	}

	/**
	 * Returns the developments whose sub-progression this progression is (hasSubProgression), i.e., its context, if it is a sub-development (OSDi-A22,
	 * P-73); an empty set otherwise
	 * @return the parent developments of this sub-development
	 */
	public Set<org.semanticweb.owlapi.model.IRI> getParentDevelopments() {
		final Set<org.semanticweb.owlapi.model.IRI> parents = new java.util.TreeSet<>();
		if (DiseaseProgression.Type.DEVELOPMENT.equals(getType())) {
			final es.ull.simulation.hta.osdi.ontology.OSDiWrapper wrap = getModel().getOwlWrapper();
			for (org.semanticweb.owlapi.model.IRI parent : wrap.getSubjectsForObjectProperty(es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_SUB_PROGRESSION)) {
				if (wrap.isInstanceOf(parent, es.ull.simulation.hta.osdi.ontology.OSDiClass.DEVELOPMENT)
					&& wrap.getValues(parent, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_SUB_PROGRESSION).contains(progressionWrapper.getIndividualIRI())) {
					parents.add(parent);
				}
			}
		}
		return parents;
	}

	/**
	 * Returns the initial proportion of this sub-development, which is a proportion within its parents (OSDi-A22, P-73), if any
	 * @return the initial proportion of this sub-development, or null if it is not a sub-development or has no initial proportion
	 */
	public ParameterWrapper getContextualInitialProportion() {
		return contextualInitialProportion;
	}

	private void createInitialProportionParam(PopulationWrapper populationWrapper) throws MalformedOSDiModelException {
		final Map<ClinicalProgressionWrapper, ParameterWrapper> initialProportions = populationWrapper.getInitialProportions();
		ParameterWrapper initialProportionParam = initialProportions.get(this.progressionWrapper);
		// The initial proportion declared from the element: the normalization (A20) relates it to the population after the wrappers were built
		if (initialProportionParam == null) {
			final java.util.Set<org.semanticweb.owlapi.model.IRI> declared = getModel().getOwlWrapper().getValues(progressionWrapper.getIndividualIRI(),
				es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_INITIAL_PROPORTION);
			if (!declared.isEmpty()) {
				try {
					if (getModel().getModelWrapper().getModelItem(declared.iterator().next()).orElse(null) instanceof ParameterWrapper param) {
						param.initialize();
						initialProportionParam = param;
					}
				} catch (es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException e) {
					throw new MalformedOSDiModelException("The initial proportion of " + progressionWrapper.getShortName() + " cannot be read: " + e.getMessage());
				}
			}
		}
		if (initialProportionParam != null) {
			if (getParentDevelopments().isEmpty()) {
				paramMapping.put(StandardParameter.DISEASE_PROGRESSION_INITIAL_PROPORTION, initialProportionParam);
			}
			else {
				contextualInitialProportion = initialProportionParam;
			}
		}
	}

	/**
	 * Returns true if every patient starts with this progression because it is the target of the interventions (decision D1) and the population
	 * does not declare its initial proportion, which is then assumed to be 1 (see {@link DESInterventionTarget}). If the population declares it,
	 * {@link DESInterventionTarget} has already checked that it is 1.
	 * @return true if the initial proportion of this progression is assumed to be 1 because it is the target of the interventions
	 */
	private boolean isTargetWithAssumedInitialProportion() {
		return getModel().isTarget(progressionWrapper) && !paramMapping.containsKey(StandardParameter.DISEASE_PROGRESSION_INITIAL_PROPORTION);
	}

	@Override
	public void createParameters() {
		for (ParameterTemplate paramDesc : paramMapping.keySet()) {
			final ParameterWrapper param = paramMapping.get(paramDesc);
			addUsedParameter(paramDesc, ParameterFactory.getParameterInstance(getModel(), param, paramDesc.getGroup()));
		}
		// A chronic target of the interventions is present in every patient at time 0 (D1)
		if (!DiseaseProgression.Type.ACUTE_MANIFESTATION.equals(getType()) && isTargetWithAssumedInitialProportion()) {
			addUsedParameter(StandardParameter.DISEASE_PROGRESSION_INITIAL_PROPORTION, "Initial proportion of the target of the interventions", "Assumption (D1)", 1.0);
		}
	}

	/**
	 * Returns the payoffs of the strategies of this progression in the arm of a patient (decision D2, see {@link DESStrategyPayoffs}). In a newborn
	 * screening model, a development is latent, so its strategies only apply once the patient is diagnosed (P-22, see {@link DESDetection}): the
	 * one-time payoffs of a development that appeared before are paid with the diagnosis (see {@link DESDetectionProcess})
	 */
	private DESStrategyPayoffs.Payoffs getStrategyPayoffs(Patient pat) {
		if (isLatent() && getModel().getDetection().defersLatentStrategies(pat)) {
			return DESStrategyPayoffs.Payoffs.NONE;
		}
		return getModel().getStrategyPayoffs().get(pat.getIntervention(), progressionWrapper.getIndividualIRI());
	}

	/**
	 * Returns true if this progression is latent: a development of a newborn screening model, whose strategies only apply once the patient is
	 * diagnosed (P-22, OSDi-D15). The one-time payoffs of the strategies of a latent development with a course are paid by its course, which
	 * starts at the diagnosis or at its onset, if later (see {@link OSDiPatientProcess}); its own one-time payoffs are paid at its onset, not
	 * deferred.
	 * @return true if this progression is a development of a newborn screening model
	 */
	public boolean isLatent() {
		return ClinicalProgressionType.DEVELOPMENT.equals(progressionWrapper.getClinicalProgressionType()) && getModel().getDetection().isActive();
	}

	/**
	 * Returns true if this progression has a course of strategies in the arm of the patient (P-21)
	 */
	private boolean hasCourse(Patient pat) {
		return getModel().getStrategyPayoffs().defersOneTimePayoffs(pat.getIntervention(), progressionWrapper.getIndividualIRI());
	}

	/**
	 * Returns the strategy payoffs whose one-time payoffs apply with the onset of this progression: none for a latent development with a course,
	 * whose course pays them
	 */
	private DESStrategyPayoffs.Payoffs getOnsetStrategyPayoffs(Patient pat) {
		return (isLatent() && hasCourse(pat)) ? DESStrategyPayoffs.Payoffs.NONE : getStrategyPayoffs(pat);
	}

	/**
	 * Adds the annual costs beyond the first one (P-18) and those of the strategies of the progression in the arm of the patient, while the patient
	 * has the progression (D2)
	 */
	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return super.getCostWithinPeriod(pat, initYear, endYear, discountRate) + ownPayoffs.getCostWithinPeriod(pat, initYear, endYear, discountRate)
			+ getStrategyPayoffs(pat).getCostWithinPeriod(pat, initYear, endYear, discountRate);
	}

	@Override
	public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return getStrategyPayoffs(pat).getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate,
			ownPayoffs.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate, super.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate)));
	}

	/**
	 * Returns true if the one-time payoffs of this progression in the arm of the patient are deferred until the course of its strategies settles
	 * (decision A of P-21, see {@link OSDiPatientProcess}); those of a latent development are not deferred (see {@link #isLatent()})
	 */
	private boolean defersOneTimePayoffs(Patient pat) {
		return hasCourse(pat) && !isLatent();
	}

	/**
	 * Adds the one-time costs beyond the first one (P-18) and those of the strategies of the progression in the arm of the patient, at its onset or
	 * with each episode (D2). They are deferred if the progression has a course of strategies in the arm (P-21, see {@link #getOnsetCost(Patient, double, Discount)})
	 */
	@Override
	public double getStartingCost(Patient pat, double time, Discount discountRate) {
		return defersOneTimePayoffs(pat) ? 0.0 : getOnsetCost(pat, time, discountRate);
	}

	/**
	 * Returns the one-time costs of this progression at its onset or with each episode, whether deferred or not (see {@link #getStartingCost(Patient, double, Discount)})
	 * @param pat A patient
	 * @param time The moment of the onset, in years
	 * @param discountRate The discount rate
	 * @return the one-time costs of this progression at its onset, discounted
	 */
	public double getOnsetCost(Patient pat, double time, Discount discountRate) {
		return super.getStartingCost(pat, time, discountRate) + ownPayoffs.getStartingCost(pat, time, discountRate) + getOnsetStrategyPayoffs(pat).getStartingCost(pat, time, discountRate);
	}

	/**
	 * Adds the annual disutilities beyond the first one (P-18) and those of the strategies of the progression in the arm of the patient (D2)
	 */
	@Override
	public double getAnnualDisutility(Patient pat) {
		return super.getAnnualDisutility(pat) + ownPayoffs.getAnnualDisutility(pat) + getStrategyPayoffs(pat).getAnnualDisutility(pat);
	}

	/**
	 * Adds the one-time disutilities beyond the first one (P-18) and those of the strategies of the progression in the arm of the patient, at its
	 * onset or with each episode (D2)
	 */
	@Override
	public double getStartingDisutility(Patient pat) {
		return defersOneTimePayoffs(pat) ? 0.0 : getOnsetDisutility(pat);
	}

	/**
	 * Returns the one-time disutility of this progression at its onset or with each episode, whether deferred or not (see {@link #getStartingDisutility(Patient)})
	 * @param pat A patient
	 * @return the one-time disutility of this progression at its onset
	 */
	public double getOnsetDisutility(Patient pat) {
		return super.getStartingDisutility(pat) + ownPayoffs.getStartingDisutility(pat) + getOnsetStrategyPayoffs(pat).getStartingDisutility(pat);
	}
	
}
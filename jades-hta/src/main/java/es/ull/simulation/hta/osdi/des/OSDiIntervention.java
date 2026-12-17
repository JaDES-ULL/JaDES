package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.factories.CostParametersHandler;
import es.ull.simulation.hta.osdi.des.factories.EffectFactory;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.des.factories.UtilityParametersHandler;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.ParameterTemplate;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.params.modifiers.CompositeParameterModifier;
import es.ull.simulation.hta.params.modifiers.ModifierOperation;
import es.ull.simulation.hta.params.modifiers.OperationParameterModifier;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * An intervention in the discrete event simulation. The intervention is applied at time 0 and is active during the whole simulation (decision D1 of
 * docs/archive/osdi-1.3-design.md): its effects modify the parameters of the patients of its arm from the start. Its annual payoffs apply from time 0, and its
 * one-time payoffs once, at time 0. If the interventions target an acute manifestation, the one-time payoffs of the intervention apply with each
 * episode of the target instead (including the episode at time 0), since each episode is treated, and its annual payoffs are ignored with a warning,
 * as in decision trees. Several costs or utilities of the same type are added, as in decision trees (P-18).
 */
public class OSDiIntervention extends Intervention {
	private final static OSDiLogger log = OSDiLogger.getLogger(OSDiIntervention.class);

	private final Set<EffectWrapper> effects;
	private final Map<ParameterTemplate, ParameterWrapper> paramMapping;
	private final InterventionWrapper interventionWrapper;
	private final CostParametersHandler costParametersHandler;
	private final UtilityParametersHandler utilityHandler;
	/** The costs and utilities of the intervention beyond the first one of each type, which are added to it (P-18) */
	private final DESStrategyPayoffs.Payoffs ownPayoffs;

	public OSDiIntervention(OSDiDESModel model, InterventionWrapper interventionWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		this(model, interventionWrapper, interventionWrapper.getCosts());
	}

	/**
	 * Creates an intervention whose own costs are some of those it declares (e.g., a screening intervention ignores its diagnosis costs, see
	 * {@link OSDiDetectionIntervention})
	 * @param model The model
	 * @param interventionWrapper The intervention
	 * @param ownCosts The own costs of the intervention
	 */
	protected OSDiIntervention(OSDiDESModel model, InterventionWrapper interventionWrapper, Set<ParameterWrapper> ownCosts) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(model, interventionWrapper.getShortName(), interventionWrapper.getDescription().orElse(interventionWrapper.getShortName()));
		this.interventionWrapper = interventionWrapper;
		// Strategy replacement effects (decision D2) do not modify parameters: they change the strategies of the arm (see DESStrategyPayoffs and
		// OSDiDetectionIntervention)
		this.effects = new TreeSet<>();
		for (EffectWrapper effect : interventionWrapper.getEffects()) {
			if (!EffectType.STRATEGY_REPLACEMENT_EFFECT.equals(effect.getEffectType())) {
				this.effects.add(effect);
			}
		}
		// Checks that the effects of the intervention can be combined (e.g., at most one of them replaces each parameter)
		for (EffectWrapper effect : effects) {
			for (IModelItemWrapper modifiedItem : effect.getModifiedItems()) {
				EffectWrapper.sortForParameter(modifiedItem, effects);
			}
		}
		initializeMortalityEffects(model);
		this.paramMapping = new TreeMap<>();

		this.costParametersHandler = new CostParametersHandler(ownCosts);
		this.utilityHandler = new UtilityParametersHandler(interventionWrapper.getUtilities());

		final Set<ParameterWrapper> oneTimeCostParams = costParametersHandler.getCostParametersByApplication(true);
		final Set<ParameterWrapper> annualCostParams = costParametersHandler.getCostParametersByApplication(false);
		final Set<ParameterWrapper> oneTimeUtilityParams = utilityHandler.getUtilityParametersByApplication(true);
		final Set<ParameterWrapper> annualUtilityParams = utilityHandler.getUtilityParametersByApplication(false);
		// An acute target is a sequence of episodes: the annual payoffs of the intervention are ignored (D1), as in decision trees
		final boolean ignoreAnnual = model.hasAcuteTarget();
		if (ignoreAnnual && (!annualCostParams.isEmpty() || !annualUtilityParams.isEmpty())) {
			final List<ParameterWrapper> annual = new ArrayList<>(annualCostParams);
			annual.addAll(annualUtilityParams);
			log.warn("The intervention " + interventionWrapper.getShortName() + ", whose target is an acute manifestation, defines annual costs or utilities (" + annual
				+ "), which are ignored: the intervention treats each episode, so only its one-time costs and utilities apply, with each episode.");
		}
		if (!oneTimeCostParams.isEmpty()) {
			paramMapping.put(StandardParameter.ONSET_COST, oneTimeCostParams.iterator().next());
		}
		if (!ignoreAnnual && !annualCostParams.isEmpty()) {
			paramMapping.put(StandardParameter.ANNUAL_COST, annualCostParams.iterator().next());
		}
		if (!oneTimeUtilityParams.isEmpty()) {
			ParameterWrapper utilityParam = oneTimeUtilityParams.iterator().next();
			boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
			paramMapping.put(isDisutility ? StandardParameter.ONSET_DISUTILITY : StandardParameter.ONSET_UTILITY, utilityParam);
		}
		if (!ignoreAnnual && !annualUtilityParams.isEmpty()) {
			ParameterWrapper utilityParam = annualUtilityParams.iterator().next();
			boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
			paramMapping.put(isDisutility ? StandardParameter.ANNUAL_DISUTILITY : StandardParameter.ANNUAL_UTILITY, utilityParam);
		}
		// The first cost and utility of each type are the standard parameters of the core, and the rest are added to them (P-18)
		this.ownPayoffs = DESStrategyPayoffs.Payoffs.beyondTheFirst(oneTimeCostParams, ignoreAnnual ? Set.of() : annualCostParams, oneTimeUtilityParams,
			ignoreAnnual ? Set.of() : annualUtilityParams);
	}

	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return super.getCostWithinPeriod(pat, initYear, endYear, discountRate) + ownPayoffs.getCostWithinPeriod(pat, initYear, endYear, discountRate);
	}

	@Override
	public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		return ownPayoffs.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate, super.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate));
	}

	@Override
	public double getStartingCost(Patient pat, double time, Discount discountRate) {
		return super.getStartingCost(pat, time, discountRate) + ownPayoffs.getStartingCost(pat, time, discountRate);
	}

	@Override
	public double getAnnualDisutility(Patient pat) {
		return super.getAnnualDisutility(pat) + ownPayoffs.getAnnualDisutility(pat);
	}

	@Override
	public double getStartingDisutility(Patient pat) {
		return super.getStartingDisutility(pat) + ownPayoffs.getStartingDisutility(pat);
	}

	public OSDiDESModel getModel() {
		return (OSDiDESModel) super.getModel();
	}
	
	public InterventionWrapper getInterventionWrapper() {
		return interventionWrapper;
	}

	/**
	 * Returns true if the effects of the intervention apply to a patient of its arm: on parameters, on the mortality and its instant deaths. By
	 * default, to every patient of the arm; the effects of a screening intervention only apply to its true positives (P-22, see
	 * {@link OSDiDetectionIntervention})
	 * @param pat A patient of the arm of the intervention
	 * @return true if the effects of the intervention apply to the patient
	 */
	public boolean appliesEffectsTo(Patient pat) {
		return true;
	}

	/**
	 * The one-time payoffs apply once, at time 0, unless the interventions target an acute manifestation: then they apply with each episode
	 * (see {@link #appliesOneTimePayoffsOn(DiseaseProgression)})
	 */
	@Override
	public boolean appliesOneTimePayoffsAtStart() {
		return !getModel().hasAcuteTarget();
	}

	/**
	 * The one-time payoffs apply with each episode of the acute manifestation that the interventions target, including the episode at time 0 (D1)
	 */
	@Override
	public boolean appliesOneTimePayoffsOn(DiseaseProgression progression) {
		return getModel().hasAcuteTarget() && getModel().getTargetProgression().get().equals(progression);
	}
	
	/**
	 * Applies the effects of the intervention on the mortality to the background mortality of its patients (phase 8 of
	 * docs/archive/osdi-1.4-transitions-plan.md), with the modifications of the intervention that every death submodel uses (see
	 * {@link OSDiDeathSubmodel}): an increased mortality rate effect multiplies the mortality rate, and a life expectancy reduction effect subtracts
	 * years from the life expectancy, as the effects of the progressions do. They do not modify an attribute. An instant death effect kills the
	 * patients of the arm of the intervention when it is applied (see {@link #createInstantDeath(OSDiDESModel, String, String)}).
	 * @param model The model
	 */
	/**
	 * Creates the death transition of an instant death effect of the intervention (P-19): the patients of its arm die with the probability of the
	 * effect when the intervention is applied, at the same moment as its one-time payoffs. That is at time 0 or, if the target of the
	 * interventions is an acute manifestation, with each episode of the target, which the intervention treats. The death is decided with a common
	 * random number of the patient for the effect (and the episode)
	 * @param model The model
	 * @param name The name of the effect
	 * @param probability The name of the parameter of the probability of death
	 */
	private void createInstantDeath(OSDiDESModel model, String name, String probability) {
		final es.ull.simulation.hta.progression.Disease disease = model.getDisease(model.getModelWrapper().getDiseaseIndividuals().iterator().next().getShortName());
		final String description = "Instant death caused by the intervention " + name();
		if (model.hasAcuteTarget()) {
			final CanonicalPathwayCondition inArm = new CanonicalPathwayCondition(model, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(name()));
			new es.ull.simulation.hta.progression.DiseaseProgressionExit(model, name, description, disease, OSDiHazardCalculator.instant(model),
				new TriggeredCondition(name, model.getTargetProgression().get(), null, probability, inArm));
		}
		else {
			new es.ull.simulation.hta.progression.DiseaseProgressionExit(model, name, description, disease, OSDiHazardCalculator.instant(model),
				new InterventionDeathCondition(name, this, probability));
		}
	}

	private void initializeMortalityEffects(OSDiDESModel model) {
		final CompositeParameterModifier mortalityRisk = new CompositeParameterModifier();
		final CompositeParameterModifier lifeExpectancy = new CompositeParameterModifier();
		for (EffectWrapper effect : effects) {
			final String magnitude = effect.getEffectMagnitude().getShortName();
			switch (effect.getEffectType()) {
				case MORTALITY_RATE_EFFECT:
					mortalityRisk.add(new OperationParameterModifier(ModifierOperation.MULTIPLY, model, magnitude, this::appliesEffectsTo));
					break;
				case LIFE_EXPECTANCY_REDUCTION_EFFECT:
					lifeExpectancy.add(new OperationParameterModifier(ModifierOperation.SUBTRACT, model, magnitude, this::appliesEffectsTo));
					break;
				case INSTANT_DEATH_EFFECT:
					createInstantDeath(model, effect.getShortName(), magnitude);
					break;
				default:
					break;
			}
		}
		if (!mortalityRisk.getModifiers().isEmpty()) {
			setMortalityRiskModification(mortalityRisk);
		}
		if (!lifeExpectancy.getModifiers().isEmpty()) {
			setLifeExpectancyModification(lifeExpectancy);
		}
	}

	@Override
	public void createParameters() {
		for (EffectWrapper mod : effects) {
			model.addParameter(EffectFactory.getParameterModifierInstance(getModel(), mod, ParameterGroup.MODIFIER));
		}
		for (ParameterTemplate paramDesc : paramMapping.keySet()) {
			final ParameterWrapper param = paramMapping.get(paramDesc);
			addUsedParameter(paramDesc, ParameterFactory.getParameterInstance(getModel(), param, paramDesc.getGroup()));
		}
	}		
}
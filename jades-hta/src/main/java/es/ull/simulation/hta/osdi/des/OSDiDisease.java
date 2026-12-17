package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.factories.CostParametersHandler;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.des.factories.UtilityParametersHandler;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ResourceUsageSKOSCategory;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.ParameterTemplate;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.Disease;

public class OSDiDisease extends Disease {
	final private Map<ParameterTemplate, ParameterWrapper> paramMapping;
	final OSDiWrapper wrap;
	final private DiseaseWrapper diseaseWrapper;
	final private CostParametersHandler	costParametersHandler;
	final private UtilityParametersHandler utilityHandler;
	/** The annual costs and utilities and the diagnosis costs of the disease beyond the first one of each type, which are added to it (P-18) */
	final private DESStrategyPayoffs.Payoffs ownPayoffs;
	/** The instant death effects of the disease, which kill the patients with the disease at time 0 (P-77) */
	final private List<EffectWrapper> instantDeaths;
	private static final OSDiLogger log = OSDiLogger.getLogger(OSDiDisease.class);

	public OSDiDisease(OSDiDESModel model, DiseaseWrapper diseaseWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(model, diseaseWrapper.getShortName(), diseaseWrapper.getDescription().orElse(""));
		paramMapping = new TreeMap<>();
		wrap = model.getOwlWrapper();
		this.diseaseWrapper = diseaseWrapper;
		this.costParametersHandler = new CostParametersHandler(diseaseWrapper.getCosts());
		this.utilityHandler = new UtilityParametersHandler(diseaseWrapper.getUtilities());

		// Create parameters: the first cost and utility of each type are the standard parameters of the core, and the rest are added to them (P-18)
		final Set<ParameterWrapper> annualCostParams = costParametersHandler.getCostParametersByApplication(false);
		if (!annualCostParams.isEmpty()) {
			paramMapping.put(StandardParameter.ANNUAL_COST, annualCostParams.iterator().next());
		}
		final Set<ParameterWrapper> diagnosisCostParams = costParametersHandler.getCostParametersByCategoryAndApplication(ResourceUsageSKOSCategory.DIAGNOSIS, true);
		if (!diagnosisCostParams.isEmpty()) {
			paramMapping.put(StandardParameter.DISEASE_DIAGNOSIS_COST, diagnosisCostParams.iterator().next());
		}

		final Set<ParameterWrapper> utilityParams = utilityHandler.getUtilityParametersByApplication(false);
		if (!utilityParams.isEmpty()) {
			ParameterWrapper utilityParam = utilityParams.iterator().next();
			boolean isDisutility = ((SpecificInformationForUtility) utilityParam.getSpecificInformation()).isDisutility();
			paramMapping.put(isDisutility ? StandardParameter.ANNUAL_DISUTILITY : StandardParameter.ANNUAL_UTILITY, utilityParam);
		}
		// The diagnosis costs are the one-time costs of the disease, applied when the patient is diagnosed
		this.ownPayoffs = DESStrategyPayoffs.Payoffs.beyondTheFirst(diagnosisCostParams, annualCostParams, Set.of(), utilityParams);
		this.instantDeaths = new ArrayList<>();
		initializeMortalityEffects();
	}

	/**
	 * Reads the effects of the disease on the mortality (P-77): its increased mortality rate and its life expectancy reduction apply to every
	 * patient with the disease, combined with those of the progressions (see {@link es.ull.simulation.hta.progression.calculator.MortalityModifiers});
	 * its instant death effects are created by {@link #createInstantDeaths()}.
	 */
	private void initializeMortalityEffects() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Map<StandardParameter, List<EffectWrapper>> byType = new TreeMap<>();
		for (EffectWrapper effect : diseaseWrapper.getEffects()) {
			if (EffectType.MORTALITY_RATE_EFFECT.equals(effect.getEffectType())) {
				byType.computeIfAbsent(StandardParameter.INCREASED_MORTALITY_RATE, k -> new ArrayList<>()).add(effect);
			}
			else if (EffectType.LIFE_EXPECTANCY_REDUCTION_EFFECT.equals(effect.getEffectType())) {
				byType.computeIfAbsent(StandardParameter.LIFE_EXPECTANCY_REDUCTION, k -> new ArrayList<>()).add(effect);
			}
			else if (EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType())) {
				instantDeaths.add(effect);
			}
		}
		for (Map.Entry<StandardParameter, List<EffectWrapper>> entry : byType.entrySet()) {
			if (entry.getValue().size() > 1) {
				log.warn("More than one effect of the same type on the mortality defined for the disease " + name() + " (" + entry.getValue() + "). Only the first will be used.");
			}
			paramMapping.put(entry.getKey(), entry.getValue().get(0).getEffectMagnitude());
		}
	}

	/**
	 * Creates the death transitions of the instant death effects of the disease (P-77): the patients with the disease die with the probability of
	 * the effect at time 0, when they enter the simulation with the disease, as in decision trees. If the interventions target an element of
	 * the disease (D1), the onset of the disease happened before the simulation, so its instant deaths are ignored, as in decision trees.
	 */
	public void createInstantDeaths() {
		for (EffectWrapper effect : instantDeaths) {
			if (getModel().getTarget().isPresent()) {
				log.warn("The instant death effect " + effect.getShortName() + " of the disease " + name() + " is ignored: the interventions target "
					+ getModel().getTarget().get().getShortName() + ", so the onset of the disease happened before the simulation.");
				continue;
			}
			new es.ull.simulation.hta.progression.DiseaseProgressionExit(getModel(), effect.getShortName(), "Instant death caused by the disease " + name(), this,
				OSDiHazardCalculator.instant(getModel()), new DiseaseDeathCondition(effect.getShortName(), this, effect.getEffectMagnitude().getShortName()));
		}
	}

	/**
	 * The diseases of OSDi schedule their progression by cumulative hazard (phase 8.1 of docs/archive/osdi-1.4-transitions-plan.md): risks may increase or
	 * decrease, pathways whose condition stops holding cancel their events, and competing pathways towards the same progression add their hazards
	 */
	@Override
	public boolean usesCumulativeHazard() {
		return true;
	}

	public DiseaseWrapper getDiseaseWrapper() {
		return diseaseWrapper;
	}

	public OSDiDESModel getModel() {
		return (OSDiDESModel) super.getModel();
	}
	
	@Override
	public void createParameters() {
		for (EffectWrapper effect : instantDeaths) {
			getModel().addParameter(ParameterFactory.getParameterInstance(getModel(), effect.getEffectMagnitude(), ParameterGroup.MODIFIER));
		}
		for (ParameterTemplate paramDesc : paramMapping.keySet()) {
			final ParameterWrapper param = paramMapping.get(paramDesc);
			addUsedParameter(paramDesc, ParameterFactory.getParameterInstance(getModel(), param, paramDesc.getGroup()));
		}
	}

	/**
	 * Returns the payoffs of the strategies of this disease in the arm of a patient (decision D2, see {@link DESStrategyPayoffs}). In a newborn
	 * screening model, the disease is latent, so its strategies only apply once the patient is diagnosed (P-22, see {@link DESDetection})
	 */
	private DESStrategyPayoffs.Payoffs getStrategyPayoffs(Patient pat) {
		if (getModel().getDetection().defersLatentStrategies(pat)) {
			return DESStrategyPayoffs.Payoffs.NONE;
		}
		return getModel().getStrategyPayoffs().get(pat.getIntervention(), diseaseWrapper.getIndividualIRI());
	}

	/**
	 * Adds the annual costs beyond the first one (P-18) and those of the strategies of the disease in the arm of the patient, from time 0 (D2)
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
	 * Adds the diagnosis costs beyond the first one (P-18), applied when the patient is diagnosed
	 */
	@Override
	public double getStartingCost(Patient pat, double time, Discount discountRate) {
		return super.getStartingCost(pat, time, discountRate) + ownPayoffs.getStartingCost(pat, time, discountRate);
	}

	/**
	 * Returns true if the one-time payoffs of the strategies of this disease in the arm of the patient are deferred until the course of its strategies
	 * settles (decision A of P-21, see {@link OSDiPatientProcess})
	 */
	private boolean defersOneTimePayoffs(Patient pat) {
		return getModel().getStrategyPayoffs().defersOneTimePayoffs(pat.getIntervention(), diseaseWrapper.getIndividualIRI());
	}

	/**
	 * Returns true if the one-time payoffs of the strategies of the disease do not apply at time 0: if they are deferred until the course of its
	 * strategies settles (P-21), or until the diagnosis in a newborn screening model, which pays them (P-22, see {@link DESDetectionProcess})
	 */
	private boolean skipsStartOfSimulation(Patient pat) {
		return defersOneTimePayoffs(pat) || getModel().getDetection().isActive();
	}

	/**
	 * The one-time costs of the strategies of the disease in the arm of the patient apply at time 0 (D2), unless they are deferred (P-21, P-22)
	 */
	@Override
	public double getStartOfSimulationCost(Patient pat, double time, Discount discountRate) {
		return skipsStartOfSimulation(pat) ? 0.0 : getStrategyPayoffs(pat).getStartingCost(pat, time, discountRate);
	}

	/**
	 * Adds the annual disutilities beyond the first one (P-18) and those of the strategies of the disease in the arm of the patient (D2)
	 */
	@Override
	public double getAnnualDisutility(Patient pat) {
		return super.getAnnualDisutility(pat) + ownPayoffs.getAnnualDisutility(pat) + getStrategyPayoffs(pat).getAnnualDisutility(pat);
	}

	/**
	 * The one-time disutilities of the strategies of the disease in the arm of the patient apply at time 0 (D2)
	 */
	@Override
	public double getStartOfSimulationDisutility(Patient pat) {
		return skipsStartOfSimulation(pat) ? 0.0 : getStrategyPayoffs(pat).getStartingDisutility(pat);
	}
}
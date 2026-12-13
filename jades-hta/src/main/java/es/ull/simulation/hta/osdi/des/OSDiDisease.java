package es.ull.simulation.hta.osdi.des;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.factories.CostParametersHandler;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.des.factories.UtilityParametersHandler;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ResourceUsageSKOSCategory;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.params.Discount;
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
		for (ParameterTemplate paramDesc : paramMapping.keySet()) {
			final ParameterWrapper param = paramMapping.get(paramDesc);
			addUsedParameter(paramDesc, ParameterFactory.getParameterInstance(getModel(), param, paramDesc.getGroup()));
		}
	}

	/**
	 * Returns the payoffs of the strategies of this disease in the arm of a patient (decision D2, see {@link DESStrategyPayoffs})
	 */
	private DESStrategyPayoffs.Payoffs getStrategyPayoffs(Patient pat) {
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
	 * The one-time costs of the strategies of the disease in the arm of the patient apply at time 0 (D2)
	 */
	@Override
	public double getStartOfSimulationCost(Patient pat, double time, Discount discountRate) {
		return getStrategyPayoffs(pat).getStartingCost(pat, time, discountRate);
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
		return getStrategyPayoffs(pat).getStartingDisutility(pat);
	}
}
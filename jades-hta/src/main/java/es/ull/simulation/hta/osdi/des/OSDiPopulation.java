package es.ull.simulation.hta.osdi.des;

import java.util.Set;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.des.factories.UtilityParametersHandler;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.EpidemiologicCharacterizationType;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiDataProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterNatureType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.DeterministicParameterData;
import es.ull.simulation.hta.osdi.ontology.PopulationWrapper;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.populations.StdPopulation;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;
import simkit.random.DiscreteRandomVariate;
import simkit.random.RandomVariate;
import simkit.random.RandomVariateFactory;

public class OSDiPopulation extends StdPopulation {
	/** The minimum age of a population that does not declare it: no limit, so that it never changes the age that the population declares (e.g., newborns) */
	private static final double UNDEFINED_MIN_AGE = 0.0;
	/** The life expectancy of the population, if it declares it */
	private ParameterWrapper lifeExpectancyWrapper = null;
	private final static OSDiLogger log = OSDiLogger.getLogger(OSDiPopulation.class);
	/** The distribution of the initial age of each patient: a constant or a first-order distribution; null if the age is common to the patients of each simulation (see {@link #commonAgeWrapper}) */
	private final RandomVariate ageVariate;
	/** The age parameter when it is second-order or calculated: its value is the age of every patient of a simulation; null otherwise (see {@link #initializeAgeVariate}) */
	private final ParameterWrapper commonAgeWrapper;
	/** The parameter that defines the sex of the patients: the proportion of women, or a first-order discrete distribution; null if the population does not declare it */
	private final ParameterWrapper sexWrapper;
	/** The distribution of the sex when the sex parameter is first-order; null otherwise (see {@link #getSexVariate(Patient)}) */
	private final DiscreteRandomVariate sexVariate;
	private final Set<ParameterWrapper> epidemParams;
	private final ParameterWrapper utilityParam;
	private final Set<ParameterWrapper> attributeValues;
	private final OSDiDisease disease;
	
	public OSDiPopulation(OSDiDESModel model, PopulationWrapper populationWrapper, OSDiDisease disease) throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
		super(model, populationWrapper.getShortName(), populationWrapper.getDescription().orElse(""), disease);
		this.disease = disease;
		if (populationWrapper.getMinAge().isPresent()) {
			setMinAge(populationWrapper.getMinAge().getAsDouble());
		} else {
			log.warn(populationWrapper.getShortName(), OSDiDataProperty.HAS_MIN_AGE, "Invalid or not defined minimum age format for population " + populationWrapper.getShortName() + ". Using default value " + UNDEFINED_MIN_AGE);
			setMinAge(UNDEFINED_MIN_AGE);
		}
		if (populationWrapper.getMaxAge().isPresent()) {
			setMaxAge(populationWrapper.getMaxAge().getAsDouble());
		} else {
			log.warn(populationWrapper.getShortName(), OSDiDataProperty.HAS_MAX_AGE, "Invalid or not defined maximum age format for population " + populationWrapper.getShortName() + ". Using default value " + super.getMaxAge());
			setMaxAge(super.getMaxAge());
		}
		 // TODO(P-39): only initially assigned attributes are defined, i.e., attributes whose value does not change during the simulation
		// Process population age
		// Decision D10: if the population does not declare an age, an initial age of 18 years is assumed, with a warning
		final java.util.Optional<ParameterWrapper> ageWrapper = populationWrapper.getAgeParameter();
		if (ageWrapper.isEmpty()) {
			log.warn("The population " + populationWrapper.getShortName() + " does not define an age. An initial age of " + PopulationWrapper.DEFAULT_AGE + " is assumed.");
		}
		this.commonAgeWrapper = ageWrapper.filter(age -> ParameterNatureType.SECOND_ORDER.equals(age.getNature()) || ParameterNatureType.CALCULATED.equals(age.getNature())).orElse(null);
		this.ageVariate = initializeAgeVariate(populationWrapper.getShortName(), ageWrapper);
		// Process population sex. Decision D10: if the population does not declare its sex, a proportion of women of 0.5 is assumed, with a warning
		this.sexWrapper = populationWrapper.getSexParameter().orElse(null);
		if (sexWrapper == null) {
			log.warn("The population " + populationWrapper.getShortName() + " does not define its sex. A proportion of women of " + PopulationWrapper.DEFAULT_PROPORTION_OF_WOMEN + " is assumed.");
		}
		this.sexVariate = initializeSexVariate(populationWrapper.getShortName());
		
		this.utilityParam = getAndCheckUtilityParam(populationWrapper);
		if (utilityParam != null)
			setUsedParameterName(StandardParameter.POPULATION_BASE_UTILITY, utilityParam.getShortName());
		
		this.epidemParams = populationWrapper.getEpidemiologicalCharacterizationOfDisease(disease.getDiseaseWrapper());
		
		// Process other attribute values
		attributeValues = populationWrapper.getAttributeValues();
		this.lifeExpectancyWrapper = populationWrapper.getLifeExpectancy().orElse(null);
	}
	
	public OSDiDESModel getModel() {
		return (OSDiDESModel) super.getModel();
	}

	/**
	 * Returns the distribution of the initial age of the patients ([OSDi-S8](docs/adr/osdi-s08-age-of-the-population.md)):
	 * <ul>
	 * <li>A deterministic age is the age of every patient.</li>
	 * <li>A first-order age is the heterogeneity of the age in the population: it is sampled for each patient.</li>
	 * <li>A second-order age is the uncertainty on the age of the population, like any other second-order parameter: it is sampled once per
	 * simulation (its expected value in the base case), and every patient of the simulation has that age. A warning recommends a first-order
	 * age, since a discrete event simulation can represent the heterogeneity.</li>
	 * <li>A calculated age is the value of its expression, the same for every patient of a simulation.</li>
	 * </ul>
	 * In every case, the age is limited to the minimum and maximum ages of the population (see {@link StdPopulation#getInitAge(Patient)}).
	 * @param populationName The name of the population, for the messages
	 * @param ageWrapper The age parameter of the population, if it declares it
	 * @return The distribution of the initial age; null if the age is second-order or calculated (see {@link #getBaselineAgeVariate(Patient)})
	 */
	private RandomVariate initializeAgeVariate(String populationName, java.util.Optional<ParameterWrapper> ageWrapper) {
		if (ageWrapper.isEmpty()) {
			return RandomVariateFactory.getInstance("ConstantVariate", PopulationWrapper.DEFAULT_AGE);
		}
		if (commonAgeWrapper == null) {
			return ParameterFactory.getRandomVariateInstance(ageWrapper.get());
		}
		if (ParameterNatureType.SECOND_ORDER.equals(commonAgeWrapper.getNature())) {
			log.warn("The age " + commonAgeWrapper.getShortName() + " of the population " + populationName + " is a second-order parameter: it is the uncertainty on the age of the population,"
				+ " so every patient of a simulation has the same age (its expected value in the base case). Use a first-order parameter to define the heterogeneity of the age in a discrete event simulation.");
		}
		return null;
	}

	/**
	 * Checks the sex parameter of the population and, if it is a first-order parameter, returns its distribution.
	 * The sex parameter represents the heterogeneity of the sex in the population (first-order uncertainty), with 0 for men and 1 for women:
	 * <ul>
	 * <li>A first-order parameter must be a discrete distribution (e.g., Bernoulli), which is sampled for each patient.</li>
	 * <li>Any other parameter (deterministic, second-order or calculated) is the proportion of women, p, which is the parameter of a
	 * Bernoulli distribution sampled for each patient. A second-order parameter defines the uncertainty on the true proportion: it is
	 * sampled once per simulation (its expected value in the base case), and the value is then used as the parameter of the Bernoulli.</li>
	 * </ul>
	 * @param populationName The name of the population, for the messages
	 * @return The distribution of the sex if the sex parameter is first-order; null otherwise
	 * @throws MalformedOSDiModelException If a first-order parameter is not a discrete distribution, or a deterministic proportion of women
	 * is not between 0 and 1
	 */
	private DiscreteRandomVariate initializeSexVariate(String populationName) throws MalformedOSDiModelException {
		if (sexWrapper == null) {
			return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), PopulationWrapper.DEFAULT_PROPORTION_OF_WOMEN);
		}
		if (ParameterNatureType.FIRST_ORDER.equals(sexWrapper.getNature())) {
			if (ParameterFactory.getRandomVariateInstance(sexWrapper) instanceof DiscreteRandomVariate discrete) {
				return discrete;
			}
			throw new MalformedOSDiModelException("The sex parameter " + sexWrapper.getShortName() + " of the population " + populationName
				+ " is a first-order parameter, so it must be a discrete distribution (e.g., Bernoulli). Use a deterministic or second-order parameter to define the proportion of women.");
		}
		if (sexWrapper.getParameterNatureData() instanceof DeterministicParameterData data && (data.value() < 0.0 || data.value() > 1.0)) {
			throw new MalformedOSDiModelException("The sex parameter " + sexWrapper.getShortName() + " of the population " + populationName
				+ " must be a proportion of women between 0 and 1. Found " + data.value());
		}
		return null;
	}

	/**
	 * Registers the attributes of the patients with their names (phase 8 of docs/archive/osdi-1.4-transitions-plan.md), so expressions and effects refer
	 * to an attribute by its name (e.g., Attribute_HbA1c):
	 * <ul>
	 * <li>The value of each attribute that the population uses (usesAttributeValue), mapped to its attribute by isValueOfAttribute, is registered
	 * once, with the name of the attribute and the nature of the parameter: a deterministic value is the value of every patient; a first-order
	 * one, the value of each patient; a second-order one, a value common to every patient in each simulation. It does not change with time
	 * (the dynamics of the attributes are planned for version 1.5), and the effects of the interventions on the attribute apply to it.</li>
	 * <li>The age (Attribute_Age) is the current age of the patient, and the sex (Attribute_Sex), its sex (0 for men, 1 for women): the population
	 * draws them from its age and its proportion of women (hasAge, hasSex), which are not values of each patient.</li>
	 * <li>The remaining life expectancy (Attribute_LifeExpectancy), if the population declares its life expectancy (hasLifeExpectancy): the
	 * initial one minus the time elapsed. It also defines the background mortality (see {@link OSDiDeathSubmodel}).</li>
	 * </ul>
	 */
	private void registerAttributes() {
		final java.util.Map<String, ParameterWrapper> byAttribute = new java.util.TreeMap<>();
		for (ParameterWrapper attrWrapper : attributeValues) {
			if (!(attrWrapper.getSpecificInformation() instanceof ParameterWrapper.SpecificInformationForAttributeValue info)) {
				throw new IllegalStateException("The parameter " + attrWrapper.getShortName() + " is used as the value of an attribute by the population " + name()
					+ ", but it does not declare its attribute (isValueOfAttribute).");
			}
			final String attribute = info.attributeIRI().getShortForm();
			if (byAttribute.put(attribute, attrWrapper) != null) {
				throw new IllegalStateException("The population " + name() + " uses two values of the attribute " + attribute + ".");
			}
			model.addParameter(ParameterFactory.getParameterInstance(getModel(), attrWrapper, ParameterGroup.ATTRIBUTE, attribute));
		}
		model.addParameter(new AttributeParameter(model, "Attribute_Age", "Current age of the patient", pat -> pat.getAge()));
		model.addParameter(new AttributeParameter(model, "Attribute_Sex", "Sex of the patient (0 for men, 1 for women)", pat -> (double) pat.getSex()));
		if (lifeExpectancyWrapper != null) {
			model.addParameter(ParameterFactory.getParameterInstance(getModel(), lifeExpectancyWrapper, ParameterGroup.OTHER));
			final String initial = lifeExpectancyWrapper.getShortName();
			model.addParameter(new AttributeParameter(model, OSDiDeathSubmodel.LIFE_EXPECTANCY, "Remaining life expectancy of the patient",
				pat -> model.getParameterValue(initial, pat) - (pat.getAge() - pat.getInitAge())));
		}
	}

	@Override
	public void createParameters() {
		registerAttributes();
		// A second-order or calculated age is a parameter of the population, common to the patients of each simulation (see initializeAgeVariate)
		if (commonAgeWrapper != null) {
			registerWithDependencies(commonAgeWrapper);
		}
		// The proportion of women is a parameter of the population, not an attribute of each patient (see initializeSexVariate)
		if (sexVariate == null) {
			model.addParameter(ParameterFactory.getParameterInstance(getModel(), sexWrapper, ParameterGroup.OTHER));
		}
		if (epidemParams.isEmpty()) {
			log.warn("No valid epidemiological parameter found for population " + name() + " and disease " + disease.name() + ". We will assume a full prevalence for the population and disease.");
		}
		else {
			// TODO(P-51): only the first epidemiological parameter found is used; choose the best suited one when there are several
			ParameterWrapper epidemParam = epidemParams.iterator().next();
			OSDiDataItemType epidemType = epidemParam.getDataItemType();
			EpidemiologicCharacterizationType epidemiologicalCharacterization = EpidemiologicCharacterizationType.fromDataItemType(epidemType);
			switch (epidemiologicalCharacterization) {
				case PREVALENCE:
					StandardParameter.PREVALENCE.addToModel(model, ParameterFactory.getParameterInstance(getModel(), epidemParam, ParameterGroup.RISK));
					break;
				case BIRTH_PREVALENCE:
					StandardParameter.BIRTH_PREVALENCE.addToModel(model, ParameterFactory.getParameterInstance(getModel(), epidemParam, ParameterGroup.RISK));
					break;
				case INCIDENCE:
					StandardParameter.INCIDENCE.addToModel(model, ParameterFactory.getParameterInstance(getModel(), epidemParam, ParameterGroup.RISK));
					break;
				default:
					break;
			}
		}

		if (utilityParam != null)
			addUsedParameter(StandardParameter.POPULATION_BASE_UTILITY, ParameterFactory.getParameterInstance(getModel(), utilityParam, StandardParameter.POPULATION_BASE_UTILITY.getGroup())); 
	}
	
	/**
	 * Registers the base utility associated to the population by extracting the information from the ontology. 
	 * @throws MalformedOSDiModelException When there was a problem parsing the ontology
	 * @throws UnsupportedOSDiFeatureException 
	 */
	private ParameterWrapper getAndCheckUtilityParam(PopulationWrapper populationWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		if (populationWrapper.getUtilities().isEmpty()) { 
			return null;
		}
		// We expect just one utility parameter
		UtilityParametersHandler utilityHandler = new UtilityParametersHandler(populationWrapper.getUtilities());
		Set<ParameterWrapper> utilityParams = utilityHandler.getUtilityParametersByTypeAndApplication(false, false);
		if (utilityParams.isEmpty()) {
			if (!utilityHandler.getUtilityParametersByApplication(true).isEmpty())
				log.warn("Population " + populationWrapper.getShortName() + " defines at least one-time utility but no annual utility. Only annual utilities should be associated to a population. Ignoring the one-time utility defined and not using any base utility for the population.");
			if (!utilityHandler.getUtilityParametersByType(false).isEmpty())
				log.warn("Population " + populationWrapper.getShortName() + " defines at least one disutility but no regular utility. Only regular utilities should be associated to a population. Ignoring the disutility defined and not using any base utility for the population.");
			return null;
		}
		if (utilityParams.size() > 1) {
			log.warn("Population " + populationWrapper.getShortName() + " defines more than one regular annual utility. Only the first one found will be used. The following parameters were found: " + utilityParams);
		}
		return utilityParams.iterator().next();
	}

	/**
	 * Returns the distribution of the sex of the patients (0 for men, 1 for women). It is called once per simulation (see
	 * {@link StdPopulation#getSex(Patient)}), so a second-order proportion of women is sampled once per simulation and then used as the
	 * parameter of a Bernoulli distribution, which is sampled for each patient (see {@link #initializeSexVariate(String)}).
	 */
	@Override
	protected DiscreteRandomVariate getSexVariate(Patient pat) {
		if (sexVariate != null) {
			return sexVariate;
		}
		return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), getModel().getParameterValue(sexWrapper.getShortName(), pat));
	}
	
	@Override
	protected DiscreteRandomVariate getDiseaseVariate(Patient pat) {
		if (!epidemParams.isEmpty())
			return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), model.getParameterValue(epidemParams.iterator().next().getShortName(), pat));
		return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), 1.0);
	}
	
	@Override
	protected DiscreteRandomVariate getDiagnosedVariate(Patient pat) {
		// In a newborn screening model, every patient starts undiagnosed: the disease is detected by the screening or clinically (P-22)
		if (DESDetection.isNewbornScreening(getModel().getModelWrapper())) {
			return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), 0.0);
		}
		// TODO(P-51): distinguish true and apparent epidemiological parameters
		return RandomVariateFactory.getDiscreteRandomVariateInstance("BernoulliVariate", getCommonRandomNumber(), 1.0);
	}
	
	/**
	 * Registers a parameter and, if it is calculated, the parameters that its expression depends on (dependsOn), recursively
	 * @param param The parameter
	 */
	private void registerWithDependencies(ParameterWrapper param) {
		model.addParameter(ParameterFactory.getParameterInstance(getModel(), param, ParameterGroup.OTHER));
		if (param.getParameterNatureData() instanceof ParameterWrapper.CalculatedParameterData data) {
			for (ParameterWrapper dependency : data.dependantParameters()) {
				registerWithDependencies(dependency);
			}
		}
	}

	/**
	 * Returns the distribution of the initial age of the patients. It is called once per simulation (see {@link StdPopulation#getInitAge(Patient)}),
	 * so a second-order or calculated age is evaluated once per simulation and is the age of every patient of the simulation (see
	 * {@link #initializeAgeVariate}).
	 */
	@Override
	protected RandomVariate getBaselineAgeVariate(Patient pat) {
		if (ageVariate != null) {
			return ageVariate;
		}
		return RandomVariateFactory.getInstance("ConstantVariate", getModel().getParameterValue(commonAgeWrapper.getShortName(), pat));
	}

	/**
	 * The background mortality: from the life expectancy of the population, if it declares it, or from the Spanish life tables (see
	 * {@link OSDiDeathSubmodel}). It is created by the constructor of the superclass, before the fields of this class are set, so it decides when
	 * it is used
	 */
	@Override
	public TimeToEventCalculator initializeDeathCharacterization() {
		return new OSDiDeathSubmodel(getModel());
	}

}
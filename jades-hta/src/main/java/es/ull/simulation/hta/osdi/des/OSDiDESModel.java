/**
 * 
 */
package es.ull.simulation.hta.osdi.des;

import java.util.Collection;
import java.util.Optional;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.slf4j.Logger;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.des.factories.InterventionFactory;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.OSDiExperimentConfigurationProvider;
import es.ull.simulation.hta.osdi.des.factories.DiseaseFactory;
import es.ull.simulation.hta.osdi.des.factories.PopulationFactory;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.ExperimentWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.TransitionVocabularyGuard;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.PopulationWrapper;
import es.ull.simulation.hta.params.Parameter;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * A DES model that is created from an OSDi model. It uses the OSDiWrapper to access the information of the ontology and create the necessary components of the model.
 * The model only uses one disease and one population.
 * @author Iván Castilla Rodríguez
 *
 */
public class OSDiDESModel extends HTAModel {
	private static final Logger log = org.slf4j.LoggerFactory.getLogger(OSDiDESModel.class);
	private final OSDiWrapper wrap; 
	private final ModelWrapper modelWrapper;
	/**
	 * The clinical progression element that the interventions target, or an empty optional if they target the disease (see {@link DESInterventionTarget})
	 */
	private final Optional<ClinicalProgressionWrapper> target;
	/**
	 * The payoffs of the strategies of the health conditions in each arm (decision D2, see {@link DESStrategyPayoffs})
	 */
	private final DESStrategyPayoffs strategyPayoffs;
	
	/**
	 * Constructor to initialize the OSDiDESModel with the specified HTA experiment, path to the ontology, model ID, and instance prefix.
	 * This constructor will parse the ontology and create the necessary model components such as diseases, populations, and interventions.
	 * @param experiment The HTA experiment associated with this model.
	 * @throws OWLOntologyCreationException 
	 * @throws MalformedSimulationModelException 
	 * TODO: Convert all the bernouilli parameters into BernouilliParam (e.g. Population parameters such as sex)
	 * @throws UnsupportedOSDiFeatureException 
	 */
	public OSDiDESModel(OSDiExperiment experiment) throws MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(experiment);
		final ExperimentWrapper experimentWrapper = ((OSDiExperimentConfigurationProvider)experiment.getConfigProvider()).getExperimentWrapper();
		this.wrap = experimentWrapper.getOSDiWrapper();
		this.modelWrapper = experimentWrapper.getModelWrapper();
		// TODO: Remove when discrete event simulations read the vocabulary of transitions of OSDi 1.4 (phase 8 of docs/plan_OSDi_1.4_transiciones.md)
		TransitionVocabularyGuard.rejectIfUsed(modelWrapper, "discrete event simulation models",
			java.util.Set.of(es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_TRANSITION_RISK, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_RISK_MODIFIER, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.REQUIRES_ABSENCE_OF, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.REQUIRES_HISTORY_OF, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.OVERRIDES_PATHWAY,
			es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_REFERENCE_PERIOD, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_ORIGIN,
			es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_DURATION,
			es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.IS_TRIGGERED_BY,
			es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.HAS_DEATH_TRANSITION), true);
		// The DES reads the canonical form of the progression (phase 8.1 of docs/plan_OSDi_1.4_transiciones.md); the normalization validates the knowledge first
		es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer.normalize(wrap, modelWrapper.getIndividualIRI());
		PopulationWrapper populationWrapper = modelWrapper.getPopulationIndividuals().iterator().next();
		DiseaseWrapper diseaseWrapper = modelWrapper.getDiseaseIndividuals().iterator().next();
		// The target must be known before building the disease, since it changes how its progressions start (D1)
		this.target = DESInterventionTarget.resolve(modelWrapper, diseaseWrapper, populationWrapper);
		final OSDiDisease disease = DiseaseFactory.getDiseaseInstance(this, diseaseWrapper, populationWrapper);
		PopulationFactory.getPopulationInstance(this, populationWrapper, disease);
		
		// Build interventions that belong to the model
		final Collection<InterventionWrapper> interventions = modelWrapper.getInterventionIndividuals();
		for (InterventionWrapper interventionWrapper : interventions) {
			InterventionFactory.getInterventionInstance(this, interventionWrapper);
		}
		// The strategies of each arm depend on the strategy replacements of its intervention (D2)
		this.strategyPayoffs = DESStrategyPayoffs.build(this, diseaseWrapper);
		// TODO: Adapt the rest to use the wrapper

		
		
	}
	
	public OSDiWrapper getOwlWrapper() {
		return wrap;
	}

	public ModelWrapper getModelWrapper() {
		return modelWrapper;
	}

	/**
	 * Returns the clinical progression element that the interventions target (decision D1), or an empty optional if they target the disease
	 * @return The clinical progression element that the interventions target, or an empty optional if they target the disease
	 */
	public Optional<ClinicalProgressionWrapper> getTarget() {
		return target;
	}

	/**
	 * Returns the payoffs of the strategies of the health conditions in each arm (decision D2)
	 * @return The payoffs of the strategies of the health conditions in each arm
	 */
	public DESStrategyPayoffs getStrategyPayoffs() {
		return strategyPayoffs;
	}

	/**
	 * Returns true if a clinical progression element is the target of the interventions
	 * @param progressionWrapper A clinical progression element
	 * @return true if the clinical progression element is the target of the interventions
	 */
	public boolean isTarget(ClinicalProgressionWrapper progressionWrapper) {
		return target.isPresent() && target.get().equals(progressionWrapper);
	}

	/**
	 * Returns true if the interventions target an acute manifestation
	 * @return true if the interventions target an acute manifestation
	 */
	public boolean hasAcuteTarget() {
		return target.isPresent() && ClinicalProgressionType.ACUTE_MANIFESTATION.equals(target.get().getClinicalProgressionType());
	}

	/**
	 * Returns the disease progression that the interventions target, if they target an element of the progression of the disease
	 * @return The disease progression that the interventions target, or an empty optional if they target the disease
	 */
	public Optional<DiseaseProgression> getTargetProgression() {
		return target.map(wrapper -> getDiseaseProgression(wrapper.getShortName()));
	}
	
	@Override
	public void createParameters() {
		log.info("Creating parameters");
		for (ParameterWrapper param : modelWrapper.getParameters()) {
			log.debug("Parameter: " + param.getShortName());
		}

		super.createParameters();
		// Create all of those parameters not directly created from a disease, disease progression, etc.
		for (ParameterWrapper param : modelWrapper.getParameters()) {
			if (!getParameters().containsKey(param.getShortName())) {
				ParameterGroup group = ParameterGroup.UNKNOWN;
				try {
					group = param.getParameterGroup();
				} catch (MalformedOSDiModelException e) {
					log.warn("Parameter " + param.getShortName() + " has an unknown parameter group. It will be added to the model with the UNKNOWN group.");
				}
				this.addParameter(ParameterFactory.getParameterInstance(this, param, group));
			}
		}
		log.info("Parameters created");
		for (Parameter param : getParameters().values()) {
			log.debug("Parameter: " + param.name());
		}
	}
}

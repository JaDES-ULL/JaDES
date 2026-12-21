/**
 * 
 */
package es.ull.simulation.hta.osdi.des;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.slf4j.Logger;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.PatientProcess;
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
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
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
	/** The detection of the disease, if the model is a newborn screening model (P-22, see {@link DESDetection}) */
	private final DESDetection detection;
	/** The general effects on parameters that depend on the state of the patient (P-20) */
	private final DESStateEffects stateEffects;
	/** The contexts of each progression: the progressions whose sub-progression it is, or the developments it is linked to (P-21) */
	private final Map<DiseaseProgression, Set<DiseaseProgression>> contexts = new HashMap<>();
	
	/**
	 * Constructor to initialize the OSDiDESModel with the specified HTA experiment, path to the ontology, model ID, and instance prefix.
	 * This constructor will parse the ontology and create the necessary model components such as diseases, populations, and interventions.
	 * @param experiment The HTA experiment associated with this model.
	 * @throws OWLOntologyCreationException 
	 * @throws MalformedSimulationModelException 
	 * TODO(P-52): convert all the Bernoulli parameters into BernouilliParam (e.g. population parameters such as sex)
	 * @throws UnsupportedOSDiFeatureException 
	 */
	public OSDiDESModel(OSDiExperiment experiment) throws MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		super(experiment);
		final ExperimentWrapper experimentWrapper = ((OSDiExperimentConfigurationProvider)experiment.getConfigProvider()).getExperimentWrapper();
		this.wrap = experimentWrapper.getOSDiWrapper();
		this.modelWrapper = experimentWrapper.getModelWrapper();
		// The DES reads the canonical form of the progression (phase 8.1 of docs/archive/osdi-1.4-transitions-plan.md); the normalization validates the knowledge first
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
		// The detection of the disease in a newborn screening model (P-22)
		this.detection = DESDetection.build(this, diseaseWrapper);
		// The effects of the disease and its progressions on parameters apply while the patient has the disease or presents the progression (P-20)
		this.stateEffects = DESStateEffects.collect(diseaseWrapper, interventions);
		// The contexts of the progressions, which leave the state with them when a strategy resolves them (P-21)
		final Set<ClinicalProgressionWrapper> progressionWrappers = new TreeSet<>(diseaseWrapper.getManifestations());
		progressionWrappers.addAll(diseaseWrapper.getStages());
		progressionWrappers.addAll(diseaseWrapper.getDevelopments());
		for (ClinicalProgressionWrapper context : progressionWrappers) {
			final Set<String> children = new TreeSet<>();
			modelWrapper.getKnowledge().getValues(context.getIndividualIRI(), OSDiObjectProperty.HAS_SUB_PROGRESSION).forEach(iri -> children.add(iri.getShortForm()));
			if (ClinicalProgressionType.DEVELOPMENT.equals(context.getClinicalProgressionType())) {
				diseaseWrapper.getManifestationsLinkedToDevelopment(context).forEach(manifestation -> children.add(manifestation.getShortName()));
			}
			final DiseaseProgression contextProgression = disease.getDiseaseProgression(context.getShortName());
			for (String child : children) {
				final DiseaseProgression childProgression = disease.getDiseaseProgression(child);
				if (contextProgression != null && childProgression != null) {
					contexts.computeIfAbsent(childProgression, k -> new TreeSet<>()).add(contextProgression);
				}
			}
		}
		// TODO(P-52): adapt the rest to use the wrapper

		
		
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
	/**
	 * Returns the contexts of a progression: the progressions whose sub-progression it is (hasSubProgression), or the developments it is linked to.
	 * When a strategy resolves a progression, whatever has it as its context leaves the state with it, unless another context is still present (P-21).
	 * @param progression A progression
	 * @return The contexts of the progression; empty if its context is the disease
	 */
	public Set<DiseaseProgression> getContexts(DiseaseProgression progression) {
		return contexts.getOrDefault(progression, Set.of());
	}

	/**
	 * Returns the detection of the disease (P-22)
	 * @return The detection of the disease; {@link DESDetection#NONE} if the model is not a newborn screening model
	 */
	public DESDetection getDetection() {
		return detection;
	}

	/**
	 * In a newborn screening model, the disease of each patient is detected (P-22, see {@link DESDetectionProcess}). Each patient of an arm where
	 * some health condition has a course of strategies follows them (P-21, see {@link OSDiPatientProcess}), after the detection.
	 */
	@Override
	public PatientProcess createPatientProcess(Patient pat) {
		final PatientProcess courses = strategyPayoffs.hasCourses(pat.getIntervention()) ? new OSDiPatientProcess(this, pat) : PatientProcess.NONE;
		if (!detection.isActive()) {
			return courses;
		}
		final PatientProcess detectionProcess = new DESDetectionProcess(this, pat, (courses instanceof OSDiPatientProcess process) ? process::diagnosed : () -> { });
		return PatientProcess.NONE.equals(courses) ? detectionProcess : new CompositePatientProcess(List.of(detectionProcess, courses));
	}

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
		stateEffects.register(this);
		// The effects of the outcomes and adverse events of the strategies (P-21)
		DESStateEffects.registerCourseEffects(this, strategyPayoffs.getCourseEffects());
		// The effects of the strategies themselves (P-40, OSDi-D16)
		DESStateEffects.registerStrategyEffects(this, strategyPayoffs.getStrategyEffects());
		// The effects of the explicit outcomes of the detection strategies (P-22)
		DESStateEffects.registerDetectionOutcomeEffects(this, detection.getOutcomeEffects());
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

package es.ull.simulation.hta.osdi.ontology;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

public class DiseaseWrapper extends BaseModelItemWrapper implements HealthConditionWrapper {
    /**
     * A set of manifestation objects associated with the disease.
     */
    private final Set<ClinicalProgressionWrapper> manifestations = new TreeSet<>();
    /**
     * A set of development objects associated with the disease.
     */
    private final Set<ClinicalProgressionWrapper> developments = new TreeSet<>();
    /**
     * A set of stages associated with the disease.
     */
    private final Set<ClinicalProgressionWrapper> stages = new TreeSet<>();
    /**
     * A map of the manifestations included by a development.
     */
    private final Map<ClinicalProgressionWrapper, Set<ClinicalProgressionWrapper>> reverseManifestationsToDevelopment = new TreeMap<>();
    /**
     * A map of the sub-developments of a development (OSDi-A22, P-73): the developments whose context is the development.
     */
    private final Map<ClinicalProgressionWrapper, Set<ClinicalProgressionWrapper>> subDevelopments = new TreeMap<>();
    /**
     * A map that indicates which combination rule affects which clinical progressions.
     */
    private final Set<ProgressionCombinationRuleWrapper> combinationRules = new TreeSet<>();
    /**
     * A map that indicates which clinical progressions are affected by a combination rule.
     */
    private final Map<ClinicalProgressionWrapper, ProgressionCombinationRuleWrapper> reverseCombinationRuleComponents = new TreeMap<>();

    /**
     * Constructs a DiseaseWrapper for the given individual IRI.
     * @param wrap The OSDi wrapper associated with this disease wrapper.
     * @param individualIRI The IRI of the individual represented by this wrapper.
     * @throws MalformedSimulationModelException
     * @throws UnsupportedOSDiFeatureException
     * @throws MalformedOSDiModelException
     */
    public DiseaseWrapper(ModelWrapper modelWrapper, IRI individualIRI) {
        super(modelWrapper, individualIRI);
    }

    @Override
    public void doInitialize() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final ModelWrapper modelWrapper = getModelWrapper();
        // First separate the progression IRIs by type to be able to process them in order
        this.developments.addAll(modelWrapper.getModelItemsByClassAs(OSDiClass.DEVELOPMENT, ClinicalProgressionWrapper.class, false));
        this.manifestations.addAll(modelWrapper.getModelItemsByClassAs(OSDiClass.MANIFESTATION, ClinicalProgressionWrapper.class, false));
        this.stages.addAll(modelWrapper.getModelItemsByClassAs(OSDiClass.STAGE, ClinicalProgressionWrapper.class, false));
        // A ProgressionCombinationRule is inferred from its members in OSDi 1.4, so the rules are collected by their asserted type and filtered
        for (OSDiClass ruleClass : new OSDiClass[] { OSDiClass.PROGRESSION_COMBINATION_RULE, OSDiClass.ALTERNATIVE_COMBINATION_RULE,
                OSDiClass.SEQUENTIAL_COMBINATION_RULE, OSDiClass.COEXISTENT_COMBINATION_RULE }) {
            for (IModelItemWrapper item : modelWrapper.getModelItemsByClassAs(ruleClass, IModelItemWrapper.class, true)) {
                if (item instanceof ProgressionCombinationRuleWrapper rule && getOSDiWrapper().isProgressionCombinationRule(rule.getIndividualIRI())) {
                    rule.initialize();
                    this.combinationRules.add(rule);
                }
            }
        }
        populateReverseManifestationToDevelopmentMap(developments);
        // Populate the reverse clinical progression to combination rule map based on the combination rules defined in the model
        for (ProgressionCombinationRuleWrapper combinationRule : combinationRules) {
            final Set<ClinicalProgressionWrapper> affectedProgressions = combinationRule.getProgressions();
            for (ClinicalProgressionWrapper progressionWrapper : affectedProgressions) {
                reverseCombinationRuleComponents.put(progressionWrapper, combinationRule);
            }
        }
    }

    @Override
    public void doPersist() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        // TODO(P-44): write the item back to OSDi
    }
    
    /**
     * Populates the reverse manifestation to development map based on the given set of development IRIs
     * @param developments The set of development to consider.
     * @return A set of strings representing manifestation IRIs.
     * @throws UnsupportedOSDiFeatureException
     * @throws MalformedOSDiModelException
     */
    private void populateReverseManifestationToDevelopmentMap(Set<ClinicalProgressionWrapper> developments) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        for (ClinicalProgressionWrapper development : developments) {
            final Set<ClinicalProgressionWrapper> subProgressions = getModelWrapper().getAndInitializeWrappersForPropertyAs(development.getIndividualIRI(), OSDiObjectProperty.HAS_SUB_PROGRESSION, ClinicalProgressionWrapper.class);
            for (ClinicalProgressionWrapper subProgression : subProgressions) {
                // A sub-development is a form of presentation within its parent, which is its context (OSDi-A22, P-73)
                if (ClinicalProgressionType.DEVELOPMENT.equals(subProgression.getClinicalProgressionType())) {
                    this.subDevelopments.computeIfAbsent(development, key -> new TreeSet<>()).add(subProgression);
                    continue;
                }
                if (!ClinicalProgressionType.ACUTE_MANIFESTATION.equals(subProgression.getClinicalProgressionType()) 
                    && !ClinicalProgressionType.CHRONIC_MANIFESTATION.equals(subProgression.getClinicalProgressionType())) {
                    throw new MalformedOSDiModelException("The development " + development + " defines a sub-progression " + subProgression + " that is neither a manifestation nor a development.");
                }
                this.reverseManifestationsToDevelopment.putIfAbsent(development, new TreeSet<>());
                this.reverseManifestationsToDevelopment.get(development).add(subProgression);
            }
        }
    }

    /**
     * Retrieves the combination rules associated with the disease.
     * @return A set of ProgressionCombinationRuleWrapper objects representing the combination rules associated with the disease.
     */
    public Set<ProgressionCombinationRuleWrapper> getCombinationRules() {
        return combinationRules;
    }

    /**
     * Retrieves the manifestations associated with the disease.
     * @return A set of ClinicalProgressionWrapper objects representing the manifestations associated with the disease.
     */
    public Set<ClinicalProgressionWrapper> getManifestations() {
        return manifestations;
    } 

    /**
     * Retrieves the stages associated with the disease.
     * @return A set of ClinicalProgressionWrapper objects representing the stages associated with the disease.
     */
    public Set<ClinicalProgressionWrapper> getStages() {
        return stages;
    }

    /**
    * Retrieves the developments associated with the disease.
    * @return A set of ClinicalProgressionWrapper objects representing the developments associated with the disease.
    */
    public Set<ClinicalProgressionWrapper> getDevelopments() {
        return developments;
    }

    /**
     * Retrieves the combination rule associated with a given progression IRI.
     * @param progressionIRI The IRI of the progression for which to retrieve the associated combination rule.
     * @return An Optional containing the ProgressionCombinationRuleWrapper representing the combination rule associated with the given progression IRI, 
     * or an empty Optional if no combination rule is associated with it.
     */
    public Optional<ProgressionCombinationRuleWrapper> getCombinationRuleForClinicalProgression(ClinicalProgressionWrapper progression) {
        final ProgressionCombinationRuleWrapper combinationRuleIRI = this.reverseCombinationRuleComponents.get(progression);
        return Optional.ofNullable(combinationRuleIRI);
    }

    /**
     * Retrieves the manifestations linked to a given development.
     * @param development The development for which to retrieve the linked manifestations.
     * @return A set of manifestation linked to the given development, or an empty set if no manifestations are linked to it.
     */
    public Set<ClinicalProgressionWrapper> getManifestationsLinkedToDevelopment(ClinicalProgressionWrapper development) {
        return this.reverseManifestationsToDevelopment.getOrDefault(development, new TreeSet<>());
    }

    /**
     * Retrieves the sub-developments of a given development (OSDi-A22, P-73): the developments that only appear within it, its context.
     * @param development The development for which to retrieve the sub-developments.
     * @return A set of the sub-developments of the given development, or an empty set if it has none.
     */
    public Set<ClinicalProgressionWrapper> getSubDevelopments(ClinicalProgressionWrapper development) {
        return this.subDevelopments.getOrDefault(development, new TreeSet<>());
    }

    /**
     * Retrieves the parent developments of a given development (OSDi-A22, P-73): those whose context includes it as a sub-development.
     * @param development The development for which to retrieve the parents.
     * @return A set of the parent developments, which is empty if the context of the development is the disease.
     */
    public Set<ClinicalProgressionWrapper> getParentDevelopments(ClinicalProgressionWrapper development) {
        final Set<ClinicalProgressionWrapper> parents = new TreeSet<>();
        for (Map.Entry<ClinicalProgressionWrapper, Set<ClinicalProgressionWrapper>> entry : subDevelopments.entrySet()) {
            if (entry.getValue().contains(development)) {
                parents.add(entry.getKey());
            }
        }
        return parents;
    }
    
	/**
	 * Creates a disease
     * @param parentModel The model wrapper that will contain the disease
	 * @param individualIRI The name of the disease instance
	 * @param description The description of the disease
	 * @param refToDO The reference to the Disease Ontology
	 * @param refToICD The reference to the International Classification of Diseases
	 * @param refToOMIM The reference to the Online Mendelian Inheritance in Man
	 * @param refToSNOMED The reference to the Systematized Nomenclature of Medicine
	 */
	public static void create(OSDiWrapper wrap, IRI parentModelIRI, IRI individualIRI, String description, String refToDO, String refToICD, String refToOMIM, String refToSNOMED) {
		wrap.createIndividual(OSDiClass.DISEASE, individualIRI);	
        wrap.assertDataProperty(individualIRI, OSDiDataProperty.HAS_DESCRIPTION, description);	
        wrap.assertDataProperty(individualIRI, OSDiDataProperty.HAS_REF_TO_DO, refToDO);
        wrap.assertDataProperty(individualIRI, OSDiDataProperty.HAS_REF_TO_ICD, refToICD);
        wrap.assertDataProperty(individualIRI, OSDiDataProperty.HAS_REF_TO_OMIM, refToOMIM);
        wrap.assertDataProperty(individualIRI, OSDiDataProperty.HAS_REF_TO_SNOMED, refToSNOMED);
		wrap.includeInModel(parentModelIRI, individualIRI);
	}
}
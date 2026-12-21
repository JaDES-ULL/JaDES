package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.DecisionTreeNode;
import es.ull.simulation.hta.osdi.decisiontree.SinglePopulationModel;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionTargets;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForCost;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.osdi.ontology.ProgressionCombinationRuleType;
import es.ull.simulation.hta.osdi.ontology.ProgressionCombinationRuleWrapper;
import es.ull.simulation.hta.osdi.ontology.ResourceUsageSKOSCategory;
import es.ull.simulation.hta.osdi.ontology.StrategyReplacements;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.TemporalConstraint;

/**
 * A sub-tree builder for a specific disease within a decision tree model.
 * 
 * The decision tree structure starts from a disease node, which may lead to various clinical progression nodes based on the disease's defined progressions. First,
 * coexistent developments are processed, followed by sets of alternative developments. Each development may lead to manifestations, which are also processed in a similar manner.
 * 
 * Developments always produce nodes. If they are part of an alternative set (with two or more members), the node is a probability node together with the other
 * developments in the set; a development without risk in such a set becomes the default branch (1 - the sum of the rest). Otherwise, they produce two probability
 * nodes: one for the development occurring, and another for it not occurring.
 *
 * A development or chronic manifestation without risk that does not belong to an alternative set with two or more members (i.e., not affected by any rule, affected
 * by a coexistent rule, or by an alternative rule with a single member) is always active in its context: it produces no chance node. Its node is linked as the only
 * (default) branch of its parent, with probability 1, so its payoffs apply to every leaf of the sub-tree that hangs from it. A manifestation without risk that
 * depends on a development is only active in the branches where such development is active.
 *
 * An acute manifestation produces the same nodes as a chronic manifestation (see {@link #generateNode}): its risk is the probability that the patient
 * suffers its episode (or episodes), and an acute manifestation without risk always happens in its context. Without frequency, the node represents a
 * single episode between the initial age of the population and death; with a frequency (hasFrequency), its one-time payoffs are multiplied by the
 * expected number of episodes (see {@link #getEpisodeFrequency}). Initial proportions of progressions (hasInitialProportion) are not supported yet.
 *
 * Manifestations declared as subprogressions of one or more developments are assumed to appear only together with such developments. Conversely, "orphan" manifestations 
 * are supposed to appear independently of any development. 
 * 
 */
public class DiseaseSubTreeGenerator implements SubTreeGenerator {
    private final static OSDiLogger log = OSDiLogger.getLogger(DiseaseSubTreeGenerator.class);
    /**
     * The parent tree model that this part belongs to.
     */
    protected final Model parentTreeModel;
    /**
     * The wrapper of the disease individual in this model.
     */
    private final DiseaseWrapper diseaseWrapper;
    /**
     * The clinical progression element that the interventions of the model target, or an empty optional if they target the disease (see
     * {@link #resolveInterventionTarget()}).
     */
    private final Optional<ClinicalProgressionWrapper> targetProgression;
    /**
     * The strategies that replace those of each health condition in the arm being generated, indexed by the IRI of the health condition
     * (see {@link #generate(String, Map)}).
     */
    private Map<IRI, Set<StrategyWrapper>> armReplacements = Map.of();
    /**
     * The own costs of the disease with the diagnosis category, if the patients of the current arm are not detected at the start and are only
     * diagnosed clinically, at the first manifestation that diagnoses the disease (see {@link #generate(String, Map, Optional)}); empty otherwise
     */
    private Optional<Collection<ParameterWrapper>> clinicalDiagnosisCosts = Optional.empty();

    /**
     * Constructs a disease part for the given NBS tree model and part name.
     *
     * @param parentTreeModel The parent NBS tree model that this part belongs to.
     * @param diseaseWrapper The wrapper of the disease individual in this model.
     * @throws UnsupportedOSDiFeatureException 
     * @throws MalformedSimulationModelException 
     * @throws MalformedOSDiModelException 
     */
    public DiseaseSubTreeGenerator(Model parentTreeModel, DiseaseWrapper diseaseWrapper) throws MalformedSimulationModelException, UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        this.diseaseWrapper = diseaseWrapper;
        this.parentTreeModel = parentTreeModel;
        this.targetProgression = resolveInterventionTarget();
    }

    /**
     * Returns the clinical progression element that the interventions of the model target, or an empty optional if they target the disease.
     * @return The clinical progression element that the interventions of the model target, or an empty optional if they target the disease.
     */
    public Optional<ClinicalProgressionWrapper> getTargetProgression() {
        return targetProgression;
    }

    /**
     * Returns true if the interventions of the model target an acute manifestation.
     * @return true if the interventions of the model target an acute manifestation.
     */
    public boolean hasAcuteTarget() {
        return targetProgression.isPresent() && ClinicalProgressionType.ACUTE_MANIFESTATION.equals(targetProgression.get().getClinicalProgressionType());
    }

    /**
     * Resolves the common target of the interventions of the model (D1 in docs/archive/osdi-1.3-design.md) with {@link InterventionTargets#resolve}, and
     * checks that decision trees support it. Stages, manifestations that depend on a development and sub-developments are not supported as targets in
     * decision trees: a patient that presents a manifestation of a development (or a sub-development) also presents the development (the parent), but
     * the manifestation may depend on several developments (P-73).
     * A target with a temporal constraint (onset or end age) is not supported either, since every patient presents the target at time 0 (phase 15 of
     * docs/archive/osdi-1.3-design.md, N35), as in discrete event simulation models.
     * @return The clinical progression element that the interventions target, or an empty optional if they target the disease.
     * @throws MalformedOSDiModelException If an intervention has more than one target, its target does not belong to the disease of the model, or the
     * interventions have different targets.
     * @throws UnsupportedOSDiFeatureException If the target is a stage, a manifestation that depends on a development, a sub-development, or defines a
     * temporal constraint.
     */
    private Optional<ClinicalProgressionWrapper> resolveInterventionTarget() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<ClinicalProgressionWrapper> resolved = InterventionTargets.resolve(parentTreeModel.getExperimentWrapper().getModelWrapper(), diseaseWrapper);
        if (resolved.isEmpty()) {
            return resolved;
        }
        final ClinicalProgressionWrapper target = resolved.get();
        if (ClinicalProgressionType.STAGE.equals(target.getClinicalProgressionType())) {
            throw new UnsupportedOSDiFeatureException("The interventions of the model target the stage " + target.getShortName() + ". Stages are not supported in decision trees.");
        }
        for (ClinicalProgressionWrapper development : diseaseWrapper.getDevelopments()) {
            if (diseaseWrapper.getManifestationsLinkedToDevelopment(development).contains(target)) {
                throw new UnsupportedOSDiFeatureException("The interventions of the model target the manifestation " + target.getShortName() + ", which depends on the development " + development.getShortName()
                    + ". A manifestation that depends on a development is not supported as the target of the interventions in decision trees.");
            }
            if (diseaseWrapper.getSubDevelopments(development).contains(target)) {
                throw new UnsupportedOSDiFeatureException("The interventions of the model target the development " + target.getShortName() + ", which is a sub-development of " + development.getShortName()
                    + ". A sub-development is not supported as the target of the interventions in decision trees.");
            }
        }
        if (getAppearanceWindow(target).isPresent()) {
            throw new UnsupportedOSDiFeatureException("The interventions of the model target " + target.getShortName() + ", which defines a temporal constraint (onset or end age)."
                + " Every patient presents the target of the interventions at time 0, so such constraint is not supported in decision trees.");
        }
        return resolved;
    }

    @Override
    public Model getParentTreeModel() {
        return parentTreeModel;
    }

    /**
     * Returns the wrapper of the disease individual in this model.
     * @return The wrapper of the disease individual in this model.
     */
    public DiseaseWrapper getDiseaseWrapper() {
        return diseaseWrapper;
    }

    /**
     * Generates the sub-tree of the disease without strategy replacements (see {@link #generate(String, Map)}).
     */
    @Override
    public BranchDestinationNode generate(String name) throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
        return generate(name, Map.of());
    }

    /**
     * Generates the sub-tree of the disease for an arm of the tree. The strategy replacements of the intervention of the arm (decision D2 of
     * docs/archive/osdi-1.3-design.md) change the strategies of the health conditions they affect, wherever such health conditions generate a node of the
     * sub-tree (see {@link #getArmStrategies(HealthConditionWrapper)}).
     * @param name The name of the root node of the sub-tree
     * @param replacements The strategies that replace those of each health condition in this arm, indexed by the IRI of the health condition
     * @return The root node of the sub-tree
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws MalformedSimulationModelException If the simulation model is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    public BranchDestinationNode generate(String name, Map<IRI, Set<StrategyWrapper>> replacements) throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
        return generate(name, replacements, Optional.empty());
    }

    /**
     * Generates the sub-tree of the disease for an arm of the tree (see {@link #generate(String, Map)}), optionally for patients that are not
     * detected at the start and are only diagnosed clinically (phase 9: e.g., the arm without screening or the false negatives of a newborn
     * screening model). The disease and its developments are latent: their follow-up and treatment strategies only apply from the diagnosis, which
     * happens at the onset of the first manifestation of the branch whose strategies include a diagnosis strategy of the disease; the diagnosis is
     * paid once, then. A branch without such manifestations is never diagnosed, so it does not pay the diagnosis nor the follow-up and treatment
     * of the disease and its developments (see {@link ClinicalDiagnosisExpander}). The strategies of the manifestations apply from their onset, as usual.
     * @param name The name of the root node of the sub-tree
     * @param replacements The strategies that replace those of each health condition in this arm, indexed by the IRI of the health condition
     * @param clinicalDiagnosisCosts The own costs of the disease with the diagnosis category, if the patients are only diagnosed clinically; empty if
     * they are detected at the start
     * @return The root node of the sub-tree
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws MalformedSimulationModelException If the simulation model is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    public BranchDestinationNode generate(String name, Map<IRI, Set<StrategyWrapper>> replacements, Optional<Collection<ParameterWrapper>> clinicalDiagnosisCosts)
            throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
        this.armReplacements = replacements;
        this.clinicalDiagnosisCosts = clinicalDiagnosisCosts;
        try {
            return generateArm(name);
        }
        finally {
            this.armReplacements = Map.of();
            this.clinicalDiagnosisCosts = Optional.empty();
        }
    }

    /**
     * Adds the strategies of a health condition in the current arm to its node: the costs and utilities of its follow-up and treatment strategies,
     * and its rules of alternative strategies. If the patients are only diagnosed clinically (see {@link #generate(String, Map, Optional)}), the
     * follow-up and treatment strategies of the disease and its developments are deferred to the diagnosis, and a manifestation records the
     * strategy that diagnoses the disease when it appears, if any.
     * @param node The node of the health condition
     * @param healthCondition The health condition
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If the latent health condition has rules of alternative strategies, or a manifestation has several
     * diagnosis strategies of the disease, when the patients are only diagnosed clinically
     */
    private void addArmStrategies(BranchDestinationNode node, HealthConditionWrapper healthCondition) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<ResourceUsageSKOSCategory> categories = Set.of(ResourceUsageSKOSCategory.FOLLOW_UP, ResourceUsageSKOSCategory.TREATMENT);
        final Set<StrategyWrapper> strategies = getArmStrategies(healthCondition);
        final List<NextStrategy> choices = getArmStrategyChoices(healthCondition);
        final boolean latent = (healthCondition instanceof DiseaseWrapper)
            || (healthCondition instanceof ClinicalProgressionWrapper progression && ClinicalProgressionType.DEVELOPMENT.equals(progression.getClinicalProgressionType()));
        if (clinicalDiagnosisCosts.isPresent() && latent) {
            // TODO(P-32): support the rules of alternative strategies of the disease and its developments when they are diagnosed clinically
            if (!choices.isEmpty()) {
                throw new UnsupportedOSDiFeatureException("The patients of the arm are only diagnosed clinically, so the strategies of " + healthCondition.getShortName()
                    + " apply from the diagnosis, but its rules of alternative strategies (" + choices.stream().map(NextStrategy::name).toList() + ") are not supported yet then.");
            }
            node.updateCosts(healthCondition, Set.of(), categories, true);
            node.updateUtility(healthCondition, Set.of(), categories);
            final Set<StrategyWrapper> selected = new TreeSet<>();
            for (ResourceUsageSKOSCategory category : categories) {
                selected.addAll(healthCondition.getOSDiWrapper().<StrategyWrapper>filterModelItemsWithSKOSCategory(strategies, category));
            }
            node.getDeferredStrategies().addAll(selected);
            return;
        }
        node.updateCosts(healthCondition, strategies, categories, true);
        node.updateUtility(healthCondition, strategies, categories);
        node.getStrategyChoices().addAll(choices);
        if (clinicalDiagnosisCosts.isPresent()) {
            final List<StrategyWrapper> diagnoses = new ArrayList<>();
            for (StrategyWrapper strategy : strategies) {
                if (StrategyType.DIAGNOSIS_STRATEGY.equals(strategy.getStrategyType()) && strategy instanceof DetectionStrategyWrapper detection
                        && (detection.getDetectedDisease().isEmpty() || detection.getDetectedDisease().get().getIndividualIRI().equals(diseaseWrapper.getIndividualIRI()))) {
                    diagnoses.add(strategy);
                }
            }
            if (diagnoses.size() > 1) {
                throw new UnsupportedOSDiFeatureException("The manifestation " + healthCondition.getShortName() + " has several strategies that diagnose " + diseaseWrapper.getShortName()
                    + " (" + diagnoses + "). Only one clinical diagnosis per manifestation is supported.");
            }
            if (!diagnoses.isEmpty()) {
                node.setClinicalDiagnosis(diagnoses.get(0));
            }
        }
    }

    /**
     * Returns the strategies of a health condition in the current arm of the tree. A strategy replacement of the intervention of the arm acts by type
     * of strategy (detection, i.e. screening or diagnosis; follow-up; or treatment): each replacement strategy replaces the strategies of its type
     * that the health condition declares, or it is assigned to the health condition if it had none of that type. The strategies of other types are kept
     * (see {@link StrategyReplacements#replaceByType(Set, Set)}).
     * @param healthCondition A health condition (the disease or one of its progressions)
     * @return The strategies of the health condition in the current arm.
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private Set<StrategyWrapper> getArmStrategies(HealthConditionWrapper healthCondition) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        return StrategyReplacements.replaceByType(healthCondition.getStrategiesTogether(), armReplacements.get(healthCondition.getIndividualIRI()));
    }

    /**
     * Returns the rules of alternative strategies of a health condition (hasStrategy) in the current arm of the tree: each patient with the health
     * condition receives one of the strategies of each rule, with its proportion, or none of them with the null option. They are expanded below the
     * leaves (see {@link StrategyOutcomeExpander}). A strategy replacement of the intervention of the arm that has the type of a member of a rule
     * replaces the whole rule (see {@link #getArmStrategies(HealthConditionWrapper)}, which adds the replacement strategy).
     * @param healthCondition A health condition (the disease or one of its progressions)
     * @return The rules of alternative strategies of the health condition in the current arm
     * @throws MalformedOSDiModelException If a rule is malformed
     * @throws UnsupportedOSDiFeatureException If a rule includes detection strategies, or uses features not supported yet
     */
    private List<NextStrategy> getArmStrategyChoices(HealthConditionWrapper healthCondition) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<NextStrategy> choices = new ArrayList<>();
        for (NextStrategy choice : healthCondition.getStrategyChoices()) {
            final List<StrategyWrapper> members = choice.alternatives().stream().map(NextStrategy.Alternative::strategy).toList();
            for (StrategyWrapper member : members) {
                if (StrategyReplacements.isDetection(member)) {
                    throw new UnsupportedOSDiFeatureException("The rule of alternative strategies " + choice.name() + " of " + healthCondition.getShortName() + " includes the detection strategy "
                        + member.getShortName() + ". Rules of alternative detection strategies are not supported yet in decision trees.");
                }
            }
            if (!StrategyReplacements.replacesAny(members, armReplacements.get(healthCondition.getIndividualIRI()))) {
                choices.add(choice);
            }
        }
        return choices;
    }

    /**
     * Checks that a health condition does not declare strategy replacement effects, which are reserved to interventions (decision D2).
     * @param healthCondition A health condition
     * @throws MalformedOSDiModelException If the health condition declares a strategy replacement effect
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private static void checkNoStrategyReplacement(HealthConditionWrapper healthCondition) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        for (EffectWrapper effect : healthCondition.getEffects()) {
            if (EffectType.STRATEGY_REPLACEMENT_EFFECT.equals(effect.getEffectType())) {
                throw new MalformedOSDiModelException("The health condition " + healthCondition.getShortName() + " declares the strategy replacement effect " + effect.getShortName()
                    + ". Only interventions can replace strategies.");
            }
        }
    }

    private BranchDestinationNode generateArm(String name) throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
        checkNoStrategyReplacement(diseaseWrapper);
        for (ClinicalProgressionWrapper progression : diseaseWrapper.getDevelopments()) {
            checkNoStrategyReplacement(progression);
        }
        for (ClinicalProgressionWrapper progression : diseaseWrapper.getManifestations()) {
            checkNoStrategyReplacement(progression);
        }
        final BranchDestinationNode rootNode = new BranchDestinationNode(parentTreeModel, name);
        rootNode.setHealthCondition(diseaseWrapper);
        addArmStrategies(rootNode, diseaseWrapper);
        rootNode.updateEffects(diseaseWrapper, EffectType.GENERAL_EFFECT);
        rootNode.updateEffects(diseaseWrapper, EffectType.MORTALITY_RATE_EFFECT);
        rootNode.updateEffects(diseaseWrapper, EffectType.LIFE_EXPECTANCY_REDUCTION_EFFECT);

        // If the disease has a probability of death, we need to create a death node. Such death happens at the onset of the disease, so it does not
        // apply when the interventions target a progression of the disease: the patients that present it have survived the onset
        boolean hasInstantDeathEffect = false;
        for (EffectWrapper effect : diseaseWrapper.getEffects()) {
            if (targetProgression.isEmpty() && EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType())) {
                final BranchDestinationNode deathNode = new BranchDestinationNode(parentTreeModel, "Death from " + diseaseWrapper.getShortName());
                deathNode.updateEffects(diseaseWrapper, EffectType.INSTANT_DEATH_EFFECT);
                rootNode.link(deathNode, effect.getEffectMagnitude());
                hasInstantDeathEffect = true;
            }
        }
        BranchDestinationNode diseaseNode = null;
        if (hasInstantDeathEffect) {
            diseaseNode = new BranchDestinationNode(parentTreeModel, "Alive with " + diseaseWrapper.getShortName());
            rootNode.link(diseaseNode);
        }
        else {
            diseaseNode = rootNode;
        }

        // Identify independent manifestations (not linked to any development)
        final Set<ClinicalProgressionWrapper> pendingManifestations = new TreeSet<>(diseaseWrapper.getManifestations());
        // ...and also create the default coexistent development set with those developments not affected by any combination rule
        final Set<ClinicalProgressionWrapper> defaultCoexistentDevelopments = new TreeSet<>();
        for (ClinicalProgressionWrapper development : diseaseWrapper.getDevelopments()) {
            pendingManifestations.removeAll(diseaseWrapper.getManifestationsLinkedToDevelopment(development));
            if (diseaseWrapper.getCombinationRuleForClinicalProgression(development).isEmpty()) {
                defaultCoexistentDevelopments.add(development);
            }
        }
        // Do the same for manifestations
        final Set<ClinicalProgressionWrapper> defaultCoexistentManifestations = new TreeSet<>();
        for (ClinicalProgressionWrapper manifestation : diseaseWrapper.getManifestations()) {
            // Only manifestations not affected by any combination rule
            if (diseaseWrapper.getCombinationRuleForClinicalProgression(manifestation).isEmpty()) {
                defaultCoexistentManifestations.add(manifestation);
            }
        }

        // Declare and simplify elements to work with
        final ArrayList<ProgressionCombinationRuleWrapper> altDevelopmentCombinationRules = new ArrayList<>();
        final ArrayList<ProgressionCombinationRuleWrapper> altManifestationCombinationRules = new ArrayList<>();
        for (ProgressionCombinationRuleWrapper combinationRule : diseaseWrapper.getCombinationRules()) {
            if (ClinicalProgressionType.DEVELOPMENT.equals(combinationRule.getCombinedElementsType())) {
                // Only alternative rules with more than one progression are relevant
                if (combinationRule.getProgressions().size() > 1 && ProgressionCombinationRuleType.ALTERNATIVE.equals(combinationRule.getCombinationType())) {
                    altDevelopmentCombinationRules.add(combinationRule);
                }
                // The rest are processed as coexistent developments
                else {
                    defaultCoexistentDevelopments.addAll(combinationRule.getProgressions());
                }
            } else if (ClinicalProgressionType.ACUTE_MANIFESTATION.equals(combinationRule.getCombinedElementsType()) ||
                       ClinicalProgressionType.CHRONIC_MANIFESTATION.equals(combinationRule.getCombinedElementsType())) {
                if (combinationRule.getProgressions().size() > 1 && ProgressionCombinationRuleType.ALTERNATIVE.equals(combinationRule.getCombinationType())) {
                    altManifestationCombinationRules.add(combinationRule);
                }
                else {
                    defaultCoexistentManifestations.addAll(combinationRule.getProgressions());
                }
            } else {
                throw new MalformedOSDiModelException("The combination rule " + combinationRule + " does not have a valid type for the combined elements.");
            }
        }
        if (targetProgression.isPresent()) {
            generateTargetSubTree(diseaseNode, defaultCoexistentManifestations);
        }
        else if (!defaultCoexistentDevelopments.isEmpty() || !altDevelopmentCombinationRules.isEmpty()) {
            continueDevelopmentSubTree(diseaseNode, defaultCoexistentDevelopments, altDevelopmentCombinationRules, defaultCoexistentManifestations, pendingManifestations);
        }
        else if (!pendingManifestations.isEmpty()) {
            generateManifestationsSubTree(diseaseNode, defaultCoexistentManifestations, new TreeSet<>(pendingManifestations));
        }
        // The death transitions with a risk over time apply to the leaves where their conditions hold (phase 7.5c)
        attachDeathTransitions(rootNode);
        // The instant deaths of the progressions are expanded below the leaves, at the onset of each progression (phase 16)
        ProgressionDeathExpander.expand(parentTreeModel, rootNode);
        // The clinical diagnosis, and the strategies of the disease and its developments from then on, are applied below the leaves (phase 9)
        if (clinicalDiagnosisCosts.isPresent()) {
            ClinicalDiagnosisExpander.expand(rootNode, clinicalDiagnosisCosts.get());
        }
        // The outcomes of the strategies are expanded below the leaves (decision D4), except below a death
        StrategyOutcomeExpander.expand(parentTreeModel, rootNode);
        return rootNode;
    }

    /**
     * Generates the sub-tree when the interventions of the model target a clinical progression element T instead of the disease (D1 in
     * docs/archive/osdi-1.3-design.md). The tree starts with the patients that present T:
     * <ul>
     * <li>The node of T is the only (default) branch of the disease node, with probability 1, and it contributes its payoffs and effects. The risk of
     * T and the combination rules that affect it are ignored.</li>
     * <li>The payoffs and effects of the disease still apply, since the patients have the disease, except for its instant death, which happens at
     * the onset of the disease (see {@link #generate(String)}). For the same reason, the instant death of T is ignored with a warning if T is a
     * development or a chronic manifestation (P67); if T is acute, its episode happens at time 0, so its instant death applies at time 0.</li>
     * <li>Only the progressions that depend on T are included: if T is a development, its own manifestations (hasSubProgression), with their
     * combination rules; if T is a manifestation, nothing else.</li>
     * </ul>
     * @param diseaseNode The node of the disease.
     * @param defaultCoexistentManifestations The manifestations that are not affected by any alternative combination rule.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     */
    private void generateTargetSubTree(BranchDestinationNode diseaseNode, Set<ClinicalProgressionWrapper> defaultCoexistentManifestations) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final ClinicalProgressionWrapper target = targetProgression.get();
        if (!target.isDefaultProgression() || diseaseWrapper.getCombinationRuleForClinicalProgression(target).isPresent()) {
            log.info("The interventions of the model target " + target.getShortName() + ", so the tree starts with the patients that present it: its risk and the combination rules that affect it are ignored.");
        }
        final BranchDestinationNode targetNode = generateNode(target);
        // The patients present a chronic target at time 0, so they survived its onset, as that of the disease. The episode of an acute target happens at
        // time 0, within the model, so its instant death applies
        if (!ClinicalProgressionType.ACUTE_MANIFESTATION.equals(target.getClinicalProgressionType())) {
            for (EffectWrapper death : targetNode.getOnsetDeathEffects()) {
                parentTreeModel.warnOnce(log, "The instant death " + death.getShortName() + " of " + target.getShortName() + ", the target of the interventions, is ignored:"
                    + " every patient presents the target at time 0, so they survived its onset.");
            }
            targetNode.getOnsetDeathEffects().clear();
        }
        diseaseNode.link(targetNode);
        if (ClinicalProgressionType.DEVELOPMENT.equals(target.getClinicalProgressionType())) {
            final Set<ClinicalProgressionWrapper> pendingManifestations = new TreeSet<>(diseaseWrapper.getManifestationsLinkedToDevelopment(target));
            // The sub-developments of the target, at any depth, are decided within it (P-73)
            final Set<ClinicalProgressionWrapper> descendants = getDescendantDevelopments(target);
            final Set<ClinicalProgressionWrapper> pendingDevelopments = new TreeSet<>();
            final ArrayList<ProgressionCombinationRuleWrapper> altRules = new ArrayList<>();
            for (ClinicalProgressionWrapper development : descendants) {
                final Optional<ProgressionCombinationRuleWrapper> rule = diseaseWrapper.getCombinationRuleForClinicalProgression(development);
                if (rule.isPresent() && rule.get().getProgressions().size() > 1 && ProgressionCombinationRuleType.ALTERNATIVE.equals(rule.get().getCombinationType())) {
                    if (!altRules.contains(rule.get())) {
                        altRules.add(rule.get());
                    }
                }
                else {
                    pendingDevelopments.add(development);
                }
            }
            if (!pendingDevelopments.isEmpty() || !altRules.isEmpty()) {
                continueDevelopmentSubTree(targetNode, pendingDevelopments, altRules, defaultCoexistentManifestations, pendingManifestations);
            }
            else if (!pendingManifestations.isEmpty()) {
                generateManifestationsSubTree(targetNode, defaultCoexistentManifestations, pendingManifestations);
            }
        }
    }

    /**
     * Returns the frequency of the episodes of an acute manifestation (hasFrequency, episodes per year) that a decision tree uses (phase 11 of
     * docs/archive/osdi-1.3-design.md). The frequency does not change the structure of the tree: the node of the acute manifestation represents the
     * patients who suffer its episodes (with the probability of its risk or, if it has no risk, always in its context), and its one-time payoffs
     * are multiplied by the expected number of episodes (see {@link BranchDestinationNode#getEpisodeFrequency()}).
     * <p>
     * If the acute manifestation is the target of the interventions, every patient starts with an episode at time 0 (D1), and the tree evaluates that
     * single episode: its frequency is ignored with a warning (P64). This is an accepted divergence with discrete event simulation models, which also
     * simulate the next episodes and treat each of them (phase 15 of docs/archive/osdi-1.3-design.md).
     * </p>
     * <p>
     * The effects of the acute manifestation on the life expectancy (instant death, life expectancy reduction, increased mortality rate) cannot be
     * multiplied by the expected number of episodes, which depends on the life years of the leaf, so they are not supported together with a frequency
     * that is used (N36, phase 16).
     * </p>
     * @param manifestation An acute manifestation
     * @return The frequency of the episodes of the acute manifestation, if it is used
     * @throws MalformedOSDiModelException If the frequency of the acute manifestation is not a valid parameter
     * @throws UnsupportedOSDiFeatureException If the frequency is used and the acute manifestation has an effect on the life expectancy
     */
    private Optional<ParameterWrapper> getEpisodeFrequency(ClinicalProgressionWrapper manifestation) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<IRI> frequencyIRI = CanonicalProgressionRisk.of(getKnowledge(), manifestation.getIndividualIRI()).frequency();
        final Optional<ParameterWrapper> frequency = frequencyIRI.isEmpty() ? Optional.empty() : Optional.of(getParameter(frequencyIRI.get(), manifestation));
        if (frequency.isPresent() && targetProgression.isPresent() && targetProgression.get().getIndividualIRI().equals(manifestation.getIndividualIRI())) {
            parentTreeModel.warnOnce(log, "The acute manifestation " + manifestation.getShortName() + ", the target of the interventions, defines a frequency (" + frequency.get().getShortName()
                + "), which is ignored: the decision tree evaluates a single episode, the one that every patient suffers at time 0 (a discrete event simulation also simulates the next episodes).");
            return Optional.empty();
        }
        if (frequency.isPresent()) {
            for (EffectWrapper effect : manifestation.getEffects()) {
                final EffectType type = effect.getEffectType();
                if (EffectType.INSTANT_DEATH_EFFECT.equals(type) || EffectType.LIFE_EXPECTANCY_REDUCTION_EFFECT.equals(type) || EffectType.MORTALITY_RATE_EFFECT.equals(type)) {
                    throw new UnsupportedOSDiFeatureException("The acute manifestation " + manifestation.getShortName() + " defines a frequency (" + frequency.get().getShortName()
                        + ") and an effect on the life expectancy (" + effect.getShortName() + "). Decision trees multiply the one-time payoffs of the episodes by the expected"
                        + " number of episodes, but not such effects, which are not supported together with a frequency.");
                }
            }
        }
        return frequency;
    }

    /**
     * Returns the wrapper of the ontology, where the model has been normalized to its canonical form (see {@link CentralModelFactory#create})
     * @return the wrapper of the ontology
     */
    private OSDiWrapper getOSDiWrapper() {
        return parentTreeModel.getExperimentWrapper().getModelWrapper().getOSDiWrapper();
    }

    /**
     * Returns the ontology as the model sees it: other models may share its disease and the elements of its progression
     * @return the knowledge of the model
     */
    private ModelKnowledge getKnowledge() {
        return parentTreeModel.getExperimentWrapper().getModelWrapper().getKnowledge();
    }

    /**
     * Returns the wrapper of a parameter of the model
     * @param parameterIRI The parameter
     * @param progression The clinical progression element that uses the parameter, for the messages
     * @return the wrapper of the parameter
     * @throws MalformedOSDiModelException If the parameter is not a parameter of the model
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private ParameterWrapper getParameter(IRI parameterIRI, ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        return getParameter(parameterIRI, progression.getShortName(), progression.getIndividualIRI());
    }

    /**
     * Returns the wrapper of a parameter of the model
     * @param parameterIRI The parameter
     * @param owner The name of the item that uses the parameter, for the messages
     * @param ownerIRI The item that uses the parameter, for the messages
     * @return the wrapper of the parameter
     * @throws MalformedOSDiModelException If the parameter is not a parameter of the model
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private ParameterWrapper getParameter(IRI parameterIRI, String owner, IRI ownerIRI) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<IModelItemWrapper> param = parentTreeModel.getExperimentWrapper().getModelWrapper().getModelItem(parameterIRI);
        if (param.isEmpty() || !(param.get() instanceof ParameterWrapper)) {
            throw new MalformedOSDiModelException("The parameter " + parameterIRI.getShortForm() + " of " + owner + " (" + ownerIRI.getShortForm() + ") is not a parameter of the model.");
        }
        // The canonical pathways are read from the ontology, so their parameters may not have been initialized through the wrappers of the elements
        param.get().initialize();
        return (ParameterWrapper) param.get();
    }

    /**
     * Returns the window in which a clinical progression element may appear: its onset and end ages or, for the ages that it does not declare, those of
     * the window shared by its pathways (see {@link CanonicalProgressionRisk#windowOnset()}). The window is used to convert a rate, or a probability
     * over a period, into the probability of appearing.
     * @param progression The clinical progression element
     * @return The window of appearance, if any age bounds it
     */
    private Optional<TemporalConstraint> getAppearanceWindow(ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<TemporalConstraint> own = progression.getTemporalConstraintForProgression();
        final CanonicalProgressionRisk risk = CanonicalProgressionRisk.of(getKnowledge(), progression.getIndividualIRI());
        Optional<ParameterWrapper> onset = own.flatMap(TemporalConstraint::startTime);
        Optional<ParameterWrapper> end = own.flatMap(TemporalConstraint::endTime);
        if (onset.isEmpty() && risk.windowOnset().isPresent()) {
            onset = Optional.of(getParameter(risk.windowOnset().get(), progression));
        }
        if (end.isEmpty() && risk.windowEnd().isPresent()) {
            end = Optional.of(getParameter(risk.windowEnd().get(), progression));
        }
        return (onset.isEmpty() && end.isEmpty()) ? Optional.empty() : Optional.of(new TemporalConstraint(onset, end));
    }

    /**
     * Returns the window in which the payoffs of a clinical progression element apply in the tree: from its onset age, or from the onset age of the
     * window of its pathways if it does not declare one (the tree places the appearance at the start of its window, an approximation F7), to its own
     * end age. The end of the window of its pathways only bounds its appearance: once it appears, it lasts until its own end age, if any.
     * @param progression The clinical progression element
     * @return The window of its payoffs, if any age bounds it
     */
    private Optional<TemporalConstraint> getPayoffWindow(ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<TemporalConstraint> own = progression.getTemporalConstraintForProgression();
        final Optional<ParameterWrapper> onset = getAppearanceWindow(progression).flatMap(TemporalConstraint::startTime);
        final Optional<ParameterWrapper> end = own.flatMap(TemporalConstraint::endTime);
        return (onset.isEmpty() && end.isEmpty()) ? Optional.empty() : Optional.of(new TemporalConstraint(onset, end));
    }

    /**
     * Returns the elements in the history of a branch of the tree, from the root to a node (and the disease): the path is the history
     * @param node The last node of the branch
     * @return The elements in the history of the branch
     */
    private Set<IRI> getHistory(BranchDestinationNode node) {
        final Set<IRI> history = new TreeSet<>();
        history.add(diseaseWrapper.getIndividualIRI());
        DecisionTreeNode current = node;
        while (current instanceof BranchDestinationNode branch) {
            branch.getHealthCondition().ifPresent(condition -> history.add(condition.getIndividualIRI()));
            current = branch.getPredecessor();
        }
        return history;
    }

    /**
     * Returns the elements present in a branch of the tree: those of its history that no later node of the branch has ended (see
     * {@link BranchDestinationNode#getEndedHealthConditions()})
     * @param node The last node of the branch
     * @return The elements present in the branch
     */
    private Set<IRI> getPresentElements(BranchDestinationNode node) {
        final Set<IRI> present = new TreeSet<>();
        final Set<IRI> ended = new TreeSet<>();
        present.add(diseaseWrapper.getIndividualIRI());
        DecisionTreeNode current = node;
        // From the last node to the root: an element is present unless a node below it ended it
        while (current instanceof BranchDestinationNode branch) {
            branch.getHealthCondition().ifPresent(condition -> {
                if (!ended.contains(condition.getIndividualIRI())) {
                    present.add(condition.getIndividualIRI());
                }
            });
            ended.addAll(branch.getEndedHealthConditions());
            current = branch.getPredecessor();
        }
        return present;
    }

    /**
     * Returns the node of a health condition in a branch of the tree
     * @param node The last node of the branch
     * @param healthCondition The health condition
     * @return The node of the health condition in the branch, if any
     */
    private Optional<BranchDestinationNode> findNode(BranchDestinationNode node, IRI healthCondition) {
        DecisionTreeNode current = node;
        while (current instanceof BranchDestinationNode branch) {
            if (branch.getHealthCondition().isPresent() && branch.getHealthCondition().get().getIndividualIRI().equals(healthCondition)) {
                return Optional.of(branch);
            }
            current = branch.getPredecessor();
        }
        return Optional.empty();
    }

    /**
     * Marks the elements present in a branch that end when a progression appears (its origin and the elements that its pathway ends): the leaf
     * represents the final state, so their payoffs and effects do not apply below the node of the progression (option C1 of phase 7)
     * @param progressionNode The node of the progression
     * @param parent The node from which the progression hangs
     * @param branchRisk How the progression appears in the branch
     * @throws UnsupportedOSDiFeatureException If an ended element has strategies with outcomes, adverse events or costs according to a guideline
     */
    private void markEndedElements(BranchDestinationNode progressionNode, BranchDestinationNode parent, CanonicalProgressionRisk.BranchRisk branchRisk) throws UnsupportedOSDiFeatureException {
        final Set<IRI> present = getPresentElements(parent);
        for (IRI ended : branchRisk.ends()) {
            if (present.contains(ended)) {
                final Optional<BranchDestinationNode> endedNode = findNode(parent, ended);
                if (endedNode.isPresent() && (!endedNode.get().getOutcomeStrategies().isEmpty() || !endedNode.get().getAdverseEventStrategies().isEmpty()
                    || !endedNode.get().getGuidelineCosts().isEmpty())) {
                    throw new UnsupportedOSDiFeatureException("The appearance of " + progressionNode.name() + " ends " + ended.getShortForm()
                        + ", which has strategies with outcomes, adverse events or costs according to a guideline. Decision trees do not support yet ending such elements.");
                }
                progressionNode.getEndedHealthConditions().add(ended);
            }
        }
    }

    /**
     * Attaches the death transitions of the disease to the leaves of its sub-tree where their conditions hold (phase 7.5c, option F): each one adds
     * its constant rate to the mortality of the leaf (see {@link BranchDestinationNode#getDeathRates()}). Its risk must be a rate, or a probability
     * over a reference period (rate = -ln(1 - p) / T); its risk modifiers apply to it. A death transition whose risk is a lifetime probability
     * (DI_LifetimeProbability) is a branch of death below the leaves where its conditions hold, at the start of its window of ages (an approximation
     * F7, as for the elements), with its costs (see {@link #expandWindowDeaths}). The death transitions triggered by the onset of an element
     * that the normalization derives from an instant death effect (A6) are not read here: they are expanded below the leaves (see
     * {@link ProgressionDeathExpander}).
     * @param rootNode The root node of the sub-tree of the disease
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If a death transition is not supported in decision trees
     * @throws MalformedSimulationModelException If the simulation model is malformed
     */
    private void attachDeathTransitions(BranchDestinationNode rootNode) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final OSDiWrapper wrap = getOSDiWrapper();
        final List<IRI> deaths = new ArrayList<>(new TreeSet<>(getKnowledge().getValues(diseaseWrapper.getIndividualIRI(), OSDiObjectProperty.HAS_DEATH_TRANSITION)));
        final Map<IRI, BranchDestinationNode.DeathRate> rates = new java.util.TreeMap<>();
        final Map<IRI, WindowDeath> windowDeaths = new java.util.TreeMap<>();
        for (IRI death : deaths) {
            if (!getKnowledge().getValues(death, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty()) {
                if (es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer.isDerived(wrap, death)) {
                    continue;
                }
                throw new UnsupportedOSDiFeatureException("The death transition " + death.getShortForm() + " is triggered by an event, which is not supported yet in decision trees (use an instant death effect).");
            }
            final Set<IRI> risks = getKnowledge().getValues(death, OSDiObjectProperty.HAS_TRANSITION_RISK);
            if (risks.size() != 1) {
                throw new MalformedOSDiModelException("The death transition " + death.getShortForm() + " must have a single risk (hasTransitionRisk).");
            }
            final ParameterWrapper risk = getParameter(risks.iterator().next(), diseaseWrapper.getShortName(), death);
            final Optional<ParameterWrapper> period = risk.getModelWrapper().getWrapperForPropertyAs(risk.getIndividualIRI(), OSDiObjectProperty.HAS_REFERENCE_PERIOD, ParameterWrapper.class);
            if (OSDiDataItemType.DI_LIFETIME_PROBABILITY.equals(risk.getDataItemType())) {
                if (!getKnowledge().getValues(death, OSDiObjectProperty.HAS_RISK_MODIFIER).isEmpty()) {
                    throw new UnsupportedOSDiFeatureException("The death transition " + death.getShortForm() + " has a lifetime probability with risk modifiers, which is not supported yet in decision trees.");
                }
                final Set<IRI> onsets = getKnowledge().getValues(death, OSDiObjectProperty.HAS_ONSET_AGE);
                final Optional<ParameterWrapper> onset = onsets.isEmpty() ? Optional.empty() : Optional.of(getParameter(onsets.iterator().next(), diseaseWrapper.getShortName(), death));
                final List<ParameterWrapper> costs = new ArrayList<>();
                for (IRI cost : getKnowledge().getValues(death, OSDiObjectProperty.HAS_COST)) {
                    costs.add(getParameter(cost, diseaseWrapper.getShortName(), death));
                }
                windowDeaths.put(death, new WindowDeath(risk, onset, costs));
                continue;
            }
            if (!(OSDiDataItemType.DI_RATE.equals(risk.getDataItemType()) || (OSDiDataItemType.DI_PROBABILITY.equals(risk.getDataItemType()) && period.isPresent()))) {
                throw new UnsupportedOSDiFeatureException("The risk " + risk.getShortName() + " of the death transition " + death.getShortForm() + " is not a rate or a probability over a period."
                    + " Decision trees add the constant rate of a death transition to the mortality, so they only support such risks.");
            }
            final List<ParameterWrapper> modifiers = new ArrayList<>();
            for (IRI modifier : getKnowledge().getValues(death, OSDiObjectProperty.HAS_RISK_MODIFIER)) {
                modifiers.add(getParameter(modifier, diseaseWrapper.getShortName(), death));
            }
            final ParameterWrapper modified = modifiers.isEmpty() ? risk : AbstractModelFactory.getModifiedRiskParameter(risk, modifiers);
            rates.put(death, new BranchDestinationNode.DeathRate(modified, OSDiDataItemType.DI_PROBABILITY.equals(risk.getDataItemType()) ? period : Optional.empty()));
        }
        if (!rates.isEmpty()) {
            attachDeathTransitions(rootNode, rates);
        }
        if (!windowDeaths.isEmpty()) {
            expandWindowDeaths(rootNode, windowDeaths);
        }
    }

    /**
     * A death transition whose risk is a lifetime probability within a window of ages
     * @param risk The lifetime probability
     * @param onset The onset age of its window, if any; otherwise, the death happens at the start of the model
     * @param costs The costs of the death transition, which apply once, at the death
     */
    private record WindowDeath(ParameterWrapper risk, Optional<ParameterWrapper> onset, List<ParameterWrapper> costs) {}

    /**
     * Expands the death transitions with a lifetime probability below the leaves of a node where their conditions hold: the leaf splits into the
     * death, with the probability, at the start of the window of the death transition (an approximation F7) and with its costs, and the survival.
     * Several such death transitions are expanded one after the other.
     * @param node The node
     * @param deaths The death transitions with a lifetime probability
     */
    private void expandWindowDeaths(BranchDestinationNode node, Map<IRI, WindowDeath> deaths) throws MalformedSimulationModelException {
        final List<BranchDestinationNode> children = new ArrayList<>(node.getSuccessors());
        if (node.getDefaultSuccessor() != null) {
            children.add(node.getDefaultSuccessor());
        }
        if (!children.isEmpty()) {
            for (BranchDestinationNode child : children) {
                expandWindowDeaths(child, deaths);
            }
            return;
        }
        final Set<IRI> present = getPresentElements(node);
        final Set<IRI> history = getHistory(node);
        BranchDestinationNode leaf = node;
        for (Map.Entry<IRI, WindowDeath> entry : deaths.entrySet()) {
            final IRI death = entry.getKey();
            final Set<IRI> presences = new TreeSet<>(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES));
            presences.addAll(getKnowledge().getValues(death, OSDiObjectProperty.HAS_ORIGIN));
            final Set<IRI> absences = new TreeSet<>(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_ABSENCE_OF));
            absences.addAll(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF));
            if (!present.containsAll(presences) || !history.containsAll(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_HISTORY_OF))
                || absences.stream().anyMatch(history::contains)) {
                continue;
            }
            final WindowDeath windowDeath = entry.getValue();
            final BranchDestinationNode deathNode = new BranchDestinationNode(parentTreeModel, "Death from " + death.getShortForm());
            if (windowDeath.onset().isPresent()) {
                deathNode.setTemporalConstraint(new TemporalConstraint(windowDeath.onset(), Optional.empty()));
            }
            deathNode.setInstantDeath(true);
            deathNode.setDeathTime(new BranchDestinationNode.PayoffWindow(deathNode, List.of(), Optional.empty()));
            deathNode.addCostParameters(windowDeath.costs());
            leaf.link(deathNode, windowDeath.risk());
            final BranchDestinationNode alive = new BranchDestinationNode(parentTreeModel, "Alive (" + death.getShortForm() + ")");
            leaf.link(alive);
            leaf = alive;
        }
    }

    /**
     * Attaches the death transitions to the leaves below a node where their conditions hold
     * @param node The node
     * @param rates The rates of the death transitions
     */
    private void attachDeathTransitions(BranchDestinationNode node, Map<IRI, BranchDestinationNode.DeathRate> rates) {
        if (!node.getSuccessors().isEmpty()) {
            for (BranchDestinationNode successor : node.getSuccessors()) {
                attachDeathTransitions(successor, rates);
            }
            return;
        }
        final Set<IRI> present = getPresentElements(node);
        final Set<IRI> history = getHistory(node);
        for (Map.Entry<IRI, BranchDestinationNode.DeathRate> entry : rates.entrySet()) {
            final IRI death = entry.getKey();
            final Set<IRI> presences = new TreeSet<>(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES));
            presences.addAll(getKnowledge().getValues(death, OSDiObjectProperty.HAS_ORIGIN));
            final Set<IRI> absences = new TreeSet<>(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_ABSENCE_OF));
            absences.addAll(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF));
            if (present.containsAll(presences) && history.containsAll(getKnowledge().getValues(death, OSDiObjectProperty.REQUIRES_HISTORY_OF))
                && absences.stream().noneMatch(history::contains)) {
                node.getDeathRates().add(entry.getValue());
            }
        }
    }

    /**
     * Returns the next element of a set of coexistent elements to decide in a branch: the first one whose pathways do not depend on the other
     * elements pending in the set (see {@link CanonicalProgressionRisk#dependencies()})
     * @param pending The elements pending to decide
     * @return The next element to decide
     * @throws UnsupportedOSDiFeatureException If the pathways of the pending elements depend on one another (a cycle)
     */
    private ClinicalProgressionWrapper nextToDecide(Set<ClinicalProgressionWrapper> pending) throws UnsupportedOSDiFeatureException {
        final Set<IRI> pendingIRIs = new TreeSet<>();
        pending.forEach(element -> pendingIRIs.add(element.getIndividualIRI()));
        for (ClinicalProgressionWrapper element : pending) {
            final Set<IRI> dependencies = CanonicalProgressionRisk.of(getKnowledge(), element.getIndividualIRI()).dependencies();
            dependencies.retainAll(pendingIRIs);
            if (dependencies.isEmpty()) {
                return element;
            }
        }
        // An element that only requires the absence of pending elements, which can only appear after it (e.g., the first step of a sequence, or
        // an element superseded by the elements that come from it): it is decided first, when the pending elements are still absent
        for (ClinicalProgressionWrapper element : pending) {
            final Set<IRI> dependencies = CanonicalProgressionRisk.of(getKnowledge(), element.getIndividualIRI()).positiveDependencies();
            dependencies.retainAll(pendingIRIs);
            if (dependencies.isEmpty()) {
                return element;
            }
        }
        throw new UnsupportedOSDiFeatureException("The pathways towards " + pending + " depend on one another, so a decision tree cannot decide them in order.");
    }

    /**
     * Returns how a clinical progression element appears in a branch of the tree, from the canonical pathways towards it (see
     * {@link CanonicalProgressionRisk#evaluate(Set)})
     * @param progression The clinical progression element, which is not a member of an alternative combination rule
     * @param parent The node from which the element hangs
     * @return How the element appears in the branch
     * @throws UnsupportedOSDiFeatureException If a pathway towards the element is not supported in decision trees, or an applicable pathway ends
     * an element present in the branch
     */
    private CanonicalProgressionRisk.BranchRisk getBranchRisk(ClinicalProgressionWrapper progression, BranchDestinationNode parent) throws UnsupportedOSDiFeatureException {
        final CanonicalProgressionRisk risk = CanonicalProgressionRisk.of(getKnowledge(), progression.getIndividualIRI());
        if (risk.initialProportion().isPresent()) {
            checkInitialProportionSupported(progression);
        }
        return risk.evaluate(getPresentElements(parent), getHistory(parent));
    }

    /**
     * Checks that decision trees support the initial proportion of a clinical progression element (phase 7.4): the element must not be a
     * sub-progression other than a sub-development (its initial proportion would be conditional on its context; that of a sub-development is a
     * proportion within its parent, P-73), nor define an onset or end age (a prevalent case would
     * start at time 0, not at its onset age)
     * @param progression The clinical progression element, which has an initial proportion
     * @throws UnsupportedOSDiFeatureException If decision trees do not support the initial proportion of the element
     */
    private void checkInitialProportionSupported(ClinicalProgressionWrapper progression) throws UnsupportedOSDiFeatureException {
        // The initial proportion of a sub-development is a proportion within its parent, which is decided before it (OSDi-A22, P-73)
        for (IRI candidate : getKnowledge().getSubjects(OSDiObjectProperty.HAS_SUB_PROGRESSION, progression.getIndividualIRI())) {
            if (!ClinicalProgressionType.DEVELOPMENT.equals(progression.getClinicalProgressionType())) {
                throw new UnsupportedOSDiFeatureException("The sub-progression " + progression.getShortName() + " of " + candidate.getShortForm()
                    + " has an initial proportion (hasInitialProportion), which is conditional on its context. It is not supported yet in decision trees.");
            }
        }
        final CanonicalProgressionRisk risk = CanonicalProgressionRisk.of(getKnowledge(), progression.getIndividualIRI());
        if (progression.getTemporalConstraintForProgression().isPresent() || risk.windowOnset().isPresent() || risk.windowEnd().isPresent()) {
            throw new UnsupportedOSDiFeatureException(progression.getShortName() + " has an initial proportion (hasInitialProportion) and an onset or end age."
                + " A prevalent case would start at time 0, not at its onset age, which is not supported yet in decision trees.");
        }
    }

    /**
     * Returns the probability that a clinical progression element appears in a branch of the tree, or null if it is always present: the
     * probability of the only applicable pathway or, if several pathways apply, 1 - (1 - p1) * ... * (1 - pn) (competing risks, decision C2)
     * @param progression The clinical progression element
     * @param branchRisk How the element appears in the branch
     * @return The probability that the element appears, or null if it is always present in the branch
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If the type of a risk is not supported
     */
    private ParameterWrapper getProbability(ClinicalProgressionWrapper progression, CanonicalProgressionRisk.BranchRisk branchRisk) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (!CanonicalProgressionRisk.Kind.CHANCE.equals(branchRisk.kind())) {
            return null;
        }
        final List<ParameterWrapper> probabilities = new ArrayList<>();
        for (CanonicalProgressionRisk.PathwayRisk risk : branchRisk.risks()) {
            final List<ParameterWrapper> modifiers = new ArrayList<>();
            for (IRI modifier : risk.modifiers()) {
                modifiers.add(getParameter(modifier, progression));
            }
            if (risk.trigger().isPresent()) {
                probabilities.add(adaptTriggeredRisk(getParameter(risk.risk(), progression), modifiers, risk.trigger().get(), progression));
            }
            else {
                probabilities.add(adaptRiskParameter(getParameter(risk.risk(), progression), modifiers, progression));
            }
        }
        return (probabilities.size() == 1) ? probabilities.get(0) : AbstractModelFactory.getCompetingRisksProbability(progression.getShortName(), probabilities);
    }

    /**
     * Returns the probability that a member of an alternative combination rule is the one that appears: its proportion within the rule
     * (hasProportionWithinGroup, which the normalization takes from its risk parameter if needed, A17), or null if it has none (it is the
     * default member).
     * @param member The member of the alternative combination rule
     * @return The probability that the member is the one that appears, or null if it is the default member
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private ParameterWrapper getAdaptedProportionWithinRule(ClinicalProgressionWrapper member) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (!getKnowledge().getValues(member.getIndividualIRI(), OSDiObjectProperty.HAS_INITIAL_PROPORTION).isEmpty()) {
            throw new UnsupportedOSDiFeatureException("The member " + member.getShortName() + " of an alternative combination rule has an initial proportion (hasInitialProportion),"
                + " which is not supported yet in decision trees.");
        }
        final Set<IRI> proportions = getKnowledge().getValues(member.getIndividualIRI(), OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP);
        return proportions.isEmpty() ? null : adaptRiskParameter(getParameter(proportions.iterator().next(), member), List.of(), member);
    }

    /**
     * Converts the risk of a pathway triggered by the episodes of an acute manifestation with a frequency f into a probability for a branch of the
     * tree (phase 7.6): each episode triggers the pathway with probability p (the risk, with its modifiers), so the triggered events happen with
     * rate p * f, and the probability within the window of the pathway is 1 - e^(-p * f * W). If the first episode happens according to the risk
     * of the acute manifestation (option E2: in the middle of the window), it is 1 - (1 - p) * e^(-p * f * W / 2).
     * @param risk The probability per episode
     * @param modifiers The risk modifiers of the pathway
     * @param trigger The episodes of the acute manifestation
     * @param progression The chronic element towards which the pathway is
     * @return The probability parameter
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If the risk is not a probability per episode
     */
    private ParameterWrapper adaptTriggeredRisk(ParameterWrapper risk, List<ParameterWrapper> modifiers, CanonicalProgressionRisk.RecurrentTrigger trigger,
        ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final ParameterWrapper probability = AbstractModelFactory.getProbabilityParameterFromGenericParameter(parentTreeModel, modifiers.isEmpty() ? risk : AbstractModelFactory.getModifiedRiskParameter(risk, modifiers));
        if (AbstractModelFactory.getTimeToEventProbability(probability).isPresent() || AbstractModelFactory.getWindowProbability(probability).isPresent()) {
            throw new UnsupportedOSDiFeatureException("The risk " + risk.getShortName() + " of a pathway triggered by the episodes of an acute manifestation must be a probability per episode.");
        }
        final ParameterWrapper frequency = getParameter(trigger.frequency(), progression);
        if (!(parentTreeModel instanceof SinglePopulationModel model)) {
            throw new UnsupportedOSDiFeatureException("A pathway triggered by the episodes of an acute manifestation is only supported in decision trees of a single population.");
        }
        final Optional<TemporalConstraint> constraint = getAppearanceWindow(progression);
        try {
            return AbstractModelFactory.getWindowProbabilityParameter(new AbstractModelFactory.WindowProbability(AbstractModelFactory.getTriggeredRateParameter(probability, frequency),
                Optional.empty(), model.getLifeExpectancy(), model.getPopulationWrapper().getAgeParameter(), model.getDefaultInitialAge(),
                parentTreeModel.getExperimentWrapper().getDeclaredTimeHorizon(), constraint.isPresent() ? constraint.get().startTime() : Optional.empty(),
                constraint.isPresent() ? constraint.get().endTime() : Optional.empty(), trigger.firstEpisode() ? Optional.of(probability) : Optional.empty()));
        } catch (MalformedSimulationModelException e) {
            throw new MalformedOSDiModelException("The life expectancy of the population cannot be read: " + e.getMessage());
        }
    }

    /**
     * Converts a risk parameter into a probability parameter for a branch of the tree. A rate (DI_Rate), or a probability over a reference
     * period (DI_Probability with hasReferencePeriod), becomes the probability that the event happens within the time window of the pathway
     * (see {@link AbstractModelFactory.WindowProbability}); the window is that of the element (its onset and end ages, which the normalization
     * copies to its pathways, A16) or, for the ages that the element does not declare, that of its pathways (see {@link #getAppearanceWindow}).
     * A lifetime probability (DI_LifetimeProbability) is used as it is.
     * The risk modifiers of the pathway apply to the risk first (see {@link AbstractModelFactory.ModifiedRisk}).
     * @param originalParam The risk parameter
     * @param modifiers The risk modifiers of the pathway
     * @param progression The clinical progression element towards which the risk is
     * @return The probability parameter
     * @throws MalformedOSDiModelException If the OSDi model is malformed
     * @throws UnsupportedOSDiFeatureException If the type of the parameter is not supported
     */
    private ParameterWrapper adaptRiskParameter(ParameterWrapper originalParam, List<ParameterWrapper> modifiers, ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<ParameterWrapper> period = originalParam.getModelWrapper().getWrapperForPropertyAs(originalParam.getIndividualIRI(), OSDiObjectProperty.HAS_REFERENCE_PERIOD, ParameterWrapper.class);
        if (!modifiers.isEmpty() && OSDiDataItemType.DI_TIME_TO_EVENT.equals(originalParam.getDataItemType())) {
            throw new UnsupportedOSDiFeatureException("The time to event " + originalParam.getShortName() + " has risk modifiers, which are not supported yet in decision trees.");
        }
        final ParameterWrapper param = modifiers.isEmpty() ? originalParam : AbstractModelFactory.getModifiedRiskParameter(originalParam, modifiers);
        if (OSDiDataItemType.DI_RATE.equals(param.getDataItemType()) || (OSDiDataItemType.DI_PROBABILITY.equals(param.getDataItemType()) && period.isPresent())) {
            if (!(parentTreeModel instanceof SinglePopulationModel model)) {
                throw new UnsupportedOSDiFeatureException("The risk " + param.getShortName() + " is a rate or a probability over a period, which is only supported in decision trees of a single population.");
            }
            final Optional<TemporalConstraint> constraint = getAppearanceWindow(progression);
            final Optional<ParameterWrapper> onset = constraint.isPresent() ? constraint.get().startTime() : Optional.empty();
            final Optional<ParameterWrapper> end = constraint.isPresent() ? constraint.get().endTime() : Optional.empty();
            try {
                return AbstractModelFactory.getWindowProbabilityParameter(new AbstractModelFactory.WindowProbability(param,
                    OSDiDataItemType.DI_PROBABILITY.equals(param.getDataItemType()) ? period : Optional.empty(), model.getLifeExpectancy(),
                    model.getPopulationWrapper().getAgeParameter(), model.getDefaultInitialAge(), parentTreeModel.getExperimentWrapper().getDeclaredTimeHorizon(), onset, end,
                    Optional.empty()));
            } catch (MalformedSimulationModelException e) {
                throw new MalformedOSDiModelException("The life expectancy of the population cannot be read: " + e.getMessage());
            }
        }
        // A time to event becomes a synthetic probability 1 - e^(-1/T), whose formula in the Excel file uses the time modified by the effects of
        // the path. The operations of the effects on the time are resolved here so that unsupported ones (e.g., a relative risk) are rejected
        // when the tree is built
        if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(param.getDataItemType())) {
            for (EffectWrapper effect : parentTreeModel.getExperimentWrapper().getModelWrapper().getAndInitializeModelItemsByClassAs(OSDiClass.EFFECT, EffectWrapper.class, false)) {
                effect.getOperation(param);
            }
        }
        // In case the original parameter was not a valid probability parameter, we need to convert it
        return AbstractModelFactory.getProbabilityParameterFromGenericParameter(parentTreeModel, param);
    }

    /**
     * Returns the developments below a development, at any depth (its sub-developments, theirs, and so on; P-73).
     * @param development A development
     * @return The developments below the development
     */
    private Set<ClinicalProgressionWrapper> getDescendantDevelopments(ClinicalProgressionWrapper development) {
        final Set<ClinicalProgressionWrapper> descendants = new TreeSet<>();
        final ArrayList<ClinicalProgressionWrapper> pending = new ArrayList<>(diseaseWrapper.getSubDevelopments(development));
        while (!pending.isEmpty()) {
            final ClinicalProgressionWrapper next = pending.remove(pending.size() - 1);
            if (descendants.add(next)) {
                pending.addAll(diseaseWrapper.getSubDevelopments(next));
            }
        }
        return descendants;
    }

    /**
     * Returns the developments that must be decided before a rule of alternative developments in a branch: the context of its members (their
     * parent developments, P-73) and the elements that the pathways towards them mention.
     * @param rule A rule of alternative developments
     * @return The developments that must be decided before the rule
     */
    private Set<IRI> getDependencies(ProgressionCombinationRuleWrapper rule) {
        final Set<IRI> dependencies = new TreeSet<>();
        for (ClinicalProgressionWrapper member : rule.getProgressions()) {
            diseaseWrapper.getParentDevelopments(member).forEach(parent -> dependencies.add(parent.getIndividualIRI()));
        }
        rule.getProgressions().forEach(member -> dependencies.remove(member.getIndividualIRI()));
        return dependencies;
    }

    /**
     * Continues the generation of the sub-tree of the developments that remain to be decided in a branch, and then that of the manifestations. The
     * next development to decide is the first coexistent one whose conditions do not depend on a pending development; otherwise, the first rule of
     * alternative developments whose context does not depend on a pending development. A sub-development is decided after its parent, its
     * context (OSDi-A22, P-73), whether the parent is a coexistent development or a member of a rule of alternatives.
     * @param node The node from which the sub-tree hangs.
     * @param pendingDevelopments The coexistent developments that remain to be decided in this branch.
     * @param altDevelopmentCombinationRules The rules of alternative developments that remain to be decided in this branch.
     * @param defaultCoexistentManifestations The manifestations that are not affected by any alternative combination rule.
     * @param pendingManifestations The manifestations that remain to be processed in this branch.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     */
    private void continueDevelopmentSubTree(BranchDestinationNode node, Set<ClinicalProgressionWrapper> pendingDevelopments, ArrayList<ProgressionCombinationRuleWrapper> altDevelopmentCombinationRules,
            Set<ClinicalProgressionWrapper> defaultCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedSimulationModelException, UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final Set<IRI> pendingIRIs = new TreeSet<>();
        pendingDevelopments.forEach(development -> pendingIRIs.add(development.getIndividualIRI()));
        altDevelopmentCombinationRules.forEach(rule -> rule.getProgressions().forEach(member -> pendingIRIs.add(member.getIndividualIRI())));
        if (!pendingDevelopments.isEmpty()) {
            for (ClinicalProgressionWrapper development : pendingDevelopments) {
                final Set<IRI> dependencies = CanonicalProgressionRisk.of(getKnowledge(), development.getIndividualIRI()).dependencies();
                dependencies.retainAll(pendingIRIs);
                if (dependencies.isEmpty()) {
                    generateCoexistentDevelopmentSubTree(node, development, pendingDevelopments, altDevelopmentCombinationRules, defaultCoexistentManifestations, pendingManifestations);
                    return;
                }
            }
        }
        for (ProgressionCombinationRuleWrapper rule : altDevelopmentCombinationRules) {
            final Set<IRI> dependencies = getDependencies(rule);
            dependencies.retainAll(pendingIRIs);
            if (dependencies.isEmpty()) {
                generateAlternativeDevelopmentSubTree(node, rule, pendingDevelopments, altDevelopmentCombinationRules, defaultCoexistentManifestations, pendingManifestations);
                return;
            }
        }
        if (!pendingDevelopments.isEmpty()) {
            // The conditions of the pending developments depend on one another: the first one that only requires the absence of the others, if any
            generateCoexistentDevelopmentSubTree(node, nextToDecide(pendingDevelopments), pendingDevelopments, altDevelopmentCombinationRules, defaultCoexistentManifestations, pendingManifestations);
        }
        else if (!altDevelopmentCombinationRules.isEmpty()) {
            throw new UnsupportedOSDiFeatureException("The contexts of the rules of alternative developments " + altDevelopmentCombinationRules + " depend on one another, so a decision tree cannot decide them in order.");
        }
        // generateManifestationsSubTree does not accept an empty set
        else if (!pendingManifestations.isEmpty()) {
            generateManifestationsSubTree(node, defaultCoexistentManifestations, pendingManifestations);
        }
    }

    /**
     * Generates the tree parts for a coexistent development, which can occur together with others: if it appears in the branch with some
     * probability, a branch represents its occurrence and the other one its absence; the rest of the developments hang from both.
     *
     * @param rootNode The root node of the set tree.
     * @param development The development to decide.
     * @param pendingDevelopments The coexistent developments that remain to be decided in this branch, including the development.
     * @param altDevelopmentCombinationRules The rules of alternative developments that remain to be decided in this branch.
     * @param defaultCoexistentManifestations The manifestations that are not affected by any alternative combination rule.
     * @param pendingManifestations A set of ClinicalManifestationWrapper objects representing the clinical manifestations that need to be processed.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     */
    private void generateCoexistentDevelopmentSubTree(BranchDestinationNode rootNode, ClinicalProgressionWrapper development, Set<ClinicalProgressionWrapper> pendingDevelopments, ArrayList<ProgressionCombinationRuleWrapper> altDevelopmentCombinationRules, Set<ClinicalProgressionWrapper> defaultCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedSimulationModelException, UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final Set<ClinicalProgressionWrapper> rest = new TreeSet<>(pendingDevelopments);
        rest.remove(development);
        final CanonicalProgressionRisk.BranchRisk branchRisk = getBranchRisk(development, rootNode);
        if (CanonicalProgressionRisk.Kind.NEVER.equals(branchRisk.kind())) {
            // No pathway towards the development applies in this branch (e.g., its parent is absent): it does not appear
            continueDevelopmentSubTree(rootNode, rest, altDevelopmentCombinationRules, defaultCoexistentManifestations, pendingManifestations);
            return;
        }
        final BranchDestinationNode progressionNode = generateNode(development);
        markEndedElements(progressionNode, rootNode, branchRisk);
        final ParameterWrapper riskParam = getProbability(development, branchRisk);
        // The progression branch also includes the manifestations linked to the development
        final Set<ClinicalProgressionWrapper> newPendingManifestations = updatePendingManifestations(pendingManifestations, development);
        if (riskParam == null) {
            // A development without risk that does not belong to a group of alternatives is always active: there is no chance node.
            // It is linked as the only (default) branch, and the rest of the sub-tree hangs from it
            log.info("Development " + development.getShortName() + " does not define a risk parameter and it does not belong to a group of alternatives. It is assumed to be always active.");
            rootNode.link(progressionNode);
            continueDevelopmentSubTree(progressionNode, rest, altDevelopmentCombinationRules, defaultCoexistentManifestations, newPendingManifestations);
            return;
        }
        rootNode.link(progressionNode, riskParam);
        // Adds the no progression branch as default branch
        final BranchDestinationNode noProgressionNode = new BranchDestinationNode(parentTreeModel, "No " + development.getShortName());
        rootNode.link(noProgressionNode);
        continueDevelopmentSubTree(progressionNode, new TreeSet<>(rest), new ArrayList<>(altDevelopmentCombinationRules), defaultCoexistentManifestations, newPendingManifestations);
        continueDevelopmentSubTree(noProgressionNode, rest, new ArrayList<>(altDevelopmentCombinationRules), defaultCoexistentManifestations, new TreeSet<>(pendingManifestations));
    }

    /**
     * Generates the tree parts for a rule of alternative developments: a branch for each member, with its proportion within the rule, and the
     * rest of the developments below each one. A rule among sub-developments only applies within their parent, its context (OSDi-A22, P-73): in a
     * branch without the parent, none of its members appears.
     * @param rootNode The node from which the branches hang.
     * @param alternativeDevelopments The rule of alternative developments to decide.
     * @param pendingDevelopments The coexistent developments that remain to be decided in this branch.
     * @param altDevelopmentCombinationRules The rules of alternative developments that remain to be decided in this branch, including the rule.
     * @param defaultCoexistentManifestations The manifestations that are not affected by any alternative combination rule.
     * @param pendingManifestations The manifestations that remain to be processed in this branch.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     */
    private void generateAlternativeDevelopmentSubTree(BranchDestinationNode rootNode, ProgressionCombinationRuleWrapper alternativeDevelopments, Set<ClinicalProgressionWrapper> pendingDevelopments,
            ArrayList<ProgressionCombinationRuleWrapper> altDevelopmentCombinationRules, Set<ClinicalProgressionWrapper> defaultCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedSimulationModelException, UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final ArrayList<ProgressionCombinationRuleWrapper> restRules = new ArrayList<>(altDevelopmentCombinationRules);
        restRules.remove(alternativeDevelopments);
        // The context of the rule: the parents of its members, one of which must be present
        final Set<IRI> context = getDependencies(alternativeDevelopments);
        if (!context.isEmpty() && context.stream().noneMatch(getPresentElements(rootNode)::contains)) {
            continueDevelopmentSubTree(rootNode, pendingDevelopments, restRules, defaultCoexistentManifestations, pendingManifestations);
            return;
        }
        final boolean hasNullProgression = alternativeDevelopments.hasNullProgression().orElse(false);
        boolean hasDefaultDevelopment = false;
        // For each disease progression in the set, create a branch in the tree
        for (ClinicalProgressionWrapper development : alternativeDevelopments.getProgressions()) {
            final BranchDestinationNode destinationNode = generateNode(development);
            final ParameterWrapper riskParam = getAdaptedProportionWithinRule(development);
            if (riskParam != null) {
                rootNode.link(destinationNode, riskParam);
            }
            else {
                if (hasDefaultDevelopment) {
                    throw new MalformedOSDiModelException("Multiple developments without risk parameter are not allowed in an alternative combination rule. Development " + development.getShortName() + " is the second one found.");
                }
                if (hasNullProgression) {
                    throw new MalformedOSDiModelException("Development " + development.getShortName() + " does not define a risk parameter and it is affected by an alternative combination rule that is supposed to include a null progression. Both things are not compatible.");
                }
                hasDefaultDevelopment = true;
                parentTreeModel.warnOnce(log, "Development " + development.getShortName() + " does not define a risk parameter and it is affected by an alternative combination rule. It will be treated as a default development.");
                // Links the default development as the default branch
                rootNode.link(destinationNode);
            }
            final Set<ClinicalProgressionWrapper> newPendingManifestations = updatePendingManifestations(pendingManifestations, development);
            continueDevelopmentSubTree(destinationNode, new TreeSet<>(pendingDevelopments), new ArrayList<>(restRules), defaultCoexistentManifestations, newPendingManifestations);
        }
        if (hasNullProgression) {
            // Adds the no progression branch as default branch
            final BranchDestinationNode noProgressionNode = new BranchDestinationNode(parentTreeModel, "None from " + alternativeDevelopments.getShortName());
            rootNode.link(noProgressionNode);
            continueDevelopmentSubTree(noProgressionNode, new TreeSet<>(pendingDevelopments), new ArrayList<>(restRules), defaultCoexistentManifestations, new TreeSet<>(pendingManifestations));
        }
    }

    private Set<ClinicalProgressionWrapper> updatePendingManifestations(Set<ClinicalProgressionWrapper> pendingManifestations, ClinicalProgressionWrapper development) {
        final Set<ClinicalProgressionWrapper> newPendingManifestations = new TreeSet<>(pendingManifestations);
        final Set<ClinicalProgressionWrapper> subManifestations = diseaseWrapper.getManifestationsLinkedToDevelopment(development);
        newPendingManifestations.addAll(subManifestations);
        return newPendingManifestations;
    }

    private void generateManifestationsSubTree(BranchDestinationNode rootNode, Set<ClinicalProgressionWrapper> defaultCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final Set<ClinicalProgressionWrapper> coexistent = new TreeSet<>(defaultCoexistentManifestations);
        coexistent.retainAll(pendingManifestations);
        if (!coexistent.isEmpty()) {
            pendingManifestations.removeAll(coexistent);
            generateCoexistentManifestationSubTree(rootNode, coexistent, pendingManifestations);
        }
        else {
            generateAlternativeManifestationSubTree(rootNode, pendingManifestations);
        }
    }

    private void generateCoexistentManifestationSubTree(BranchDestinationNode rootNode, Set<ClinicalProgressionWrapper> pendingCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        // Pick the first manifestation whose conditions only depend on manifestations already decided
        final ClinicalProgressionWrapper manifestation = nextToDecide(pendingCoexistentManifestations);
        pendingCoexistentManifestations.remove(manifestation);
        final CanonicalProgressionRisk.BranchRisk branchRisk = getBranchRisk(manifestation, rootNode);
        if (CanonicalProgressionRisk.Kind.NEVER.equals(branchRisk.kind())) {
            // No pathway towards the manifestation applies in this branch: it does not appear
            continueCoexistentManifestationSubTree(rootNode, pendingCoexistentManifestations, pendingManifestations);
            return;
        }
        final BranchDestinationNode progressionNode = generateNode(manifestation);
        markEndedElements(progressionNode, rootNode, branchRisk);
        final ParameterWrapper riskParam = getProbability(manifestation, branchRisk);
        if (riskParam == null) {
            // A manifestation without risk that does not belong to a group of alternatives is always active in its context (e.g., in the branches
            // where the development it depends on is active): there is no chance node. It is linked as the only (default) branch, and the rest of
            // the sub-tree hangs from it
            log.info("Manifestation " + manifestation.getShortName() + " does not define a risk parameter and it does not belong to a group of alternatives. It is assumed to be always active.");
            rootNode.link(progressionNode);
            continueCoexistentManifestationSubTree(progressionNode, pendingCoexistentManifestations, pendingManifestations);
            return;
        }
        rootNode.link(progressionNode, riskParam);
        // Adds the no progression branch as default branch
        final BranchDestinationNode noProgressionNode = new BranchDestinationNode(parentTreeModel, "No " + manifestation.getShortName());
        rootNode.link(noProgressionNode);
        continueCoexistentManifestationSubTree(noProgressionNode, new TreeSet<>(pendingCoexistentManifestations), new TreeSet<>(pendingManifestations));
        continueCoexistentManifestationSubTree(progressionNode, pendingCoexistentManifestations, pendingManifestations);
    }

    /**
     * Continues the generation of the sub-tree that hangs from a coexistent manifestation: first, the rest of coexistent manifestations; then,
     * once all of them are processed, the alternative ones.
     * @param node The node from which the sub-tree hangs.
     * @param pendingCoexistentManifestations The coexistent manifestations that remain to be processed in this branch.
     * @param pendingManifestations The alternative manifestations that remain to be processed in this branch.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     */
    private void continueCoexistentManifestationSubTree(BranchDestinationNode node, Set<ClinicalProgressionWrapper> pendingCoexistentManifestations, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        if (!pendingCoexistentManifestations.isEmpty()) {
            generateCoexistentManifestationSubTree(node, pendingCoexistentManifestations, pendingManifestations);
        }
        else if (!pendingManifestations.isEmpty()) {
            // generateAlternativeManifestationSubTree removes elements from the set it receives
            generateAlternativeManifestationSubTree(node, new TreeSet<>(pendingManifestations));
        }
    }

    private void generateAlternativeManifestationSubTree(BranchDestinationNode rootNode, Set<ClinicalProgressionWrapper> pendingManifestations) throws MalformedSimulationModelException, UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        // First creates a subset of manifestations affected by the same alternative combination rule
        final ProgressionCombinationRuleWrapper alternativeRule = diseaseWrapper.getCombinationRuleForClinicalProgression(pendingManifestations.iterator().next()).get();
        final Set<ClinicalProgressionWrapper> alternativeManifestations = new TreeSet<>(pendingManifestations);
        alternativeManifestations.retainAll(alternativeRule.getProgressions());
        if (alternativeManifestations.isEmpty()) {
            throw new IllegalStateException("The application logic should prevent this from happening, since combination rules are previously checked. No manifestation from the pending set is affected by an alternative combination rule.");
        }
        pendingManifestations.removeAll(alternativeManifestations);
        final boolean hasNullProgression = alternativeRule.hasNullProgression().orElse(false);
        boolean hasDefaultManifestation = false;
        // Then creates the branches for each manifestation in the set
        for (ClinicalProgressionWrapper manifestation : alternativeManifestations) {
            final BranchDestinationNode destinationNode = generateNode(manifestation);
            final ParameterWrapper riskParam = getAdaptedProportionWithinRule(manifestation);
            if (riskParam != null) {
                rootNode.link(destinationNode, riskParam);
            }
            else {
                if (hasDefaultManifestation) {
                    throw new MalformedOSDiModelException("Multiple manifestations without risk parameter are not allowed in an alternative combination rule. Manifestation " + manifestation.getShortName() + " is the second one found.");
                }
                if (hasNullProgression) {
                    throw new MalformedOSDiModelException("Manifestation " + manifestation.getShortName() + " does not define a risk parameter and it is affected by an alternative combination rule that is supposed to include a null progression. Both things are not compatible.");
                }
                hasDefaultManifestation = true;
                parentTreeModel.warnOnce(log, "Manifestation " + manifestation.getShortName() + " does not define a risk parameter and it is affected by an alternative combination rule. It will be treated as a default manifestation.");
                // Links the default manifestation as the default branch
                rootNode.link(destinationNode);
            }
            if (!pendingManifestations.isEmpty()) {
                generateAlternativeManifestationSubTree(destinationNode, new TreeSet<>(pendingManifestations));
            }
        }
        if (hasNullProgression) {
            // Adds the no progression branch as default branch
            final BranchDestinationNode noProgressionNode = new BranchDestinationNode(parentTreeModel, "None from " + alternativeRule.getShortName());
            rootNode.link(noProgressionNode);
            if (!pendingManifestations.isEmpty()) {
                generateAlternativeManifestationSubTree(noProgressionNode, pendingManifestations);
            }
        }
    }

    /**
     * Generates a BranchDestinationNode for this clinical progression.
     * <p>
     * The node of an acute manifestation represents a single episode between the initial age of the population and death. Its one-time costs and
     * utilities apply once, when the episode happens: at the start of the model, or at the onset age, if defined (see
     * {@link es.ull.simulation.hta.osdi.decisiontree.excelport.PayoffWrapper}). A one-time utility is a QALY loss. Annual costs and utilities
     * of an acute manifestation are ignored with a warning, as in the discrete-event simulation: an episode has no annual payoffs, and charging
     * them until death would treat the acute manifestation as a chronic one.
     * </p>
     * @param progression The clinical progression.
     * @return The generated BranchDestinationNode representing this clinical progression.
     * @throws MalformedOSDiModelException If the OSDi model is malformed, such as if the progression IRI does not correspond to a valid instance.
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered, such as if the progression defines unsupported parameters.
     * @throws MalformedSimulationModelException If the simulation model is malformed, such as if the progression does not define valid cost or disutility parameters.
     */
    public BranchDestinationNode generateNode(ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final Optional<TemporalConstraint> temporalConstraint = getPayoffWindow(progression);
        final BranchDestinationNode node = new BranchDestinationNode(parentTreeModel, progression.getClinicalProgressionType() + ": " + progression.getShortName());
        node.setHealthCondition(progression);
        if (temporalConstraint.isPresent()) {
            node.setTemporalConstraint(temporalConstraint.get());
        }
        addArmStrategies(node, progression);
        // The instant deaths of the progression are branches of their own, at its onset (see ProgressionDeathExpander)
        node.updateEffectsOfProgression(progression);
        if (ClinicalProgressionType.ACUTE_MANIFESTATION.equals(progression.getClinicalProgressionType())) {
            final String owner = "The acute manifestation " + progression.getShortName();
            removeAnnualPayoffs(parentTreeModel, owner, node.getCostParameters());
            removeAnnualPayoffs(parentTreeModel, owner, node.getDisutilityParameters());
            final Optional<ParameterWrapper> frequency = getEpisodeFrequency(progression);
            if (frequency.isPresent()) {
                node.setEpisodeFrequency(frequency.get());
                // The first episode according to the risk (or the alternative rule), and the next ones according to the frequency (decision 3b of phase 5)
                node.setFirstEpisodeByRisk(CanonicalProgressionRisk.of(getKnowledge(), progression.getIndividualIRI()).recurrence());
            }
        }
        return node;
    }

    /**
     * Removes, with a warning, the annual costs or utilities that apply to a single episode of an acute manifestation: those of the acute
     * manifestation itself (see {@link #generateNode}) and those of an intervention whose target is an acute manifestation (see
     * {@link SimpleInterventionGenerator#generate(String)}).
     * @param model The model, which logs the warning once
     * @param owner A description of the item that defines the parameters, used in the warning (e.g., "The acute manifestation X").
     * @param parameters The cost or utility parameters, from which the annual ones are removed.
     */
    static void removeAnnualPayoffs(Model model, String owner, Collection<ParameterWrapper> parameters) {
        final List<ParameterWrapper> annual = parameters.stream().filter(param -> !appliesOneTime(param)).toList();
        if (!annual.isEmpty()) {
            model.warnOnce(log, owner + " defines annual costs or utilities (" + annual
                + "), which are ignored in decision trees: an acute manifestation is a single episode, so only one-time costs and utilities apply.");
            parameters.removeAll(annual);
        }
    }

    /**
     * Returns true if the parameter is a cost or utility that applies only once.
     * @param param The parameter.
     * @return true if the parameter is a cost or utility that applies only once.
     */
    private static boolean appliesOneTime(ParameterWrapper param) {
        if (param.getSpecificInformation() instanceof SpecificInformationForCost info) {
            return info.appliesOneTime();
        }
        if (param.getSpecificInformation() instanceof SpecificInformationForUtility info) {
            return info.appliesOneTime();
        }
        return false;
    }

}

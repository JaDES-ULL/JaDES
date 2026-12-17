package es.ull.simulation.hta.osdi.decisiontree;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.Named;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.TemporalConstraint;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWithEffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWithStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.ExpressionLanguageType;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ResourceUsageSKOSCategory;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;

/**
 * Destinations of branches in a decision tree, either a probability node or a payoff node.
 */
public class BranchDestinationNode implements Named, DecisionTreeNode {
    private final static OSDiLogger log = OSDiLogger.getLogger(BranchDestinationNode.class);
    /**
     * The name of this node. It is used as the label of the node in the decision tree.
     */
    private final String name;
    /**
     * The predecessor of this probability node, which is the component that leads to this node in the decision tree.
     */
    private DecisionTreeNode predecessor;
    /**
     * The probability used to select this node from its predecessor.
     * This parameter can be null if the node is used as a default branch.
     */
    private ParameterWrapper probability;
    /**
     * The list of cost parameters associated with this node, which is used to calculate the cost of the decision represented by this node.
     */
    private final ArrayList<ParameterWrapper> costParameters;
    /**
     * The list of disutility parameters associated with this node, which is used to calculate the disutility of the decision represented by this node.
     */
    private final Set<ParameterWrapper> disutilityParameters;
    /**
     * The list of lifetime reduction parameters associated with this node, which is used to calculate the lifetime associated with the decision represented by this node.
     */
    private final Set<EffectWrapper> effects;
    /**
     * The costs of the health technologies of the strategies of this node that apply according to a guideline (see {@link StrategyCosts}).
     */
    private final ArrayList<StrategyCosts.GuidelineCost> guidelineCosts;
    /**
     * The temporal constraint for this node, which defines the time period during which this node is valid. Such restrictions are used to 
     * properly compute the payoffs of the decision tree.
     */
    private TemporalConstraint temporalConstraint;
    /**
     * The parent tree model that this part belongs to.
     */
    protected final Model parentTreeModel;
    /**
     * The list of links in this probability node, where each branch is associated with a parameter that characterizes it and points to another probability node or payoff.
     */
    private final ArrayList<BranchDestinationNode> successors;
    /**
     * The default link of this probability node. The probability of the default successor is always "1 -" the sum of the probabilities of the rest of successors.
     */
    private BranchDestinationNode defaultSuccessor = null;

    /**
     * Creates a new ParameterizedDecisionTreeComponent.
     *
     * @param context The context for this node.
     * @param name The name of this node.
     * @throws MalformedSimulationModelException
     */
    public BranchDestinationNode(Model parentTreeModel, String name) {
        this.parentTreeModel = parentTreeModel;
        this.name = name;
        this.predecessor = null;
        this.probability = null;
        this.costParameters = new ArrayList<>();
        this.disutilityParameters = new TreeSet<>();
        this.effects = new TreeSet<>();
        this.guidelineCosts = new ArrayList<>();
        this.temporalConstraint = null; // Initialize temporal constraint as null
        this.successors = new ArrayList<>();
    }

    @Override
    public String name() {
        return name;
    }

    /**
     * Returns the predecessor of this node.
     * @return The predecessor of this node.
     */
    public DecisionTreeNode getPredecessor() {
        return predecessor;
    }

    public void setPredecessor(DecisionTreeNode predecessor) {
        this.predecessor = predecessor;
    }

    /**
     * Returns the probability used to select this node from its predecessor.
     * This parameter can be null if the node is used as a default branch.
     * @return The probability used to select this node, or null if it is a default branch.
     */
    public ParameterWrapper getProbability() {
        return probability;
    }

    public void setProbability(ParameterWrapper probability) {
        this.probability = probability;
    }

    /**
     * Returns the list of cost parameters associated with this branch destination component.
     * The cost associated with the decision represented by this component is calculated as the sum of these parameters.
     * @return The list of cost parameters for this branch destination component.
     */
    public ArrayList<ParameterWrapper> getCostParameters() {
        return costParameters;
    }

    /**
     * Returns the list of disutility parameters associated with this branch destination component.
     * The disutility associated with the decision represented by this component is calculated according to the disutility combination method defined for the model.
     * @return The list of disutility parameters for this branch destination component.
     */
    public Set<ParameterWrapper> getDisutilityParameters() {
        return disutilityParameters;
    }

    /**
     * Returns the list of effects associated with this branch destination component.
     * @return The list of effects for this branch destination component.
     */
    public Set<EffectWrapper> getEffects() {
        return effects;
    }

    /**
     * A period, relative to the start of the node of a health condition (owner), during which some payoffs apply (decision D4): from the sum of the
     * "from" times to the sum of the "to" times (or until the end of the owner, if there is no "to"). One-time payoffs apply at the start of the period.
     * @param owner The node of the health condition that applies the strategy
     * @param from The times (evaluation times of the previous outcomes) whose sum gives the start of the period, since the start of the owner
     * @param to The times whose sum gives the end of the period, since the start of the owner; empty if the period lasts until the end of the owner
     */
    public record PayoffWindow(BranchDestinationNode owner, List<ParameterWrapper> from, Optional<List<ParameterWrapper>> to) {}

    /** Expression of the synthetic parameters that mark a time that cannot be earlier than an age (see {@link #notBeforeAge(ParameterWrapper)}) */
    private static final String NOT_BEFORE_AGE = "NOT_BEFORE_AGE";
    /** The expression of the synthetic parameters that mark a time that cannot be earlier than the earliest of several ages (see {@link #notBeforeEarliestAge(List)}) */
    private static final String NOT_BEFORE_EARLIEST_AGE = "NOT_BEFORE_EARLIEST_AGE";

    /**
     * Returns a mark for a list of times of a {@link PayoffWindow} or a {@link Resolution}: the time accumulated so far cannot be earlier than the
     * time when the patient reaches an age, i.e., time = MAX(time, age - initial age of the population). It is used, e.g., for the failure of a
     * strategy when a health condition with an onset age appears (decision D5). The mark is a synthetic parameter that is not registered in the model.
     * @param age The age
     * @return The mark
     */
    public static ParameterWrapper notBeforeAge(ParameterWrapper age) {
        final ArrayList<ParameterWrapper> dependants = new ArrayList<>();
        dependants.add(age);
        return new ParameterWrapper.SyntheticBuilder(age.getModelWrapper(), "NotBefore_" + age.getShortName(),
            new ParameterWrapper.CalculatedParameterData(NOT_BEFORE_AGE, dependants, new ArrayList<>(), ExpressionLanguageType.EXCEL)).build();
    }

    /**
     * Creates a mark of a time that cannot be earlier than the earliest of several ages, i.e., time = MAX(time, MIN(ages) - initial age of the
     * population). It is used, e.g., for the clinical diagnosis of the disease, at the onset of the first manifestation that diagnoses it. The mark is
     * a synthetic parameter that is not registered in the model.
     * @param ages The ages
     * @return The mark
     */
    public static ParameterWrapper notBeforeEarliestAge(List<ParameterWrapper> ages) {
        final ArrayList<ParameterWrapper> dependants = new ArrayList<>(ages);
        return new ParameterWrapper.SyntheticBuilder(ages.get(0).getModelWrapper(), "NotBeforeEarliest_" + String.join("_", ages.stream().map(ParameterWrapper::getShortName).toList()),
            new ParameterWrapper.CalculatedParameterData(NOT_BEFORE_EARLIEST_AGE, dependants, new ArrayList<>(), ExpressionLanguageType.EXCEL)).build();
    }

    /**
     * Returns the ages of a mark created by {@link #notBeforeEarliestAge(List)}.
     * @param time A time of a list of times
     * @return The ages of the mark; empty if the time is not such a mark
     */
    public static List<ParameterWrapper> getNotBeforeEarliestAges(ParameterWrapper time) {
        if (time.isSynthetic() && time.getParameterNatureData() instanceof ParameterWrapper.CalculatedParameterData data && NOT_BEFORE_EARLIEST_AGE.equals(data.expression())) {
            return data.dependantParameters();
        }
        return List.of();
    }

    /**
     * Returns the age of a mark created by {@link #notBeforeAge(ParameterWrapper)}.
     * @param time A time of a list of times
     * @return The age of the mark; empty if the time is not a mark
     */
    public static Optional<ParameterWrapper> getNotBeforeAge(ParameterWrapper time) {
        if (time.isSynthetic() && time.getParameterNatureData() instanceof ParameterWrapper.CalculatedParameterData data && NOT_BEFORE_AGE.equals(data.expression())) {
            return Optional.of(data.dependantParameters().get(0));
        }
        return Optional.empty();
    }
    /**
     * A cost or utility that applies within a period (see {@link PayoffWindow}).
     * @param parameter The cost or utility
     * @param window The period
     */
    public record WindowedPayoff(ParameterWrapper parameter, PayoffWindow window) {}
    /**
     * The resolution of a health condition by an outcome of a strategy: the annual payoffs of the health condition (those of its node when the
     * outcomes were expanded) stop at the given time since the start of its node.
     * @param owner The node of the health condition
     * @param time The times whose sum gives the moment of the resolution, since the start of the owner
     * @param parameters The payoffs of the health condition that stop
     */
    public record Resolution(BranchDestinationNode owner, List<ParameterWrapper> time, Set<ParameterWrapper> parameters) {}

    /** The health condition represented by this node, if any */
    private Optional<HealthConditionWrapper> healthCondition = Optional.empty();
    /** The strategies with outcomes of the health condition of this node, whose outcomes are expanded below the leaves (see StrategyOutcomeExpander) */
    private final List<StrategyWrapper> outcomeStrategies = new ArrayList<>();
    /** The strategies without outcomes of the health condition of this node that have adverse events, which are expanded below the leaves (see StrategyOutcomeExpander) */
    private final List<StrategyWrapper> adverseEventStrategies = new ArrayList<>();
    /**
     * The rules of alternative strategies of the health condition of this node (hasStrategy): each patient receives one of their strategies, which
     * are expanded below the leaves as branches with their proportions (see StrategyOutcomeExpander)
     */
    private final List<NextStrategy> strategyChoices = new ArrayList<>();
    /** The costs of this node that apply according to a guideline, within the window of another node (the node of the health condition of the strategy) */
    private final List<WindowedGuidelineCost> windowedGuidelineCosts = new ArrayList<>();
    /**
     * The follow-up and treatment strategies of the health condition of this node that only apply once the disease is diagnosed (the disease and its
     * developments, when the patient has not been detected at the start, e.g., in the arm without screening of a newborn screening model). They are
     * applied below the leaves, from the clinical diagnosis (see ClinicalDiagnosisExpander)
     */
    private final List<StrategyWrapper> deferredStrategies = new ArrayList<>();
    /** The strategy that diagnoses the disease when the manifestation of this node appears (clinical diagnosis), if any (see ClinicalDiagnosisExpander) */
    private Optional<StrategyWrapper> clinicalDiagnosis = Optional.empty();
    /** The costs of this node that apply within a period */
    private final List<WindowedPayoff> windowedCosts = new ArrayList<>();
    /** The disutilities of this node that apply within a period */
    private final List<WindowedPayoff> windowedDisutilities = new ArrayList<>();
    /** The resolution of a health condition produced by this node, if any */
    private Optional<Resolution> resolution = Optional.empty();

    /**
     * A cost that applies according to a guideline (see {@link StrategyCosts.GuidelineCost}) within the time window of another node: e.g., the cost
     * of a strategy chosen from a rule of alternatives, whose branch is below the leaves, but which applies from the start of the node of its health
     * condition.
     * @param cost The cost
     * @param owner The node whose time window applies
     * @param from The times whose sum gives the start of the guideline since the start of the owner (empty for the start of the owner; it may
     * include marks such as {@link #notBeforeEarliestAge(List)})
     */
    public record WindowedGuidelineCost(StrategyCosts.GuidelineCost cost, BranchDestinationNode owner, List<ParameterWrapper> from) {
        public WindowedGuidelineCost(StrategyCosts.GuidelineCost cost, BranchDestinationNode owner) {
            this(cost, owner, List.of());
        }
    }

    public List<StrategyWrapper> getDeferredStrategies() {
        return deferredStrategies;
    }

    public Optional<StrategyWrapper> getClinicalDiagnosis() {
        return clinicalDiagnosis;
    }

    public void setClinicalDiagnosis(StrategyWrapper clinicalDiagnosis) {
        this.clinicalDiagnosis = Optional.of(clinicalDiagnosis);
    }

    public List<NextStrategy> getStrategyChoices() {
        return strategyChoices;
    }

    public List<WindowedGuidelineCost> getWindowedGuidelineCosts() {
        return windowedGuidelineCosts;
    }

    public Optional<HealthConditionWrapper> getHealthCondition() {
        return healthCondition;
    }

    public void setHealthCondition(HealthConditionWrapper healthCondition) {
        this.healthCondition = Optional.of(healthCondition);
    }

    public List<StrategyWrapper> getOutcomeStrategies() {
        return outcomeStrategies;
    }

    /** The frequency of the episodes of the acute manifestation represented by this node (hasFrequency), if it is used (see {@link #getEpisodeFrequency()}) */
    private Optional<ParameterWrapper> episodeFrequency = Optional.empty();

    /**
     * Returns the frequency of the episodes (per year) of the acute manifestation represented by this node, if any. The frequency does not change the
     * structure of the tree: each one-time payoff whose owner is this node (those of the acute manifestation, of its strategies, and of their outcomes
     * and adverse events) is multiplied by the expected number of episodes, i.e., it becomes an annual payoff of frequency * payoff within the time
     * window of the node (see {@link es.ull.simulation.hta.osdi.decisiontree.excelport.PayoffWrapper}).
     * @return The frequency of the episodes of the acute manifestation represented by this node, if any
     */
    public Optional<ParameterWrapper> getEpisodeFrequency() {
        return episodeFrequency;
    }

    public void setEpisodeFrequency(ParameterWrapper episodeFrequency) {
        this.episodeFrequency = Optional.of(episodeFrequency);
    }

    /**
     * The rate of a death transition (phase 7.5c of docs/archive/osdi-1.4-transitions-plan.md): its risk, a rate, or a probability over a reference period
     * @param risk The risk of the death transition (possibly modified by its risk modifiers)
     * @param period The reference period, if the risk is a probability
     */
    public record DeathRate(ParameterWrapper risk, Optional<ParameterWrapper> period) {
    }

    /** The death transitions that apply below this node (see {@link #getDeathRates()}) */
    private final List<DeathRate> deathRates = new ArrayList<>();

    /**
     * Returns the death transitions whose conditions hold in the branch of this node, which is a leaf of the sub-tree of the disease. Each one adds
     * its constant rate to the mortality of the leaf (option F of phase 7): the life expectancy of the leaf becomes LE / (IMR + sum(rate) * LE)
     * (see {@link es.ull.simulation.hta.osdi.decisiontree.excelport.PayoffWrapper}).
     * @return The death transitions that apply below this node
     */
    public List<DeathRate> getDeathRates() {
        return deathRates;
    }

    /** The health conditions that end when the progression of this node appears (see {@link #getEndedHealthConditions()}) */
    private final Set<IRI> endedHealthConditions = new TreeSet<>();

    /**
     * Returns the health conditions that end when the progression of this node appears: the origin of the pathway towards it and the elements
     * that the pathway ends (phase 7 of docs/archive/osdi-1.4-transitions-plan.md). The leaf represents the final state (option C1): the payoffs and
     * effects of the nodes of the ended health conditions along the path do not apply below this node.
     * @return The health conditions that end when the progression of this node appears
     */
    public Set<IRI> getEndedHealthConditions() {
        return endedHealthConditions;
    }

    /** True if the first episode of the acute manifestation represented by this node happens according to its risk, and the next ones according to its frequency */
    private boolean firstEpisodeByRisk = false;

    /**
     * Returns true if the first episode of the acute manifestation represented by this node happens according to its risk, and the next ones
     * according to its frequency (decision 3b of phase 5 of docs/archive/osdi-1.4-transitions-plan.md). The tree does not know when the first episode
     * happens, so it assumes that it happens in the middle of the time window of the node: the expected number of episodes is 1 + f * W / 2,
     * with W the duration of the window (option E2 of phase 7).
     * @return true if the first episode happens according to the risk of the acute manifestation, and the next ones according to its frequency
     */
    public boolean isFirstEpisodeByRisk() {
        return firstEpisodeByRisk;
    }

    public void setFirstEpisodeByRisk(boolean firstEpisodeByRisk) {
        this.firstEpisodeByRisk = firstEpisodeByRisk;
    }

    /**
     * Returns the strategies without outcomes of the health condition of this node that have adverse events. Their payoffs are added to this node,
     * and their adverse events are expanded below the leaves (see StrategyOutcomeExpander). The adverse events of the strategies with outcomes are
     * expanded together with their outcomes.
     * @return The strategies without outcomes of the health condition of this node that have adverse events
     */
    public List<StrategyWrapper> getAdverseEventStrategies() {
        return adverseEventStrategies;
    }

    public List<WindowedPayoff> getWindowedCosts() {
        return windowedCosts;
    }

    public List<WindowedPayoff> getWindowedDisutilities() {
        return windowedDisutilities;
    }

    public Optional<Resolution> getResolution() {
        return resolution;
    }

    public void setResolution(Resolution resolution) {
        this.resolution = Optional.of(resolution);
    }

    /** The moment of the instant death represented by this node, if it does not happen at the start of the model (see {@link #getDeathTime()}) */
    private Optional<PayoffWindow> deathTime = Optional.empty();

    /**
     * Returns the moment of the instant death represented by this node, if it does not happen at the start of the model: the start of the period
     * (the start of the node of its owner plus the "from" times). It is used for the death caused by an adverse event of a strategy, which happens
     * at the start of the strategy (phase 16 of docs/archive/osdi-1.3-design.md). Without it, the death happens at the start of the model.
     * @return The moment of the instant death represented by this node, if any
     */
    public Optional<PayoffWindow> getDeathTime() {
        return deathTime;
    }

    public void setDeathTime(PayoffWindow deathTime) {
        this.deathTime = Optional.of(deathTime);
    }

    /** True if this node represents an instant death that does not come from an instant death effect (see {@link #isInstantDeath()}) */
    private boolean instantDeath = false;

    /**
     * Returns true if this node represents an instant death that does not come from an instant death effect: the death of a death transition with a
     * lifetime probability within a window of ages, which happens at the start of the window (see {@link #getDeathTime()}).
     * @return true if this node represents such an instant death
     */
    public boolean isInstantDeath() {
        return instantDeath;
    }

    public void setInstantDeath(boolean instantDeath) {
        this.instantDeath = instantDeath;
    }

    /** The instant deaths at the onset of the clinical progression represented by this node (see {@link #getOnsetDeathEffects()}) */
    private final List<EffectWrapper> onsetDeathEffects = new ArrayList<>();

    /**
     * Returns the instant deaths (InstantDeathEffect) of the clinical progression represented by this node. They are not effects of the node: each
     * one becomes a branch of death below the leaves where the node is active, with the probability of its magnitude, at the onset of the
     * progression (see ProgressionDeathExpander, phase 16 of docs/archive/osdi-1.3-design.md).
     * @return The instant deaths at the onset of the clinical progression represented by this node
     */
    public List<EffectWrapper> getOnsetDeathEffects() {
        return onsetDeathEffects;
    }

    /**
     * Adds the effects of a clinical progression to this node, except its instant deaths, which are kept apart (see {@link #getOnsetDeathEffects()}).
     * @param progression The clinical progression represented by this node
     */
    public void updateEffectsOfProgression(IModelItemWithEffectWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        for (EffectWrapper effect : progression.getEffects()) {
            if (EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType())) {
                onsetDeathEffects.add(effect);
            }
            else {
                addEffect(effect);
            }
            final Optional<ParameterWrapper> effectCost = effect.getCost();
            if (effectCost.isPresent()) {
                addCostParameter(effectCost.get());
            }
        }
    }

    /**
     * Returns the costs of the health technologies of the strategies of this node that apply according to a guideline.
     * @return The costs that apply according to a guideline.
     */
    public List<StrategyCosts.GuidelineCost> getGuidelineCosts() {
        return guidelineCosts;
    }

    /**
     * Adds costs that apply according to a guideline to this node.
     * @param guidelineCosts The costs to add.
     */
    public void addGuidelineCosts(Collection<StrategyCosts.GuidelineCost> guidelineCosts) {
        this.guidelineCosts.addAll(guidelineCosts);
    }

    /**
     * Adds a list of cost parameters to this branch destination component.
     * These parameters are used to calculate the cost associated with the decision represented by this component.
     * The final cost is calculated as the sum of the cost parameters.
     * @param costParameters The list of cost parameters to add.
     */
    public void addCostParameters(Collection<ParameterWrapper> costParameters) {
        this.costParameters.addAll(costParameters);
    }

    /**
     * Adds a list of disutility parameters to this branch destination component.
     * These parameters are used to calculate the disutility associated with the decision represented by this component.
     * The final disutility is calculated according to the disutility combination method defined for the model.
     * @param disutilityParameters The list of disutility parameters to add.
     */
    public void addDisutilityParameters(Collection<ParameterWrapper> disutilityParameters) {
        this.disutilityParameters.addAll(disutilityParameters);
    }

    /**
     * Adds a list of effects to this branch destination component.
     * @param effects The list of effects to add.
     */
    public void addEffects(Collection<EffectWrapper> effects) {
        this.effects.addAll(effects);
    }

    /**
     * Adds a cost parameter for this branch destination component.
     * This parameter is used to calculate the cost associated with the decision represented by this component. 
     * The final cost is calculated as the sum of the cost parameters.
     * @param costParameter The cost parameter to set.
     */
    void addCostParameter(ParameterWrapper costParameter) {
        this.costParameters.add(costParameter);
    }

    /**
     * Adds a disutility parameter for this branch destination component.
     * This parameter is used to calculate the disutility associated with the decision represented by this component.
     * The final disutility is calculated according to the disutility combination method defined for the model.
     * @param disutilityParameter The disutility parameter to set.
     */
    void addDisutilityParameter(ParameterWrapper disutilityParameter) {
        this.disutilityParameters.add(disutilityParameter);
    }

    /**
     * Adds an effect for this branch destination component.
     * @param effect The effect to set.
     */ 
    void addEffect(EffectWrapper effect) {
        this.effects.add(effect);
    }

    /**
     * Sets the temporal constraint for this node.
     * This constraint defines the time period during which this node is valid.
     * @param temporalConstraint The temporal constraint to set.
     */
    public void setTemporalConstraint(TemporalConstraint temporalConstraint) {
        this.temporalConstraint = temporalConstraint;
    }
    
    /** Returns the temporal constraint for this node. 
     * This constraint defines the time period during which this node is valid.
     */
    public TemporalConstraint getTemporalConstraint() {
        return temporalConstraint;
    }

    @Override
    public void addSuccessor(BranchDestinationNode successor) throws MalformedSimulationModelException {
        if (successor == null) {
            throw new IllegalArgumentException("Successor cannot be null");
        }
        // If the successor did not specify a probability, it is considered a default branch.
        if (successor.getProbability() == null) {
            if (this.defaultSuccessor != null) {
                throw new MalformedSimulationModelException("A default successor already exists for this probability node");
            }
            this.defaultSuccessor = successor;
        }
        else
            successors.add(successor);
    }

    @Override
    public ArrayList<BranchDestinationNode> getSuccessors() {
        return successors;
    }

    /**
     * Returns the default link of this probability node.
     * @return The default link, or null if no default branch has been set.
     */
    public BranchDestinationNode getDefaultSuccessor() {
        return defaultSuccessor;
    }

    /**
     * Returns true if this node is a payoff, i.e., it has no successors
     * @return True if this node is a payoff, i.e., it has no successors
     */
    public boolean isPayoff() {
        return successors.isEmpty() && (defaultSuccessor == null);
    }

    /**
     * Adds the costs of an element of the model, including those of its own strategies (see {@link #updateCosts(IModelItemWithStrategyWrapper, Set, Set, boolean)}).
     * @param osdiElement The element of the model
     * @param categories The categories of the costs and strategies to include
     * @param includeUncategorized If true, the own costs without category are also included
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If the strategies use features not supported by decision trees
     */
    public void updateCosts(IModelItemWithStrategyWrapper osdiElement, Set<ResourceUsageSKOSCategory> categories, boolean includeUncategorized) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        updateCosts(osdiElement, osdiElement.getStrategies(), categories, includeUncategorized);
    }

    /**
     * Adds the costs of an element of the model: its own costs of the given categories (and, optionally, those without category), plus the costs of
     * the given strategies of such categories (see {@link StrategyCosts}). Both are added: a modeler may define an overall estimated cost for an
     * element and a detailed cost through its strategies, and include in each model the one that suits it, since only the items included in the
     * model are read.
     * @param osdiElement The element of the model
     * @param strategies The strategies of the element in the current arm of the tree (they may have been replaced by an intervention)
     * @param categories The categories of the costs and strategies to include
     * @param includeUncategorized If true, the own costs without category are also included
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If the strategies use features not supported by decision trees
     */
    public void updateCosts(IModelItemWithStrategyWrapper osdiElement, Set<StrategyWrapper> strategies, Set<ResourceUsageSKOSCategory> categories, boolean includeUncategorized) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        updateCosts(osdiElement, strategies, categories, true, includeUncategorized);
    }

    /**
     * Adds the costs of the strategies of an element of the model of the given categories, but not its own costs (e.g., those of a screening
     * intervention, which are classified apart; see {@link es.ull.simulation.hta.osdi.ontology.ScreeningInterventionCosts})
     * @param osdiElement The element of the model
     * @param categories The categories of the strategies to include
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If the strategies use features not supported by decision trees
     */
    public void updateStrategyCosts(IModelItemWithStrategyWrapper osdiElement, Set<ResourceUsageSKOSCategory> categories) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        updateCosts(osdiElement, osdiElement.getStrategies(), categories, false, false);
    }

    private void updateCosts(IModelItemWithStrategyWrapper osdiElement, Set<StrategyWrapper> strategies, Set<ResourceUsageSKOSCategory> categories, boolean includeOwnCosts,
            boolean includeUncategorized) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<ParameterWrapper> costParameters = new TreeSet<>();
        final Set<StrategyWrapper> selectedStrategies = new TreeSet<>();
        for (ResourceUsageSKOSCategory category : categories) {
            if (includeOwnCosts) {
                costParameters.addAll(osdiElement.getOSDiWrapper().<ParameterWrapper>filterModelItemsWithSKOSCategory(osdiElement.getCosts(), category));
            }
            selectedStrategies.addAll(osdiElement.getOSDiWrapper().<StrategyWrapper>filterModelItemsWithSKOSCategory(strategies, category));
        }
        if (includeOwnCosts && includeUncategorized) {
            costParameters.addAll(osdiElement.getOSDiWrapper().filterModelItemsWithoutAnySKOSCategory(osdiElement.getCosts()));
        }
        addCostParameters(costParameters);
        for (StrategyWrapper strategy : selectedStrategies) {
            // The payoffs of a strategy with outcomes depend on its outcomes: they are added when the outcomes are expanded (see StrategyOutcomeExpander)
            if (strategy.hasOutcomes()) {
                if (!outcomeStrategies.contains(strategy)) {
                    outcomeStrategies.add(strategy);
                }
                continue;
            }
            final ArrayList<ParameterWrapper> strategyCosts = new ArrayList<>();
            StrategyCosts.collect(strategy, strategyCosts, guidelineCosts);
            addCostParameters(strategyCosts);
            // The adverse events of the strategy are expanded below the leaves (decision D8)
            if (strategy.hasAdverseEvents() && !adverseEventStrategies.contains(strategy)) {
                adverseEventStrategies.add(strategy);
            }
        }
    }

    /**
     * Adds the utilities of an element of the model, including those of its own strategies (see {@link #updateUtility(IModelItemWithStrategyWrapper, Set, Set)}).
     * @param osdiElement The element of the model
     * @param categories The categories of the strategies to include
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    public void updateUtility(IModelItemWithStrategyWrapper osdiElement, Set<ResourceUsageSKOSCategory> categories) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        updateUtility(osdiElement, osdiElement.getStrategies(), categories);
    }

    /**
     * Adds the utilities of an element of the model: its own utilities (which do not use categories), plus the utilities of the given strategies
     * of the given categories. Both are added, as the costs (see {@link #updateCosts(IModelItemWithStrategyWrapper, Set, Set, boolean)}).
     * @param osdiElement The element of the model
     * @param strategies The strategies of the element in the current arm of the tree (they may have been replaced by an intervention)
     * @param categories The categories of the strategies to include
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    public void updateUtility(IModelItemWithStrategyWrapper osdiElement, Set<StrategyWrapper> strategies, Set<ResourceUsageSKOSCategory> categories) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (osdiElement.getUtilities() != null) {
            addDisutilityParameters(osdiElement.getUtilities());
        }
        final Set<StrategyWrapper> selectedStrategies = new TreeSet<>();
        for (ResourceUsageSKOSCategory category : categories) {
            selectedStrategies.addAll(osdiElement.getOSDiWrapper().<StrategyWrapper>filterModelItemsWithSKOSCategory(strategies, category));
        }
        for (StrategyWrapper strategy : selectedStrategies) {
            // The utilities of a strategy with outcomes are added when the outcomes are expanded (see StrategyOutcomeExpander)
            if (!strategy.hasOutcomes()) {
                addDisutilityParameters(strategy.getUtilities());
            }
        }
    }

    public void updateEffects(IModelItemWithEffectWrapper osdiElement) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<EffectWrapper> effectWrappers = osdiElement.getEffects();
        addEffects(effectWrappers);
        // Effects may also define cost parameters
        for (EffectWrapper effectWrapper : effectWrappers) {
            final Optional<ParameterWrapper> effectCost = effectWrapper.getCost();
            if (effectCost.isPresent()) {
                addCostParameter(effectCost.get());
            }
        }
    }

    public void updateEffects(IModelItemWithEffectWrapper osdiElement, EffectType effectType) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<EffectWrapper> effectWrappers = osdiElement.getEffects();
        // Effects may also define cost parameters
        for (EffectWrapper effectWrapper : effectWrappers) {
            if (effectWrapper.getEffectType().equals(effectType)) {
                addEffect(effectWrapper);
                final Optional<ParameterWrapper> effectCost = effectWrapper.getCost();
                if (effectCost.isPresent()) {
                    addCostParameter(effectCost.get());
                }
            }
        }
    }
}

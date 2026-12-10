package es.ull.simulation.hta.osdi.decisiontree.excelport;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;
import java.util.TreeSet;

import org.apache.poi.ss.util.CellReference;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.PayoffWindow;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.Resolution;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.WindowedPayoff;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.TemporalConstraint;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForCost;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.outcomes.CombinationMethod;
import es.ull.simulation.hta.outcomes.CostCombinationMethod;
import es.ull.simulation.hta.outcomes.DisutilityCombinationMethod;
import es.ull.simulation.hta.outcomes.LifeExpectancyReductionCombinationMethod;
import es.ull.simulation.hta.outcomes.MortalityRateCombinationMethod;
import es.ull.simulation.utils.ExcelFormulaLibrary;

/**
 * Wrapper class for HTA payoffs in Excel.
 * This class is responsible for managing the various parameters and their associated Excel representations
 * for the payoffs in a Health Technology Assessment (HTA) context.
 * <p>
 * The wrapper accumulates the payoffs of every node along a path of the tree. A parameter that is shared by several nodes
 * of the same path is kept once per node, together with the temporal constraint of that node. How these payoffs are combined 
 * is decided when the formulas are built, according to the combination methods defined in the experiment 
 * ({@link CostCombinationMethod}, {@link DisutilityCombinationMethod}, {@link LifeExpectancyReductionCombinationMethod} and 
 * {@link MortalityRateCombinationMethod}). One-time costs and disutilities are always added, once per node.
 * </p>
 */
public class PayoffWrapper {
    /**
     * Logger for the PayoffWrapper class.
     */
    private final static OSDiLogger log = OSDiLogger.getLogger(PayoffWrapper.class);
    /**
     * A cost or utility parameter contributed by a node of the tree, together with the temporal constraint of such node.
     * @param parameter The parameter
     * @param constraint The temporal constraint of the node that contributed the parameter (may be null)
     */
    private record ParameterEntry(ParameterWrapper parameter, TemporalConstraint constraint, BranchDestinationNode owner, PayoffWindow window) {}
    /**
     * A cost that applies according to a guideline, contributed by a node of the tree, together with the temporal constraint of such node.
     * @param cost The cost that applies according to a guideline
     * @param constraint The temporal constraint of the node that contributed the cost (may be null)
     */
    private record GuidelineEntry(GuidelineCost cost, TemporalConstraint constraint, List<ParameterWrapper> from) {
        GuidelineEntry(GuidelineCost cost, TemporalConstraint constraint) {
            this(cost, constraint, List.of());
        }
    }
    /**
     * Hours per year, used to translate the period of a guideline (in hours) into years.
     */
    private static final String HOURS_PER_YEAR = "8760";
    /**
     * The costs that apply according to a guideline, contributed by the nodes along the path, in order of appearance.
     */
    private final ArrayList<GuidelineEntry> guidelineEntries;
    /**
     * The resolutions of health conditions produced by the outcomes of strategies along the path (decision D4).
     */
    private final ArrayList<Resolution> resolutions;
    /**
     * The moments of the instant deaths along the path that do not happen at the start of the model (see {@link BranchDestinationNode#getDeathTime()}).
     */
    private final ArrayList<PayoffWindow> deathTimes;
    /**
     * The number of nodes along the path that represent an instant death that does not come from an instant death effect (see
     * {@link BranchDestinationNode#isInstantDeath()}).
     */
    private int instantDeathNodes;
    /**
     * The list of probabilities associated with this node, which is used to calculate the expected value of the decision represented by this node.
     */
    private final ArrayList<CellReference> probabilities;
    /**
     * The cost parameters contributed by the nodes along the path, in order of appearance.
     */
    private final ArrayList<ParameterEntry> costEntries;
    /**
     * The disutility parameters contributed by the nodes along the path, in order of appearance.
     */
    private final ArrayList<ParameterEntry> disutilityEntries;
    /**
     * The distinct effects associated with the nodes along the path. Used to modify parameters and probabilities.
     */
    private final Set<EffectWrapper> effects;
    /**
     * The effects contributed by the nodes along the path, in order of appearance and including repetitions. Used to compute the 
     * outcomes (life expectancy) according to the combination methods.
     */
    private final ArrayList<EffectWrapper> effectEntries;
    /**
     * The node that contributed each entry of {@link #effectEntries}, or null if it was not contributed by a node of the tree.
     */
    private final ArrayList<BranchDestinationNode> effectOwners;
    /**
     * The death transitions that apply along the path (see {@link BranchDestinationNode#getDeathRates()}).
     */
    private final ArrayList<BranchDestinationNode.DeathRate> deathRates;
    /**
     * The OSDi wrapper associated with this payoff wrapper.
     */
    private final OSDiWrapper wrap;
    /**
     * The name of the parameter that defines the initial age of the population (or a constant). Used to translate the onset and end ages of the
     * progressions into times since the start of the model.
     */
    private final String populationAgeName;

    /**
     * Constructor for the wrapper of the payoff for an HTA model in Excel.
     * This constructor initializes the context and the lists of costs, disutilities and lifetime reductions, if the intervention defines them.
     * @param wrap The OSDi wrapper associated with this payoff wrapper.
     * @param populationAgeName The name of the parameter that defines the initial age of the population, or a constant ("0") if the population
     * does not define it.
     */
    public PayoffWrapper(OSDiWrapper wrap, String populationAgeName) {
        this.wrap = wrap;
        this.populationAgeName = populationAgeName;
        this.probabilities = new ArrayList<>();
        this.costEntries = new ArrayList<>();
        this.guidelineEntries = new ArrayList<>();
        this.resolutions = new ArrayList<>();
        this.deathTimes = new ArrayList<>();
        this.instantDeathNodes = 0;
        this.disutilityEntries = new ArrayList<>();
        this.effects = new TreeSet<>();
        this.effectEntries = new ArrayList<>();
        this.effectOwners = new ArrayList<>();
        this.deathRates = new ArrayList<>();
    }

    /**
     * Copy constructor for the HTAExcelPayoffWrapper class.
     * @param original The original HTAExcelPayoffWrapper to copy.
     */
    public PayoffWrapper(PayoffWrapper original) {
        this.wrap = original.wrap;
        this.populationAgeName = original.populationAgeName;
        this.probabilities = new ArrayList<>(original.probabilities);
        this.costEntries = new ArrayList<>(original.costEntries);
        this.guidelineEntries = new ArrayList<>(original.guidelineEntries);
        this.resolutions = new ArrayList<>(original.resolutions);
        this.deathTimes = new ArrayList<>(original.deathTimes);
        this.instantDeathNodes = original.instantDeathNodes;
        this.disutilityEntries = new ArrayList<>(original.disutilityEntries);
        this.effects = new TreeSet<>(original.effects);
        this.effectEntries = new ArrayList<>(original.effectEntries);
        this.effectOwners = new ArrayList<>(original.effectOwners);
        this.deathRates = new ArrayList<>(original.deathRates);
    }

    /**
     * Gets the list of probabilities associated with this node, used to compute the probability of the decision represented by this node.
     * @return The list of probabilities.
     */
    public ArrayList<CellReference> getProbabilities() {
        return probabilities;
    }

    /**
     * Gets the cost parameters contributed by the nodes along the path, including repetitions.
     * @return The list of cost parameters.
     */
    public List<ParameterWrapper> getCostParameters() {
        return costEntries.stream().map(entry -> entry.parameter()).toList();
    }

    /**
     * Gets the distinct disutility parameters contributed by the nodes along the path.
     * @return The set of disutility parameters.
     */
    public Set<ParameterWrapper> getDisutilityParameters() {
        final Set<ParameterWrapper> result = new TreeSet<>();
        for (ParameterEntry entry : disutilityEntries) {
            result.add(entry.parameter());
        }
        return result;
    }

    /**
     * Gets the distinct effects associated with the nodes along the path, which are used to modify parameters and probabilities.
     * @return The set of effects.
     */
    public Set<EffectWrapper> getEffects() {
        return effects;
    }

    /**
     * Adds a probability cell reference to this wrapper.
     * @param probability The probability cell reference to add.
     */
    public void addProbability(CellReference probability) {
        this.probabilities.add(probability);
    }

    /**
     * Adds a cost parameter with no temporal constraint to this wrapper.
     * @param parameter The cost parameter to add.
     */
    public void addCostParameter(ParameterWrapper parameter) {
        this.costEntries.add(new ParameterEntry(parameter, null, null, null));
    }

    /**
     * Adds a disutility parameter with no temporal constraint to this wrapper.
     * @param parameter The disutility parameter to add.
     */
    public void addDisutilityParameter(ParameterWrapper parameter) {
        this.disutilityEntries.add(new ParameterEntry(parameter, null, null, null));
    }

    /**
     * Adds an effect to this wrapper.
     * @param effect The effect to add.
     */
    public void addEffect(EffectWrapper effect) {
        addEffect(effect, null);
    }

    /**
     * Adds an effect contributed by a node of the tree to this wrapper.
     * @param effect The effect to add.
     * @param owner The node that contributes the effect, or null.
     */
    private void addEffect(EffectWrapper effect, BranchDestinationNode owner) {
        this.effects.add(effect);
        this.effectEntries.add(effect);
        this.effectOwners.add(owner);
    }

    /**
     * Removes the payoffs and effects contributed by the nodes of some health conditions along the path, which have ended (see
     * {@link BranchDestinationNode#getEndedHealthConditions()}): the leaf represents the final state (option C1 of phase 7).
     * @param ended The health conditions that have ended.
     */
    private void removeEndedHealthConditions(Set<IRI> ended) {
        if (ended.isEmpty()) {
            return;
        }
        final java.util.function.Predicate<BranchDestinationNode> isEnded = owner -> owner != null && owner.getHealthCondition().isPresent()
            && ended.contains(owner.getHealthCondition().get().getIndividualIRI());
        costEntries.removeIf(entry -> isEnded.test(entry.owner()));
        disutilityEntries.removeIf(entry -> isEnded.test(entry.owner()));
        for (int i = effectEntries.size() - 1; i >= 0; i--) {
            if (isEnded.test(effectOwners.get(i))) {
                effectEntries.remove(i);
                effectOwners.remove(i);
            }
        }
        effects.clear();
        effects.addAll(effectEntries);
    }

    /**
     * Adds a list of probabilities to this wrapper.
     * @param probabilities The list of probability cell references to add.
     */
    public void addProbabilities(Collection<CellReference> probabilities) {
        this.probabilities.addAll(probabilities);
    }

    /**
     * Adds a list of effects to this wrapper.
     * @param effects The list of effects to add.
     */
    public void addEffects(Collection<EffectWrapper> effects) {
        for (EffectWrapper effect : effects) {
            addEffect(effect);
        }
    }

    /**
     * Updates this wrapper with the parameters and constraints from a decision tree node.
     * @param node The decision tree node to update from.
     */
    public void updateWithTreeNode(BranchDestinationNode node) {
        removeEndedHealthConditions(node.getEndedHealthConditions());
        deathRates.addAll(node.getDeathRates());
        final TemporalConstraint constraint = node.getTemporalConstraint();
        // Add cost parameters from the node
        for (ParameterWrapper param : node.getCostParameters()) {
            this.costEntries.add(new ParameterEntry(param, constraint, node, null));
        }
        // Add the costs and disutilities that apply within a period (strategies with outcomes), relative to the node of their health condition
        for (WindowedPayoff payoff : node.getWindowedCosts()) {
            this.costEntries.add(new ParameterEntry(payoff.parameter(), payoff.window().owner().getTemporalConstraint(), payoff.window().owner(), payoff.window()));
        }
        for (WindowedPayoff payoff : node.getWindowedDisutilities()) {
            this.disutilityEntries.add(new ParameterEntry(payoff.parameter(), payoff.window().owner().getTemporalConstraint(), payoff.window().owner(), payoff.window()));
        }
        node.getResolution().ifPresent(resolutions::add);
        node.getDeathTime().ifPresent(deathTimes::add);
        if (node.isInstantDeath()) {
            instantDeathNodes++;
        }
        // Add the costs that apply according to a guideline
        for (GuidelineCost cost : node.getGuidelineCosts()) {
            this.guidelineEntries.add(new GuidelineEntry(cost, constraint));
        }
        for (BranchDestinationNode.WindowedGuidelineCost cost : node.getWindowedGuidelineCosts()) {
            this.guidelineEntries.add(new GuidelineEntry(cost.cost(), cost.owner().getTemporalConstraint(), cost.from()));
        }
        // Add disutility parameters from the node
        for (ParameterWrapper param : node.getDisutilityParameters()) {
            this.disutilityEntries.add(new ParameterEntry(param, constraint, node, null));
        }
        // Add effects (e.g. lifetime reductions) from the node
        for (EffectWrapper effect : node.getEffects()) {
            addEffect(effect, node);
        }
    }

    /**
     * Selects the entries that must be included in a formula. One-time entries are always included. Annual entries are included once 
     * per node, unless the combination method counts shared items once; in such case, only the first entry for each parameter is included.
     * @param entries The entries to select from.
     * @param method The combination method.
     * @param payoffName A name for the payoff (used in error messages).
     * @return The selected entries.
     * @throws UnsupportedOSDiFeatureException If a parameter that must be counted once is shared by nodes with different temporal constraints.
     */
    private List<ParameterEntry> selectEntries(List<ParameterEntry> entries, CombinationMethod method, String payoffName) throws UnsupportedOSDiFeatureException {
        final ArrayList<ParameterEntry> selected = new ArrayList<>();
        final Map<String, ParameterEntry> firstEntries = new HashMap<>();
        for (ParameterEntry entry : entries) {
            if (method.countsSharedItemsOnce() && !appliesOneTime(entry.parameter())) {
                final String key = entry.parameter().getIndividualIRI().toString();
                final ParameterEntry first = firstEntries.get(key);
                if (first != null) {
                    if (!sameConstraint(first.constraint(), entry.constraint())) {
                        throw new UnsupportedOSDiFeatureException("The " + payoffName + " parameter " + entry.parameter().getShortName() 
                            + " is shared by several items with different temporal constraints, and the experiment combines it with " + method 
                            + ". Combining shared " + payoffName + " parameters with different onset or end times is not supported. Use a different parameter for each item or a non-distinct combination method.");
                    }
                    log.debug("The " + payoffName + " parameter " + entry.parameter().getShortName() + " is shared by several items in the same path. It is considered only once (" + method + ").");
                    continue;
                }
                firstEntries.put(key, entry);
            }
            selected.add(entry);
        }
        return selected;
    }

    /**
     * Selects the costs that apply according to a guideline that must be included in the cost formula. All of them are included, unless the
     * combination method counts shared items once; in such case, a cost shared by several nodes (same cost parameter and guideline) is included once.
     * @param method The combination method of the costs.
     * @return The selected entries.
     * @throws UnsupportedOSDiFeatureException If a cost that must be counted once is shared by nodes with different temporal constraints.
     */
    private List<GuidelineEntry> selectGuidelineEntries(CombinationMethod method) throws UnsupportedOSDiFeatureException {
        if (!method.countsSharedItemsOnce()) {
            return guidelineEntries;
        }
        final ArrayList<GuidelineEntry> selected = new ArrayList<>();
        final Map<String, GuidelineEntry> firstEntries = new HashMap<>();
        for (GuidelineEntry entry : guidelineEntries) {
            final GuidelineEntry first = firstEntries.putIfAbsent(entry.cost().key(), entry);
            if (first != null) {
                if (!sameConstraint(first.constraint(), entry.constraint())) {
                    throw new UnsupportedOSDiFeatureException("The cost " + entry.cost().unitCost().getShortName() + " of the guideline " + entry.cost().guidelineName()
                        + " is shared by several items with different temporal constraints, and the experiment combines it with " + method
                        + ". Combining shared costs with different onset or end times is not supported.");
                }
                continue;
            }
            selected.add(entry);
        }
        return selected;
    }

    /**
     * The time interval of a guideline (see {@link GuidelineCost}), as text formulas, in years since the start of the simulation.
     * @param start The start of the guideline (its first application)
     * @param end The end of the guideline, i.e., when the next sub-guideline of a sequence starts; never before the start
     * @param limits The formulas that the start must not exceed for the guideline to apply at all: the end of the node, and the maximum age (excluded)
     * @param rate The number of applications per year, if the guideline has a frequency
     */
    private record GuidelineSpan(String start, String end, List<String> limits, Optional<String> rate) {}

    /**
     * Returns the time interval of a guideline. A guideline starts at the start of the node that contributed it (MAX(0, Onset - Age0), or 0 if the
     * node has no onset age) or, if it follows another sub-guideline in a sequential composite guideline, at the end of the previous one; plus its
     * start offset; and not before its minimum application age, MAX(start, MinAge - Age0). It ends at the earliest of the end of the node
     * (MIN(LY, End - Age0), or LY if the node has no end age), its maximum application age (MaxAge - Age0, excluded), start + duration and
     * start + count / r. A guideline without frequency ends at its start.
     * @param cost The cost of the guideline
     * @param nodeStart The start of the node
     * @param nodeEnd The end of the node
     * @return The time interval of the guideline
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    private GuidelineSpan getGuidelineSpan(GuidelineCost cost, String nodeStart, String nodeEnd) throws MalformedOSDiModelException {
        final String base = cost.previous().isPresent() ? getGuidelineSpan(cost.previous().get(), nodeStart, nodeEnd).end() : nodeStart;
        String start = cost.startOffset().isPresent() ? "(" + base + " + " + getParameterTextFormula(cost.startOffset().get()) + ")" : base;
        if (cost.minAge().isPresent()) {
            start = ExcelFormulaLibrary.MAX.getFormula(start + ", " + getParameterTextFormula(cost.minAge().get()) + " - " + populationAgeName);
        }
        final ArrayList<String> limits = new ArrayList<>();
        limits.add(nodeEnd);
        if (cost.maxAge().isPresent()) {
            limits.add("(" + getParameterTextFormula(cost.maxAge().get()) + " - " + populationAgeName + ")");
        }
        if (cost.frequency().isEmpty()) {
            return new GuidelineSpan(start, start, limits, Optional.empty());
        }
        final String frequency = getParameterTextFormula(cost.frequency().get());
        final String rate = cost.period().isPresent() ? "(" + frequency + " * " + HOURS_PER_YEAR + " / " + getParameterTextFormula(cost.period().get()) + ")" : frequency;
        final ArrayList<String> ends = new ArrayList<>(limits);
        if (cost.duration().isPresent()) {
            ends.add(start + " + " + getParameterTextFormula(cost.duration().get()));
        }
        if (cost.count().isPresent()) {
            ends.add(start + " + " + getParameterTextFormula(cost.count().get()) + " / " + rate);
        }
        final String end = (ends.size() == 1) ? ends.get(0) : ExcelFormulaLibrary.MIN.getFormula(String.join(", ", ends));
        return new GuidelineSpan(start, ExcelFormulaLibrary.MAX.getFormula(start + ", " + end), limits, Optional.of(rate));
    }

    /**
     * Returns the formula of a cost that applies according to a guideline (see {@link GuidelineCost}), within its time interval (see
     * {@link #getGuidelineSpan}). With r = frequency * 8760 / period applications per year:
     * <ul>
     * <li>With a frequency, the cost is an annual payoff r * c from the start to the end of the guideline: PV(rate, End - Start, -r * c) / (1 + rate) ^ Start.</li>
     * <li>Without a frequency, the cost is a one-time payoff N * c at the start, where N is the count (1 by default), only if the start is not
     * after the end of the node and is before the maximum application age: N * c / (1 + rate) ^ Start.</li>
     * </ul>
     * @param entry The cost and the temporal constraint of the node that contributed it.
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @return The formula of the cost.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    private String getGuidelineCostFormula(GuidelineEntry entry, CellReference cellUndiscountedLY) throws MalformedOSDiModelException {
        final GuidelineCost cost = entry.cost();
        final String discount = HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_COSTS.getName();
        final String ly = cellUndiscountedLY.formatAsString();
        final Optional<ParameterWrapper> onsetAge = (entry.constraint() == null) ? Optional.empty() : entry.constraint().startTime();
        final Optional<ParameterWrapper> endAge = (entry.constraint() == null) ? Optional.empty() : entry.constraint().endTime();
        final String nodeStart = addTimes(onsetAge.isPresent() ? ExcelFormulaLibrary.MAX.getFormula("0, " + onsetAge.get().getShortName() + " - " + populationAgeName) : "0", entry.from());
        final String nodeEnd = endAge.isPresent() ? ExcelFormulaLibrary.MIN.getFormula(ly + ", " + endAge.get().getShortName() + " - " + populationAgeName) : ly;
        final GuidelineSpan span = getGuidelineSpan(cost, nodeStart, nodeEnd);
        final String unitCost = getParameterTextFormula(cost.unitCost());
        if (span.rate().isEmpty()) {
            final String amount = cost.count().isPresent() ? "(" + getParameterTextFormula(cost.count().get()) + " * " + unitCost + ")" : unitCost;
            final String condition = (span.limits().size() == 1) ? span.start() + " <= " + span.limits().get(0)
                : ExcelFormulaLibrary.AND.getFormula(span.start() + " <= " + span.limits().get(0) + ", " + span.start() + " < " + span.limits().get(1));
            return ExcelFormulaLibrary.IF.getFormula(condition, FormulaLibrary.PUNCTUAL_DISCOUNT.getFormula(amount, discount, span.start()), "0");
        }
        final String duration = ExcelFormulaLibrary.MAX.getFormula("0, " + span.end() + " - " + span.start());
        return FormulaLibrary.FUTURE_CONT_DISCOUNT.getFormula(discount, duration, "(" + span.rate().get() + " * " + unitCost + ")", span.start());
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

    /**
     * Checks whether two temporal constraints are equivalent, i.e., they use the same parameters to define start and end times.
     * @param c1 First constraint (may be null).
     * @param c2 Second constraint (may be null).
     * @return true if both constraints are equivalent.
     */
    private static boolean sameConstraint(TemporalConstraint c1, TemporalConstraint c2) {
        if (c1 == null || c2 == null) {
            return c1 == c2;
        }
        return sameParameter(c1.startTime(), c2.startTime()) && sameParameter(c1.endTime(), c2.endTime());
    }

    /**
     * Checks whether two optional parameters refer to the same individual.
     * @param p1 First parameter.
     * @param p2 Second parameter.
     * @return true if both are empty or refer to the same individual.
     */
    private static boolean sameParameter(Optional<ParameterWrapper> p1, Optional<ParameterWrapper> p2) {
        if (p1.isEmpty() || p2.isEmpty()) {
            return p1.isEmpty() && p2.isEmpty();
        }
        return p1.get().getIndividualIRI().equals(p2.get().getIndividualIRI());
    }

    /**
     * Returns the cost formula for the parameters in this wrapper. Processes each cost parameter by taking into account whether they are modified or not,
     * whether they applied once or annually, and when they should start and/or end to account. With all this information, the appropriate discounting formula can be applied.
     * The onset and end ages are interpreted as described in {@link #applyDiscountToFormula}: only what happens between the initial age of the population and death is accounted.
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @param method The method to combine the annual costs of the nodes along the path.
     * @return The cost formula as a string.
     * @throws UnsupportedOSDiFeatureException If the cost parameters cannot be processed.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    public String getCostFormula(CellReference cellUndiscountedLY, CostCombinationMethod method) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final ArrayList<String> costTexts = new ArrayList<>();
        // If there are no cost parameters, return an empty string
        if (costEntries.isEmpty() && guidelineEntries.isEmpty()) {
            return "";
        }

        for (ParameterEntry entry : selectEntries(costEntries, method, "cost")) {
            final ParameterWrapper param = entry.parameter();
            // Define the base text formula for the parameter, including any modifications
            String text = getParameterTextFormula(param);
            text = applyDiscount(text, HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_COSTS.getName(), ((SpecificInformationForCost) param.getSpecificInformation()).appliesOneTime(), entry, cellUndiscountedLY);
            costTexts.add(text);
        }
        for (GuidelineEntry entry : selectGuidelineEntries(method)) {
            costTexts.add(getGuidelineCostFormula(entry, cellUndiscountedLY));
        }
        if (costTexts.size() == 1) {
            // If there is only one cost parameter, we can return it directly
            return costTexts.get(0);
        }
        return ExcelFormulaLibrary.SUM.getFormula(String.join(", ", costTexts));
    }

    /**
     * Returns the QALE formula for the parameters in this wrapper. Processes each disutility parameter by taking into account whether they are modified or not,
     * whether they applied once or annually, and when they should start and/or end to account. With all this information, the appropriate discounting formula can be applied.
     * <p>
     * A utility parameter (isDisutility = false) u of a progression, the disease or an intervention is equivalent to a disutility of (base utility - u), where
     * the base utility is that of the population. Hence, if it is the only one active, the patient gets exactly the utility u. The converted value is then combined
     * with the rest of disutilities by using the combination method of the experiment. This rule applies both to annual and one-time utilities, and it is the same
     * used by the discrete-event simulation (see {@link es.ull.simulation.hta.params.UsesParameters#forceUtilityParameterValue}). It assumes that the utility was
     * measured in a population with the same base utility as that of the model.
     * </p>
     * <p>
     * The combination method of the experiment (ADD, ADD_DISTINCT or MAX) only applies to the annual disutilities. One-time disutilities are always added,
     * once per each item that defines them, as in the discrete-event simulation. Hence, the formula is: base utility - combination of the annual disutilities
     * - sum of the one-time disutilities. Note that MAX is applied to the discounted lifetime totals of each annual disutility, not year by year.
     * </p>
     * <p>
     * The onset and end ages are interpreted as described in {@link #applyDiscountToFormula}: only what happens between the initial age of the population and death is accounted.
     * </p>
     * TODO(P-30): review how absolute utilities and disutilities are combined (see docs/adr/osdi-s02-absolute-utilities.md)
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @param baseUtilityParam The base utility parameter to which the disutilities will be applied.
     * @param method The method to combine the annual disutilities (ADD, ADD_DISTINCT or MAX). One-time disutilities are always added.
     * @return The QALE formula as a string.
     * @throws UnsupportedOSDiFeatureException If the disutility parameters cannot be processed or if the combination method is unsupported.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    public String getQALEFormula(CellReference cellUndiscountedLY, ParameterWrapper baseUtilityParam, DisutilityCombinationMethod method) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final ArrayList<String> annualTexts = new ArrayList<>();
        final ArrayList<String> oneTimeTexts = new ArrayList<>();
        final String baseUtilityText = FormulaLibrary.CONT_DISCOUNT.getFormula(HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_QALE.getName(), cellUndiscountedLY.formatAsString(), baseUtilityParam.getShortName());
        // If there are no disutility parameters, return the base utility
        if (disutilityEntries.isEmpty()) {
            return baseUtilityText;
        }

        for (ParameterEntry entry : selectEntries(disutilityEntries, method, "utility")) {
            final ParameterWrapper param = entry.parameter();
            // Define the base text formula for the parameter, including any modifications
            String text = getParameterTextFormula(param);
            final SpecificInformationForUtility specificInfo = (SpecificInformationForUtility)param.getSpecificInformation(); 
            if (!specificInfo.isDisutility()) {
                // A utility u is equivalent to a disutility of (base utility - u)
                text = "(" + baseUtilityParam.getShortName() + " - " + text + ")";
            }
            text = applyDiscount(text, HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_QALE.getName(), specificInfo.appliesOneTime(), entry, cellUndiscountedLY);
            // The combination method only applies to annual disutilities; one-time disutilities are always added
            if (specificInfo.appliesOneTime())
                oneTimeTexts.add(text);
            else
                annualTexts.add(text);
        }
        String formula = baseUtilityText;
        if (annualTexts.size() == 1) {
            formula += " - " + annualTexts.get(0);
        }
        else if (annualTexts.size() > 1) {
            switch (method) {
                case MAX:
                    formula += " - " + ExcelFormulaLibrary.MAX.getFormula(String.join(", ", annualTexts));
                    break;
                case ADD:
                case ADD_DISTINCT:
                    formula += " - " + ExcelFormulaLibrary.SUM.getFormula(String.join(", ", annualTexts));
                    break;
                default:
                    log.warn("The disutility combination method " + method + " is not supported in the Excel model builder. We will use the addition method instead.");
                    formula += " - " + ExcelFormulaLibrary.SUM.getFormula(String.join(", ", annualTexts));
                    break;
            }
        }
        if (oneTimeTexts.size() == 1) {
            formula += " - " + oneTimeTexts.get(0);
        }
        else if (oneTimeTexts.size() > 1) {
            formula += " - " + ExcelFormulaLibrary.SUM.getFormula(String.join(", ", oneTimeTexts));
        }
        return formula;
    }

    /**
     * Returns the undiscounted life expectancy formula for the parameters in this wrapper. The base life expectancy is first divided by the combined 
     * increased mortality rate (if any), and then the combined life expectancy reduction (if any) is subtracted. The result is never negative.
     * This is the same order used by the discrete-event simulation death submodels.
     * <p>
     * An instant death (InstantDeathEffect) of the disease happens at the start of the model, so the life expectancy is 0. The death caused by an
     * adverse event happens at the start of its strategy T, so the life expectancy is MIN(T, life expectancy without the death): the life years and
     * the payoffs of the leaf are cut at T (phase 16 of docs/archive/osdi-1.3-design.md). If the patient dies earlier, the adverse event does not happen.
     * </p>
     * @param baseLifeExpectancyParam The base (population's) life expectancy parameter for which the undiscounted life expectancy formula is calculated.
     * @param lerMethod The method to combine the life expectancy reductions of the nodes along the path.
     * @param imrMethod The method to combine the increased mortality rates of the nodes along the path.
     * @return The undiscounted life expectancy formula as a string.
     * @throws UnsupportedOSDiFeatureException If the lifetime reduction parameters cannot be processed.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    public String getUndiscountedLEFormula(ParameterWrapper baseLifeExpectancyParam, LifeExpectancyReductionCombinationMethod lerMethod, MortalityRateCombinationMethod imrMethod) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final ArrayList<String> lifetimeReductionTexts = new ArrayList<>();
        final ArrayList<String> mortalityRateTexts = new ArrayList<>();
        final Set<String> lerKeys = new TreeSet<>();

        int instantDeaths = instantDeathNodes;
        for (EffectWrapper effect : effectEntries) {
            switch (effect.getEffectType()) {
                case INSTANT_DEATH_EFFECT:
                    instantDeaths++;
                    break;
                case LIFE_EXPECTANCY_REDUCTION_EFFECT: {
                    // The magnitude parameter identifies the reduction
                    final String key = effect.getEffectMagnitude().getIndividualIRI().toString();
                    if (!lerKeys.add(key) && lerMethod.countsSharedItemsOnce()) {
                        log.debug("The life expectancy reduction " + effect.getEffectMagnitude().getShortName() + " is shared by several items in the same path. It is considered only once (" + lerMethod + ").");
                    }
                    else {
                        lifetimeReductionTexts.add(getParameterTextFormula(effect.getEffectMagnitude()));
                    }
                    break;
                }
                case MORTALITY_RATE_EFFECT:
                    mortalityRateTexts.add(getParameterTextFormula(effect.getEffectMagnitude()));
                    break;
                default:
                    break;
            }
        }
        // An instant death at the start of the model (e.g., that of the disease) leaves a life expectancy of 0
        if (instantDeaths > deathTimes.size()) {
            return "0";
        }
        // The death transitions add their constant rates to the mortality (option F of phase 7)
        final ArrayList<String> deathRateTexts = new ArrayList<>();
        for (BranchDestinationNode.DeathRate deathRate : deathRates) {
            final String risk = getParameterTextFormula(deathRate.risk());
            deathRateTexts.add(deathRate.period().isPresent() ? "(-LN(1 - " + risk + ") / " + getParameterTextFormula(deathRate.period().get()) + ")" : risk);
        }
        final String lifeExpectancy = getUndiscountedLEFormula(baseLifeExpectancyParam, lerMethod, imrMethod, lifetimeReductionTexts, mortalityRateTexts, deathRateTexts);
        if (instantDeaths == 0) {
            return lifeExpectancy;
        }
        // An instant death at the start of a strategy (adverse event): the patient lives until then, unless he dies earlier
        final ArrayList<String> ends = new ArrayList<>();
        for (PayoffWindow deathTime : deathTimes) {
            final TemporalConstraint constraint = deathTime.owner().getTemporalConstraint();
            final Optional<ParameterWrapper> onsetAge = (constraint == null) ? Optional.empty() : constraint.startTime();
            final String start0 = onsetAge.isPresent() ? ExcelFormulaLibrary.MAX.getFormula("0, " + onsetAge.get().getShortName() + " - " + populationAgeName) : "0";
            ends.add(addTimes(start0, deathTime.from()));
        }
        ends.add(lifeExpectancy);
        return ExcelFormulaLibrary.MIN.getFormula(String.join(", ", ends));
    }

    /**
     * Returns the undiscounted life expectancy formula without instant deaths: the base life expectancy divided by the combined increased mortality
     * rate (if any), minus the combined life expectancy reduction (if any), never negative.
     */
    private String getUndiscountedLEFormula(ParameterWrapper baseLifeExpectancyParam, LifeExpectancyReductionCombinationMethod lerMethod, MortalityRateCombinationMethod imrMethod,
            List<String> lifetimeReductionTexts, List<String> mortalityRateTexts, List<String> deathRateTexts) {
        final String baseLE = baseLifeExpectancyParam.getShortName();
        String txtFormula = baseLE;
        // Increased mortality rates are applied first, by dividing the life expectancy by the combined rate ratio
        String imr = null;
        if (mortalityRateTexts.size() == 1) {
            imr = mortalityRateTexts.get(0);
        }
        else if (mortalityRateTexts.size() > 1) {
            switch (imrMethod) {
                case MULT:
                    imr = ExcelFormulaLibrary.PRODUCT.getFormula(String.join(", ", mortalityRateTexts));
                    break;
                case MAX:
                default:
                    imr = ExcelFormulaLibrary.MAX.getFormula(String.join(", ", mortalityRateTexts));
                    break;
            }
        }
        // The rates of the death transitions add to the background mortality 1 / LE: LE / (IMR + sum(rate) * LE)
        if (!deathRateTexts.isEmpty()) {
            txtFormula = baseLE + " / (" + (imr == null ? "1" : imr) + " + (" + String.join(" + ", deathRateTexts) + ") * " + baseLE + ")";
        }
        else if (imr != null) {
            txtFormula = baseLE + " / " + imr;
        }
        // Then, the combined life expectancy reduction is subtracted
        if (lifetimeReductionTexts.isEmpty()) {
            return txtFormula;
        }
        if (lifetimeReductionTexts.size() == 1) {
            txtFormula += " - " + lifetimeReductionTexts.get(0);
        }
        else {
            switch (lerMethod) {
                case MAX:
                    txtFormula += " - " + ExcelFormulaLibrary.MAX.getFormula(String.join(", ", lifetimeReductionTexts));
                    break;
                case ADD:
                case ADD_DISTINCT:
                default:
                    txtFormula += " - " + ExcelFormulaLibrary.SUM.getFormula(String.join(", ", lifetimeReductionTexts));
                    break;
            }
        }
        // The life expectancy can never be negative
        return ExcelFormulaLibrary.MAX.getFormula("0, " + txtFormula);
    }

    /**
     * Returns the probability formula for the probabilities in this wrapper. If there are no probabilities, it returns an empty string.
     * @return The probability formula as a string.
     */
    public String getProbabilityFormula() {
        if (probabilities.isEmpty()) {
            return "";
        }
        if (probabilities.size() == 1) {
            return probabilities.get(0).formatAsString();
        }
        return ExcelFormulaLibrary.PRODUCT.getFormula(String.join(", ", probabilities.stream().map(celRef -> celRef.formatAsString()).toList()));
    }

    /**
     * Applies the discount formula to the payoff of an entry. If the entry applies within a period (a strategy with outcomes, see
     * {@link PayoffWindow}) or belongs to a health condition resolved along the path (see {@link Resolution}), with Start0 = MAX(0, Onset - Age0)
     * (or 0) and End0 = MIN(LY, End - Age0) (or LY) for the node of the health condition:
     * <ul>
     * <li>Start = Start0 + the sum of the "from" times of the period (Start0 if there is no period).</li>
     * <li>End = MIN(End0, Start0 + the sum of the "to" times of the period, Start0 + the time of the resolution), ignoring the missing terms.</li>
     * <li>Annual payoffs: PV(r, MAX(0, End - Start), -x) / (1 + r) ^ Start.</li>
     * <li>One-time payoffs of a period: x / (1 + r) ^ Start, only if Start &lt;= End0. A resolution does not change one-time payoffs.</li>
     * </ul>
     * Otherwise, see {@link #applyDiscountToFormula(String, String, boolean, TemporalConstraint, CellReference)}.
     * @param text The text formula of the payoff.
     * @param discountName The name of the discount parameter to use.
     * @param appliesOneTime Whether the payoff applies once, or it is annual.
     * @param entry The entry of the payoff.
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @return The text formula with the discount applied.
     * @throws UnsupportedOSDiFeatureException If the discount formula is not supported.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    private String applyDiscount(String text, String discountName, boolean appliesOneTime, ParameterEntry entry, CellReference cellUndiscountedLY) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        // A one-time payoff of an acute manifestation with a frequency f (or of its strategies, outcomes and adverse events) happens in every episode:
        // it is multiplied by the expected number of episodes, i.e., it becomes an annual payoff f * x within the time window of the acute manifestation.
        // It is still a one-time payoff for the combination methods (always added)
        if (appliesOneTime && entry.owner() != null && entry.owner().getEpisodeFrequency().isPresent()) {
            final String repeated = "(" + text + " * " + getParameterTextFormula(entry.owner().getEpisodeFrequency().get()) + ")";
            if (entry.owner().isFirstEpisodeByRisk()) {
                return applyFirstEpisodeAndRecurrence(text, repeated, discountName, entry.owner().getTemporalConstraint(), cellUndiscountedLY);
            }
            return applyDiscountToFormula(repeated, discountName, false, entry.owner().getTemporalConstraint(), cellUndiscountedLY);
        }
        Optional<Resolution> resolution = Optional.empty();
        for (Resolution candidate : resolutions) {
            if (entry.owner() != null && candidate.owner() == entry.owner() && candidate.parameters().contains(entry.parameter())) {
                resolution = Optional.of(candidate);
            }
        }
        final PayoffWindow window = entry.window();
        if (window == null && (resolution.isEmpty() || appliesOneTime)) {
            return applyDiscountToFormula(text, discountName, appliesOneTime, entry.constraint(), cellUndiscountedLY);
        }
        final String ly = cellUndiscountedLY.formatAsString();
        final Optional<ParameterWrapper> onsetAge = (entry.constraint() == null) ? Optional.empty() : entry.constraint().startTime();
        final Optional<ParameterWrapper> endAge = (entry.constraint() == null) ? Optional.empty() : entry.constraint().endTime();
        final String start0 = onsetAge.isPresent() ? ExcelFormulaLibrary.MAX.getFormula("0, " + onsetAge.get().getShortName() + " - " + populationAgeName) : "0";
        final String end0 = endAge.isPresent() ? ExcelFormulaLibrary.MIN.getFormula(ly + ", " + endAge.get().getShortName() + " - " + populationAgeName) : ly;
        final String start = (window == null) ? start0 : addTimes(start0, window.from());
        if (appliesOneTime) {
            return ExcelFormulaLibrary.IF.getFormula(start + " <= " + end0, FormulaLibrary.PUNCTUAL_DISCOUNT.getFormula(text, discountName, start), "0");
        }
        final ArrayList<String> ends = new ArrayList<>();
        ends.add(end0);
        if (window != null && window.to().isPresent()) {
            ends.add(addTimes(start0, window.to().get()));
        }
        if (resolution.isPresent()) {
            ends.add(addTimes(start0, resolution.get().time()));
        }
        final String end = (ends.size() == 1) ? end0 : ExcelFormulaLibrary.MIN.getFormula(String.join(", ", ends));
        final String duration = ExcelFormulaLibrary.MAX.getFormula("0, " + end + " - " + start);
        return FormulaLibrary.FUTURE_CONT_DISCOUNT.getFormula(discountName, duration, text, start);
    }

    /**
     * Applies the discount to a one-time payoff of an acute manifestation whose first episode happens according to its risk and the next ones
     * according to its frequency f (option E2 of phase 7 of docs/archive/osdi-1.4-transitions-plan.md). With Start = MAX(0, Onset - Age0) (or 0),
     * End = MIN(LY, End - Age0) (or LY), W = MAX(0, End - Start) and Mid = Start + W / 2, the first episode happens at Mid, and the next ones
     * happen with frequency f from Mid to End: x / (1 + r) ^ Mid, if W &gt; 0, plus the annual payoff f * x within [Mid, End]. The expected
     * number of episodes is 1 + f * W / 2.
     * @param text The text formula of the payoff of an episode.
     * @param repeated The text formula of the payoff multiplied by the frequency.
     * @param discountName The name of the discount parameter to use.
     * @param constraint The time window of the acute manifestation, if any.
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @return The text formula with the discount applied.
     */
    private String applyFirstEpisodeAndRecurrence(String text, String repeated, String discountName, TemporalConstraint constraint, CellReference cellUndiscountedLY) {
        final String ly = cellUndiscountedLY.formatAsString();
        final Optional<ParameterWrapper> onsetAge = (constraint == null) ? Optional.empty() : constraint.startTime();
        final Optional<ParameterWrapper> endAge = (constraint == null) ? Optional.empty() : constraint.endTime();
        final String start = onsetAge.isPresent() ? ExcelFormulaLibrary.MAX.getFormula("0, " + onsetAge.get().getShortName() + " - " + populationAgeName) : "0";
        final String end = endAge.isPresent() ? ExcelFormulaLibrary.MIN.getFormula(ly + ", " + endAge.get().getShortName() + " - " + populationAgeName) : ly;
        final String duration = ExcelFormulaLibrary.MAX.getFormula("0, " + end + " - " + start);
        final String half = "(" + duration + " / 2)";
        final String mid = "(" + start + " + " + half + ")";
        final String first = ExcelFormulaLibrary.IF.getFormula(duration + " > 0", FormulaLibrary.PUNCTUAL_DISCOUNT.getFormula(text, discountName, mid), "0");
        return "(" + first + " + " + FormulaLibrary.FUTURE_CONT_DISCOUNT.getFormula(discountName, half, repeated, mid) + ")";
    }

    /**
     * Returns a formula that adds some times to a base time.
     * @param base The base time.
     * @param times The parameters to add.
     * @return The formula.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the same parameter.
     */
    private String addTimes(String base, List<ParameterWrapper> times) throws MalformedOSDiModelException {
        String formula = base;
        for (ParameterWrapper time : times) {
            // A mark of a time that cannot be earlier than an age (e.g., the onset of a health condition that makes a strategy fail, D5)
            final Optional<ParameterWrapper> age = BranchDestinationNode.getNotBeforeAge(time);
            final List<ParameterWrapper> earliest = BranchDestinationNode.getNotBeforeEarliestAges(time);
            if (age.isPresent()) {
                formula = ExcelFormulaLibrary.MAX.getFormula(formula + ", " + getParameterTextFormula(age.get()) + " - " + populationAgeName);
            }
            // A mark of a time that cannot be earlier than the earliest of several ages (e.g., the clinical diagnosis at the first manifestation)
            else if (!earliest.isEmpty()) {
                final List<String> ages = new ArrayList<>();
                for (ParameterWrapper earliestAge : earliest) {
                    ages.add(getParameterTextFormula(earliestAge));
                }
                final String min = (ages.size() == 1) ? ages.get(0) : ExcelFormulaLibrary.MIN.getFormula(String.join(", ", ages));
                formula = ExcelFormulaLibrary.MAX.getFormula(formula + ", " + min + " - " + populationAgeName);
            }
            else {
                formula = "(" + formula + " + " + getParameterTextFormula(time) + ")";
            }
        }
        return formula;
    }

    /**
     * Applies the discount formula to the given text formula based on whether it applies once or continuously, and on the temporal constraint.
     * <p>
     * The onset and end ages of the temporal constraint (hasOnsetAge, hasEndAge) are ages, so they are translated into times since the start of
     * the model by subtracting the initial age of the population (Age0). Only what happens between the initial age and death, i.e., within
     * [Age0, Age0 + LY], where LY is the undiscounted life years of the leaf, is accounted:
     * <ul>
     * <li>Start = MAX(0, Onset - Age0), or 0 if there is no onset age.</li>
     * <li>End = MIN(LY, End - Age0), or LY if there is no end age.</li>
     * <li>Duration = MAX(0, End - Start).</li>
     * <li>Annual payoffs: PV(r, Duration, -x) / (1 + r) ^ Start; PV(r, LY, -x) if there is no temporal constraint.</li>
     * <li>One-time payoffs: x if there is no onset age (they happen at the start of the model); x / (1 + r) ^ (Onset - Age0) if
     * Age0 &lt;= Onset &lt;= Age0 + LY; 0 otherwise. Hence, a one-time payoff whose onset age is lower than the initial age is assumed to have
     * happened before the start of the model, and it is not accounted.</li>
     * </ul>
     * </p>
     * @param text The text formula to which the discount will be applied.
     * @param discountName The name of the discount parameter to use.
     * @param appliesOneTime Whether the payoff applies once, or it is annual.
     * @param constraint The temporal constraint of the node that contributed the payoff (may be null).
     * @param cellUndiscountedLY The cell reference for the undiscounted life years.
     * @return The text formula with the discount applied.
     * @throws UnsupportedOSDiFeatureException If the discount formula is not supported.
     */
    private String applyDiscountToFormula(String text, String discountName, boolean appliesOneTime, TemporalConstraint constraint, CellReference cellUndiscountedLY) throws UnsupportedOSDiFeatureException {
        final String ly = cellUndiscountedLY.formatAsString();
        final Optional<ParameterWrapper> onsetAge = (constraint == null) ? Optional.empty() : constraint.startTime();
        final Optional<ParameterWrapper> endAge = (constraint == null) ? Optional.empty() : constraint.endTime();
        if (appliesOneTime) {
            // Parameters that apply once at the start of the model
            if (onsetAge.isEmpty()) {
                return text;
            }
            // Parameters that apply once at the onset age, only if it happens between the initial age and death
            final String onset = onsetAge.get().getShortName();
            final String condition = ExcelFormulaLibrary.AND.getFormula(populationAgeName + " <= " + onset + ", " + onset + " <= " + populationAgeName + " + " + ly);
            return ExcelFormulaLibrary.IF.getFormula(condition, FormulaLibrary.PUNCTUAL_DISCOUNT.getFormula(text, discountName, "(" + onset + " - " + populationAgeName + ")"), "0");
        }
        if (onsetAge.isEmpty() && endAge.isEmpty()) {
            // Parameters that apply annually, from the start of the model until death
            return FormulaLibrary.CONT_DISCOUNT.getFormula(discountName, ly, text);
        }
        // Parameters that apply annually within a time window, limited to the period between the initial age and death
        final String start = onsetAge.isPresent() ? ExcelFormulaLibrary.MAX.getFormula("0, " + onsetAge.get().getShortName() + " - " + populationAgeName) : "0";
        final String end = endAge.isPresent() ? ExcelFormulaLibrary.MIN.getFormula(ly + ", " + endAge.get().getShortName() + " - " + populationAgeName) : ly;
        final String duration = ExcelFormulaLibrary.MAX.getFormula("0, " + end + " - " + start);
        return FormulaLibrary.FUTURE_CONT_DISCOUNT.getFormula(discountName, duration, text, start);
    }

    /**
     * Returns the text formula for a parameter in the decision tree, modified by all the effects of the path that affect it
     * (see {@link HTAExcelModelFactory#getParameterTextFormula(ParameterWrapper, Set)}).
     * @param param The parameter
     * @return The string formula for the parameter.
     * @throws MalformedOSDiModelException If more than one effect of the path replaces the parameter
     */
    private String getParameterTextFormula(ParameterWrapper param) throws MalformedOSDiModelException {
        return HTAExcelModelFactory.getParameterTextFormula(param, effects);
    }
}

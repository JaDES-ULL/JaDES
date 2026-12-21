package es.ull.simulation.hta.osdi.decisiontree;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;

/**
 * Collects the costs of a strategy for a decision tree or a discrete event simulation model (decision D2 of docs/archive/osdi-1.3-design.md):
 * <ul>
 * <li>The own costs of the strategy (hasCost), which apply annually or once, as any other cost.</li>
 * <li>The costs of each health technology that the strategy uses (usesHealthTechnology), according to the guideline that applies to it: that
 * of the technology (hasGuideline) or, if it has none, that of the strategy. Without guideline, the costs of the technology apply annually or once,
 * as any other cost. With a guideline, the cost of the technology is a cost per application (see {@link GuidelineCost}), and appliesOneTime
 * is ignored.</li>
 * </ul>
 * A guideline may limit its applications to an interval of ages (hasMinApplicationAge, included; hasMaxApplicationAge, excluded). A composite
 * guideline (a guideline with sub-guidelines, hasSubGuideline or hasCombinedItem) is read as its sub-guidelines: one cost per sub-guideline. If it
 * is a sequential combination rule, its sub-guidelines apply one after the other, in the order given by hasFirst and hasNext: each one starts when
 * the previous one ends; if it is a coexistent combination rule, they all apply together. Alternative composite guidelines, composite guidelines
 * with their own scheduling (frequency, period, duration, count, start offset, application ages or condition), nested composite guidelines and
 * condition expressions (hasConditionExpression) are not supported yet. The dose (hasDose) is not used, since the cost is per application.
 */
public final class StrategyCosts {
    private final static OSDiLogger log = OSDiLogger.getLogger(StrategyCosts.class);

    /**
     * The cost of a health technology that is applied according to a guideline. With r = frequency * 8760 / period applications per year (the
     * period is expressed in hours; without period, the frequency is already annual), the guideline starts at the start offset (in years, 0 by
     * default) and lasts L = MIN(duration, count / r), where the missing terms are ignored:
     * <ul>
     * <li>With a frequency, the cost is an annual payoff r * c during [start, start + L], limited to the period of the node and the life of the leaf.</li>
     * <li>Without a frequency, the N applications given by hasCount (1 by default) are a one-time payoff N * c at the start.</li>
     * </ul>
     * @param unitCost The cost per application (c)
     * @param guidelineName The name of the guideline (used in messages and to identify the cost)
     * @param frequency The number of applications per period, if defined
     * @param period The length of the period in hours, if defined
     * @param duration The duration of the guideline in years, if defined
     * @param count The total number of applications, if defined
     * @param startOffset The time from the start of the guideline (the start of the item that has the strategy, or the end of the previous
     * sub-guideline) to its first application, in years, if defined
     * @param minAge The minimum age (included) at which the guideline applies, if defined: the guideline does not start before it
     * @param maxAge The maximum age (excluded) at which the guideline applies, if defined: the guideline ends at it
     * @param previous The previous sub-guideline of a sequential composite guideline, if any: this one starts when the previous one ends
     */
    public record GuidelineCost(ParameterWrapper unitCost, String guidelineName, Optional<ParameterWrapper> frequency, Optional<ParameterWrapper> period,
            Optional<ParameterWrapper> duration, Optional<ParameterWrapper> count, Optional<ParameterWrapper> startOffset,
            Optional<ParameterWrapper> minAge, Optional<ParameterWrapper> maxAge, Optional<GuidelineCost> previous) {
        /**
         * Returns a key that identifies this cost: the cost parameter and the guideline.
         * @return A key that identifies this cost.
         */
        public String key() {
            return unitCost.getIndividualIRI() + "@" + guidelineName;
        }
    }

    private StrategyCosts() {
    }

    /**
     * Collects the costs of a strategy.
     * @param strategy The strategy
     * @param ordinaryCosts The collection where the costs that apply annually or once are added
     * @param guidelineCosts The collection where the costs that apply according to a guideline are added
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If a guideline uses features not supported yet, or an item defines several guidelines
     */
    public static void collect(StrategyWrapper strategy, Collection<ParameterWrapper> ordinaryCosts, Collection<GuidelineCost> guidelineCosts) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final ModelWrapper modelWrapper = strategy.getModelWrapper();
        ordinaryCosts.addAll(strategy.getCosts());
        final Optional<IModelItemWrapper> strategyGuideline = getGuideline(modelWrapper, strategy);
        for (IModelItemWrapper technology : modelWrapper.getWrappersForProperty(strategy.getIndividualIRI(), OSDiObjectProperty.USES_HEALTH_TECHNOLOGY)) {
            final Set<ParameterWrapper> technologyCosts = modelWrapper.getWrappersForPropertyAs(technology.getIndividualIRI(), OSDiObjectProperty.HAS_COST, ParameterWrapper.class);
            Optional<IModelItemWrapper> guideline = getGuideline(modelWrapper, technology);
            if (guideline.isEmpty()) {
                guideline = strategyGuideline;
            }
            if (guideline.isEmpty()) {
                ordinaryCosts.addAll(technologyCosts);
            }
            else {
                for (ParameterWrapper unitCost : technologyCosts) {
                    guidelineCosts.addAll(createGuidelineCosts(modelWrapper, unitCost, guideline.get()));
                }
            }
        }
    }

    /**
     * Returns the guideline of a strategy or health technology, if any.
     * @param modelWrapper The model wrapper
     * @param item A strategy or health technology
     * @return The guideline of the item, if any
     * @throws UnsupportedOSDiFeatureException If the item defines several guidelines
     * @throws MalformedOSDiModelException If the ontology is malformed
     */
    private static Optional<IModelItemWrapper> getGuideline(ModelWrapper modelWrapper, IModelItemWrapper item) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<IModelItemWrapper> guidelines = modelWrapper.getWrappersForProperty(item.getIndividualIRI(), OSDiObjectProperty.HAS_GUIDELINE);
        if (guidelines.size() > 1) {
            throw new UnsupportedOSDiFeatureException(item.getShortName() + " defines several guidelines (" + guidelines + "). Only one guideline per strategy or health technology is supported.");
        }
        return guidelines.stream().findFirst();
    }

    /**
     * Creates the costs of a health technology that is applied according to a guideline: one cost for a simple guideline, or one per sub-guideline
     * for a composite guideline.
     * @param modelWrapper The model wrapper
     * @param unitCost The cost per application
     * @param guideline The guideline
     * @return The costs of the health technology according to the guideline
     * @throws UnsupportedOSDiFeatureException If the guideline uses features not supported yet
     * @throws MalformedOSDiModelException If the composite guideline is malformed
     */
    private static List<GuidelineCost> createGuidelineCosts(ModelWrapper modelWrapper, ParameterWrapper unitCost, IModelItemWrapper guideline) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
        final Map<IRI, IModelItemWrapper> members = getSubGuidelines(modelWrapper, guideline);
        if (members.isEmpty()) {
            return List.of(createGuidelineCost(modelWrapper, unitCost, guideline, guideline.getShortName(), Optional.empty()));
        }
        final IRI iri = guideline.getIndividualIRI();
        // TODO(P-31): support the own scheduling of composite guidelines, nested and alternative composite guidelines (see docs/generators/decision-tree.md)
        for (OSDiObjectProperty own : new OSDiObjectProperty[] {OSDiObjectProperty.HAS_FREQUENCY, OSDiObjectProperty.HAS_PERIOD, OSDiObjectProperty.HAS_DURATION,
                OSDiObjectProperty.HAS_COUNT, OSDiObjectProperty.HAS_START_OFFSET, OSDiObjectProperty.HAS_MIN_APPLICATION_AGE, OSDiObjectProperty.HAS_MAX_APPLICATION_AGE,
                OSDiObjectProperty.HAS_CONDITION_EXPRESSION}) {
            if (!modelWrapper.getKnowledge().getValues(iri, own).isEmpty()) {
                throw new UnsupportedOSDiFeatureException("The composite guideline " + guideline.getShortName() + " defines " + own.getShortName()
                    + ", which is not supported yet for composite guidelines: declare it in its sub-guidelines.");
            }
        }
        for (IModelItemWrapper member : members.values()) {
            if (!getSubGuidelines(modelWrapper, member).isEmpty()) {
                throw new UnsupportedOSDiFeatureException("The composite guideline " + guideline.getShortName() + " includes the composite guideline " + member.getShortName()
                    + ". Nested composite guidelines are not supported yet.");
            }
        }
        final List<GuidelineCost> costs = new ArrayList<>();
        if (wrap.isInstanceOf(iri, OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
            Optional<GuidelineCost> previous = Optional.empty();
            for (IModelItemWrapper member : getSequence(modelWrapper.getKnowledge(), guideline, members)) {
                final GuidelineCost cost = createGuidelineCost(modelWrapper, unitCost, member, guideline.getShortName() + "." + member.getShortName(), previous);
                costs.add(cost);
                previous = Optional.of(cost);
            }
            return costs;
        }
        if (wrap.isInstanceOf(iri, OSDiClass.COEXISTENT_COMBINATION_RULE)) {
            for (IModelItemWrapper member : members.values()) {
                costs.add(createGuidelineCost(modelWrapper, unitCost, member, guideline.getShortName() + "." + member.getShortName(), Optional.empty()));
            }
            return costs;
        }
        if (wrap.isInstanceOf(iri, OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
            throw new UnsupportedOSDiFeatureException("The composite guideline " + guideline.getShortName() + " is an alternative combination rule of guidelines, which is not supported yet.");
        }
        throw new MalformedOSDiModelException("The composite guideline " + guideline.getShortName() + " has sub-guidelines, but it is not asserted as an alternative, coexistent "
            + "or sequential combination rule, which states how its sub-guidelines combine.");
    }

    /**
     * Returns the sub-guidelines of a guideline (hasSubGuideline, or hasCombinedItem, of which it is a subproperty) included in the model.
     * @param modelWrapper The model wrapper
     * @param guideline The guideline
     * @return The sub-guidelines, by IRI; empty if it is not a composite guideline
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    private static Map<IRI, IModelItemWrapper> getSubGuidelines(ModelWrapper modelWrapper, IModelItemWrapper guideline) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Map<IRI, IModelItemWrapper> members = new TreeMap<>();
        for (OSDiObjectProperty property : new OSDiObjectProperty[] {OSDiObjectProperty.HAS_SUB_GUIDELINE, OSDiObjectProperty.HAS_COMBINED_ITEM}) {
            for (IModelItemWrapper member : modelWrapper.getWrappersForProperty(guideline.getIndividualIRI(), property)) {
                members.put(member.getIndividualIRI(), member);
            }
        }
        return members;
    }

    /**
     * Returns the sub-guidelines of a sequential composite guideline in order: from its first one (hasFirst), following hasNext.
     * @param knowledge The knowledge of the model
     * @param guideline The composite guideline
     * @param members Its sub-guidelines
     * @return The sub-guidelines in order
     * @throws MalformedOSDiModelException If the first sub-guideline is missing or is not a member, if a sub-guideline has several next ones, or if
     * the sequence goes back to a previous sub-guideline or does not include all the sub-guidelines
     */
    private static List<IModelItemWrapper> getSequence(ModelKnowledge knowledge, IModelItemWrapper guideline, Map<IRI, IModelItemWrapper> members) throws MalformedOSDiModelException {
        final Set<IRI> firsts = new TreeSet<>(knowledge.getValues(guideline.getIndividualIRI(), OSDiObjectProperty.HAS_FIRST));
        if (firsts.size() != 1 || !members.containsKey(firsts.iterator().next())) {
            throw new MalformedOSDiModelException("The sequential composite guideline " + guideline.getShortName() + " must declare one of its sub-guidelines as its first one (hasFirst).");
        }
        final List<IModelItemWrapper> sequence = new ArrayList<>();
        final Set<IRI> visited = new HashSet<>();
        IRI current = firsts.iterator().next();
        while (current != null) {
            if (!visited.add(current)) {
                throw new MalformedOSDiModelException("The sequence of sub-guidelines of the composite guideline " + guideline.getShortName() + " goes back to " + current.getShortForm() + ".");
            }
            sequence.add(members.get(current));
            final Set<IRI> nexts = new TreeSet<>(knowledge.getValues(current, OSDiObjectProperty.HAS_NEXT));
            nexts.retainAll(members.keySet());
            if (nexts.size() > 1) {
                throw new MalformedOSDiModelException("In the sequential composite guideline " + guideline.getShortName() + ", the sub-guideline " + current.getShortForm()
                    + " has several next sub-guidelines (hasNext): " + nexts.stream().map(IRI::getShortForm).toList() + ".");
            }
            current = nexts.isEmpty() ? null : nexts.iterator().next();
        }
        if (sequence.size() != members.size()) {
            final Set<IRI> missing = new TreeSet<>(members.keySet());
            missing.removeAll(visited);
            throw new MalformedOSDiModelException("The sequence of sub-guidelines of the composite guideline " + guideline.getShortName() + " (hasFirst and hasNext) does not include "
                + missing.stream().map(IRI::getShortForm).toList() + ".");
        }
        return sequence;
    }

    /**
     * Creates the cost of a health technology that is applied according to a simple guideline (or a sub-guideline).
     * @param modelWrapper The model wrapper
     * @param unitCost The cost per application
     * @param guideline The guideline
     * @param name The name of the guideline, which identifies the cost (with the sub-guideline, if it is part of a composite guideline)
     * @param previous The previous sub-guideline, if the guideline is part of a sequential composite guideline
     * @return The cost of the health technology according to the guideline
     * @throws UnsupportedOSDiFeatureException If the guideline uses features not supported yet
     * @throws MalformedOSDiModelException If the ontology is malformed
     */
    private static GuidelineCost createGuidelineCost(ModelWrapper modelWrapper, ParameterWrapper unitCost, IModelItemWrapper guideline, String name, Optional<GuidelineCost> previous)
            throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final IRI iri = guideline.getIndividualIRI();
        // TODO(P-31): support condition expressions (see docs/generators/decision-tree.md)
        if (!modelWrapper.getKnowledge().getValues(iri, OSDiObjectProperty.HAS_CONDITION_EXPRESSION).isEmpty()) {
            throw new UnsupportedOSDiFeatureException("The guideline " + guideline.getShortName() + " defines " + OSDiObjectProperty.HAS_CONDITION_EXPRESSION.getShortName()
                + ", which is not supported yet, since it changes the number of applications.");
        }
        final Optional<ParameterWrapper> frequency = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_FREQUENCY, ParameterWrapper.class);
        final Optional<ParameterWrapper> period = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_PERIOD, ParameterWrapper.class);
        final Optional<ParameterWrapper> duration = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_DURATION, ParameterWrapper.class);
        final Optional<ParameterWrapper> count = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_COUNT, ParameterWrapper.class);
        final Optional<ParameterWrapper> startOffset = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_START_OFFSET, ParameterWrapper.class);
        final Optional<ParameterWrapper> minAge = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_MIN_APPLICATION_AGE, ParameterWrapper.class);
        final Optional<ParameterWrapper> maxAge = modelWrapper.getWrapperForPropertyAs(iri, OSDiObjectProperty.HAS_MAX_APPLICATION_AGE, ParameterWrapper.class);
        if (frequency.isEmpty()) {
            if (period.isPresent() || duration.isPresent()) {
                log.warn("The guideline " + guideline.getShortName() + " defines a period or a duration but no frequency. They are ignored: the guideline is applied "
                    + (count.isPresent() ? "as many times as its count (hasCount) says" : "once") + ", at its start.");
            }
        }
        return new GuidelineCost(unitCost, name, frequency, period, duration, count, startOffset, minAge, maxAge, previous);
    }
}

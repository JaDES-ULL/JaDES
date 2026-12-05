package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

public interface IModelItemWithStrategyWrapper extends IModelItemWithCostWrapper, IModelItemWithUtilityWrapper {
    /**
     * Returns the strategies of this item (hasStrategy): each one is a strategy or a coexistent rule of strategies, whose members are returned
     * @return The strategies of this item
     * @throws MalformedOSDiModelException If a strategy of this item is a group (rejected since OSDi 1.4), or neither a strategy nor a rule of strategies
     * @throws UnsupportedOSDiFeatureException If a strategy of this item is an alternative or sequential rule of strategies
     */
    public default Set<StrategyWrapper> getStrategies() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        Set<StrategyWrapper> strategies = new TreeSet<>();
        for (IModelItemWrapper item : getModelWrapper().getWrappersForProperty(getIndividualIRI(), OSDiObjectProperty.HAS_STRATEGY)) {
            strategies.addAll(StrategyCombination.strategiesTogether(getModelWrapper(), item, "The strategy of " + getShortName() + " (hasStrategy)"));
        }
        return strategies;
    }

    /**
     * Returns the strategies of this item that apply together (hasStrategy): each one is a strategy or a coexistent rule of strategies, whose
     * members are returned. Unlike {@link #getStrategies()}, the rules of alternative strategies are skipped: they are read by
     * {@link #getStrategyChoices()}, for the generators that support them.
     * @return The strategies of this item that apply together
     * @throws MalformedOSDiModelException If a strategy of this item is a group (rejected since OSDi 1.4), or neither a strategy nor a rule of strategies
     * @throws UnsupportedOSDiFeatureException If a strategy of this item is a sequential rule of strategies
     */
    public default Set<StrategyWrapper> getStrategiesTogether() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        Set<StrategyWrapper> strategies = new TreeSet<>();
        for (IModelItemWrapper item : getModelWrapper().getWrappersForProperty(getIndividualIRI(), OSDiObjectProperty.HAS_STRATEGY)) {
            if (!StrategyCombination.isAlternativeRule(getModelWrapper(), item)) {
                strategies.addAll(StrategyCombination.strategiesTogether(getModelWrapper(), item, "The strategy of " + getShortName() + " (hasStrategy)"));
            }
        }
        return strategies;
    }

    /**
     * Returns the rules of alternative strategies that this item declares as its strategies (hasStrategy): each patient with the item receives
     * one of the strategies of each rule, with its proportion, or none of them with the null option (see {@link NextStrategy}).
     * @return The rules of alternative strategies of this item, as choices among their strategies
     * @throws MalformedOSDiModelException If a rule is malformed (see {@link NextStrategy#readStrategyChoice})
     * @throws UnsupportedOSDiFeatureException If a rule uses features not supported yet (see {@link NextStrategy#readStrategyChoice})
     */
    public default List<NextStrategy> getStrategyChoices() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<NextStrategy> choices = new ArrayList<>();
        final Set<IModelItemWrapper> items = new TreeSet<>((a, b) -> a.getIndividualIRI().compareTo(b.getIndividualIRI()));
        items.addAll(getModelWrapper().getWrappersForProperty(getIndividualIRI(), OSDiObjectProperty.HAS_STRATEGY));
        for (IModelItemWrapper item : items) {
            if (StrategyCombination.isAlternativeRule(getModelWrapper(), item)) {
                choices.add(NextStrategy.readStrategyChoice(getModelWrapper(), item, getIndividualIRI()));
            }
        }
        return choices;
    }

    /**
     * Returns the set of specific strategies associated with this health condition.
     * @return The set of specific strategies.
     */
    public default Set<StrategyWrapper> getSpecificStrategies(StrategyType strategyType) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        Set<StrategyWrapper> strategies = new TreeSet<>();
        for (StrategyWrapper strategy : getStrategies()) {
            if (getOSDiWrapper().isInstanceOf(strategy.getIndividualIRI(), strategyType.getClazz())) {
                strategies.add(strategy);
            }
        }
        return strategies;
    }

}

package es.ull.simulation.hta.osdi.ontology;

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

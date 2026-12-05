package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

/**
 * Reads the combination rules of strategies (StrategyCombinationRule, OSDi 1.4) where OSDi expects a strategy: the strategy of a health condition
 * (hasStrategy), the replacement of a strategy replacement effect (hasReplacementStrategy) and the next strategy (followedByStrategy,
 * followedOnFailureBy, followedOnSuccessBy, see {@link NextStrategy}). A rule of strategies is identified from its members, since the structural
 * reasoner does not infer it (see {@link OSDiWrapper#isStrategyCombinationRule(IRI)}), and it is read with a generic wrapper.
 * <p>
 * Since OSDi 1.4, a group (Group) only classifies items: a group used as a strategy is rejected, with a message that explains how to declare it
 * with a combination rule.
 * </p>
 */
public final class StrategyCombination {
	/** The explanation of why a group cannot be used as a strategy */
	public static final String GROUP_MESSAGE = "Since OSDi 1.4, a group (Group) only classifies items and is not a strategy: declare a combination rule of strategies "
		+ "(AlternativeCombinationRule, CoexistentCombinationRule or SequentialCombinationRule) whose members are the strategies (hasCombinedItem).";

	private StrategyCombination() {
	}

	/**
	 * Checks that an item that is used as a strategy is a strategy or a rule of strategies
	 * @param modelWrapper The model
	 * @param item The item
	 * @param source A description of where the item is used, for the messages
	 * @throws MalformedOSDiModelException If the item is a group, or neither a strategy nor a rule of strategies
	 */
	public static void checkStrategyOrRule(ModelWrapper modelWrapper, IModelItemWrapper item, String source) throws MalformedOSDiModelException {
		if (item instanceof StrategyWrapper) {
			return;
		}
		final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
		final IRI iri = item.getIndividualIRI();
		if (wrap.isInstanceOf(iri, OSDiClass.GROUP)) {
			throw new MalformedOSDiModelException(source + " refers to the group " + item.getShortName() + ". " + GROUP_MESSAGE);
		}
		if (!wrap.isStrategyCombinationRule(iri)) {
			throw new MalformedOSDiModelException(source + " refers to " + item.getShortName() + ", which is neither a strategy nor a combination rule of strategies.");
		}
	}

	/**
	 * Returns true if an item is a rule of alternative strategies (an alternative combination rule whose members are strategies).
	 * @param modelWrapper The model
	 * @param item The item
	 * @return true if the item is a rule of alternative strategies
	 */
	public static boolean isAlternativeRule(ModelWrapper modelWrapper, IModelItemWrapper item) {
		final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
		return !(item instanceof StrategyWrapper) && wrap.isInstanceOf(item.getIndividualIRI(), OSDiClass.ALTERNATIVE_COMBINATION_RULE)
			&& wrap.isStrategyCombinationRule(item.getIndividualIRI());
	}

	/**
	 * Returns the strategies that apply together when an item is used as a strategy: the item itself, if it is a strategy, or the members of a
	 * coexistent rule of strategies
	 * @param modelWrapper The model
	 * @param item The item (a strategy or a rule of strategies)
	 * @param source A description of where the item is used, for the messages
	 * @return The strategies, initialized
	 * @throws MalformedOSDiModelException If the item is a group, neither a strategy nor a rule of strategies, or a rule without members or with
	 * members that are not strategies
	 * @throws UnsupportedOSDiFeatureException If the item is an alternative or sequential rule of strategies, or a rule with other rules as members
	 */
	public static Set<StrategyWrapper> strategiesTogether(ModelWrapper modelWrapper, IModelItemWrapper item, String source) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		checkStrategyOrRule(modelWrapper, item, source);
		final Set<StrategyWrapper> result = new TreeSet<>();
		if (item instanceof StrategyWrapper strategy) {
			strategy.initialize();
			result.add(strategy);
			return result;
		}
		if (!modelWrapper.getOSDiWrapper().isInstanceOf(item.getIndividualIRI(), OSDiClass.COEXISTENT_COMBINATION_RULE)) {
			throw new UnsupportedOSDiFeatureException(source + " refers to the combination rule of strategies " + item.getShortName() + ", which is not a coexistent rule. "
				+ "Only coexistent rules of strategies (all their strategies apply together) are supported here yet.");
		}
		result.addAll(members(modelWrapper, item, source));
		return result;
	}

	/**
	 * Returns the members of a rule of strategies, which must be strategies
	 * @param modelWrapper The model
	 * @param rule The rule of strategies
	 * @param source A description of where the rule is used, for the messages
	 * @return The members of the rule, initialized
	 * @throws MalformedOSDiModelException If the rule has no members in the model, or a member that is neither a strategy nor a rule of strategies
	 * @throws UnsupportedOSDiFeatureException If a member is another rule of strategies
	 */
	public static List<StrategyWrapper> members(ModelWrapper modelWrapper, IModelItemWrapper rule, String source) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Set<IModelItemWrapper> members = modelWrapper.getWrappersForProperty(rule.getIndividualIRI(), OSDiObjectProperty.HAS_COMBINED_ITEM);
		if (members.isEmpty()) {
			throw new MalformedOSDiModelException("The combination rule of strategies " + rule.getShortName() + ", which " + source + " refers to, has no members in the model (hasCombinedItem).");
		}
		final List<StrategyWrapper> result = new ArrayList<>();
		for (IModelItemWrapper member : members) {
			if (member instanceof StrategyWrapper strategy) {
				strategy.initialize();
				result.add(strategy);
			}
			else if (modelWrapper.getOSDiWrapper().isStrategyCombinationRule(member.getIndividualIRI())) {
				throw new UnsupportedOSDiFeatureException("The combination rule of strategies " + rule.getShortName() + " includes another rule of strategies, " + member.getShortName()
					+ ". Nested rules of strategies are not supported yet.");
			}
			else {
				throw new MalformedOSDiModelException("The combination rule of strategies " + rule.getShortName() + " includes " + member.getShortName() + ", which is not a strategy.");
			}
		}
		return result;
	}
}

package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

/**
 * The strategy that follows a strategy or one of its outcomes (followedByStrategy, followedOnFailureBy, followedOnSuccessBy): either a single strategy,
 * or an alternative combination rule of strategies (OSDi 1.4; a group of strategies in OSDi 1.3, phase 12 of docs/archive/osdi-1.3-design.md). In a rule of
 * alternatives, each patient receives one of its strategies, with the proportion that the strategy declares (hasProportionWithinGroup), or none of
 * them if the rule has a null option (hasNullOption). Without a null option, at most one strategy of the rule may lack a proportion: it takes the rest
 * (1 minus the sum of the proportions of the others). With a null option, every strategy declares its proportion, and the null option takes the rest.
 * <p>
 * Alternatives chosen by applicability conditions, coexistent and sequential rules, and rules with other rules as members are not supported yet as
 * the next strategy. A group (Group) is not a strategy since OSDi 1.4, so it is rejected.
 * </p>
 * @param alternatives The alternative strategies, with their proportions; the one without proportion, if any, is the last one. Empty if there is no next strategy
 * @param rule The rule of alternative strategies, if the next strategy is a rule
 * @param nullOption True if the rule has a null option, which takes the rest of the proportion
 */
public record NextStrategy(List<Alternative> alternatives, Optional<IModelItemWrapper> rule, boolean nullOption) {
    /**
     * One of the alternative strategies that may follow a strategy or an outcome
     * @param strategy The strategy
     * @param proportion The proportion of the patients who receive the strategy; empty for a single next strategy, or for the strategy of a rule that takes the rest
     */
    public record Alternative(StrategyWrapper strategy, Optional<ParameterWrapper> proportion) {}

    /** No next strategy */
    public static final NextStrategy NONE = new NextStrategy(List.of(), Optional.empty(), false);

    /**
     * Returns true if there is a next strategy (a single one or a rule of alternatives)
     * @return true if there is a next strategy
     */
    public boolean isPresent() {
        return !alternatives.isEmpty();
    }

    /**
     * Returns true if the next strategy is a rule of alternative strategies
     * @return true if the next strategy is a rule of alternative strategies
     */
    public boolean isRule() {
        return rule.isPresent();
    }

    /**
     * Returns the next strategy, if it is a single strategy
     * @return The next strategy, if it is a single strategy; empty if there is none or if it is a rule of alternatives
     */
    public Optional<StrategyWrapper> single() {
        return (isRule() || alternatives.isEmpty()) ? Optional.empty() : Optional.of(alternatives.get(0).strategy());
    }

    /**
     * Returns this next strategy, if present, or another one otherwise
     * @param other The next strategy to use if this one is not present
     * @return This next strategy, if present, or the other one
     */
    public NextStrategy or(NextStrategy other) {
        return isPresent() ? this : other;
    }

    /**
     * Returns a description of the next strategy, for the messages
     * @return The name of the strategy or of the rule
     */
    public String name() {
        if (rule.isPresent()) {
            return rule.get().getShortName();
        }
        return alternatives.isEmpty() ? "none" : alternatives.get(0).strategy().getShortName();
    }

    /**
     * Reads the strategy, or the rule of alternative strategies, that an individual points to with a property.
     * @param modelWrapper The model
     * @param individualIRI The individual (a strategy or an outcome)
     * @param property The property (followedByStrategy, followedOnFailureBy or followedOnSuccessBy)
     * @return The next strategy
     * @throws MalformedOSDiModelException If the individual points to a group, or to something that is neither a strategy nor a rule of strategies; if
     * a rule has members that are not strategies, more than one member without proportion, a member without proportion and a null option, or
     * deterministic proportions that do not add up to 1 (to at most 1 with a null option)
     * @throws UnsupportedOSDiFeatureException If the rule is not a rule of alternatives, has other rules as members, or chooses its members by their
     * applicability conditions
     */
    public static NextStrategy read(ModelWrapper modelWrapper, IRI individualIRI, OSDiObjectProperty property) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Optional<IModelItemWrapper> value = modelWrapper.getWrapperForProperty(individualIRI, property);
        if (value.isEmpty()) {
            return NONE;
        }
        final IModelItemWrapper item = value.get();
        final String source = "The next strategy of " + individualIRI.getShortForm() + " (" + property.getShortName() + ")";
        StrategyCombination.checkStrategyOrRule(modelWrapper, item, source);
        if (item instanceof StrategyWrapper strategy) {
            strategy.initialize();
            return new NextStrategy(List.of(new Alternative(strategy, Optional.empty())), Optional.empty(), false);
        }
        if (!modelWrapper.getOSDiWrapper().isInstanceOf(item.getIndividualIRI(), OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
            throw new UnsupportedOSDiFeatureException(source + " is the combination rule of strategies " + item.getShortName()
                + ", which is not a rule of alternatives. Only rules of alternative strategies are supported yet as the next strategy.");
        }
        return readAlternatives(modelWrapper, item, "which follows " + individualIRI.getShortForm(), "the next strategy of " + individualIRI.getShortForm() + " (" + property.getShortName() + ")");
    }

    /**
     * Reads a rule of alternative strategies that an item declares as its strategy (hasStrategy): each patient with the item receives one of the
     * strategies of the rule, with its proportion, or none of them with the null option (see {@link NextStrategy}).
     * @param modelWrapper The model
     * @param rule The rule of alternative strategies
     * @param ownerIRI The item that declares the rule as its strategy
     * @return The rule, as a choice among its strategies
     * @throws MalformedOSDiModelException If the rule has members that are not strategies, more than one member without proportion, a member without
     * proportion and a null option, or deterministic proportions that do not add up to 1 (to at most 1 with a null option)
     * @throws UnsupportedOSDiFeatureException If the rule has other rules as members, or chooses its members by their applicability conditions
     */
    public static NextStrategy readStrategyChoice(ModelWrapper modelWrapper, IModelItemWrapper rule, IRI ownerIRI) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        return readAlternatives(modelWrapper, rule, "which is the strategy of " + ownerIRI.getShortForm(), "the strategy of " + ownerIRI.getShortForm() + " (hasStrategy)");
    }

    /**
     * Reads the members of a rule of alternative strategies, with their proportions, and checks them.
     * @param modelWrapper The model
     * @param item The rule of alternative strategies
     * @param context How the rule is used, for the messages (e.g., "which follows X")
     * @param source Where the rule is used, for the messages of its members
     * @return The rule, as a choice among its strategies
     */
    private static NextStrategy readAlternatives(ModelWrapper modelWrapper, IModelItemWrapper item, String context, String source) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
        final String ruleName = "The rule of alternative strategies " + item.getShortName() + ", " + context;
        final boolean nullOption = wrap.getNullOption(item.getIndividualIRI()).orElse(false);
        final List<Alternative> withProportion = new ArrayList<>();
        final List<Alternative> withoutProportion = new ArrayList<>();
        double sum = 0.0;
        boolean deterministic = true;
        for (StrategyWrapper strategy : StrategyCombination.members(modelWrapper, item, source)) {
            final IRI strategyIRI = strategy.getIndividualIRI();
            if (!modelWrapper.getKnowledge().getValues(strategyIRI, OSDiObjectProperty.HAS_CONDITION_EXPRESSION).isEmpty() || !modelWrapper.getKnowledge().getValues(strategyIRI, OSDiObjectProperty.HAS_MIN_APPLICATION_AGE).isEmpty()
                    || !modelWrapper.getKnowledge().getValues(strategyIRI, OSDiObjectProperty.HAS_MAX_APPLICATION_AGE).isEmpty()) {
                throw new UnsupportedOSDiFeatureException(ruleName + ", includes " + strategy.getShortName() + ", which declares applicability conditions. "
                    + "Alternatives chosen by their applicability conditions are not supported yet.");
            }
            final Optional<ParameterWrapper> proportion = modelWrapper.getWrapperForPropertyAs(strategyIRI, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP, ParameterWrapper.class);
            if (proportion.isEmpty()) {
                withoutProportion.add(new Alternative(strategy, Optional.empty()));
                continue;
            }
            proportion.get().initialize();
            withProportion.add(new Alternative(strategy, proportion));
            if (proportion.get().getParameterNatureData() instanceof ParameterWrapper.DeterministicParameterData data) {
                sum += data.value();
            }
            else if (proportion.get().getParameterNatureData() instanceof ParameterWrapper.SecondOrderUncertaintyParameterData data) {
                sum += data.expectedValue();
            }
            else {
                deterministic = false;
            }
        }
        if (withoutProportion.size() > 1) {
            throw new MalformedOSDiModelException(ruleName + ", has several strategies without proportion: "
                + withoutProportion.stream().map(a -> a.strategy().getShortName()).toList() + ". Only one of them may take the rest.");
        }
        if (nullOption && !withoutProportion.isEmpty()) {
            throw new MalformedOSDiModelException(ruleName + ", has a null option, which takes the rest, so every strategy must declare its proportion (hasProportionWithinGroup), but "
                + withoutProportion.get(0).strategy().getShortName() + " does not.");
        }
        if (deterministic && !nullOption && withoutProportion.isEmpty() && Math.abs(sum - 1.0) > 1e-9) {
            throw new MalformedOSDiModelException(ruleName + ", has proportions that add up to " + sum + " instead of 1, and neither a strategy nor a null option (hasNullOption) takes the rest.");
        }
        if (deterministic && sum > 1.0 + 1e-9) {
            throw new MalformedOSDiModelException(ruleName + ", has proportions that add up to " + sum + ", more than 1.");
        }
        final List<Alternative> alternatives = new ArrayList<>(withProportion);
        alternatives.addAll(withoutProportion);
        return new NextStrategy(alternatives, Optional.of(item), nullOption);
    }
}

package es.ull.simulation.hta.osdi.decisiontree.verification;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.AdverseEventWrapper;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.PopulationWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyCombination;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.params.modifiers.ModifierOperation;

/**
 * The random results of the strategies of a decision tree, as the {@link ExtremeValueVerifier} needs them (P-85): the outcomes of a strategy, each
 * of its adverse events (which happens or not), the strategies of a rule of alternatives, and the explicit outcomes of a detection strategy, for the
 * individuals with and without the disease. Each one is a choice among several options, one of which may have no risk and take the rest.
 * <p>
 * A {@link Setting} makes an option certain and the rest of options of its choice impossible, and tells which costs and utilities belong only to
 * what is impossible.
 * </p>
 */
final class StrategyChoices {
    /** Data item types of a risk that is a probability in the decision tree, and can be set to 0 or 1 */
    private static final Set<OSDiDataItemType> PROBABILITIES = EnumSet.of(OSDiDataItemType.DI_PROBABILITY, OSDiDataItemType.DI_LIFETIME_PROBABILITY,
        OSDiDataItemType.DI_INCIDENCE, OSDiDataItemType.DI_PREVALENCE, OSDiDataItemType.DI_BIRTH_PREVALENCE, OSDiDataItemType.DI_PROPORTION,
        OSDiDataItemType.DI_SENSITIVITY, OSDiDataItemType.DI_SPECIFICITY);
    /** Operations that keep at 0 a probability of 0 */
    private static final Set<ModifierOperation> KEEP_ZERO = EnumSet.of(ModifierOperation.MULTIPLY, ModifierOperation.RATE_RATIO,
        ModifierOperation.TIME_HAZARD_RATIO, ModifierOperation.ODDS_RATIO);
    /**
     * Properties that do not mean that an item uses another one: inverse properties, the modification of a parameter by an effect, and the failure
     * condition of a strategy
     */
    private static final Set<OSDiObjectProperty> NOT_USES = EnumSet.of(OSDiObjectProperty.AFFECTS, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT,
        OSDiObjectProperty.CAUSES_FAIL_OF, OSDiObjectProperty.FAILS_IF, OSDiObjectProperty.FOLLOWS_STRATEGY,
        OSDiObjectProperty.HAS_DEPENDANT_CALCULATED_PARAMETER, OSDiObjectProperty.INCLUDED_BY_MODEL, OSDiObjectProperty.INCLUDES_MODEL_ITEM);
    /** Prefix of the names of the inverse properties */
    private static final String INVERSE_PREFIX = "IS_";

    /**
     * The use of an item by another one
     * @param user The item that uses the other one
     * @param used The item that is used
     */
    private record Use(IRI user, IRI used) {}

    /**
     * An option of a choice
     * @param name The name of the option, for the messages
     * @param risks The probability of the option for each status of the patient (with and without the disease in a detection strategy, only one status
     * otherwise); empty if the option takes the rest
     */
    private record Option(String name, List<Optional<ParameterWrapper>> risks) {}

    /**
     * A choice among several options
     * @param options The options
     * @param uses Given the impossible options, the uses of items that only they need
     */
    private record Choice(List<Option> options, Function<Set<Option>, Set<Use>> uses) {
        int statuses() {
            return options.get(0).risks().size();
        }

        /** Names of the risks of the options for a status */
        Set<String> risks(int status) {
            final Set<String> names = new TreeSet<>();
            options.forEach(option -> option.risks().get(status).ifPresent(risk -> names.add(risk.getShortName())));
            return names;
        }

        /** Number of options with a risk for a status */
        long count(int status, String risk) {
            return options.stream().filter(option -> option.risks().get(status).filter(r -> r.getShortName().equals(risk)).isPresent()).count();
        }

        /** True if an option takes the rest for a status */
        boolean hasDefault(int status) {
            return options.stream().anyMatch(option -> option.risks().get(status).isEmpty());
        }
    }

    /**
     * The values that make an option certain and the rest of options of its choice impossible
     * @param name What is certain, for the messages
     * @param certain The short names of the risks to set to 1
     * @param impossible The short names of the risks to set to 0
     * @param unchanged The short names of the calculated risks of other choices, which keep their value although they depend on a risk of this one
     * @param subtracted The magnitudes that an effect subtracts from each risk of this setting: the modified risk may be out of [0, 1] (OSDi-D3)
     * @param irrelevantPayoffs The short names of the costs and utilities that belong only to what is impossible
     * @param notChecked The reasons why some impossible options are not considered as such
     */
    record Setting(String name, Set<String> certain, Set<String> impossible, Set<String> unchanged, Map<String, Set<String>> subtracted,
            Set<String> irrelevantPayoffs, List<String> notChecked) {}

    /** The model */
    private final ModelWrapper modelWrapper;
    /** The items of the model */
    private final Collection<IModelItemWrapper> items;
    /** The operations that the effects of the model apply to each parameter, by its short name */
    private final Map<String, Set<ModifierOperation>> operations = new TreeMap<>();
    /** The short names of the magnitudes that the effects of the model subtract from each parameter, by its short name */
    private final Map<String, Set<String>> subtracted = new TreeMap<>();
    /** Short names of the magnitudes of the effects */
    private final Set<String> magnitudes;
    /** The other risks that must be 0 when a risk of the progression of the disease is 1 */
    private final Function<String, Set<String>> diseaseAlternatives;
    /** The choices of the model */
    private final List<Choice> choices = new ArrayList<>();
    /** The settings of the choices */
    private final List<Setting> settings = new ArrayList<>();
    /** The options that cannot be made certain, with the reason */
    private final List<String> notChecked = new ArrayList<>();
    /** The items that each item uses */
    private final Map<IRI, Set<IRI>> uses = new LinkedHashMap<>();
    /**
     * The items that the model always needs: those that no other item uses, and the population, the disease, its progressions and the interventions,
     * which may use each other (e.g., the disease has an intervention whose test detects the disease)
     */
    private final Set<IRI> roots = new HashSet<>();

    /**
     * Reads the choices of the strategies of a model
     * @param modelWrapper The model
     * @param effects The effects of the model
     * @param magnitudes The short names of the magnitudes of the effects
     * @param diseaseAlternatives For each risk of the progression of the disease, the other risks that must be 0 when it is 1; empty for other parameters
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    StrategyChoices(ModelWrapper modelWrapper, Collection<EffectWrapper> effects, Set<String> magnitudes, Function<String, Set<String>> diseaseAlternatives)
            throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        this.modelWrapper = modelWrapper;
        this.items = modelWrapper.getAndInitializeModelItems();
        this.magnitudes = magnitudes;
        this.diseaseAlternatives = diseaseAlternatives;
        for (EffectWrapper effect : effects) {
            for (IModelItemWrapper item : effect.getModifiedItems()) {
                if (effect.getOperation(item) != null) {
                    operations.computeIfAbsent(item.getShortName(), key -> EnumSet.noneOf(ModifierOperation.class)).add(effect.getOperation(item));
                    if (ModifierOperation.SUBTRACT.equals(effect.getOperation(item)) && effect.getEffectMagnitude() != null) {
                        subtracted.computeIfAbsent(item.getShortName(), key -> new TreeSet<>()).add(effect.getEffectMagnitude().getShortName());
                    }
                }
            }
        }
        for (IModelItemWrapper item : items) {
            try {
                if (item instanceof StrategyWrapper strategy) {
                    addAdverseEvents(strategy);
                    addOutcomes(strategy);
                }
                else if (StrategyCombination.isAlternativeRule(modelWrapper, item)) {
                    addRule(item);
                }
            } catch (MalformedOSDiModelException | UnsupportedOSDiFeatureException e) {
                // The tree was generated, so it does not use this item
                notChecked.add("the results of " + item.getShortName() + ", which the tree does not use: " + e.getMessage());
            }
        }
        // A choice without risks is not random (e.g., a failure produced by a health condition)
        choices.removeIf(choice -> {
            for (int status = 0; status < choice.statuses(); status++) {
                if (!choice.risks(status).isEmpty()) {
                    return false;
                }
            }
            return true;
        });
        if (choices.isEmpty()) {
            return;
        }
        readUses();
        for (Choice choice : choices) {
            for (Option option : choice.options()) {
                if (choice.statuses() == 1) {
                    addSetting(choice, option, option.name(), List.of(0));
                }
                else {
                    addSetting(choice, option, option.name() + " with the disease", List.of(0));
                    addSetting(choice, option, option.name() + " without the disease", List.of(1));
                    // An outcome is only impossible if it is so with and without the disease
                    addSetting(choice, option, option.name(), List.of(0, 1));
                }
            }
        }
    }

    /**
     * Adds a choice for each adverse event of a strategy, which happens or not. If the strategy fails if the adverse event happens, what follows its
     * failure depends on the adverse event too, and what follows its success depends on its absence.
     */
    private void addAdverseEvents(StrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (!strategy.hasAdverseEvents()) {
            return;
        }
        final IRI iri = strategy.getIndividualIRI();
        final List<StrategyWrapper.Outcome> outcomes = (strategy instanceof DetectionStrategyWrapper) ? List.of() : strategy.getOutcomes();
        for (AdverseEventWrapper adverseEvent : strategy.getAdverseEvents()) {
            final Option happens = new Option(adverseEvent.getShortName(), List.of(Optional.of(adverseEvent.getRisk())));
            final Option doesNotHappen = new Option("No " + adverseEvent.getShortName(), List.of(Optional.empty()));
            final Optional<StrategyWrapper.Outcome> failure = outcomes.stream()
                .filter(o -> o.failureCondition().map(IModelItemWrapper::getIndividualIRI).filter(adverseEvent.getIndividualIRI()::equals).isPresent()).findFirst();
            choices.add(new Choice(List.of(happens, doesNotHappen), impossible -> {
                final Set<Use> result = new HashSet<>();
                if (impossible.contains(happens)) {
                    result.add(new Use(iri, adverseEvent.getIndividualIRI()));
                }
                if (failure.isPresent()) {
                    final Set<IRI> next = new HashSet<>();
                    final Set<IRI> possibleNext = new HashSet<>();
                    for (StrategyWrapper.Outcome outcome : outcomes) {
                        final boolean isImpossible = impossible.contains(outcome == failure.get() ? happens : doesNotHappen);
                        nextItem(outcome.next()).ifPresent((isImpossible ? next : possibleNext)::add);
                    }
                    next.removeAll(possibleNext);
                    next.forEach(item -> result.add(new Use(iri, item)));
                }
                return result;
            }));
        }
    }

    /**
     * Adds the choice among the outcomes of a strategy
     */
    private void addOutcomes(StrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final IRI iri = strategy.getIndividualIRI();
        final List<Option> options = new ArrayList<>();
        // The items that each outcome needs: itself, if it is explicit, and the strategy or rule that follows it
        final Map<Option, IRI> outcomeItems = new LinkedHashMap<>();
        final Map<Option, IRI> nextItems = new LinkedHashMap<>();
        if (strategy instanceof DetectionStrategyWrapper detection) {
            for (DetectionStrategyWrapper.DetectionOutcome outcome : detection.getDetectionOutcomes()) {
                final Option option = new Option(outcome.name(), List.of(outcome.riskIfDiseased(), outcome.riskIfNotDiseased()));
                options.add(option);
                outcomeItems.put(option, outcome.wrapper().getIndividualIRI());
                outcome.nextStrategy().ifPresent(next -> nextItems.put(option, next.getIndividualIRI()));
            }
        }
        else {
            for (StrategyWrapper.Outcome outcome : strategy.getOutcomes()) {
                // The path decides whether a failure produced by a health condition happens
                if (outcome.failureCondition().isPresent()) {
                    return;
                }
                final Option option = new Option(outcome.name(), List.of(outcome.risk()));
                options.add(option);
                outcome.wrapper().ifPresent(wrapper -> outcomeItems.put(option, wrapper.getIndividualIRI()));
                nextItem(outcome.next()).ifPresent(next -> nextItems.put(option, next));
            }
        }
        if (options.isEmpty()) {
            return;
        }
        choices.add(new Choice(options, impossible -> {
            final Set<Use> result = new HashSet<>();
            final Set<IRI> possibleNext = new HashSet<>();
            options.stream().filter(option -> !impossible.contains(option) && nextItems.containsKey(option)).forEach(option -> possibleNext.add(nextItems.get(option)));
            for (Option option : impossible) {
                if (outcomeItems.containsKey(option)) {
                    result.add(new Use(iri, outcomeItems.get(option)));
                }
                if (nextItems.containsKey(option) && !possibleNext.contains(nextItems.get(option))) {
                    result.add(new Use(iri, nextItems.get(option)));
                }
            }
            return result;
        }));
    }

    /**
     * Adds the choice among the strategies of a rule of alternatives
     */
    private void addRule(IModelItemWrapper rule) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final NextStrategy alternatives = NextStrategy.readStrategyChoice(modelWrapper, rule, rule.getIndividualIRI());
        final Map<Option, IRI> strategies = new LinkedHashMap<>();
        for (NextStrategy.Alternative alternative : alternatives.alternatives()) {
            strategies.put(new Option(alternative.strategy().getShortName() + " in " + rule.getShortName(), List.of(alternative.proportion())), alternative.strategy().getIndividualIRI());
        }
        final List<Option> options = new ArrayList<>(strategies.keySet());
        if (alternatives.nullOption()) {
            options.add(new Option("The null option of " + rule.getShortName(), List.of(Optional.empty())));
        }
        choices.add(new Choice(options, impossible -> {
            final Set<Use> result = new HashSet<>();
            impossible.stream().filter(strategies::containsKey).forEach(option -> result.add(new Use(rule.getIndividualIRI(), strategies.get(option))));
            return result;
        }));
    }

    /**
     * Returns the item that follows an outcome: a strategy or a rule of alternatives
     */
    private static Optional<IRI> nextItem(NextStrategy next) {
        return next.rule().map(IModelItemWrapper::getIndividualIRI).or(() -> next.single().map(IModelItemWrapper::getIndividualIRI));
    }

    /**
     * Adds the setting that makes an option certain for some statuses, unless it is not possible
     * @param choice The choice
     * @param option The option
     * @param name What is certain, for the messages
     * @param statuses The statuses for which the option is certain
     * @throws MalformedOSDiModelException If a parameter is malformed
     */
    private void addSetting(Choice choice, Option option, String name, List<Integer> statuses) throws MalformedOSDiModelException {
        final Set<String> certain = new TreeSet<>();
        final Set<String> impossible = new TreeSet<>();
        final List<String> reasons = new ArrayList<>();
        for (int status : statuses) {
            for (Option other : choice.options()) {
                if (other.risks().get(status).isPresent()) {
                    final ParameterWrapper risk = other.risks().get(status).get();
                    (other == option ? certain : impossible).add(risk.getShortName());
                    if (!PROBABILITIES.contains(risk.getDataItemType())) {
                        reasons.add(risk.getShortName() + " is not a probability (" + risk.getDataItemType() + ")");
                    }
                    if (magnitudes.contains(risk.getShortName())) {
                        reasons.add(risk.getShortName() + " is also the magnitude of an effect");
                    }
                }
            }
        }
        if (certain.isEmpty() && impossible.isEmpty()) {
            return;
        }
        // A risk may take part in other choices too: the rest of their options are 0 when it is 1
        for (String risk : certain) {
            impossible.addAll(diseaseAlternatives.apply(risk));
            for (Choice other : choices) {
                for (int status = 0; status < other.statuses(); status++) {
                    if (other.risks(status).contains(risk)) {
                        impossible.addAll(other.risks(status));
                        impossible.remove(risk);
                    }
                    if (other.count(status, risk) > 1) {
                        reasons.add("several options share the risk " + risk);
                    }
                }
            }
        }
        if (certain.stream().anyMatch(impossible::contains)) {
            reasons.add("some risks should be 0 and 1 at the same time: " + certain.stream().filter(impossible::contains).toList());
        }
        // One of the options of each choice must happen
        for (Choice other : choices) {
            for (int status = 0; status < other.statuses(); status++) {
                final Set<String> risks = other.risks(status);
                if (!risks.isEmpty() && !other.hasDefault(status) && impossible.containsAll(risks)) {
                    reasons.add("no option of another choice would be possible: " + risks);
                }
            }
        }
        if (!reasons.isEmpty()) {
            reasons.stream().distinct().forEach(reason -> notChecked.add(name + ", since " + reason));
            return;
        }
        final List<String> notImpossible = new ArrayList<>();
        final Set<Option> impossibleOptions = new HashSet<>();
        if (statuses.size() == choice.statuses()) {
            for (Option other : choice.options()) {
                if (other != option) {
                    final Optional<String> reason = statuses.stream().map(status -> whyPossible(choice, option, other, status)).flatMap(Optional::stream).findFirst();
                    if (reason.isEmpty()) {
                        impossibleOptions.add(other);
                    }
                    else {
                        notImpossible.add(other.name() + " when " + name + " is certain, since " + reason.get());
                    }
                }
            }
        }
        final Map<String, Set<String>> settingSubtracted = new TreeMap<>(subtracted);
        settingSubtracted.keySet().removeIf(risk -> !certain.contains(risk) && !impossible.contains(risk));
        settings.add(new Setting(name, certain, impossible, calculatedRisksOfOtherChoices(certain, impossible), settingSubtracted, impossibleOptions.isEmpty() ? Set.of() : irrelevantPayoffs(choice.uses().apply(impossibleOptions)), notImpossible));
    }

    /**
     * Returns the calculated risks of the choices that a setting does not change. They may depend on the risks of the setting (e.g., the efficacy of a
     * treatment as a difference with another one), but only one choice changes at a time.
     * @param certain The short names of the risks of the setting that are 1
     * @param impossible The short names of the risks of the setting that are 0
     * @return The short names of the calculated risks
     */
    private Set<String> calculatedRisksOfOtherChoices(Set<String> certain, Set<String> impossible) {
        final Set<String> calculated = new TreeSet<>();
        final Set<String> changed = new TreeSet<>();
        for (Choice choice : choices) {
            for (int status = 0; status < choice.statuses(); status++) {
                final Set<String> risks = choice.risks(status);
                if (risks.stream().anyMatch(risk -> certain.contains(risk) || impossible.contains(risk))) {
                    changed.addAll(risks);
                }
                for (Option option : choice.options()) {
                    option.risks().get(status).filter(risk -> risk.getParameterNatureData() instanceof ParameterWrapper.CalculatedParameterData)
                        .ifPresent(risk -> calculated.add(risk.getShortName()));
                }
            }
        }
        calculated.removeAll(changed);
        return calculated;
    }

    /**
     * Returns the reason why an option may happen although another one of its choice is certain: an effect modifies the risks
     * @param choice The choice
     * @param certain The certain option
     * @param other Another option
     * @param status The status of the patient
     * @return The reason, or empty if the option is impossible
     */
    private Optional<String> whyPossible(Choice choice, Option certain, Option other, int status) {
        final Optional<ParameterWrapper> risk = other.risks().get(status);
        if (risk.isPresent()) {
            return keepsZero(risk.get()) ? Optional.empty() : Optional.of("an effect may increase " + risk.get().getShortName());
        }
        // The option takes the rest: nothing, unless an effect changes the risk that is 1
        final Optional<ParameterWrapper> certainRisk = certain.risks().get(status);
        if (certainRisk.isPresent() && operations.containsKey(certainRisk.get().getShortName())) {
            return Optional.of("an effect modifies " + certainRisk.get().getShortName());
        }
        return choice.options().stream().map(option -> option.risks().get(status)).flatMap(Optional::stream).filter(r -> !keepsZero(r)).findFirst()
            .map(r -> "an effect modifies " + r.getShortName());
    }

    /**
     * Returns true if a risk of 0 is still 0 with the effects of the model
     */
    private boolean keepsZero(ParameterWrapper risk) {
        return KEEP_ZERO.containsAll(operations.getOrDefault(risk.getShortName(), Set.of()));
    }

    /**
     * Reads which items use each item, from the object properties of the individuals and the expressions of the calculated parameters
     */
    private void readUses() {
        final Set<IRI> all = new HashSet<>();
        items.forEach(item -> all.add(item.getIndividualIRI()));
        roots.addAll(all);
        for (IModelItemWrapper item : items) {
            final Set<IRI> used = new HashSet<>();
            for (OSDiObjectProperty property : OSDiObjectProperty.values()) {
                if (property.isCore() && !NOT_USES.contains(property) && !property.name().startsWith(INVERSE_PREFIX)) {
                    used.addAll(modelWrapper.getOSDiWrapper().getValues(item.getIndividualIRI(), property));
                }
            }
            if (item instanceof ParameterWrapper parameter && parameter.getParameterNatureData() instanceof ParameterWrapper.CalculatedParameterData data) {
                data.dependantParameters().forEach(dependency -> used.add(dependency.getIndividualIRI()));
            }
            used.retainAll(all);
            used.remove(item.getIndividualIRI());
            uses.put(item.getIndividualIRI(), used);
            roots.removeAll(used);
        }
        for (IModelItemWrapper item : items) {
            if (item instanceof PopulationWrapper || item instanceof DiseaseWrapper || item instanceof ClinicalProgressionWrapper || item instanceof InterventionWrapper) {
                roots.add(item.getIndividualIRI());
            }
        }
    }

    /**
     * Returns the items that the model needs, directly or not, if some uses are impossible
     * @param impossible The impossible uses
     * @return The items that are needed
     */
    private Set<IRI> needed(Set<Use> impossible) {
        final Set<IRI> needed = new HashSet<>(roots);
        final Deque<IRI> pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            final IRI user = pending.pop();
            for (IRI used : uses.getOrDefault(user, Set.of())) {
                if (!impossible.contains(new Use(user, used)) && needed.add(used)) {
                    pending.push(used);
                }
            }
        }
        return needed;
    }

    /**
     * Returns the costs and utilities that only impossible uses need
     * @param impossible The impossible uses
     * @return The short names of the costs, utilities and disutilities
     * @throws MalformedOSDiModelException If a parameter is malformed
     */
    private Set<String> irrelevantPayoffs(Set<Use> impossible) throws MalformedOSDiModelException {
        final Set<IRI> always = needed(Set.of());
        final Set<IRI> now = needed(impossible);
        final Set<String> payoffs = new TreeSet<>();
        for (IModelItemWrapper item : items) {
            if (item instanceof ParameterWrapper parameter && always.contains(item.getIndividualIRI()) && !now.contains(item.getIndividualIRI())) {
                switch (parameter.getParameterGroup()) {
                    case COST, UTILITY, DISUTILITY -> payoffs.add(parameter.getShortName());
                    default -> {
                        // Only the costs and utilities are changed
                    }
                }
            }
        }
        return payoffs;
    }

    /**
     * Returns the settings that make certain an option of each choice
     * @return The settings, in the order of the items of the model
     */
    List<Setting> getSettings() {
        return settings;
    }

    /**
     * Returns the options that cannot be made certain
     * @return The options, with the reason
     */
    List<String> getNotChecked() {
        return notChecked;
    }

    /**
     * Returns the risks that some setting changes
     * @return The short names of the risks
     */
    Set<String> getRisks() {
        final Set<String> risks = new TreeSet<>();
        for (Setting setting : settings) {
            risks.addAll(setting.certain());
            risks.addAll(setting.impossible());
        }
        return risks;
    }
}

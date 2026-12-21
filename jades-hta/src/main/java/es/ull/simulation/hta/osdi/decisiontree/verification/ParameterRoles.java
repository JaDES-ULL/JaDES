package es.ull.simulation.hta.osdi.decisiontree.verification;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.decisiontree.SingleDiseaseAndPopulationModel;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWithUtilityWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.PathwayWrapper;
import es.ull.simulation.hta.osdi.ontology.ProgressionCombinationRuleType;
import es.ull.simulation.hta.osdi.ontology.ProgressionCombinationRuleWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyOutcomeWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.params.modifiers.ModifierOperation;

/**
 * The role of each parameter of a decision tree, as the {@link ExtremeValueVerifier} needs it. The role comes from the model, not from the
 * group of the parameter in the Excel file, since that group does not tell rates, hazard ratios or factors (P-50).
 */
final class ParameterRoles {
    /** Data item types of a risk that is a probability, and can be set to 0 or 1 */
    private static final Set<OSDiDataItemType> PROBABILITIES = EnumSet.of(OSDiDataItemType.DI_PROBABILITY, OSDiDataItemType.DI_LIFETIME_PROBABILITY,
        OSDiDataItemType.DI_INCIDENCE, OSDiDataItemType.DI_PREVALENCE, OSDiDataItemType.DI_BIRTH_PREVALENCE, OSDiDataItemType.DI_PROPORTION);
    /** Operations whose neutral magnitude is 1 */
    private static final Set<ModifierOperation> NEUTRAL_ONE = EnumSet.of(ModifierOperation.MULTIPLY, ModifierOperation.RATE_RATIO,
        ModifierOperation.TIME_HAZARD_RATIO, ModifierOperation.ODDS_RATIO);
    /** Data item types of the parameters that characterize a detection test, which no scenario changes */
    private static final Set<OSDiDataItemType> DETECTION = EnumSet.of(OSDiDataItemType.DI_SENSITIVITY, OSDiDataItemType.DI_SPECIFICITY);

    /**
     * A risk of the progression of the disease
     * @param name The short name of the parameter
     * @param probability True if the risk is a probability (it can be set to 1); false if it is a rate (it can only be set to 0)
     * @param alternatives The short names of the risks of the other progressions of its sets of alternatives, if any: they must be 0 when
     * this risk is 1
     */
    record DiseaseRisk(String name, boolean probability, Set<String> alternatives) {}

    /** Short names of the costs */
    private final Set<String> costs = new TreeSet<>();
    /** Short names of the utilities */
    private final Set<String> utilities = new TreeSet<>();
    /** Short names of the disutilities */
    private final Set<String> disutilities = new TreeSet<>();
    /** The magnitudes of the effects on costs, with the value that keeps the modified cost at 0 */
    private final Map<String, Double> zeroCostMagnitudes = new TreeMap<>();
    /** The magnitudes of the effects on utilities and disutilities, with the value that keeps a modified utility at 1 and a disutility at 0 */
    private final Map<String, Double> perfectHealthMagnitudes = new TreeMap<>();
    /** The risks of the progression of the disease, by short name */
    private final Map<String, DiseaseRisk> diseaseRisks = new TreeMap<>();
    /** Short names of the risks of the progression that cannot be set to 0 (e.g., a time to event) */
    private final Set<String> risksWithoutZero = new TreeSet<>();
    /** Short names of the risks of the progression that cannot be set to 0 */
    private final Set<String> risksWithoutZeroNames = new TreeSet<>();
    /** The sets of alternative progressions without null progression: one of them always happens, so their risks cannot all be 0 */
    private final List<String> exhaustiveAlternatives = new ArrayList<>();
    /** The progression that the interventions target, if any: it always happens (the tree starts with it) */
    private final Optional<String> targetProgression;
    /** The neutral value of the magnitude of each effect, by short name of the magnitude */
    private final Map<String, Double> neutralMagnitudes = new LinkedHashMap<>();
    /** Short names of the magnitudes of every effect, neutral or not */
    private final Set<String> magnitudes = new TreeSet<>();
    /** The effects whose magnitude has no neutral value, with the reason */
    private final List<String> effectsWithoutNeutral = new ArrayList<>();
    /** The effects that replace the value of a parameter */
    private final List<String> replacingEffects = new ArrayList<>();
    /** The effects that change the mortality (instant death, increased mortality rate, life expectancy reduction) and are not caused by a health condition */
    private final List<String> mortalityEffects = new ArrayList<>();
    /** The utilities and disutilities of interventions, strategies and outcomes of strategies, which do not depend on the disease */
    private final Set<String> armUtilities = new TreeSet<>();
    /** The random results of the strategies */
    private final StrategyChoices strategyChoices;
    /** Short names of the parameters whose role is unknown */
    private final Set<String> unclassified = new TreeSet<>();

    /**
     * Classifies the parameters of a model
     * @param model A decision tree model
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     * @throws MalformedSimulationModelException If the model is malformed
     */
    ParameterRoles(SingleDiseaseAndPopulationModel model) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final List<EffectWrapper> effects = new ArrayList<>();
        final List<ProgressionCombinationRuleWrapper> alternativeRules = new ArrayList<>();
        // The risks of each progression, and every risk of the disease
        final Map<ClinicalProgressionWrapper, Set<ParameterWrapper>> progressionRisks = new LinkedHashMap<>();
        final Set<ParameterWrapper> risks = new TreeSet<>();
        for (IModelItemWrapper item : model.getModelWrapper().getAndInitializeModelItems()) {
            if (item instanceof EffectWrapper effect) {
                effects.add(effect);
            }
            else if (item instanceof ClinicalProgressionWrapper progression) {
                final Set<ParameterWrapper> own = progressionRisks(model, progression);
                progressionRisks.put(progression, own);
                risks.addAll(own);
            }
            else if (item instanceof PathwayWrapper pathway) {
                risks.addAll(pathwayRisks(model, pathway));
            }
            else if (item instanceof ProgressionCombinationRuleWrapper rule && ProgressionCombinationRuleType.ALTERNATIVE.equals(rule.getCombinationType())) {
                alternativeRules.add(rule);
            }
            if ((item instanceof StrategyWrapper || item instanceof StrategyOutcomeWrapper) && item instanceof IModelItemWithUtilityWrapper withUtility) {
                withUtility.getUtilities().forEach(utility -> armUtilities.add(utility.getShortName()));
            }
        }
        for (InterventionWrapper intervention : model.getInterventions()) {
            model.getModelWrapper().getWrappersForPropertyAs(intervention.getIndividualIRI(), OSDiObjectProperty.HAS_UTILITY, ParameterWrapper.class)
                .forEach(utility -> armUtilities.add(utility.getShortName()));
        }
        // TODO(P-83): the epidemiological parameters of the population that are not parameters of the disease are assumed to be of the disease
        // since P-82, but they are not risks of the verification yet: with a birth prevalence of 1, the calculated specificity of the biotinidase
        // example divides by zero
        for (ParameterWrapper epidemiological : model.getPopulationWrapper().getEpidemiologicalCharacterizationOfDisease(model.getDiseaseWrapper())) {
            if (model.getModelWrapper().getWrappersForProperty(epidemiological.getIndividualIRI(), OSDiObjectProperty.IS_PARAMETER_OF).contains(model.getDiseaseWrapper())) {
                risks.add(epidemiological);
            }
        }
        risks.addAll(model.getPopulationWrapper().getInitialProportions().values());
        targetProgression = model.getDiseaseGenerator().getTargetProgression().map(IModelItemWrapper::getShortName);

        for (EffectWrapper effect : effects) {
            classifyEffect(effect);
        }
        classifyRisks(risks, alternativesOf(alternativeRules, progressionRisks));
        strategyChoices = new StrategyChoices(model.getModelWrapper(), effects, magnitudes,
            name -> diseaseRisks.containsKey(name) ? diseaseRisks.get(name).alternatives() : Set.of());
        classifyParameters(model);
    }

    /**
     * Returns the risks of a progression: its risk characterization, which is a parameter or a pathway, and the proportion of the population
     * that starts with the progression (OSDi-A20)
     * @param model A decision tree model
     * @param progression A progression of the model
     * @return The risks of the progression
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private static Set<ParameterWrapper> progressionRisks(SingleDiseaseAndPopulationModel model, ClinicalProgressionWrapper progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<ParameterWrapper> own = new TreeSet<>();
        for (IModelItemWrapper risk : progression.getProgressionRisks()) {
            if (risk instanceof ParameterWrapper parameter) {
                own.add(parameter);
            }
            else if (risk instanceof PathwayWrapper pathway) {
                own.addAll(pathwayRisks(model, pathway));
            }
        }
        own.addAll(model.getModelWrapper().getWrappersForPropertyAs(progression.getIndividualIRI(), OSDiObjectProperty.HAS_INITIAL_PROPORTION, ParameterWrapper.class));
        return own;
    }

    /**
     * Returns, for each risk of a progression in a set of alternatives, the risks of the other progressions of the set; registers the sets of
     * alternatives without a null progression as exhaustive
     * @param alternativeRules The rules of alternatives of the model
     * @param progressionRisks The risks of each progression
     * @return The risks of the alternatives of each risk
     */
    private Map<String, Set<String>> alternativesOf(List<ProgressionCombinationRuleWrapper> alternativeRules, Map<ClinicalProgressionWrapper, Set<ParameterWrapper>> progressionRisks) {
        final Map<String, Set<String>> alternativesOf = new TreeMap<>();
        for (ProgressionCombinationRuleWrapper rule : alternativeRules) {
            final Set<String> members = new TreeSet<>();
            for (ClinicalProgressionWrapper progression : rule.getProgressions()) {
                progressionRisks.getOrDefault(progression, Set.of()).forEach(risk -> members.add(risk.getShortName()));
            }
            for (String member : members) {
                final Set<String> others = new TreeSet<>(members);
                others.remove(member);
                alternativesOf.computeIfAbsent(member, key -> new TreeSet<>()).addAll(others);
            }
            if (!rule.hasNullProgression().orElse(false)) {
                exhaustiveAlternatives.add(rule.getShortName());
            }
        }
        return alternativesOf;
    }

    /**
     * Classifies the risks of the disease into probabilities, rates and risks that cannot be set to 0
     * @param risks The risks of the disease
     * @param alternativesOf The risks of the alternatives of each risk
     */
    private void classifyRisks(Set<ParameterWrapper> risks, Map<String, Set<String>> alternativesOf) {
        for (ParameterWrapper risk : risks) {
            final String name = risk.getShortName();
            if (magnitudes.contains(name)) {
                continue;
            }
            final OSDiDataItemType type = risk.getDataItemType();
            final Set<String> alternatives = alternativesOf.getOrDefault(name, Set.of());
            if (type != null && PROBABILITIES.contains(type)) {
                diseaseRisks.put(name, new DiseaseRisk(name, true, alternatives));
            }
            else if (OSDiDataItemType.DI_RATE.equals(type)) {
                diseaseRisks.put(name, new DiseaseRisk(name, false, alternatives));
            }
            else {
                risksWithoutZero.add(name + " (" + type + ")");
                risksWithoutZeroNames.add(name);
            }
        }
    }

    /**
     * Classifies the parameters of the model by their group: costs, utilities, disutilities and parameters whose role is unknown
     * @param model A decision tree model
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     * @throws MalformedSimulationModelException If the model is malformed
     */
    private void classifyParameters(SingleDiseaseAndPopulationModel model) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException, MalformedSimulationModelException {
        final Set<String> strategyRisks = strategyChoices.getRisks();
        for (ParameterWrapper param : model.getParameters()) {
            final String name = param.getShortName();
            switch (param.getParameterGroup()) {
                case COST -> costs.add(name);
                case UTILITY -> utilities.add(name);
                case DISUTILITY -> disutilities.add(name);
                case ATTRIBUTE, LIFE_EXPECTANCY -> {
                    // They keep their value in every scenario
                }
                default -> {
                    // A parameter that no scenario changes, whatever its group (P-50): not a risk of the progression, nor of a result of a strategy, nor
                    // the magnitude of an effect, nor a property of a detection test
                    if (!diseaseRisks.containsKey(name) && !risksWithoutZeroNames.contains(name) && !magnitudes.contains(name)
                            && !strategyRisks.contains(name) && !DETECTION.contains(param.getDataItemType())) {
                        unclassified.add(name);
                    }
                }
            }
        }
        // The base utility of the population, synthetic if the population declares none, is a utility, and the life expectancy (also synthetic
        // if the population declares none) keeps its value
        utilities.add(model.getBaseUtility().getShortName());
        unclassified.remove(model.getLifeExpectancy().getShortName());
    }

    /**
     * Returns the risks of a pathway: its risk characterization parameters and, in the canonical form, its transition risk
     * @param model A decision tree model
     * @param pathway A pathway of the model
     * @return The risks of the pathway
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private static Set<ParameterWrapper> pathwayRisks(SingleDiseaseAndPopulationModel model, PathwayWrapper pathway) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final Set<ParameterWrapper> risks = new TreeSet<>(pathway.getRiskParameters());
        risks.addAll(model.getModelWrapper().getWrappersForPropertyAs(pathway.getIndividualIRI(), OSDiObjectProperty.HAS_TRANSITION_RISK, ParameterWrapper.class));
        return risks;
    }

    /**
     * Finds the neutral value of the magnitude of an effect, or the reason why it has none, and its extreme values when it modifies costs or
     * utilities
     * @param effect An effect
     * @throws MalformedOSDiModelException If a modified parameter is malformed
     */
    private void classifyEffect(EffectWrapper effect) throws MalformedOSDiModelException {
        if (effect.getEffectMagnitude() != null) {
            magnitudes.add(effect.getEffectMagnitude().getShortName());
        }
        switch (effect.getEffectType()) {
            case STRATEGY_REPLACEMENT_EFFECT -> effectsWithoutNeutral.add(effect.getShortName() + " replaces strategies");
            case INSTANT_DEATH_EFFECT, LIFE_EXPECTANCY_REDUCTION_EFFECT -> {
                addMortalityEffect(effect);
                addNeutral(effect, 0.0);
            }
            case MORTALITY_RATE_EFFECT -> {
                addMortalityEffect(effect);
                addNeutral(effect, 1.0);
            }
            default -> {
                final Set<ModifierOperation> operations = EnumSet.noneOf(ModifierOperation.class);
                for (IModelItemWrapper item : effect.getModifiedItems()) {
                    final ModifierOperation operation = effect.getOperation(item);
                    if (operation != null) {
                        operations.add(operation);
                        addExtremeValues(effect, item, operation);
                    }
                }
                if (operations.contains(ModifierOperation.REPLACE)) {
                    replacingEffects.add(effect.getShortName());
                    effectsWithoutNeutral.add(effect.getShortName() + " replaces the value of a parameter");
                }
                else if (operations.isEmpty()) {
                    effectsWithoutNeutral.add(effect.getShortName() + " modifies no parameter");
                }
                else if (NEUTRAL_ONE.containsAll(operations)) {
                    addNeutral(effect, 1.0);
                }
                else if (operations.equals(EnumSet.of(ModifierOperation.SUBTRACT))) {
                    addNeutral(effect, 0.0);
                }
                else {
                    effectsWithoutNeutral.add(effect.getShortName() + " multiplies and subtracts with the same magnitude " + operations);
                }
            }
        }
    }

    /**
     * Records the value of the magnitude of an effect that keeps a modified cost at 0 (zero costs), or a modified utility at 1 and a modified
     * disutility at 0 (perfect health). A magnitude that multiplies a cost or a disutility keeps it at 0 whatever its value.
     * @param effect An effect
     * @param item An item modified by the effect
     * @param operation The operation that the effect applies to the item
     * @throws MalformedOSDiModelException If the modified parameter is malformed
     */
    private void addExtremeValues(EffectWrapper effect, IModelItemWrapper item, ModifierOperation operation) throws MalformedOSDiModelException {
        if (!(item instanceof ParameterWrapper parameter) || effect.getEffectMagnitude() == null) {
            return;
        }
        final String magnitude = effect.getEffectMagnitude().getShortName();
        switch (parameter.getParameterGroup()) {
            case COST -> {
                if (!ModifierOperation.MULTIPLY.equals(operation)) {
                    zeroCostMagnitudes.put(magnitude, 0.0);
                }
            }
            case UTILITY -> perfectHealthMagnitudes.put(magnitude, ModifierOperation.SUBTRACT.equals(operation) ? 0.0 : 1.0);
            case DISUTILITY -> {
                if (!ModifierOperation.MULTIPLY.equals(operation)) {
                    perfectHealthMagnitudes.put(magnitude, 0.0);
                }
            }
            default -> {
                // Effects on other parameters do not take part in these scenarios
            }
        }
    }

    /**
     * Records an effect on the mortality, unless only health conditions cause it
     * @param effect An effect on the mortality
     */
    private void addMortalityEffect(EffectWrapper effect) {
        if (effect.getCauses().stream().anyMatch(cause -> !(cause instanceof HealthConditionWrapper))) {
            mortalityEffects.add(effect.getShortName());
        }
    }

    /**
     * Records the neutral value of the magnitude of an effect, unless its magnitude has another neutral value for another effect
     * @param effect An effect
     * @param neutral The neutral value of its magnitude
     */
    private void addNeutral(EffectWrapper effect, double neutral) {
        final ParameterWrapper magnitude = effect.getEffectMagnitude();
        if (magnitude == null) {
            effectsWithoutNeutral.add(effect.getShortName() + " has no magnitude");
            return;
        }
        final Double previous = neutralMagnitudes.putIfAbsent(magnitude.getShortName(), neutral);
        if (previous != null && previous != neutral) {
            effectsWithoutNeutral.add(effect.getShortName() + " shares its magnitude " + magnitude.getShortName() + " with an effect of other neutral value");
        }
    }

    Set<String> getCosts() {
        return costs;
    }

    Set<String> getUtilities() {
        return utilities;
    }

    Set<String> getDisutilities() {
        return disutilities;
    }

    Map<String, Double> getZeroCostMagnitudes() {
        return zeroCostMagnitudes;
    }

    Map<String, Double> getPerfectHealthMagnitudes() {
        return perfectHealthMagnitudes;
    }

    Map<String, DiseaseRisk> getDiseaseRisks() {
        return diseaseRisks;
    }

    Set<String> getRisksWithoutZero() {
        return risksWithoutZero;
    }

    List<String> getExhaustiveAlternatives() {
        return exhaustiveAlternatives;
    }

    Optional<String> getTargetProgression() {
        return targetProgression;
    }

    Map<String, Double> getNeutralMagnitudes() {
        return neutralMagnitudes;
    }

    List<String> getEffectsWithoutNeutral() {
        return effectsWithoutNeutral;
    }

    List<String> getReplacingEffects() {
        return replacingEffects;
    }

    List<String> getMortalityEffects() {
        return mortalityEffects;
    }

    Set<String> getArmUtilities() {
        return armUtilities;
    }

    StrategyChoices getStrategyChoices() {
        return strategyChoices;
    }

    Set<String> getUnclassified() {
        return unclassified;
    }
}

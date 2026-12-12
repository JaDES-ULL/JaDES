package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.parameters.Imports;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.AttributeWrapper;
import es.ull.simulation.hta.osdi.ontology.ExperimentWrapper;
import es.ull.simulation.hta.osdi.ontology.ExpressionLanguageType;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.CalculatedParameterData;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.ParameterNatureData;
import es.ull.simulation.ontology.OWLOntologyWrapper.InstanceCheckMode;

public interface AbstractModelFactory {
    /**
     * Returns a suitability score (0-100) for the given wrapper.
     * @param wrap The wrapper to evaluate.
     * @return A suitability score (0-100) with the reasons for the score.
     */
    FactorySuitabilityScore getSuitability(ExperimentWrapper experiment) throws MalformedSimulationModelException;

    /**
     * Returns a DecisionTreeModel created from the given wrapper.
     * @param experiment The experiment wrapper containing the ontology and experiment details.
     * @return A DecisionTreeModel instance.
     * @throws MalformedSimulationModelException If the simulation model is malformed.
     * @throws MalformedOSDiModelException If the OSDi model is malformed.
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features.
     */
    Model createModelGenerator(ExperimentWrapper experiment) throws MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException;
    
    /**
     * A probability derived from a time to event T (assumed exponential): the probability that the event happens within a period, 1 - e^(-period / T).
     * @param time The time to event
     * @param periodParameter The parameter that defines the period (e.g., the evaluation time of an outcome), if any
     * @param periodValue The period, if it is not defined by a parameter (e.g., the time horizon of the experiment)
     */
    record TimeToEventProbability(ParameterWrapper time, Optional<ParameterWrapper> periodParameter, double periodValue) {}

    /**
     * Returns a probability parameter that can be used in the decision tree by processing the original parameter. If the original parameter
     * is already a probability or proportion returns the parameter unmodified.
     * A time to event T (DI_TimeToEvent, assumed exponential) is converted into the probability that the event happens within the time horizon
     * H of the experiment, 1 - e^(-H/T) (decision D6). If the experiment does not declare a time horizon, the annual probability 1 - e^(-1/T)
     * is used, with a warning. See {@link #getProbabilityParameterFromTimeToEvent(ParameterWrapper, Optional, double)}.
     * @param model The model, which logs the warning once
     * @param originalParam The original parameter
     * @throws UnsupportedOSDiFeatureException
     * @throws MalformedOSDiModelException
     */
    static ParameterWrapper getProbabilityParameterFromGenericParameter(Model model, ParameterWrapper originalParam) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(originalParam.getDataItemType())) {
            final OptionalDouble horizon = originalParam.getModelWrapper().getExperimentWrapper().getDeclaredTimeHorizon();
            if (horizon.isPresent()) {
                return getProbabilityParameterFromTimeToEvent(originalParam, Optional.empty(), horizon.getAsDouble());
            }
            model.warnOnce(OSDiLogger.getLogger(AbstractModelFactory.class), "The risk " + originalParam.getShortName() + " is a time to event, but the experiment does not declare a time horizon (hasTimeHorizon). "
                + "The annual probability of the event, 1 - exp(-1 / T), is used. Declare a time horizon to use the probability of the event within it.");
            return getProbabilityParameterFromTimeToEvent(originalParam, Optional.empty(), 1.0);
        }
        return getProbabilityParameterFromProbabilityTypes(originalParam);
    }

    /**
     * Returns a synthetic probability parameter P_T derived from a time to event T: the probability that the event happens within a period,
     * 1 - e^(-period / T). The synthetic parameter is not written in the Excel file: {@link #getTimeToEventProbability(ParameterWrapper)}
     * identifies it, so that the formula of each branch computes the probability from the time, modified by the effects of the path
     * (see {@link es.ull.simulation.hta.osdi.decisiontree.excelport.HTAExcelModelFactory#getParameterTextFormula(ParameterWrapper, Set)}).
     * @param time The time to event
     * @param periodParameter The parameter that defines the period (e.g., the evaluation time of an outcome), if any
     * @param periodValue The period, used if there is no period parameter
     * @return The synthetic probability parameter
     */
    static ParameterWrapper getProbabilityParameterFromTimeToEvent(ParameterWrapper time, Optional<ParameterWrapper> periodParameter, double periodValue) {
        final ArrayList<ParameterWrapper> dependantParameters = new ArrayList<>();
        dependantParameters.add(time);
        periodParameter.ifPresent(dependantParameters::add);
        final String period = periodParameter.isPresent() ? periodParameter.get().getShortName() : Double.toString(periodValue);
        final ParameterNatureData paramData = new CalculatedParameterData(TTE_PREFIX + period + TTE_SEPARATOR + time.getShortName() + ")",
            dependantParameters, new ArrayList<AttributeWrapper>(), ExpressionLanguageType.EXCEL);
        return new ParameterWrapper.SyntheticBuilder(time.getModelWrapper(), "P_" + time.getShortName() + (periodParameter.isPresent() ? "_" + period : ""), paramData)
            .withSource("Computed from " + time.getShortName())
            .withDescription("Probability that the event of the time to event " + time.getShortName() + " happens within " + period + " years")
            .withDataItemType(OSDiDataItemType.DI_PROBABILITY)
            .build();
    }

    /**
     * The probability that an event with a constant rate happens within the time window of a pathway (decision D of phase 7.5 of
     * docs/archive/osdi-1.4-transitions-plan.md): 1 - e^(-lambda * W). The rate lambda is the risk, if it is a rate (DI_Rate), or -ln(1 - p) / T for a
     * probability p over a reference period T (DI_Probability with hasReferencePeriod). With Age0 the initial age of the population, L the time
     * horizon H (or, without horizon, the life expectancy LE of the population without the effects of the path), Start = MAX(0, Onset - Age0)
     * (or 0) and End = MIN(L, End - Age0) (or L), the window is W = MAX(0, End - Start).
     * @param risk The risk: a rate or a probability over a period
     * @param period The reference period of the probability, if the risk is a probability
     * @param lifeExpectancy The life expectancy of the population
     * @param age The initial age of the population, if it is a parameter
     * @param defaultAge The initial age of the population if it is not a parameter
     * @param horizon The time horizon of the experiment, if any
     * @param onset The onset age of the pathway, if any
     * @param end The end age of the pathway, if any
     * @param firstEpisode The probability that the first episode of an acute manifestation triggers the pathway, if the first episode happens in
     * the middle of the window and the next ones with the rate (option E2): the probability becomes 1 - (1 - p) * e^(-lambda * W / 2)
     */
    public record WindowProbability(ParameterWrapper risk, Optional<ParameterWrapper> period, ParameterWrapper lifeExpectancy, Optional<ParameterWrapper> age,
        double defaultAge, OptionalDouble horizon, Optional<ParameterWrapper> onset, Optional<ParameterWrapper> end, Optional<ParameterWrapper> firstEpisode) {
    }

    /** Beginning of the expression of the rate of the pathways triggered by the episodes of an acute manifestation */
    static final String TRIGGERED_RATE_PREFIX = "TRIGGERED_RATE(";

    /**
     * The rate of the events triggered by the episodes of an acute manifestation with a frequency f, each one with probability p (phase 7.6): the
     * triggered events happen with rate p * f (a thinning of the episodes, assumed to happen with a constant rate)
     * @param probability The probability per episode
     * @param frequency The frequency of the episodes
     */
    public record TriggeredRate(ParameterWrapper probability, ParameterWrapper frequency) {
    }

    /**
     * Returns a synthetic rate of the events triggered by the episodes of an acute manifestation (see {@link TriggeredRate})
     * @param probability The probability per episode
     * @param frequency The frequency of the episodes
     * @return The synthetic rate
     */
    static ParameterWrapper getTriggeredRateParameter(ParameterWrapper probability, ParameterWrapper frequency) {
        final ArrayList<ParameterWrapper> dependants = new ArrayList<>(List.of(probability, frequency));
        return new ParameterWrapper.SyntheticBuilder(probability.getModelWrapper(), "R_" + probability.getShortName() + "_" + frequency.getShortName(),
            new CalculatedParameterData(TRIGGERED_RATE_PREFIX + probability.getShortName() + ", " + frequency.getShortName() + ")", dependants, new ArrayList<AttributeWrapper>(),
                ExpressionLanguageType.EXCEL))
            .withSource("Computed from " + probability.getShortName() + " and " + frequency.getShortName())
            .withDescription("Rate of the events triggered with probability " + probability.getShortName() + " by episodes with frequency " + frequency.getShortName())
            .withDataItemType(OSDiDataItemType.DI_RATE)
            .build();
    }

    /**
     * Returns the components of a synthetic triggered rate (see {@link #getTriggeredRateParameter(ParameterWrapper, ParameterWrapper)})
     * @param param A parameter
     * @return The components of the rate, if the parameter is such a rate
     */
    public static Optional<TriggeredRate> getTriggeredRate(ParameterWrapper param) {
        if (param.isSynthetic() && param.getParameterNatureData() instanceof CalculatedParameterData data && data.expression().startsWith(TRIGGERED_RATE_PREFIX)) {
            return Optional.of(new TriggeredRate(data.dependantParameters().get(0), data.dependantParameters().get(1)));
        }
        return Optional.empty();
    }

    /** Beginning of the expression of a risk modified by risk modifiers */
    static final String MODIFIED_RISK_PREFIX = "MODIFIED_RISK(";

    /**
     * A risk modified by its risk modifiers (hasRiskModifier, phase 7.5): they apply in order, as the magnitude of an effect does. A relative risk
     * or a hazard ratio m multiplies a rate (x * m); on a probability, it multiplies the underlying constant rate, 1 - (1 - x)^m. An odds ratio m
     * on a probability gives x * m / (1 - x + x * m). A factor m multiplies the risk (x * m).
     * @param risk The risk
     * @param modifiers The risk modifiers
     */
    public record ModifiedRisk(ParameterWrapper risk, List<ParameterWrapper> modifiers) {
    }

    /**
     * Returns a synthetic parameter for a risk modified by its risk modifiers (see {@link ModifiedRisk}), with the data item type of the risk.
     * The synthetic parameter is not written in the Excel file: {@link #getModifiedRisk(ParameterWrapper)} identifies it.
     * @param risk The risk
     * @param modifiers The risk modifiers
     * @return The synthetic parameter
     * @throws UnsupportedOSDiFeatureException If a modifier is not supported for the risk
     */
    static ParameterWrapper getModifiedRiskParameter(ParameterWrapper risk, List<ParameterWrapper> modifiers) throws UnsupportedOSDiFeatureException {
        for (ParameterWrapper modifier : modifiers) {
            final OSDiDataItemType type = modifier.getDataItemType();
            final boolean rate = OSDiDataItemType.DI_RATE.equals(risk.getDataItemType());
            if (!(OSDiDataItemType.DI_RELATIVE_RISK.equals(type) || OSDiDataItemType.DI_HAZARD_RATIO.equals(type) || OSDiDataItemType.DI_FACTOR.equals(type)
                || (OSDiDataItemType.DI_ODDS_RATIO.equals(type) && !rate))) {
                throw new UnsupportedOSDiFeatureException("The risk modifier " + modifier.getShortName() + " (" + type + ") of " + risk.getShortName() + " (" + risk.getDataItemType()
                    + ") is not supported in decision trees: only relative risks, hazard ratios, factors and, on probabilities, odds ratios.");
            }
            if (modifier.getParameterNatureData() instanceof CalculatedParameterData data && !ExpressionLanguageType.EXCEL.equals(data.expressionLanguage())) {
                throw new UnsupportedOSDiFeatureException("The risk modifier " + modifier.getShortName() + " of " + risk.getShortName() + " is an expression that depends on "
                    + "attributes of the individual (F9), which decision trees do not support yet.");
            }
        }
        final ArrayList<ParameterWrapper> dependants = new ArrayList<>();
        dependants.add(risk);
        dependants.addAll(modifiers);
        final List<String> names = modifiers.stream().map(m -> m.getShortName()).toList();
        return new ParameterWrapper.SyntheticBuilder(risk.getModelWrapper(), "M_" + risk.getShortName() + "_" + String.join("_", names),
            new CalculatedParameterData(MODIFIED_RISK_PREFIX + String.join(", ", names) + ")", dependants, new ArrayList<AttributeWrapper>(), ExpressionLanguageType.EXCEL))
            .withSource("Computed from " + risk.getShortName() + " and " + String.join(", ", names))
            .withDescription("Risk " + risk.getShortName() + " modified by " + String.join(", ", names))
            .withDataItemType(risk.getDataItemType())
            .build();
    }

    /**
     * Returns the components of a synthetic modified risk (see {@link #getModifiedRiskParameter(ParameterWrapper, List)})
     * @param param A parameter
     * @return The components of the modified risk, if the parameter is such a risk
     */
    public static Optional<ModifiedRisk> getModifiedRisk(ParameterWrapper param) {
        if (param.isSynthetic() && param.getParameterNatureData() instanceof CalculatedParameterData data && data.expression().startsWith(MODIFIED_RISK_PREFIX)) {
            return Optional.of(new ModifiedRisk(data.dependantParameters().get(0), List.copyOf(data.dependantParameters().subList(1, data.dependantParameters().size()))));
        }
        return Optional.empty();
    }

    /** Beginning of the expression of a probability within the window of a pathway */
    static final String WINDOW_PREFIX = "WINDOW_PROBABILITY(";

    /**
     * Returns a synthetic probability parameter for a rate, or a probability over a period, within the window of a pathway (see
     * {@link WindowProbability}). The synthetic parameter is not written in the Excel file: {@link #getWindowProbability(ParameterWrapper)}
     * identifies it, so that the formula of each branch computes the probability from the risk, modified by the effects of the path.
     * @param window The components of the probability
     * @return The synthetic probability parameter
     */
    static ParameterWrapper getWindowProbabilityParameter(WindowProbability window) {
        final ArrayList<ParameterWrapper> dependants = new ArrayList<>();
        dependants.add(window.risk());
        window.period().ifPresent(dependants::add);
        dependants.add(window.lifeExpectancy());
        window.age().ifPresent(dependants::add);
        window.onset().ifPresent(dependants::add);
        window.end().ifPresent(dependants::add);
        window.firstEpisode().ifPresent(dependants::add);
        final String flags = (window.period().isPresent() ? "1" : "0") + (window.age().isPresent() ? "1" : "0") + (window.onset().isPresent() ? "1" : "0")
            + (window.end().isPresent() ? "1" : "0") + (window.firstEpisode().isPresent() ? "1" : "0");
        final String expression = WINDOW_PREFIX + flags + ";" + window.defaultAge() + ";" + (window.horizon().isPresent() ? window.horizon().getAsDouble() : "NaN") + ")";
        final String name = window.risk().getShortName();
        return new ParameterWrapper.SyntheticBuilder(window.risk().getModelWrapper(), "P_Window_" + name,
            new CalculatedParameterData(expression, dependants, new ArrayList<AttributeWrapper>(), ExpressionLanguageType.EXCEL))
            .withSource("Computed from " + name)
            .withDescription("Probability that the event of " + name + " happens within the time window of its pathway")
            .withDataItemType(OSDiDataItemType.DI_PROBABILITY)
            .build();
    }

    /**
     * Returns the components of a synthetic probability within the window of a pathway (see {@link #getWindowProbabilityParameter(WindowProbability)})
     * @param param A parameter
     * @return The components of the probability, if the parameter is such a probability
     */
    public static Optional<WindowProbability> getWindowProbability(ParameterWrapper param) {
        if (!(param.isSynthetic() && param.getParameterNatureData() instanceof CalculatedParameterData data && data.expression().startsWith(WINDOW_PREFIX))) {
            return Optional.empty();
        }
        final String[] parts = data.expression().substring(WINDOW_PREFIX.length(), data.expression().length() - 1).split(";");
        final String flags = parts[0];
        final List<ParameterWrapper> dependants = data.dependantParameters();
        int i = 0;
        final ParameterWrapper risk = dependants.get(i++);
        final Optional<ParameterWrapper> period = flags.charAt(0) == '1' ? Optional.of(dependants.get(i++)) : Optional.empty();
        final ParameterWrapper lifeExpectancy = dependants.get(i++);
        final Optional<ParameterWrapper> age = flags.charAt(1) == '1' ? Optional.of(dependants.get(i++)) : Optional.empty();
        final Optional<ParameterWrapper> onset = flags.charAt(2) == '1' ? Optional.of(dependants.get(i++)) : Optional.empty();
        final Optional<ParameterWrapper> end = flags.charAt(3) == '1' ? Optional.of(dependants.get(i++)) : Optional.empty();
        final Optional<ParameterWrapper> firstEpisode = flags.charAt(4) == '1' ? Optional.of(dependants.get(i++)) : Optional.empty();
        final double horizon = Double.parseDouble(parts[2]);
        return Optional.of(new WindowProbability(risk, period, lifeExpectancy, age, Double.parseDouble(parts[1]),
            Double.isNaN(horizon) ? OptionalDouble.empty() : OptionalDouble.of(horizon), onset, end, firstEpisode));
    }

    /** Beginning of the expression of the probability of several competing risks */
    static final String COMPETING_RISKS_PREFIX = "1 - PRODUCT(1 - ";

    /**
     * Returns a synthetic probability parameter that combines several competing risks towards the same clinical progression element (decision
     * C2 of docs/archive/osdi-1.4-phase0-inventory.md, phase 7 of docs/archive/osdi-1.4-transitions-plan.md): the pathways are independent, so the element
     * appears with probability 1 - (1 - p1) * ... * (1 - pn). It is exact when the risks are constant within the same window, since it is the
     * same as adding their rates. The synthetic parameter is not written in the Excel file: {@link #getCompetingRisks(ParameterWrapper)}
     * identifies it, so that the formula of each branch combines the formulas of the probabilities, modified by the effects of the path.
     * @param element The name of the clinical progression element
     * @param probabilities The probabilities of the competing risks
     * @return The synthetic probability parameter
     */
    static ParameterWrapper getCompetingRisksProbability(String element, List<ParameterWrapper> probabilities) {
        final List<String> names = probabilities.stream().map(p -> p.getShortName()).toList();
        final ParameterNatureData paramData = new CalculatedParameterData(COMPETING_RISKS_PREFIX + String.join(", 1 - ", names) + ")",
            new ArrayList<>(probabilities), new ArrayList<AttributeWrapper>(), ExpressionLanguageType.EXCEL);
        return new ParameterWrapper.SyntheticBuilder(probabilities.get(0).getModelWrapper(), "P_" + element + "_" + String.join("_", names), paramData)
            .withSource("Computed from " + String.join(", ", names))
            .withDescription("Probability that " + element + " appears through any of the competing pathways " + String.join(", ", names))
            .withDataItemType(OSDiDataItemType.DI_PROBABILITY)
            .build();
    }

    /**
     * Returns the competing risks combined by a synthetic probability parameter (see {@link #getCompetingRisksProbability(String, List)})
     * @param param A parameter
     * @return The probabilities of the competing risks, if the parameter combines them
     */
    public static Optional<List<ParameterWrapper>> getCompetingRisks(ParameterWrapper param) {
        if (param.isSynthetic() && param.getParameterNatureData() instanceof CalculatedParameterData data && data.expression().startsWith(COMPETING_RISKS_PREFIX)) {
            return Optional.of(List.copyOf(data.dependantParameters()));
        }
        return Optional.empty();
    }

    /** Beginning of the expression of a probability derived from a time to event, followed by the period */
    static final String TTE_PREFIX = "1.0 - EXP(-";
    /** Separator between the period and the time to event in the expression of a probability derived from a time to event */
    static final String TTE_SEPARATOR = " / ";

    /**
     * Returns the time to event, and the period, from which a synthetic probability parameter was derived by
     * {@link #getProbabilityParameterFromTimeToEvent(ParameterWrapper, Optional, double)}.
     * @param param A parameter
     * @return The time to event and the period from which the parameter was derived; an empty optional if the parameter is not a synthetic
     * probability derived from a time to event
     */
    static Optional<TimeToEventProbability> getTimeToEventProbability(ParameterWrapper param) {
        if (param.isSynthetic() && param.getParameterNatureData() instanceof CalculatedParameterData data && !data.dependantParameters().isEmpty()
                && data.expression().startsWith(TTE_PREFIX)) {
            final ParameterWrapper time = data.dependantParameters().get(0);
            if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(time.getDataItemType())) {
                if (data.dependantParameters().size() > 1) {
                    return Optional.of(new TimeToEventProbability(time, Optional.of(data.dependantParameters().get(1)), Double.NaN));
                }
                final String period = data.expression().substring(TTE_PREFIX.length(), data.expression().indexOf(TTE_SEPARATOR));
                return Optional.of(new TimeToEventProbability(time, Optional.empty(), Double.parseDouble(period)));
            }
        }
        return Optional.empty();
    }

    /**
     * Returns the parameter unmodified if its data item type is a probability, proportion, incidence, prevalence, sensitivity or specificity.
     * @throws UnsupportedOSDiFeatureException If the data item type cannot be used as a probability in the decision tree
     */
    private static ParameterWrapper getProbabilityParameterFromProbabilityTypes(ParameterWrapper originalParam) throws UnsupportedOSDiFeatureException {
        switch (originalParam.getDataItemType()) {
            case OSDiDataItemType.DI_PROBABILITY:
            case OSDiDataItemType.DI_LIFETIME_PROBABILITY:
            case OSDiDataItemType.DI_PROPORTION:
            case OSDiDataItemType.DI_INCIDENCE:
            case OSDiDataItemType.DI_PREVALENCE:
            case OSDiDataItemType.DI_BIRTH_PREVALENCE:
            case OSDiDataItemType.DI_SENSITIVITY:
            case OSDiDataItemType.DI_SPECIFICITY:
                return originalParam;
            default:
                throw new UnsupportedOSDiFeatureException("The data type (" + originalParam.getDataItemType() + ") for the parameter " + originalParam.getShortName() + " cannot be used as a probability in the decision tree.");
        }
    }

    /**
     * Returns the class of a given intervention IRI.
     * The intervention class is determined by checking its superclasses in the ontology.
     * @param interventionIRI The IRI of the intervention.
     * @return The class of the intervention.
     * @throws MalformedOSDiModelException If the intervention is not a subclass of Intervention.
     */
    static OSDiClass getInterventionClass(OSDiWrapper wrap, IRI interventionIRI) throws MalformedOSDiModelException {
        final Set<IRI> superclasses = wrap.getTypes(interventionIRI, Imports.INCLUDED, InstanceCheckMode.ASSERTED_ALL);
        if (!superclasses.contains(wrap.toIRI(OSDiClass.INTERVENTION)))
            throw new MalformedOSDiModelException("The intervention " + interventionIRI + " is not a subclass of Intervention");
        if (superclasses.contains(wrap.toIRI(OSDiClass.SCREENING_INTERVENTION)))
            return OSDiClass.SCREENING_INTERVENTION;
        else if (superclasses.contains(wrap.toIRI(OSDiClass.DIAGNOSIS_INTERVENTION)))
            return OSDiClass.DIAGNOSIS_INTERVENTION;
        else if (superclasses.contains(wrap.toIRI(OSDiClass.DETECTION_INTERVENTION)))
            return OSDiClass.DETECTION_INTERVENTION;
        else if (superclasses.contains(wrap.toIRI(OSDiClass.THERAPEUTIC_INTERVENTION)))
            return OSDiClass.THERAPEUTIC_INTERVENTION;
        return OSDiClass.INTERVENTION;
    }
}

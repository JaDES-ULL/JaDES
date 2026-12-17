package es.ull.simulation.hta.osdi.decisiontree.nbsdecisiontree;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.DetectionInterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.DetectionStrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ScreeningInterventionCosts;
import es.ull.simulation.hta.osdi.ontology.StrategyReplacements;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;

/**
 * The detection strategies of an arm of a newborn screening model, and the costs they produce (decision D2 of docs/archive/osdi-1.3-design.md).
 * <p>
 * The detection strategies of an arm are those of the disease after applying the strategy replacements of the intervention of the arm, by type of
 * strategy (see {@link StrategyReplacements#replaceByType(Set, Set)}). A screening intervention usually replaces the detection strategies of the
 * disease with a group of a screening strategy and a diagnosis strategy. An arm may have at most one screening strategy and one diagnosis strategy,
 * and the arm without screening cannot have a screening strategy. A detection strategy that declares the disease it detects (detects) must detect the
 * disease of the model.
 * </p>
 * <ul>
 * <li>Screening costs (paid by the whole population of the screening arm): the own costs of the intervention with the screening category, plus
 * the costs of the screening strategy (see {@link StrategyCosts}).</li>
 * <li>Diagnosis costs (paid by the patients diagnosed): the own costs of the disease with the diagnosis category, plus the costs of the diagnosis
 * strategy of the arm.</li>
 * </ul>
 * The results of the screening are those of the screening strategy: its sensitivity and specificity, or its explicit detection outcomes (see
 * {@link NBSScreeningInterventionBuilder}). The diagnosis confirms the positive results and is assumed to be perfect: the sensitivity and
 * specificity of the diagnosis strategy are not used, and a diagnosis strategy with explicit outcomes is not supported yet. A positive result may
 * be confirmed by another diagnosis strategy (the strategy that follows it); the confirmation costs are then the own costs of the disease with the
 * diagnosis category plus the costs of such strategy (see {@link #addConfirmationCosts(BranchDestinationNode, Optional)}).
 */
public final class NBSDetectionArm {
    private static final OSDiLogger log = OSDiLogger.getLogger(NBSDetectionArm.class);

    /** The strategies that replace those of each health condition in this arm, indexed by the IRI of the health condition */
    private final Map<IRI, Set<StrategyWrapper>> replacements;
    /** The screening strategy of this arm, if any */
    private final Optional<DetectionStrategyWrapper> screeningStrategy;
    /** The costs paid by the whole population of the arm because of the screening */
    private final List<ParameterWrapper> screeningCosts = new ArrayList<>();
    /** The own costs of the screening intervention with categories other than those of the detection, which are ordinary costs of the intervention */
    private final List<ParameterWrapper> interventionOtherCosts = new ArrayList<>();
    /** The costs paid by the whole population of the arm because of the screening, which apply according to a guideline */
    private final List<GuidelineCost> screeningGuidelineCosts = new ArrayList<>();
    /** The diagnosis strategy of this arm, if any */
    private final Optional<DetectionStrategyWrapper> diagnosisStrategy;
    /** The own costs of the disease with the diagnosis category */
    private final Set<ParameterWrapper> ownDiagnosisCosts;
    /**
     * The diagnosis strategy of the disease itself, without the strategy replacements of the arm, if any: the patients that the arm does not detect
     * (the false negatives of the screening) are diagnosed with it at the start, as in the arm without screening (see {@link #getUndetectedDiagnosis()})
     */
    private final Optional<DetectionStrategyWrapper> undetectedDiagnosis;
    /** The costs paid by each patient diagnosed */
    private final List<ParameterWrapper> diagnosisCosts = new ArrayList<>();
    /** The costs paid by each patient diagnosed, which apply according to a guideline */
    private final List<GuidelineCost> diagnosisGuidelineCosts = new ArrayList<>();

    /**
     * Creates the detection strategies of an arm.
     * @param model The newborn screening model
     * @param intervention The intervention of the arm
     * @param ownDiagnosisCosts The own costs of the disease with the diagnosis category
     * @throws MalformedOSDiModelException If the arm is malformed
     * @throws UnsupportedOSDiFeatureException If the arm uses features not supported by newborn screening models
     */
    NBSDetectionArm(NBSModel model, DetectionInterventionWrapper intervention, Set<ParameterWrapper> ownDiagnosisCosts) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final DiseaseWrapper disease = model.getDiseaseWrapper();
        this.replacements = StrategyReplacements.of(intervention);
        final Set<StrategyWrapper> strategies = StrategyReplacements.replaceByType(disease.getStrategies(), replacements.get(disease.getIndividualIRI()));
        this.screeningStrategy = getDetectionStrategy(intervention, disease, strategies, StrategyType.SCREENING_STRATEGY);
        this.diagnosisStrategy = getDetectionStrategy(intervention, disease, strategies, StrategyType.DIAGNOSIS_STRATEGY);
        this.ownDiagnosisCosts = ownDiagnosisCosts;
        this.undetectedDiagnosis = getDetectionStrategy(intervention, disease, disease.getStrategies(), StrategyType.DIAGNOSIS_STRATEGY);
        // TODO(P-32): support diagnosis strategies with explicit outcomes (see docs/generators/decision-tree.md)
        if (diagnosisStrategy.isPresent() && diagnosisStrategy.get().hasExplicitOutcomes()) {
            throw new UnsupportedOSDiFeatureException("The diagnosis strategy " + diagnosisStrategy.get().getShortName() + " of the arm of the intervention " + intervention.getShortName()
                + " defines explicit outcomes. The diagnosis is assumed to be perfect in newborn screening models, so diagnosis strategies with outcomes are not supported yet.");
        }
        // TODO(P-32): support the adverse events of detection strategies (e.g., the complications of an invasive test) in newborn screening models
        for (Optional<DetectionStrategyWrapper> detection : List.of(screeningStrategy, diagnosisStrategy)) {
            if (detection.isPresent() && detection.get().hasAdverseEvents()) {
                throw new UnsupportedOSDiFeatureException("The detection strategy " + detection.get().getShortName() + " of the arm of the intervention " + intervention.getShortName()
                    + " defines adverse events, which are not supported yet in newborn screening models.");
            }
        }
        if (screeningStrategy.isPresent() && !InterventionType.SCREENING.equals(intervention.getInterventionType())) {
            throw new MalformedOSDiModelException("The arm of the intervention " + intervention.getShortName() + " uses the screening strategy " + screeningStrategy.get().getShortName()
                + ", but it is not a screening intervention.");
        }
        if (InterventionType.SCREENING.equals(intervention.getInterventionType())) {
            // The own costs of the intervention, by category (P-25, decision 6): the same ones as in discrete event simulation models
            final ScreeningInterventionCosts interventionCosts = ScreeningInterventionCosts.of(model.getOSDiWrapper(), intervention, log);
            screeningCosts.addAll(interventionCosts.screening());
            interventionOtherCosts.addAll(interventionCosts.other());
            if (screeningStrategy.isPresent()) {
                StrategyCosts.collect(screeningStrategy.get(), screeningCosts, screeningGuidelineCosts);
            }
        }
        diagnosisCosts.addAll(ownDiagnosisCosts);
        if (diagnosisStrategy.isPresent()) {
            StrategyCosts.collect(diagnosisStrategy.get(), diagnosisCosts, diagnosisGuidelineCosts);
        }
    }

    /**
     * Returns the only detection strategy of a type among the strategies of an arm, if any.
     * @param intervention The intervention of the arm
     * @param disease The disease of the model
     * @param strategies The strategies of the disease in the arm
     * @param type The type of detection strategy
     * @return The detection strategy of the given type, if any
     * @throws UnsupportedOSDiFeatureException If the arm has more than one detection strategy of the type
     * @throws MalformedOSDiModelException If the strategy detects a disease that is not the disease of the model
     */
    private static Optional<DetectionStrategyWrapper> getDetectionStrategy(DetectionInterventionWrapper intervention, DiseaseWrapper disease, Set<StrategyWrapper> strategies, StrategyType type) throws UnsupportedOSDiFeatureException, MalformedOSDiModelException {
        final List<StrategyWrapper> found = strategies.stream().filter(strategy -> type.equals(strategy.getStrategyType())).toList();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        if (found.size() > 1) {
            throw new UnsupportedOSDiFeatureException("The arm of the intervention " + intervention.getShortName() + " has more than one strategy of type " + type + ": " + found
                + ". Newborn screening models support at most one screening strategy and one diagnosis strategy per arm.");
        }
        final DetectionStrategyWrapper strategy = (DetectionStrategyWrapper) found.get(0);
        if (strategy.getDetectedDisease().isPresent() && !strategy.getDetectedDisease().get().getIndividualIRI().equals(disease.getIndividualIRI())) {
            throw new MalformedOSDiModelException("The detection strategy " + strategy.getShortName() + " of the arm of the intervention " + intervention.getShortName()
                + " detects " + strategy.getDetectedDisease().get().getShortName() + ", which is not the disease of the model (" + disease.getShortName() + ").");
        }
        return Optional.of(strategy);
    }

    /**
     * Returns the strategies that replace those of each health condition in this arm (see {@link DiseaseSubTreeGenerator#generate(String, Map)}).
     * @return The strategies that replace those of each health condition in this arm, indexed by the IRI of the health condition
     */
    public Map<IRI, Set<StrategyWrapper>> getReplacements() {
        return replacements;
    }

    /**
     * Returns the screening strategy of this arm, if any.
     * @return The screening strategy of this arm, if any
     */
    public Optional<DetectionStrategyWrapper> getScreeningStrategy() {
        return screeningStrategy;
    }

    /**
     * Returns true if the diseased patients of this arm are diagnosed at the start, i.e., if the arm has a diagnosis strategy of the disease. In the
     * arm without screening, if not, they are only diagnosed clinically (see {@link DiseaseSubTreeGenerator#generate(String, Map, Optional)}).
     * @return true if the diseased patients of this arm are diagnosed at the start
     */
    public boolean diagnosesAtStart() {
        return diagnosisStrategy.isPresent();
    }

    /**
     * Returns the own costs of the disease with the diagnosis category, which every diagnosis pays.
     * @return The own costs of the disease with the diagnosis category
     */
    public Set<ParameterWrapper> getOwnDiagnosisCosts() {
        return ownDiagnosisCosts;
    }

    /**
     * Returns the diagnosis strategy of the disease itself, without the strategy replacements of the arm, if any. The patients that the arm does not
     * detect (the false negatives of the screening) are diagnosed with it at the start; without it, they are only diagnosed clinically.
     * @return The diagnosis strategy of the disease itself, if any
     */
    public Optional<DetectionStrategyWrapper> getUndetectedDiagnosis() {
        return undetectedDiagnosis;
    }

    /**
     * Returns the own costs of the screening intervention with categories other than those of the detection, which apply as ordinary costs of the
     * intervention (see {@link ScreeningInterventionCosts})
     * @return The ordinary costs of the screening intervention; empty for the arm without screening
     */
    public List<ParameterWrapper> getInterventionOtherCosts() {
        return interventionOtherCosts;
    }

    /**
     * Adds the screening costs of this arm to a node.
     * @param node The node
     */
    public void addScreeningCosts(BranchDestinationNode node) {
        node.addCostParameters(screeningCosts);
        node.addGuidelineCosts(screeningGuidelineCosts);
    }

    /**
     * Adds the diagnosis costs of this arm to a node.
     * @param node The node
     */
    public void addDiagnosisCosts(BranchDestinationNode node) {
        node.addCostParameters(diagnosisCosts);
        node.addGuidelineCosts(diagnosisGuidelineCosts);
    }

    /**
     * Adds to a node the costs of the confirmation of a result with a diagnosis strategy: the diagnosis costs of this arm if the confirmation uses
     * its diagnosis strategy (or no specific strategy), or the own costs of the disease with the diagnosis category plus the costs of the
     * confirmation strategy otherwise.
     * @param node The node
     * @param confirmation The strategy that confirms the result, if not the diagnosis strategy of this arm
     * @throws MalformedOSDiModelException If the costs of the confirmation strategy are malformed
     * @throws UnsupportedOSDiFeatureException If the confirmation strategy has explicit outcomes, or its costs use features not supported yet
     */
    public void addConfirmationCosts(BranchDestinationNode node, Optional<StrategyWrapper> confirmation) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (confirmation.isEmpty() || (diagnosisStrategy.isPresent() && diagnosisStrategy.get().getIndividualIRI().equals(confirmation.get().getIndividualIRI()))) {
            addDiagnosisCosts(node);
            return;
        }
        // TODO(P-32): support diagnosis strategies with explicit outcomes (see docs/generators/decision-tree.md)
        if (confirmation.get() instanceof DetectionStrategyWrapper detection && detection.hasExplicitOutcomes()) {
            throw new UnsupportedOSDiFeatureException("The diagnosis strategy " + detection.getShortName() + " defines explicit outcomes. The diagnosis is assumed to be perfect "
                + "in newborn screening models, so diagnosis strategies with outcomes are not supported yet.");
        }
        final List<ParameterWrapper> costs = new ArrayList<>(ownDiagnosisCosts);
        final List<GuidelineCost> guidelineCosts = new ArrayList<>();
        StrategyCosts.collect(confirmation.get(), costs, guidelineCosts);
        node.addCostParameters(costs);
        node.addGuidelineCosts(guidelineCosts);
    }
}

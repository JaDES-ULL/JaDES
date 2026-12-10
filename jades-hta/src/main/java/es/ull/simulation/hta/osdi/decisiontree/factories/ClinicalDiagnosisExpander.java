package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.PayoffWindow;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.WindowedGuidelineCost;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode.WindowedPayoff;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.TemporalConstraint;

/**
 * Applies the clinical diagnosis of the disease below the leaves of a sub-tree whose patients are not detected at the start (phase 9; see
 * {@link DiseaseSubTreeGenerator#generate(String, java.util.Map, Optional)}). In each leaf:
 * <ul>
 * <li>If the path includes manifestations whose strategies include a diagnosis strategy of the disease, the disease is diagnosed at the onset of the
 * first of them: T = MAX(0, MIN(onset ages of such manifestations) - Age0), or 0 if one of them has no onset age. The leaf pays then, once, the
 * own costs of the disease with the diagnosis category and the costs of the diagnosis strategy, and, from T, the follow-up and treatment strategies
 * of the disease and its developments in the path (deferred by the generator), within the time windows of their nodes.</li>
 * <li>Otherwise, the disease is never diagnosed: the leaf pays neither the diagnosis nor the follow-up and treatment of the disease and its
 * developments.</li>
 * </ul>
 * The manifestations of a path must use the same diagnosis strategy, since the tree does not know which one appears first. The deferred strategies
 * cannot have outcomes or adverse events yet. A death branch is a leaf as any other: if its path includes a manifestation that diagnoses the
 * disease, it pays the diagnosis and the one-time payoffs of the strategies at T, and their annual payoffs until the death.
 */
final class ClinicalDiagnosisExpander {
    /** A node whose follow-up and treatment strategies apply from the diagnosis */
    private record Deferred(BranchDestinationNode owner, List<StrategyWrapper> strategies) {}
    /** A manifestation of a path that diagnoses the disease when it appears */
    private record Diagnosis(BranchDestinationNode node, StrategyWrapper strategy) {}

    private ClinicalDiagnosisExpander() {
    }

    /**
     * Applies the clinical diagnosis below the leaves of a sub-tree.
     * @param root The root of the sub-tree
     * @param ownDiagnosisCosts The own costs of the disease with the diagnosis category
     * @throws MalformedOSDiModelException If the costs of the strategies are malformed
     * @throws UnsupportedOSDiFeatureException If a path includes several diagnosis strategies, or a deferred strategy has outcomes or adverse
     * events
     */
    static void expand(BranchDestinationNode root, Collection<ParameterWrapper> ownDiagnosisCosts) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        visit(root, root, new ArrayList<>(), new ArrayList<>(), ownDiagnosisCosts);
    }

    private static void visit(BranchDestinationNode root, BranchDestinationNode node, List<Deferred> deferred, List<Diagnosis> diagnoses, Collection<ParameterWrapper> ownDiagnosisCosts)
            throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<Deferred> newDeferred = new ArrayList<>(deferred);
        if (!node.getDeferredStrategies().isEmpty()) {
            newDeferred.add(new Deferred(node, node.getDeferredStrategies()));
        }
        final List<Diagnosis> newDiagnoses = new ArrayList<>(diagnoses);
        if (node.getClinicalDiagnosis().isPresent()) {
            newDiagnoses.add(new Diagnosis(node, node.getClinicalDiagnosis().get()));
        }
        final List<BranchDestinationNode> children = new ArrayList<>(node.getSuccessors());
        if (node.getDefaultSuccessor() != null) {
            children.add(node.getDefaultSuccessor());
        }
        if (children.isEmpty()) {
            diagnoseLeaf(root, node, newDeferred, newDiagnoses, ownDiagnosisCosts);
            return;
        }
        for (BranchDestinationNode child : children) {
            visit(root, child, newDeferred, newDiagnoses, ownDiagnosisCosts);
        }
    }

    private static void diagnoseLeaf(BranchDestinationNode root, BranchDestinationNode leaf, List<Deferred> deferred, List<Diagnosis> diagnoses, Collection<ParameterWrapper> ownDiagnosisCosts)
            throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (diagnoses.isEmpty()) {
            return;
        }
        final TreeSet<StrategyWrapper> strategies = new TreeSet<>();
        diagnoses.forEach(diagnosis -> strategies.add(diagnosis.strategy()));
        // TODO(P-32): support several clinical diagnosis strategies in a path (the tree does not know which manifestation appears first)
        if (strategies.size() > 1) {
            throw new UnsupportedOSDiFeatureException("The manifestations " + diagnoses.stream().map(diagnosis -> diagnosis.node().name()).toList() + " of a branch diagnose the disease with different strategies ("
                + strategies + "). Decision trees do not know which one appears first, so they only support one clinical diagnosis strategy per branch.");
        }
        final List<ParameterWrapper> from = getDiagnosisTime(diagnoses);
        // The diagnosis, once, at T
        final PayoffWindow atDiagnosis = new PayoffWindow(root, from, Optional.empty());
        final List<ParameterWrapper> diagnosisCosts = new ArrayList<>(ownDiagnosisCosts);
        final List<GuidelineCost> diagnosisGuidelineCosts = new ArrayList<>();
        StrategyCosts.collect(strategies.first(), diagnosisCosts, diagnosisGuidelineCosts);
        diagnosisCosts.forEach(cost -> leaf.getWindowedCosts().add(new WindowedPayoff(cost, atDiagnosis)));
        diagnosisGuidelineCosts.forEach(cost -> leaf.getWindowedGuidelineCosts().add(new WindowedGuidelineCost(cost, root, from)));
        // The follow-up and treatment of the disease and its developments, from T
        for (Deferred item : deferred) {
            final PayoffWindow window = new PayoffWindow(item.owner(), from, Optional.empty());
            for (StrategyWrapper strategy : item.strategies()) {
                // TODO(P-32): support outcomes and adverse events in the strategies applied from the clinical diagnosis
                if (strategy.hasOutcomes() || strategy.hasAdverseEvents()) {
                    throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " of " + item.owner().name() + " applies from the clinical diagnosis, "
                        + "but it has outcomes or adverse events, which are not supported yet then.");
                }
                final List<ParameterWrapper> costs = new ArrayList<>();
                final List<GuidelineCost> guidelineCosts = new ArrayList<>();
                StrategyCosts.collect(strategy, costs, guidelineCosts);
                costs.forEach(cost -> leaf.getWindowedCosts().add(new WindowedPayoff(cost, window)));
                guidelineCosts.forEach(cost -> leaf.getWindowedGuidelineCosts().add(new WindowedGuidelineCost(cost, item.owner(), from)));
                strategy.getUtilities().forEach(utility -> leaf.getWindowedDisutilities().add(new WindowedPayoff(utility, window)));
            }
        }
    }

    /**
     * Returns the time of the clinical diagnosis, as a list of times to add to the start of a node: empty if a manifestation that diagnoses the
     * disease has no onset age (it may appear at the start), or a mark of the earliest onset age of such manifestations otherwise.
     * @param diagnoses The manifestations of the path that diagnose the disease
     * @return The time of the diagnosis
     */
    private static List<ParameterWrapper> getDiagnosisTime(List<Diagnosis> diagnoses) {
        final List<ParameterWrapper> ages = new ArrayList<>();
        for (Diagnosis diagnosis : diagnoses) {
            final TemporalConstraint constraint = diagnosis.node().getTemporalConstraint();
            final Optional<ParameterWrapper> onset = (constraint == null) ? Optional.empty() : constraint.startTime();
            if (onset.isEmpty()) {
                return List.of();
            }
            if (ages.stream().noneMatch(age -> age.getIndividualIRI().equals(onset.get().getIndividualIRI()))) {
                ages.add(onset.get());
            }
        }
        return List.of(BranchDestinationNode.notBeforeEarliestAge(ages));
    }
}

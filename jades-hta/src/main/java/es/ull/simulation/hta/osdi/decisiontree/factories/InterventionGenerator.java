package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;

public abstract class InterventionGenerator implements SubTreeGenerator {
    private final InterventionWrapper interventionWrapper;
    /**
     * The parent tree model associated with this factory.
     */
    private final Model parentTreeModel;

    public InterventionGenerator(Model parentTreeModel, InterventionWrapper interventionWrapper) {
        this.interventionWrapper = interventionWrapper;
        this.parentTreeModel = parentTreeModel;
    }

    @Override
    public Model getParentTreeModel() {
        return parentTreeModel;
    }

    public InterventionWrapper getInterventionWrapper() {
        return interventionWrapper;
    }

    /**
     * Adds the effects of the intervention, and their costs, to the node where they apply, except its instant deaths, which are not effects of the
     * node: they would kill every patient of its sub-tree. Call {@link #expandInstantDeaths(BranchDestinationNode)} once the sub-tree is complete.
     * @param node The node where the effects of the intervention apply
     * @throws MalformedOSDiModelException If the effects are malformed
     * @throws UnsupportedOSDiFeatureException If the effects are not supported
     */
    protected void addEffectsExceptInstantDeaths(BranchDestinationNode node) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final BranchDestinationNode effects = new BranchDestinationNode(parentTreeModel, node.name());
        effects.updateEffects(interventionWrapper);
        node.addCostParameters(effects.getCostParameters());
        node.addEffects(split(effects.getEffects(), false));
    }

    /**
     * Expands the instant deaths of the intervention below the leaves of the sub-tree where its effects apply: they happen when the intervention is
     * applied, at the start of the tree, at the same moment as its one-time payoffs (P-19, see {@link ProgressionDeathExpander#expandAtStart}).
     * @param node The root of the complete sub-tree where the effects of the intervention apply
     * @throws MalformedSimulationModelException If the tree cannot be built
     * @throws MalformedOSDiModelException If the effects are malformed
     * @throws UnsupportedOSDiFeatureException If the effects are not supported
     */
    protected void expandInstantDeaths(BranchDestinationNode node) throws MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        ProgressionDeathExpander.expandAtStart(parentTreeModel, node, interventionWrapper.getShortName(), split(interventionWrapper.getEffects(), true));
    }

    /**
     * Returns the instant deaths among some effects, or the rest of them.
     * @param effects The effects
     * @param instantDeaths True to return the instant deaths; false to return the rest of the effects
     * @return The instant deaths among the effects, or the rest of them
     */
    protected static List<EffectWrapper> split(Collection<EffectWrapper> effects, boolean instantDeaths) {
        final List<EffectWrapper> selected = new ArrayList<>();
        for (EffectWrapper effect : effects) {
            if (EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType()) == instantDeaths) {
                selected.add(effect);
            }
        }
        return selected;
    }
}

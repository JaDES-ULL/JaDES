package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.adequacy.Adequacy;
import es.ull.simulation.hta.osdi.adequacy.AdequacyAnalyzer;
import es.ull.simulation.hta.osdi.adequacy.AdequacyReport;
import es.ull.simulation.hta.osdi.adequacy.GeneratorProfile;
import es.ull.simulation.hta.osdi.adequacy.ProfileAssessment;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.decisiontree.nbsdecisiontree.NBSModel;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ExperimentWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelType;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.TransitionVocabularyGuard;

/**
 * A factory class for creating decision tree models. It analyzes the provided OSDiWrapper
 * and creates the appropriate decision tree model based on the interventions found.
 *
 * Currently, only supports one disease, one population and two interventions (one of them must be the assessed intervention and the other must be the comparator intervention).
 * If more than two interventions are found, only the first ones identified as assessed and comparator will be used. Prints warnings if additional interventions, populations, or diseases are found.
 */
public class CentralModelFactory {
    private static final Logger log = org.slf4j.LoggerFactory.getLogger(CentralModelFactory.class);
    private static final List<AbstractModelFactory> factories = new ArrayList<>();
    /** The vocabulary of transitions of OSDi 1.4 that decision trees already read (phase 7 of docs/plan_OSDi_1.4_transiciones.md) */
    private static final Set<OSDiObjectProperty> SUPPORTED_VOCABULARY = Set.of(OSDiObjectProperty.HAS_TRANSITION_RISK, OSDiObjectProperty.REQUIRES_HISTORY_OF,
        OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, OSDiObjectProperty.REQUIRES_ABSENCE_OF, OSDiObjectProperty.IS_TRIGGERED_BY, OSDiObjectProperty.OVERRIDES_PATHWAY,
        OSDiObjectProperty.HAS_ORIGIN, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, OSDiObjectProperty.HAS_REFERENCE_PERIOD, OSDiObjectProperty.HAS_RISK_MODIFIER,
        OSDiObjectProperty.HAS_DEATH_TRANSITION);

    /**
     * Registers a factory of decision tree models. A factory of a class that is already registered is ignored, so registering the default
     * factories several times (e.g., from {@link #registerDefaultFactories()} and from the tests) has no effect.
     * @param factory The factory
     */
    public static synchronized void register(AbstractModelFactory factory) {
        if (factories.stream().noneMatch(f -> f.getClass().equals(factory.getClass()))) {
            factories.add(factory);
        }
    }

    /**
     * Registers the factories of the decision tree models included in JaDES: newborn screening ({@link NBSModel}) and single disease and
     * population ({@link SimpleModel}).
     */
    public static void registerDefaultFactories() {
        register(NBSModel.getFactory());
        register(SimpleModel.getFactory());
    }

    public static void checkSuitability(ExperimentWrapper experiment) throws MalformedSimulationModelException {
        for (AbstractModelFactory factory : factories) {
            FactorySuitabilityScore score = factory.getSuitability(experiment);
            log.info("Suitability score for " + factory.getClass().getSimpleName() + ": " + score);
        }
    }

    public static Model create(ExperimentWrapper experiment) throws MalformedOSDiModelException, MalformedSimulationModelException, UnsupportedOSDiFeatureException {
        // Checks if the provided model is a valid decision tree model
        if (!ModelType.DECISION_TREE.equals(experiment.getModelType()))
            throw new MalformedOSDiModelException("According to the ontology, the provided model is not a valid decision tree model. Decision trees must be of type " + OSDiClass.DECISION_TREE_MODEL.getShortName());
        // TODO: Remove when decision trees read the vocabulary of transitions of OSDi 1.4 (phase 7 of docs/plan_OSDi_1.4_transiciones.md)
        TransitionVocabularyGuard.rejectIfUsed(experiment.getModelWrapper(), "decision trees", SUPPORTED_VOCABULARY, true);
        checkAdequacy(experiment);
        // Factories with score 0 are not considered
        int maxScore = 0;
        AbstractModelFactory chosenFactory = null;
        for (AbstractModelFactory factory : factories) {
            final FactorySuitabilityScore score = factory.getSuitability(experiment);
            if (score.getScore() > maxScore) {
                maxScore = score.getScore();
                chosenFactory = factory;
            }
        }
        if (chosenFactory == null) {
            throw new UnsupportedOSDiFeatureException("Could not find a suitable decision tree factory.");
        }
        return chosenFactory.createModelGenerator(experiment);
    }

    /**
     * Normalizes the model to its canonical form, which the generators of decision trees read, and checks that a decision tree can represent its
     * knowledge, according to the profile of decision trees (phases 6 and 7 of docs/plan_OSDi_1.4_transiciones.md). The approximations of the
     * tree are logged as warnings.
     * @param experiment The experiment
     * @throws MalformedOSDiModelException If the knowledge of the model is incoherent
     * @throws UnsupportedOSDiFeatureException If a decision tree cannot represent the knowledge of the model
     */
    private static void checkAdequacy(ExperimentWrapper experiment) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final AdequacyReport report = AdequacyAnalyzer.analyze(experiment.getModelWrapper().getOSDiWrapper(), experiment.getModelWrapper().getIndividualIRI(),
            List.of(GeneratorProfile.DECISION_TREE));
        final ProfileAssessment assessment = report.get(GeneratorProfile.DECISION_TREE);
        if (Adequacy.NOT_ADEQUATE.equals(assessment.adequacy())) {
            throw new UnsupportedOSDiFeatureException("A decision tree cannot represent the knowledge of the model " + report.getModelIRI().getShortForm() + ". " + assessment);
        }
        if (Adequacy.ADEQUATE_WITH_APPROXIMATIONS.equals(assessment.adequacy())) {
            log.warn("The decision tree approximates the knowledge of the model " + report.getModelIRI().getShortForm() + ". " + assessment);
        }
    }
}

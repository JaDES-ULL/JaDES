package es.ull.simulation.hta.osdi.adequacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Tests of the adequacy analysis (phase 6 of docs/plan_OSDi_1.4_transiciones.md), on the models of OSDi_test_progression_features.ttl. The
 * verdicts expected follow from the features of each model (see {@link TestFeatureExtractor}) and the profiles of reference.
 */
@OSDiTest
public class TestAdequacyAnalyzer {
	private static final String FEATURES = "/OSDi_test_progression_features.ttl";

	private static Set<KnowledgeFeature> set(KnowledgeFeature... features) {
		final Set<KnowledgeFeature> result = EnumSet.noneOf(KnowledgeFeature.class);
		result.addAll(List.of(features));
		return result;
	}

	/** Case; verdict, unsupported and approximated features for the tree; verdict and approximated features for Markov */
	static Stream<Arguments> cases() {
		return Stream.of(
			Arguments.of("None", Adequacy.ADEQUATE, set(), set(), Adequacy.ADEQUATE, set()),
			Arguments.of("F1b", Adequacy.ADEQUATE, set(), set(), Adequacy.ADEQUATE, set()),
			Arguments.of("F4", Adequacy.NOT_ADEQUATE, set(KnowledgeFeature.F4), set(KnowledgeFeature.F3), Adequacy.ADEQUATE, set()),
			Arguments.of("F5a", Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(), set(KnowledgeFeature.F5), Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(KnowledgeFeature.F5)),
			Arguments.of("F6", Adequacy.ADEQUATE, set(), set(), Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(KnowledgeFeature.F6)),
			Arguments.of("F8b", Adequacy.NOT_ADEQUATE, set(KnowledgeFeature.F4, KnowledgeFeature.F8), set(), Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(KnowledgeFeature.F8)),
			Arguments.of("F9a", Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(), set(KnowledgeFeature.F9), Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(KnowledgeFeature.F9)),
			Arguments.of("F10b", Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(), set(KnowledgeFeature.F2, KnowledgeFeature.F10), Adequacy.ADEQUATE, set()),
			Arguments.of("SeqA", Adequacy.ADEQUATE_WITH_APPROXIMATIONS, set(), set(KnowledgeFeature.F3), Adequacy.ADEQUATE, set()),
			Arguments.of("SeqB", Adequacy.NOT_ADEQUATE, set(KnowledgeFeature.F4, KnowledgeFeature.F8), set(KnowledgeFeature.F3), Adequacy.ADEQUATE_WITH_APPROXIMATIONS,
				set(KnowledgeFeature.F8)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("cases")
	@DisplayName("The verdict for each type of model follows from the features and the profiles")
	void verdicts(String caseId, Adequacy tree, Set<KnowledgeFeature> treeUnsupported, Set<KnowledgeFeature> treeApproximated, Adequacy markov,
		Set<KnowledgeFeature> markovApproximated) throws MalformedOSDiModelException {
		final OSDiWrapper wrap = TestFeatureExtractor.load(FEATURES);
		final AdequacyReport report = AdequacyAnalyzer.analyze(wrap, wrap.toIRI("TF_" + caseId + "_Model"));
		final ProfileAssessment treeAssessment = report.get(GeneratorProfile.DECISION_TREE);
		assertEquals(tree, treeAssessment.adequacy(), report.toString());
		assertEquals(treeUnsupported, treeAssessment.getUnsupportedFeatures(), report.toString());
		assertEquals(treeApproximated, treeAssessment.getApproximatedFeatures(), report.toString());
		final ProfileAssessment markovAssessment = report.get(GeneratorProfile.MARKOV);
		assertEquals(markov, markovAssessment.adequacy(), report.toString());
		assertEquals(set(), markovAssessment.getUnsupportedFeatures(), report.toString());
		assertEquals(markovApproximated, markovAssessment.getApproximatedFeatures(), report.toString());
		// The discrete event simulation supports every feature
		assertEquals(Adequacy.ADEQUATE, report.get(GeneratorProfile.DISCRETE_EVENT_SIMULATION).adequacy(), report.toString());
	}

	@Test
	@DisplayName("The report lists the types of model that can represent the knowledge, and explains the verdicts")
	void report() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = TestFeatureExtractor.load(FEATURES);
		final AdequacyReport report = AdequacyAnalyzer.analyze(wrap, wrap.toIRI("TF_F8b_Model"));
		assertEquals(List.of(GeneratorProfile.MARKOV, GeneratorProfile.DISCRETE_EVENT_SIMULATION), report.getAdequateProfiles());
		final String text = report.toString();
		assertTrue(text.contains("Decision tree: NOT_ADEQUATE"), text);
		assertTrue(text.contains("not supported: F8"), text);
		assertTrue(text.contains("Markov model (informative: there is no generator yet): ADEQUATE_WITH_APPROXIMATIONS"), text);
		assertTrue(text.contains("assuming tunnel states"), text);
		assertTrue(text.contains("TF_F8b_E_DurationExit happens after a time in its origin"), text);
	}

	@Test
	@DisplayName("Only the profiles requested are analyzed")
	void someProfiles() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = TestFeatureExtractor.load(FEATURES);
		final AdequacyReport report = AdequacyAnalyzer.analyze(wrap, wrap.toIRI("TF_F4_Model"), List.of(GeneratorProfile.DECISION_TREE));
		assertEquals(1, report.getAssessments().size());
		assertTrue(report.getAdequateProfiles().isEmpty());
	}

	@Test
	@DisplayName("Each profile declares the support of every feature, and the approximations state their assumption")
	void profiles() {
		for (GeneratorProfile profile : GeneratorProfile.ALL) {
			for (KnowledgeFeature feature : KnowledgeFeature.values()) {
				final FeatureSupport support = profile.getSupport(feature);
				assertNotNull(support, profile + " " + feature);
				if (support.level() == SupportLevel.APPROXIMATED) {
					assertFalse(support.assumption().isEmpty(), profile + " " + feature);
				}
			}
		}
		assertEquals(Optional.of(GeneratorProfile.DECISION_TREE), GeneratorProfile.forModelClass(OSDiClass.DECISION_TREE_MODEL));
		assertEquals(Optional.of(GeneratorProfile.DISCRETE_EVENT_SIMULATION), GeneratorProfile.forModelClass(OSDiClass.DISCRETE_EVENT_SIMULATION_MODEL));
		assertEquals(Optional.empty(), GeneratorProfile.forModelClass(OSDiClass.AGENT_BASED_MODEL));
		assertFalse(GeneratorProfile.MARKOV.isGeneratorAvailable());
	}
}

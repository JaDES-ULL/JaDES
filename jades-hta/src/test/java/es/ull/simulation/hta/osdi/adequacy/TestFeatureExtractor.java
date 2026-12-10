package es.ull.simulation.hta.osdi.adequacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.semanticweb.owlapi.io.StreamDocumentSource;
import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Tests of the features of the knowledge (phase 6 of docs/archive/osdi-1.4-transitions-plan.md). Each model of OSDi_test_progression_features.ttl
 * (TF_&lt;case&gt;_Model) states in its description the features expected, which were computed by hand on its canonical form.
 */
@OSDiTest
public class TestFeatureExtractor {
	private static final String FEATURES = "/OSDi_test_progression_features.ttl";
	private static final String MALFORMED = "/OSDi_test_progression_malformed.ttl";

	/** A new wrapper for each test, since the normalization changes the ontology */
	static OSDiWrapper load(String resource) {
		try {
			return new OSDiWrapper.Builder().build(new StreamDocumentSource(Objects.requireNonNull(TestFeatureExtractor.class.getResourceAsStream(resource), resource)));
		} catch (Exception e) {
			throw new IllegalStateException("The ontology " + resource + " cannot be loaded", e);
		}
	}

	static Stream<Arguments> cases() {
		return Stream.of(
			Arguments.of("None", EnumSet.noneOf(KnowledgeFeature.class)),
			Arguments.of("F1a", EnumSet.of(KnowledgeFeature.F1)),
			Arguments.of("F1b", EnumSet.of(KnowledgeFeature.F1)),
			Arguments.of("F2a", EnumSet.of(KnowledgeFeature.F2)),
			Arguments.of("F2b", EnumSet.of(KnowledgeFeature.F2)),
			Arguments.of("F2c", EnumSet.of(KnowledgeFeature.F2, KnowledgeFeature.F3)),
			Arguments.of("F3", EnumSet.of(KnowledgeFeature.F3)),
			Arguments.of("F4", EnumSet.of(KnowledgeFeature.F3, KnowledgeFeature.F4)),
			Arguments.of("F5a", EnumSet.of(KnowledgeFeature.F5)),
			Arguments.of("F5b", EnumSet.of(KnowledgeFeature.F5)),
			Arguments.of("F6", EnumSet.of(KnowledgeFeature.F6)),
			Arguments.of("F7", EnumSet.of(KnowledgeFeature.F7)),
			Arguments.of("F8", EnumSet.of(KnowledgeFeature.F8)),
			Arguments.of("F8b", EnumSet.of(KnowledgeFeature.F4, KnowledgeFeature.F8)),
			// The duration of an acute episode only matters if something depends on its end: annual payoffs, here
			Arguments.of("F8c", EnumSet.noneOf(KnowledgeFeature.class)),
			Arguments.of("F8d", EnumSet.of(KnowledgeFeature.F8)),
			Arguments.of("F9a", EnumSet.of(KnowledgeFeature.F9)),
			Arguments.of("F9b", EnumSet.of(KnowledgeFeature.F9)),
			Arguments.of("F9c", EnumSet.noneOf(KnowledgeFeature.class)),
			Arguments.of("F10a", EnumSet.of(KnowledgeFeature.F10)),
			Arguments.of("F10b", EnumSet.of(KnowledgeFeature.F2, KnowledgeFeature.F10)),
			// A sequence that only moves forward does not go back; one that the individual leaves and enters again is a cycle
			Arguments.of("SeqA", EnumSet.of(KnowledgeFeature.F3)),
			Arguments.of("SeqB", EnumSet.of(KnowledgeFeature.F3, KnowledgeFeature.F4, KnowledgeFeature.F8)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("cases")
	@DisplayName("The features of each model are the ones computed by hand")
	void features(String caseId, Set<KnowledgeFeature> expected) throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(FEATURES);
		final FeatureReport report = FeatureExtractor.extract(wrap, wrap.toIRI("TF_" + caseId + "_Model"));
		assertEquals(expected, report.getFeatures(), report.toString());
	}

	@Test
	@DisplayName("The evidence names the pathways and elements that cause each feature")
	void evidence() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(FEATURES);
		// From A to B, from B back to A: A ends through B_FromA and appears again through its risk or through A_FromB; B ends through A_FromB
		// and appears again through B_FromA
		final FeatureReport report = FeatureExtractor.extract(wrap, wrap.toIRI("TF_F4_Model"));
		final List<FeatureOccurrence> cycles = report.getOccurrences(KnowledgeFeature.F4);
		assertEquals(3, cycles.size(), report.toString());
		final IRI a = wrap.toIRI("TF_F4_A");
		final IRI bFromA = wrap.toIRI("TF_F4_B_FromA");
		assertTrue(cycles.contains(new FeatureOccurrence(KnowledgeFeature.F4, "TF_F4_A ends through TF_F4_B_FromA and may appear again through TF_F4_A_RiskPathway",
			List.of(a, bFromA, wrap.toIRI("TF_F4_A_RiskPathway")))), report.toString());
		assertTrue(cycles.contains(new FeatureOccurrence(KnowledgeFeature.F4, "TF_F4_A ends through TF_F4_B_FromA and may appear again through TF_F4_A_FromB",
			List.of(a, bFromA, wrap.toIRI("TF_F4_A_FromB")))), report.toString());
		assertEquals(2, report.getOccurrences(KnowledgeFeature.F3).size(), report.toString());
	}

	@Test
	@DisplayName("The features of the same model can be extracted twice")
	void twice() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(FEATURES);
		final IRI model = wrap.toIRI("TF_F5b_Model");
		final FeatureReport first = FeatureExtractor.extract(wrap, model);
		final FeatureReport second = FeatureExtractor.extract(wrap, model);
		assertEquals(first.getOccurrences(), second.getOccurrences());
	}

	@Test
	@DisplayName("Incoherent knowledge is rejected")
	void incoherent() {
		final OSDiWrapper wrap = load(MALFORMED);
		assertThrows(MalformedOSDiModelException.class, () -> FeatureExtractor.extract(wrap, wrap.toIRI("TV_V2_Model")));
	}
}

package es.ull.simulation.hta.osdi.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.semanticweb.owlapi.io.StreamDocumentSource;
import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Tests of the conceptual validator of the progression (phase 4 of docs/archive/osdi-1.4-transitions-plan.md). Each model of
 * OSDi_test_progression_malformed.ttl breaks one rule (or none, TV_OK); the expected rules were derived from the definition of each rule, not
 * from the output of the validator. The inventory test records the diagnostics of the current test ontologies, to be migrated in phase 10.
 */
@OSDiTest
public class TestConceptualValidator {
	private static final String MALFORMED = "/OSDi_test_progression_malformed.ttl";
	private static final Map<String, OSDiWrapper> LOADED = new HashMap<>();

	private static OSDiWrapper load(String resource) {
		return LOADED.computeIfAbsent(resource, r -> {
			try {
				return new OSDiWrapper.Builder().build(new StreamDocumentSource(Objects.requireNonNull(TestConceptualValidator.class.getResourceAsStream(r), r)));
			} catch (Exception e) {
				throw new IllegalStateException("The ontology " + r + " cannot be loaded", e);
			}
		});
	}

	private static ValidationReport validate(String resource, String model) {
		final OSDiWrapper wrap = load(resource);
		return ConceptualValidator.validate(wrap, wrap.toIRI(model));
	}

	static Stream<Arguments> cases() {
		return Stream.of(
			Arguments.of("TV_OK", Map.of()),
			Arguments.of("TV_V1", Map.of(ConceptualRule.V1, 1)),
			Arguments.of("TV_V2", Map.of(ConceptualRule.V2, 1)),
			// With the cycle, neither element can appear
			Arguments.of("TV_V3", Map.of(ConceptualRule.V3, 1, ConceptualRule.W4, 2)),
			Arguments.of("TV_V4a", Map.of(ConceptualRule.V4, 1)),
			Arguments.of("TV_V4b", Map.of(ConceptualRule.V4, 1)),
			Arguments.of("TV_V4c", Map.of(ConceptualRule.V4, 1)),
			Arguments.of("TV_V6", Map.of(ConceptualRule.V6, 1)),
			Arguments.of("TV_V7a", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_V7b", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_V7c", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_V7d", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_V7e", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_W1", Map.of(ConceptualRule.W1, 1)),
			// A probability and an incidence without period, and a prevalence as a risk
			Arguments.of("TV_W3", Map.of(ConceptualRule.W3, 3)),
			// A depends on an intervention that the model does not include, and B on A
			Arguments.of("TV_W4", Map.of(ConceptualRule.W4, 2)),
			Arguments.of("TV_W5", Map.of(ConceptualRule.W5, 1)),
			Arguments.of("TV_W6", Map.of(ConceptualRule.W6, 1)),
			Arguments.of("TV_W7", Map.of(ConceptualRule.W7, 1)),
			// Phase 5: the conditions of the canonical form
			Arguments.of("TV_OK2", Map.of()),
			Arguments.of("TV_W6b", Map.of(ConceptualRule.W6, 1)),
			Arguments.of("TV_OK3", Map.of()),
			Arguments.of("TV_V7f", Map.of(ConceptualRule.V7, 1)),
			Arguments.of("TV_V7g", Map.of(ConceptualRule.V7, 1)),
			// W4 ignores the absence of elements, so B is still reachable: only V8
			Arguments.of("TV_V8", Map.of(ConceptualRule.V8, 1)),
			Arguments.of("TV_V8b", Map.of(ConceptualRule.V8, 1)),
			Arguments.of("TV_OK8", Map.of()),
			Arguments.of("TV_V9", Map.of(ConceptualRule.V9, 1)),
			Arguments.of("TV_V10a", Map.of(ConceptualRule.V10, 1)),
			Arguments.of("TV_V10b", Map.of(ConceptualRule.V10, 1)),
			Arguments.of("TV_V11", Map.of(ConceptualRule.V11, 1)),
			Arguments.of("TV_OK4", Map.of()),
			Arguments.of("TV_V12a", Map.of(ConceptualRule.V12, 1)),
			Arguments.of("TV_V12b", Map.of(ConceptualRule.V12, 1)),
			Arguments.of("TV_V12c", Map.of(ConceptualRule.V12, 1)),
			Arguments.of("TV_V12d", Map.of(ConceptualRule.V12, 1)),
			Arguments.of("TV_OK5", Map.of()),
			Arguments.of("TV_V14a", Map.of(ConceptualRule.V14, 1)),
			Arguments.of("TV_V14b", Map.of(ConceptualRule.V14, 1)),
			Arguments.of("TV_V14c", Map.of(ConceptualRule.V14, 1)),
			Arguments.of("TV_V14d", Map.of(ConceptualRule.V14, 1)),
			Arguments.of("TV_W8a", Map.of(ConceptualRule.W8, 1)),
			Arguments.of("TV_W8b", Map.of(ConceptualRule.W8, 1)),
			Arguments.of("TV_W9", Map.of(ConceptualRule.W9, 1)),
			Arguments.of("TV_OK6", Map.of()),
			// S2 has no risk, and S1 has no duration
			Arguments.of("TV_W4b", Map.of(ConceptualRule.W4, 1)),
			Arguments.of("TV_OK7", Map.of()),
			Arguments.of("TV_V13a", Map.of(ConceptualRule.V13, 1)),
			Arguments.of("TV_V13b", Map.of(ConceptualRule.V13, 1)),
			Arguments.of("TV_W10", Map.of(ConceptualRule.W10, 1)),
			Arguments.of("TV_V15", Map.of(ConceptualRule.V15, 1)),
			// A development has no temporal component (OSDi-A22)
			Arguments.of("TV_V16a", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16b", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16c", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16d", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16e", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16f", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16g", Map.of(ConceptualRule.V16, 1)),
			Arguments.of("TV_V16h", Map.of(ConceptualRule.V16, 1)),
			// W3 and W8 do not apply to developments
			Arguments.of("TV_OK9", Map.of()),
			// The pathway towards A only belongs to TV_OK10_Model (P-86). B has no risk in any model, so it is always present in both
			Arguments.of("TV_V17", Map.of(ConceptualRule.V17, 1)),
			Arguments.of("TV_OK10", Map.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("cases")
	@DisplayName("Each model breaks exactly the expected rules")
	void detectsTheExpectedRules(String caseId, Map<ConceptualRule, Integer> expected) {
		final ValidationReport report = validate(MALFORMED, caseId + "_Model");
		final Map<ConceptualRule, Integer> found = new TreeMap<>();
		for (Diagnostic diagnostic : report.getDiagnostics()) {
			found.merge(diagnostic.rule(), 1, Integer::sum);
		}
		assertEquals(new TreeMap<>(expected), found, "Unexpected diagnostics for " + caseId + ":" + System.lineSeparator() + report);
	}

	@Test
	@DisplayName("Errors are rejected with all of them in the message; warnings alone are not")
	void throwsOnlyOnErrors() throws MalformedOSDiModelException {
		final ValidationReport error = validate(MALFORMED, "TV_V2_Model");
		final MalformedOSDiModelException exception = assertThrows(MalformedOSDiModelException.class, () -> error.throwIfErrors());
		assertTrue(exception.getMessage().contains("V2"), exception.getMessage());
		final ValidationReport warning = validate(MALFORMED, "TV_W5_Model");
		assertFalse(warning.hasErrors(), warning.toString());
		warning.throwIfErrors();
	}

	@Test
	@DisplayName("The class of the model is ignored")
	void ignoresTheTypeOfModel() {
		final OSDiWrapper wrap = load(MALFORMED);
		final IRI model = wrap.toIRI("TV_V2_Model");
		final ValidationReport asIs = ConceptualValidator.validate(wrap, model);
		wrap.createIndividual(OSDiClass.DISCRETE_EVENT_SIMULATION_MODEL, model);
		final ValidationReport asDES = ConceptualValidator.validate(wrap, model);
		assertEquals(asIs.getDiagnostics(), asDES.getDiagnostics());
	}

	@Test
	@DisplayName("The copies of the normalization of a model are not declared triples for another model that shares the same items")
	void ignoresTheCopiesOfTheNormalizationOfAnotherModel() throws Exception {
		// A fresh wrapper: the normalization changes it
		final OSDiWrapper wrap = new OSDiWrapper.Builder().build(new StreamDocumentSource(Objects.requireNonNull(TestConceptualValidator.class.getResourceAsStream(MALFORMED))));
		es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer.normalize(wrap, wrap.toIRI("TV_V15s_ModelA"));
		final ValidationReport report = ConceptualValidator.validate(wrap, wrap.toIRI("TV_V15s_ModelB"));
		assertTrue(report.getDiagnostics().isEmpty(), report.toString());
	}

	@Test
	@DisplayName("A pathway derived for an element without risk in another model is not a declared one (V17)")
	void ignoresThePathwaysDerivedForAnotherModel() throws Exception {
		final OSDiWrapper wrap = new OSDiWrapper.Builder().build(new StreamDocumentSource(Objects.requireNonNull(TestConceptualValidator.class.getResourceAsStream(MALFORMED))));
		es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer.normalize(wrap, wrap.toIRI("TV_OK10_Model"));
		final ValidationReport report = ConceptualValidator.validate(wrap, wrap.toIRI("TV_V17_Model"));
		// Only A, whose declared pathway belongs to the other model; not B, although it has a derived pathway in the other model
		assertEquals(1, report.getDiagnostics().size(), report.toString());
		assertTrue(report.getDiagnostics().get(0).individuals().contains(wrap.toIRI("TV_V17_A")), report.toString());
	}

	static Stream<Arguments> inventory() {
		// No errors are expected in the existing test ontologies. OSDi_test.ttl had V2 (C10) until the beginning of phase 7, and T1DM.ttl had V7 (a
		// probability and a relative risk as risk characterizations) until phase 8.1, when they were migrated. T1DM.ttl was migrated to the canonical
		// vocabulary in phase 8.6 (alternatives under the coronary heart disease, an origin and reference periods), without errors
		return Stream.of(
			Arguments.of("/OSDi_test.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/T1DM.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_des.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_developments.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_manifestations.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_payoffs.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_scenarios.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_nbs.ttl", EnumSet.noneOf(ConceptualRule.class)),
			// N01 (two alternative developments without risk) and N02 (a null progression and a development without risk) are malformed knowledge
			// that the decision trees already rejected, and V12 now detects
			Arguments.of("/OSDi_test_tree_malformed.ttl", EnumSet.of(ConceptualRule.V12)),
			Arguments.of("/PBD.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_progression_features.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_tree_pathways.ttl", EnumSet.noneOf(ConceptualRule.class)),
			Arguments.of("/OSDi_test_des_hazards.ttl", EnumSet.noneOf(ConceptualRule.class)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("inventory")
	@DisplayName("Inventory: errors of the current test ontologies")
	void inventoryOfCurrentOntologies(String resource, Set<ConceptualRule> expectedErrors) {
		final OSDiWrapper wrap = load(resource);
		final Set<ConceptualRule> errors = EnumSet.noneOf(ConceptualRule.class);
		final StringBuilder all = new StringBuilder();
		for (IRI model : wrap.getIndividualsOfClass(OSDiClass.MODEL)) {
			final ValidationReport report = ConceptualValidator.validate(wrap, model);
			report.errors().forEach(d -> errors.add(d.rule()));
			all.append(report).append(System.lineSeparator());
		}
		assertEquals(expectedErrors, errors, "Unexpected errors in " + resource + ":" + System.lineSeparator() + all);
	}

	/** The ontologies of the validation examples (examples/&lt;case&gt;/&lt;case&gt;.ttl), whose folder can be changed with the property jades.examples.dir */
	static Stream<java.nio.file.Path> examples() throws Exception {
		final java.nio.file.Path dir = java.nio.file.Paths.get(System.getProperty("jades.examples.dir", "examples"));
		assertTrue(java.nio.file.Files.isDirectory(dir), "The folder of the validation examples does not exist: " + dir.toAbsolutePath());
		try (Stream<java.nio.file.Path> paths = java.nio.file.Files.walk(dir, 2)) {
			final java.util.List<java.nio.file.Path> files = paths.filter(p -> p.toString().endsWith(".ttl")).sorted().toList();
			assertFalse(files.isEmpty(), "No validation example found in " + dir.toAbsolutePath());
			return files.stream();
		}
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("examples")
	@DisplayName("Inventory: the models of the validation examples have no conceptual diagnostics (phase 10)")
	void validationExamplesHaveNoDiagnostics(java.nio.file.Path file) throws Exception {
		final OSDiWrapper wrap;
		try (java.io.InputStream stream = java.nio.file.Files.newInputStream(file)) {
			wrap = new OSDiWrapper.Builder().build(new StreamDocumentSource(stream));
		}
		final Set<IRI> models = wrap.getIndividualsOfClass(OSDiClass.MODEL);
		assertFalse(models.isEmpty(), "No model in " + file);
		for (IRI model : models) {
			final ValidationReport report = ConceptualValidator.validate(wrap, model);
			assertTrue(report.getDiagnostics().isEmpty(), file + ": " + report);
		}
	}
}

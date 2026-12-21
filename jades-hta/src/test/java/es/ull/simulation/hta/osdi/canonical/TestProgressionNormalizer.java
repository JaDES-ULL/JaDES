package es.ull.simulation.hta.osdi.canonical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.semanticweb.owlapi.io.StreamDocumentSource;
import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Tests of the normalization of the progression to its canonical form (phase 5 of docs/archive/osdi-1.4-transitions-plan.md). For each short form,
 * OSDi_test_progression_canonical.ttl has a model with the short form (TC_&lt;case&gt;s_Model) and a model with its canonical form written by
 * hand (TC_&lt;case&gt;c_Model): once normalized, both must have the same pathways, and the normalization of the canonical model must add
 * nothing. The pathways are compared by what they declare, without the prefix of each model, not by their names.
 */
@OSDiTest
public class TestProgressionNormalizer {
	private static final String CANONICAL = "/OSDi_test_progression_canonical.ttl";
	private static final String MALFORMED = "/OSDi_test_progression_malformed.ttl";
	/** The properties of a pathway that are compared, in the canonical form */
	private static final OSDiObjectProperty[] PROPERTIES = { OSDiObjectProperty.HAS_ORIGIN, OSDiObjectProperty.REQUIRES, OSDiObjectProperty.REQUIRES_HISTORY_OF,
		OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, OSDiObjectProperty.REQUIRES_ABSENCE_OF, OSDiObjectProperty.IS_TRIGGERED_BY,
		OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, OSDiObjectProperty.HAS_TRANSITION_RISK, OSDiObjectProperty.HAS_FREQUENCY, OSDiObjectProperty.HAS_DURATION,
		OSDiObjectProperty.HAS_RISK_MODIFIER, OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE };

	/** A new wrapper for each test, since the normalization changes the ontology */
	private static OSDiWrapper load(String resource) {
		try {
			return new OSDiWrapper.Builder().build(new StreamDocumentSource(Objects.requireNonNull(TestProgressionNormalizer.class.getResourceAsStream(resource), resource)));
		} catch (Exception e) {
			throw new IllegalStateException("The ontology " + resource + " cannot be loaded", e);
		}
	}

	private static String strip(IRI iri, String caseId) {
		return iri.getShortForm().replace("TC_" + caseId + "s_", "").replace("TC_" + caseId + "c_", "");
	}

	private static Set<IRI> elements(OSDiWrapper wrap, IRI model) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI item : wrap.getValues(model, OSDiObjectProperty.INCLUDES_MODEL_ITEM)) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				result.add(item);
			}
		}
		return result;
	}

	/** The pathways of a model: included, towards its elements, and death transitions of its diseases */
	private static Set<IRI> pathways(OSDiWrapper wrap, IRI model) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI item : wrap.getValues(model, OSDiObjectProperty.INCLUDES_MODEL_ITEM)) {
			if (wrap.isInstanceOf(item, OSDiClass.PATHWAY)) {
				result.add(item);
			}
			if (wrap.isInstanceOf(item, OSDiClass.DISEASE)) {
				result.addAll(wrap.getValues(item, OSDiObjectProperty.HAS_DEATH_TRANSITION));
			}
		}
		for (IRI element : elements(wrap, model)) {
			for (IRI risk : wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
				if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
					result.add(risk);
				}
			}
		}
		return result;
	}

	private static String signature(OSDiWrapper wrap, IRI model, IRI pathway, String caseId, boolean withOverrides) {
		final List<String> parts = new ArrayList<>();
		parts.add(wrap.isInstanceOf(pathway, OSDiClass.DEATH_TRANSITION) ? "DeathTransition" : wrap.isInstanceOf(pathway, OSDiClass.EXIT_TRANSITION) ? "ExitTransition" : "Pathway");
		final Set<String> destinations = new TreeSet<>();
		for (IRI element : elements(wrap, model)) {
			if (wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION).contains(pathway)) {
				destinations.add(strip(element, caseId));
			}
		}
		parts.add("to=" + destinations);
		for (OSDiObjectProperty property : PROPERTIES) {
			final Set<String> values = new TreeSet<>();
			wrap.getValues(pathway, property).forEach(value -> values.add(strip(value, caseId)));
			if (!values.isEmpty()) {
				parts.add(property.getShortName() + "=" + values);
			}
		}
		if (withOverrides) {
			final Set<String> overridden = new TreeSet<>();
			wrap.getValues(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY).forEach(other -> overridden.add("{" + signature(wrap, model, other, caseId, false) + "}"));
			if (!overridden.isEmpty()) {
				parts.add("overrides=" + overridden);
			}
		}
		return String.join(" ", parts);
	}

	private static Set<String> signatures(OSDiWrapper wrap, IRI model, String caseId) {
		final Set<String> result = new TreeSet<>();
		for (IRI pathway : pathways(wrap, model)) {
			result.add(signature(wrap, model, pathway, caseId, true));
		}
		return result;
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "A1", "A2", "A3", "A4", "A5", "A6", "A7", "A8", "A8b", "A8d", "A9", "A11", "A14", "A15", "A15b", "A16", "A21" })
	@DisplayName("The short form and its canonical form written by hand have the same pathways once normalized")
	void shortAndCanonicalFormsAreEquivalent(String caseId) throws MalformedOSDiModelException {
		final OSDiWrapper shortWrap = load(CANONICAL);
		final IRI shortModel = shortWrap.toIRI("TC_" + caseId + "s_Model");
		final Normalization shortNormalization = ProgressionNormalizer.normalize(shortWrap, shortModel);
		assertFalse(shortNormalization.isEmpty(), "The short form of " + caseId + " was not normalized");
		final OSDiWrapper canonicalWrap = load(CANONICAL);
		final IRI canonicalModel = canonicalWrap.toIRI("TC_" + caseId + "c_Model");
		final Normalization canonicalNormalization = ProgressionNormalizer.normalize(canonicalWrap, canonicalModel);
		assertTrue(canonicalNormalization.isEmpty(), "The canonical form of " + caseId + " is not canonical: " + canonicalNormalization);
		assertEquals(signatures(canonicalWrap, canonicalModel, caseId), signatures(shortWrap, shortModel, caseId), shortNormalization.toString());
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "A1", "A2", "A3", "A4", "A5", "A6", "A7", "A8", "A8b", "A8d", "A9", "A11", "A14", "A15", "A15b", "A16", "A21", "NP" })
	@DisplayName("Normalizing twice adds nothing the second time")
	void isIdempotent(String caseId) throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(CANONICAL);
		final IRI model = wrap.toIRI("TC_" + caseId + "s_Model");
		assertFalse(ProgressionNormalizer.normalize(wrap, model).isEmpty());
		// The steps themselves add nothing when they are applied again
		final Normalization steps = ProgressionNormalizer.normalizeWithoutValidation(wrap, model);
		assertTrue(steps.isEmpty(), steps.toString());
		final Normalization second = ProgressionNormalizer.normalize(wrap, model);
		assertTrue(second.isEmpty(), second.toString());
	}

	@Test
	@DisplayName("The derived individuals record what the user declared")
	void recordsTheSourceOfTheDerivedIndividuals() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(CANONICAL);
		final Normalization normalization = ProgressionNormalizer.normalize(wrap, wrap.toIRI("TC_A11s_Model"));
		final IRI rule = wrap.toIRI("TC_A11s_Seq");
		final IRI fromS1ToS2 = IRI.create(rule.toString() + "_TC_A11s_S1_TC_A11s_S2");
		assertEquals(Optional.of(rule), normalization.sourceOf(fromS1ToS2), normalization.toString());
		final IRI s1 = wrap.toIRI("TC_A11s_S1");
		assertEquals(Optional.of(s1), normalization.sourceOf(IRI.create(s1.toString() + "_RiskPathway")), normalization.toString());
		assertTrue(normalization.getDerivedIndividuals().stream().anyMatch(d -> d.individual().equals(fromS1ToS2) && d.form() == ProgressionShortForm.A11));
		assertEquals(Optional.empty(), normalization.sourceOf(s1));
	}

	/** The pathways towards an element that a model sees, with the properties of each one that it sees */
	private static Map<String, String> pathwaysTowards(OSDiWrapper wrap, String model, String element) {
		final ModelKnowledge knowledge = new ModelKnowledge(wrap, wrap.toIRI(model));
		final Map<String, String> result = new TreeMap<>();
		for (IRI risk : knowledge.getValues(wrap.toIRI(element), OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
				final StringBuilder properties = new StringBuilder();
				for (OSDiObjectProperty property : new OSDiObjectProperty[] { OSDiObjectProperty.REQUIRES, OSDiObjectProperty.HAS_TRANSITION_RISK, OSDiObjectProperty.OVERRIDES_PATHWAY }) {
					final Set<String> values = new TreeSet<>();
					knowledge.getValues(risk, property).forEach(value -> values.add(value.getShortForm()));
					properties.append(property.getShortName()).append(values);
				}
				result.put(risk.getShortForm(), properties.toString());
			}
		}
		return result;
	}

	@ParameterizedTest(name = "{0}, then {1}")
	@CsvSource({ "TT_R30_Model, TT_R31_Model", "TT_R31_Model, TT_R30_Model" })
	@DisplayName("The canonical form of a model does not depend on the models that share its elements, nor on the order of the normalizations (P-86)")
	void modelsThatShareElementsDoNotInterfere(String first, String second) throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load("/OSDi_test_tree_pathways.ttl");
		ProgressionNormalizer.normalize(wrap, wrap.toIRI(first));
		ProgressionNormalizer.normalize(wrap, wrap.toIRI(second));
		// R30: the only parent of ManZ is DevB, with the risk of R30
		assertEquals(Map.of("TT_R30_ManZ_RiskPathway", "requires[TT_R30_DevB]hasTransitionRisk[TT_R30_ManZ_Risk]overridesPathway[]"),
			pathwaysTowards(wrap, "TT_R30_Model", "TT_R30_ManZ"));
		// R31: a pathway for each parent, DevA and DevB, with the risk of R31 (OSDi-A8)
		assertEquals(Map.of("TT_R30_ManZ_RiskPathway", "requires[TT_R30_DevA]hasTransitionRisk[TT_R31_ManZ_Risk]overridesPathway[]",
			"TT_R30_ManZ_RiskPathway_In_TT_R30_DevB", "requires[TT_R30_DevB]hasTransitionRisk[TT_R31_ManZ_Risk]overridesPathway[TT_R30_ManZ_RiskPathway]"),
			pathwaysTowards(wrap, "TT_R31_Model", "TT_R30_ManZ"));
	}

	@Test
	@DisplayName("Incoherent knowledge is rejected before normalizing")
	void rejectsIncoherentKnowledge() {
		final OSDiWrapper wrap = load(MALFORMED);
		final MalformedOSDiModelException exception = assertThrows(MalformedOSDiModelException.class,
			() -> ProgressionNormalizer.normalize(wrap, wrap.toIRI("TV_V2_Model")));
		assertTrue(exception.getMessage().contains("V2"), exception.getMessage());
	}

	@Test
	@DisplayName("Short forms that are not pathways: proportions within alternatives, rule members, inverse properties and initial proportions")
	void normalizesShortFormsThatAreNotPathways() throws MalformedOSDiModelException {
		final OSDiWrapper wrap = load(CANONICAL);
		final Normalization normalization = ProgressionNormalizer.normalize(wrap, wrap.toIRI("TC_NPs_Model"));
		final String message = normalization.toString();
		// A17 and A19
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_A"), OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP).contains(wrap.toIRI("TC_NPs_A_Risk")), message);
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_Alt"), OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT).contains(wrap.toIRI("TC_NPs_B")), message);
		// A member of an alternative rule is not always present, even without proportion: B is the default member
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_B"), OSDiObjectProperty.HAS_RISK_CHARACTERIZATION).isEmpty(), message);
		// A18
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_C"), OSDiObjectProperty.HAS_SUB_PROGRESSION).contains(wrap.toIRI("TC_NPs_D")), message);
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_C"), OSDiObjectProperty.SUPERSEDES_CLINICAL_PROGRESSION).contains(wrap.toIRI("TC_NPs_E")), message);
		// A20
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_Pop"), OSDiObjectProperty.HAS_INITIAL_PROPORTION).contains(wrap.toIRI("TC_NPs_E_Initial")), message);
		assertTrue(wrap.getValues(wrap.toIRI("TC_NPs_C"), OSDiObjectProperty.HAS_INITIAL_PROPORTION).contains(wrap.toIRI("TC_NPs_C_Initial")), message);
	}

	@Test
	@DisplayName("The models of an ontology that share elements can be normalized one after another")
	void normalizesModelsThatShareElements() throws MalformedOSDiModelException {
		// Both models of case SMs include the same element with ages: the pathway derived for the first model must not be seen, when
		// validating the second one, as ages declared twice (V15). Two things prevent it: every model is validated before normalizing any,
		// and V15 ignores the ages copied by the normalization (A16)
		final OSDiWrapper wrap = load(CANONICAL);
		final List<String> models = List.of("TC_SMs_Model1", "TC_SMs_Model2");
		for (String model : models) {
			ProgressionNormalizer.normalize(wrap, wrap.toIRI(model));
		}
		// Each model includes the pathway derived from the element, although the first one derived it
		final IRI pathway = wrap.toIRI("TC_SMs_E_RiskPathway");
		for (String model : models) {
			assertTrue(wrap.getValues(wrap.toIRI(model), OSDiObjectProperty.INCLUDES_MODEL_ITEM).contains(pathway), model);
		}
	}
}

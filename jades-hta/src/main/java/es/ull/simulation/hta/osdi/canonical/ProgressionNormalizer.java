package es.ull.simulation.hta.osdi.canonical;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.validation.ConceptualValidator;
import es.ull.simulation.hta.osdi.validation.ValidationReport;

/**
 * Normalizes the progression of a model of OSDi to its canonical form: the pathway (phase 5 of docs/archive/osdi-1.4-transitions-plan.md). Every short
 * form of the progression ({@link ProgressionShortForm}) is expressed with the vocabulary of OSDi, so that a program only needs to read the
 * pathways and their properties: origin (hasOrigin), conditions (requires, requiresHistoryOf, requiresAbsenceOf), triggering event
 * (isTriggeredBy), how it happens (hasTransitionRisk with hasRiskModifier, hasFrequency or hasDuration), the elements it ends
 * (endsClinicalProgression), the pathways it overrides (overridesPathway) and its ages (hasOnsetAge, hasEndAge).
 * <p>
 * The normalization only adds triples and individuals to the ontology, in memory: the short forms are kept, nothing is saved, and normalizing
 * twice adds nothing the second time. The derived individuals have deterministic IRIs, built from the individual they come from, and are
 * included in the model. The knowledge must be coherent: the normalization first applies the {@link ConceptualValidator}, and rejects the
 * model if there are errors. Since the models of an ontology may share items, the first normalization in an ontology validates all its models,
 * before adding anything. It does not depend on the type of model.
 * </p>
 * <p>
 * What is not a pathway is not changed: alternative combination rules (heterogeneity fixed when entering the context), initial proportions, the
 * effects of interventions and the background mortality.
 * </p>
 * @author Iván Castilla Rodríguez
 */
public final class ProgressionNormalizer {
	/** A duration of zero years: a pathway with this duration happens as soon as it applies */
	public static final String DURATION_ZERO = "Constant_Duration0";
	/** The suffixes of the pathways derived from an element */
	private static final List<String> DERIVED_SUFFIXES = List.of("_RiskPathway", "_RecurrencePathway", "_FrequencyPathway", "_ContextPathway");
	/** The models already normalized in each ontology */
	private static final Map<OSDiWrapper, Set<IRI>> NORMALIZED = Collections.synchronizedMap(new WeakHashMap<>());
	/** What the normalization derived in each ontology: the derived individuals and the derived triples (subject, property, object) */
	private static final Map<OSDiWrapper, Set<List<Object>>> DERIVED = Collections.synchronizedMap(new WeakHashMap<>());
	/** The validation of every model of each ontology, made before normalizing any of them */
	private static final Map<OSDiWrapper, Map<IRI, ValidationReport>> VALIDATIONS = Collections.synchronizedMap(new WeakHashMap<>());

	private final OSDiWrapper wrap;
	private final IRI modelIRI;
	private final Normalization result;
	/** The items included in the model */
	private final Set<IRI> items;
	/** The clinical progression elements of the model */
	private final Set<IRI> elements = new TreeSet<>();
	/** The members of the alternative combination rules: their risk parameters are proportions, not pathways */
	private final Set<IRI> alternativeMembers = new TreeSet<>();
	/** The steps after the first one of the sequential combination rules: their risk parameters are the transitions from the previous step */
	private final Set<IRI> laterSteps = new TreeSet<>();
	/** The steps of the sequential combination rules: their durations are handled by the rule */
	private final Set<IRI> steps = new TreeSet<>();
	/** For each element, the pathways that the user declared towards it, before the normalization */
	private final Map<IRI, Set<IRI>> declaredPathways = new TreeMap<>();

	private ProgressionNormalizer(OSDiWrapper wrap, IRI modelIRI) {
		this.wrap = wrap;
		this.modelIRI = modelIRI;
		this.result = new Normalization(modelIRI);
		this.items = new TreeSet<>(wrap.getValues(modelIRI, OSDiObjectProperty.INCLUDES_MODEL_ITEM));
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				elements.add(item);
			}
		}
	}

	/**
	 * Normalizes the progression of a model to its canonical form
	 * @param wrap The wrapper of the ontology, which receives the canonical triples
	 * @param modelIRI The individual of the model, which delimits the knowledge to normalize (its class is ignored)
	 * @return What the normalization added, and where it comes from
	 * @throws MalformedOSDiModelException If the conceptual validator finds errors in the knowledge
	 */
	public static Normalization normalize(OSDiWrapper wrap, IRI modelIRI) throws MalformedOSDiModelException {
		final Set<IRI> normalized = NORMALIZED.computeIfAbsent(wrap, k -> new HashSet<>());
		// A normalized model keeps its short forms and their canonical forms, which the validator would report as declared twice (e.g., V6, V15)
		if (normalized.contains(modelIRI)) {
			return new Normalization(modelIRI);
		}
		// The models of an ontology may share items (e.g., the elements of a disease): the canonical triples added when normalizing a model are
		// seen by the others, so every model is validated before normalizing any of them
		final Map<IRI, ValidationReport> validations = VALIDATIONS.computeIfAbsent(wrap, k -> {
			final Map<IRI, ValidationReport> reports = new HashMap<>();
			for (IRI model : wrap.getIndividualsOfClass(OSDiClass.MODEL)) {
				reports.put(model, ConceptualValidator.validate(wrap, model));
			}
			return reports;
		});
		validations.computeIfAbsent(modelIRI, k -> ConceptualValidator.validate(wrap, modelIRI)).throwIfErrors();
		final Normalization result = normalizeWithoutValidation(wrap, modelIRI);
		normalized.add(modelIRI);
		return result;
	}

	/**
	 * Returns true if the normalization created an individual in an ontology
	 * @param wrap The wrapper of the ontology
	 * @param individual The individual
	 * @return true if the normalization created the individual
	 */
	public static boolean isDerived(OSDiWrapper wrap, IRI individual) {
		return DERIVED.getOrDefault(wrap, Set.of()).contains(List.of(individual));
	}

	/**
	 * Returns true if the normalization added a triple to an ontology
	 * @param wrap The wrapper of the ontology
	 * @param subject The subject of the triple
	 * @param property The property of the triple
	 * @param object The object of the triple
	 * @return true if the normalization added the triple
	 */
	public static boolean isDerived(OSDiWrapper wrap, IRI subject, OSDiObjectProperty property, IRI object) {
		return DERIVED.getOrDefault(wrap, Set.of()).contains(List.of(subject, property, object));
	}

	/**
	 * Applies the steps of the normalization, without validating the knowledge first. Only for testing that the steps add nothing when they
	 * are applied again
	 */
	static Normalization normalizeWithoutValidation(OSDiWrapper wrap, IRI modelIRI) {
		final ProgressionNormalizer normalizer = new ProgressionNormalizer(wrap, modelIRI);
		normalizer.normalizeInverses();
		normalizer.normalizeParametersOfPathways();
		normalizer.normalizeAlternativeMembers();
		normalizer.recordDeclaredPathways();
		normalizer.normalizeSequences();
		normalizer.normalizeRisksOfElements();
		normalizer.normalizeElementsWithoutRisk();
		normalizer.normalizeSequenceEntries();
		normalizer.normalizeDurations();
		normalizer.normalizeInstantDeaths();
		normalizer.normalizeSubProgressionConditions();
		normalizer.normalizeAcuteRequirements();
		normalizer.normalizeModifiersAndAges();
		normalizer.normalizeSupersedes();
		normalizer.normalizeSubProgressionEnds();
		normalizer.normalizeInitialProportions();
		return normalizer.result;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void assertTriple(IRI subject, OSDiObjectProperty property, IRI object, ProgressionShortForm form, IRI source) {
		if (!wrap.getValues(subject, property).contains(object)) {
			wrap.assertObjectProperty(subject, property, object);
			result.add(new Normalization.DerivedTriple(subject, property, object, form, source));
			DERIVED.computeIfAbsent(wrap, k -> Collections.synchronizedSet(new HashSet<>())).add(List.of(subject, property, object));
		}
	}

	/** Creates (if it does not exist yet) a derived individual, included in the model */
	private IRI derive(IRI source, String suffix, OSDiClass clazz, ProgressionShortForm form) {
		final IRI derived = IRI.create(source.toString() + suffix);
		if (!wrap.isInstanceOf(derived, clazz)) {
			wrap.createIndividual(clazz, derived);
			result.add(new Normalization.DerivedIndividual(derived, clazz, form, source));
			DERIVED.computeIfAbsent(wrap, k -> Collections.synchronizedSet(new HashSet<>())).add(List.of(derived));
		}
		if (!items.contains(derived)) {
			wrap.includeInModel(modelIRI, derived);
			items.add(derived);
		}
		return derived;
	}

	/** Creates a derived pathway towards an element */
	private IRI derivePathwayTowards(IRI element, IRI source, String suffix, OSDiClass clazz, ProgressionShortForm form) {
		final IRI pathway = derive(source, suffix, clazz, form);
		assertTriple(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION, pathway, form, source);
		return pathway;
	}

	/**
	 * Returns true if a class is one of the combination rules, whose instances are only considered if they combine clinical progression
	 * elements (a ProgressionCombinationRule is inferred from its members in OSDi 1.4, see OSDiWrapper#isProgressionCombinationRule)
	 */
	private static boolean isRuleClass(OSDiClass clazz) {
		return clazz == OSDiClass.PROGRESSION_COMBINATION_RULE || clazz == OSDiClass.ALTERNATIVE_COMBINATION_RULE
			|| clazz == OSDiClass.SEQUENTIAL_COMBINATION_RULE || clazz == OSDiClass.COEXISTENT_COMBINATION_RULE;
	}

	private Set<IRI> itemsOfClass(OSDiClass clazz) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI item : items) {
			if (isRuleClass(clazz) ? wrap.isProgressionCombinationRule(item) && (clazz == OSDiClass.PROGRESSION_COMBINATION_RULE || wrap.isInstanceOf(item, clazz))
					: wrap.isInstanceOf(item, clazz)) {
				result.add(item);
			}
		}
		return result;
	}

	private Set<IRI> members(IRI rule) {
		return new TreeSet<>(wrap.getValues(rule, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT));
	}

	/** The risk parameters (not pathways) of an element */
	private Set<IRI> riskParameters(IRI element) {
		final Set<IRI> params = new TreeSet<>();
		for (IRI risk : wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (!wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
				params.add(risk);
			}
		}
		return params;
	}

	/** The pathways towards an element, at this moment of the normalization */
	private Set<IRI> pathwaysTowards(IRI element) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI risk : wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
				result.add(risk);
			}
		}
		return result;
	}

	/** All the pathways of the model, at this moment of the normalization: included, towards its elements, and death transitions of its diseases */
	private Set<IRI> allPathways() {
		final Set<IRI> result = itemsOfClass(OSDiClass.PATHWAY);
		for (IRI element : elements) {
			result.addAll(pathwaysTowards(element));
		}
		for (IRI disease : itemsOfClass(OSDiClass.DISEASE)) {
			result.addAll(wrap.getValues(disease, OSDiObjectProperty.HAS_DEATH_TRANSITION));
		}
		return result;
	}

	private Set<IRI> parents(IRI element) {
		final Set<IRI> parents = new TreeSet<>();
		for (IRI candidate : elements) {
			if (wrap.getValues(candidate, OSDiObjectProperty.HAS_SUB_PROGRESSION).contains(element)) {
				parents.add(candidate);
			}
		}
		return parents;
	}

	/** The disease whose progression includes an element, or the only disease of the model */
	private Optional<IRI> diseaseOf(IRI element) {
		final Set<IRI> diseases = itemsOfClass(OSDiClass.DISEASE);
		for (IRI disease : diseases) {
			if (wrap.getValues(disease, OSDiObjectProperty.HAS_PROGRESSION_ELEMENT).contains(element)) {
				return Optional.of(disease);
			}
		}
		return diseases.size() == 1 ? Optional.of(diseases.iterator().next()) : Optional.empty();
	}

	private boolean supersedes(IRI a, IRI b) {
		return wrap.getValues(a, OSDiObjectProperty.SUPERSEDES_CLINICAL_PROGRESSION).contains(b);
	}

	private boolean isAcute(IRI element) {
		return wrap.isInstanceOf(element, OSDiClass.ACUTE_MANIFESTATION);
	}

	private Optional<IRI> single(Set<IRI> values) {
		return values.size() == 1 ? Optional.of(values.iterator().next()) : Optional.empty();
	}

	/** Elements with an initial proportion, declared from the element or from a population */
	private Set<IRI> elementsWithInitialProportion() {
		final Set<IRI> result = new TreeSet<>();
		for (IRI element : elements) {
			if (!wrap.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION).isEmpty()) {
				result.add(element);
			}
		}
		for (IRI population : itemsOfClass(OSDiClass.POPULATION)) {
			for (IRI param : wrap.getValues(population, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
				for (IRI owner : wrap.getValues(param, OSDiObjectProperty.IS_PARAMETER_OF)) {
					if (elements.contains(owner)) {
						result.add(owner);
					}
				}
			}
		}
		return result;
	}

	// ------------------------------------------------------------------------------------------------ steps

	/** A18 and A19: inverse properties and the deprecated members of the combination rules */
	private void normalizeInverses() {
		for (IRI element : elements) {
			for (IRI parent : wrap.getValues(element, OSDiObjectProperty.IS_SUB_PROGRESSION_OF)) {
				assertTriple(parent, OSDiObjectProperty.HAS_SUB_PROGRESSION, element, ProgressionShortForm.A18, element);
			}
			for (IRI previous : wrap.getValues(element, OSDiObjectProperty.HAS_PREVIOUS)) {
				assertTriple(previous, OSDiObjectProperty.HAS_NEXT, element, ProgressionShortForm.A18, element);
			}
			for (IRI superseding : wrap.getValues(element, OSDiObjectProperty.IS_SUPERSEDED_BY_CLINICAL_PROGRESSION)) {
				assertTriple(superseding, OSDiObjectProperty.SUPERSEDES_CLINICAL_PROGRESSION, element, ProgressionShortForm.A18, element);
			}
		}
		for (IRI rule : itemsOfClass(OSDiClass.PROGRESSION_COMBINATION_RULE)) {
			for (IRI member : wrap.getValues(rule, OSDiObjectProperty.HAS_PROGRESSION_ELEMENT)) {
				assertTriple(rule, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT, member, ProgressionShortForm.A19, rule);
			}
		}
	}

	/** A2: a pathway with a single parameter and without hasTransitionRisk */
	private void normalizeParametersOfPathways() {
		for (IRI pathway : allPathways()) {
			if (wrap.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK).isEmpty()) {
				single(wrap.getValues(pathway, OSDiObjectProperty.HAS_PARAMETER)).ifPresent(
					param -> assertTriple(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK, param, ProgressionShortForm.A2, pathway));
			}
		}
	}

	/** A17: the risk parameter of a member of an alternative combination rule is its proportion within the rule */
	private void normalizeAlternativeMembers() {
		for (IRI rule : itemsOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
			for (IRI member : members(rule)) {
				alternativeMembers.add(member);
				if (wrap.getValues(member, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP).isEmpty()) {
					single(riskParameters(member)).ifPresent(
						param -> assertTriple(member, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP, param, ProgressionShortForm.A17, member));
				}
			}
		}
	}

	/**
	 * Records the pathways that the user declared towards each element. The pathways derived by a previous normalization are excluded, so that
	 * normalizing again adds nothing: they are recognized by their deterministic IRIs
	 */
	private void recordDeclaredPathways() {
		final Set<String> rulePrefixes = new TreeSet<>();
		for (IRI rule : itemsOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			rulePrefixes.add(rule.toString() + "_");
		}
		for (IRI element : elements) {
			final Set<IRI> declared = pathwaysTowards(element);
			declared.removeIf(pathway -> DERIVED_SUFFIXES.stream().anyMatch(suffix -> pathway.toString().equals(element.toString() + suffix))
				|| rulePrefixes.stream().anyMatch(prefix -> pathway.toString().startsWith(prefix)) || isCopyForParent(pathway, element));
			declaredPathways.put(element, declared);
		}
	}

	/** The pathways that the user declared towards an element take precedence over a pathway derived from its risk parameter or frequency (A4) */
	private void overrideBy(IRI element, IRI derived) {
		for (IRI pathway : declaredPathways.getOrDefault(element, Set.of())) {
			assertTriple(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY, derived, ProgressionShortForm.A4, element);
		}
	}

	/** A11, A12 and A13: the steps of the sequential combination rules */
	private void normalizeSequences() {
		for (IRI rule : itemsOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			final Set<IRI> members = members(rule);
			steps.addAll(members);
			final Optional<IRI> first = single(wrap.getValues(rule, OSDiObjectProperty.HAS_FIRST));
			if (first.isEmpty()) {
				continue;
			}
			// The validator ensures that hasNext does not branch nor form a cycle that goes back to the first step
			IRI current = first.get();
			final Set<IRI> visited = new HashSet<>();
			while (current != null && visited.add(current)) {
				final Set<IRI> nexts = new TreeSet<>(wrap.getValues(current, OSDiObjectProperty.HAS_NEXT));
				nexts.retainAll(members);
				final IRI next = nexts.isEmpty() ? null : nexts.iterator().next();
				final Optional<IRI> duration = single(wrap.getValues(current, OSDiObjectProperty.HAS_DURATION));
				final String exitSuffix = "_" + current.getShortForm() + "_Exit";
				final String fromTo = "_" + current.getShortForm() + (next == null ? "" : "_" + next.getShortForm());
				if (next != null) {
					laterSteps.add(next);
					final Optional<IRI> risk = single(riskParameters(next));
					if (risk.isPresent()) {
						final IRI pathway = derivePathwayTowards(next, rule, fromTo, OSDiClass.PATHWAY, ProgressionShortForm.A11);
						assertTriple(pathway, OSDiObjectProperty.HAS_ORIGIN, current, ProgressionShortForm.A11, rule);
						assertTriple(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK, risk.get(), ProgressionShortForm.A11, next);
						overrideBy(next, pathway);
						if (duration.isPresent()) {
							final IRI exit = derive(rule, exitSuffix, OSDiClass.EXIT_TRANSITION, ProgressionShortForm.A13);
							assertTriple(exit, OSDiObjectProperty.HAS_ORIGIN, current, ProgressionShortForm.A13, rule);
							assertTriple(exit, OSDiObjectProperty.HAS_DURATION, duration.get(), ProgressionShortForm.A13, current);
						}
					}
					else if (duration.isPresent()) {
						final IRI pathway = derivePathwayTowards(next, rule, fromTo, OSDiClass.PATHWAY, ProgressionShortForm.A12);
						assertTriple(pathway, OSDiObjectProperty.HAS_ORIGIN, current, ProgressionShortForm.A12, rule);
						assertTriple(pathway, OSDiObjectProperty.HAS_DURATION, duration.get(), ProgressionShortForm.A12, current);
						overrideBy(next, pathway);
					}
				}
				else if (duration.isPresent()) {
					final IRI exit = derive(rule, exitSuffix, OSDiClass.EXIT_TRANSITION, ProgressionShortForm.A13);
					assertTriple(exit, OSDiObjectProperty.HAS_ORIGIN, current, ProgressionShortForm.A13, rule);
					assertTriple(exit, OSDiObjectProperty.HAS_DURATION, duration.get(), ProgressionShortForm.A13, current);
				}
				current = next;
			}
		}
	}

	/** A1, A4, A15 and A21: the risk parameter and the frequency of an element */
	private void normalizeRisksOfElements() {
		for (IRI element : elements) {
			if (alternativeMembers.contains(element) && isAcute(element)) {
				// The first episode of an acute member is the one of the rule, when the individual enters its context; the next ones happen with its frequency
				single(wrap.getValues(element, OSDiObjectProperty.HAS_FREQUENCY)).ifPresent(frequency -> {
					final IRI recurrence = derivePathwayTowards(element, element, "_RecurrencePathway", OSDiClass.PATHWAY, ProgressionShortForm.A15);
					assertTriple(recurrence, OSDiObjectProperty.REQUIRES_HISTORY_OF, element, ProgressionShortForm.A15, element);
					assertTriple(recurrence, OSDiObjectProperty.HAS_FREQUENCY, frequency, ProgressionShortForm.A15, element);
				});
			}
			if (alternativeMembers.contains(element) || laterSteps.contains(element)) {
				continue;
			}
			final Optional<IRI> risk = single(riskParameters(element));
			final Optional<IRI> frequency = isAcute(element) ? single(wrap.getValues(element, OSDiObjectProperty.HAS_FREQUENCY)) : Optional.empty();
			if (risk.isPresent()) {
				final IRI pathway = derivePathwayTowards(element, element, "_RiskPathway", OSDiClass.PATHWAY, ProgressionShortForm.A1);
				assertTriple(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK, risk.get(), ProgressionShortForm.A1, element);
				overrideBy(element, pathway);
				if (frequency.isPresent()) {
					// The first episode according to the risk, and the next ones according to the frequency
					assertTriple(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, element, ProgressionShortForm.A21, element);
					final IRI recurrence = derivePathwayTowards(element, element, "_RecurrencePathway", OSDiClass.PATHWAY, ProgressionShortForm.A21);
					assertTriple(recurrence, OSDiObjectProperty.REQUIRES_HISTORY_OF, element, ProgressionShortForm.A21, element);
					assertTriple(recurrence, OSDiObjectProperty.HAS_FREQUENCY, frequency.get(), ProgressionShortForm.A21, element);
					overrideBy(element, recurrence);
				}
			}
			else if (frequency.isPresent()) {
				final IRI pathway = derivePathwayTowards(element, element, "_FrequencyPathway", OSDiClass.PATHWAY, ProgressionShortForm.A15);
				assertTriple(pathway, OSDiObjectProperty.HAS_FREQUENCY, frequency.get(), ProgressionShortForm.A15, element);
				overrideBy(element, pathway);
			}
		}
	}

	/**
	 * A11: the individual is in at most one step of a sequence at a time, so the pathways that enter the sequence (towards its first step, from
	 * outside the sequence) require the absence of the other steps. The individual may enter the sequence again after leaving it
	 */
	private void normalizeSequenceEntries() {
		for (IRI rule : itemsOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			final Set<IRI> members = members(rule);
			final Optional<IRI> first = single(wrap.getValues(rule, OSDiObjectProperty.HAS_FIRST));
			if (first.isEmpty() || !members.contains(first.get())) {
				continue;
			}
			for (IRI pathway : pathwaysTowards(first.get())) {
				if (!Collections.disjoint(wrap.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN), members)) {
					continue;
				}
				for (IRI other : members) {
					if (!other.equals(first.get())) {
						assertTriple(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF, other, ProgressionShortForm.A11, rule);
					}
				}
			}
		}
	}

	/** A7: an element without risk, which is always present in its context */
	private void normalizeElementsWithoutRisk() {
		final Set<IRI> withInitialProportion = elementsWithInitialProportion();
		for (IRI element : elements) {
			if (alternativeMembers.contains(element) || laterSteps.contains(element) || withInitialProportion.contains(element)
				|| !riskParameters(element).isEmpty() || !declaredPathways.getOrDefault(element, Set.of()).isEmpty()
				|| (isAcute(element) && !wrap.getValues(element, OSDiObjectProperty.HAS_FREQUENCY).isEmpty())) {
				continue;
			}
			// Once, as soon as the pathway applies (its context, through A8, and its ages, through A16); not again when the element ends
			final IRI pathway = derivePathwayTowards(element, element, "_ContextPathway", OSDiClass.PATHWAY, ProgressionShortForm.A7);
			assertTriple(pathway, OSDiObjectProperty.HAS_DURATION, wrap.toIRI(DURATION_ZERO), ProgressionShortForm.A7, element);
			assertTriple(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, element, ProgressionShortForm.A7, element);
		}
	}

	/** A14: the duration of an element out of a sequence */
	private void normalizeDurations() {
		for (IRI element : elements) {
			if (steps.contains(element)) {
				continue;
			}
			single(wrap.getValues(element, OSDiObjectProperty.HAS_DURATION)).ifPresent(duration -> {
				final IRI exit = derive(element, "_DurationExit", OSDiClass.EXIT_TRANSITION, ProgressionShortForm.A14);
				assertTriple(exit, OSDiObjectProperty.HAS_ORIGIN, element, ProgressionShortForm.A14, element);
				assertTriple(exit, OSDiObjectProperty.HAS_DURATION, duration, ProgressionShortForm.A14, element);
			});
		}
	}

	/** A6: an instant death effect is a death transition triggered by the onset of its element */
	private void normalizeInstantDeaths() {
		for (IRI element : elements) {
			for (IRI effect : wrap.getValues(element, OSDiObjectProperty.HAS_EFFECT)) {
				if (!wrap.isInstanceOf(effect, OSDiClass.INSTANT_DEATH_EFFECT)) {
					continue;
				}
				final Optional<IRI> magnitude = single(wrap.getValues(effect, OSDiObjectProperty.HAS_EFFECT_MAGNITUDE));
				final Optional<IRI> disease = diseaseOf(element);
				if (magnitude.isPresent() && disease.isPresent()) {
					final IRI death = derive(effect, "_DeathTransition", OSDiClass.DEATH_TRANSITION, ProgressionShortForm.A6);
					assertTriple(disease.get(), OSDiObjectProperty.HAS_DEATH_TRANSITION, death, ProgressionShortForm.A6, effect);
					assertTriple(death, OSDiObjectProperty.IS_TRIGGERED_BY, element, ProgressionShortForm.A6, effect);
					assertTriple(death, OSDiObjectProperty.HAS_TRANSITION_RISK, magnitude.get(), ProgressionShortForm.A6, effect);
				}
			}
		}
	}

	/** The properties of a pathway that a copy for another parent keeps (see {@link #normalizeSubProgressionConditions()}) */
	private static final OSDiObjectProperty[] COPIED_PROPERTIES = { OSDiObjectProperty.HAS_ORIGIN, OSDiObjectProperty.REQUIRES, OSDiObjectProperty.REQUIRES_HISTORY_OF,
		OSDiObjectProperty.REQUIRES_NO_HISTORY_OF, OSDiObjectProperty.REQUIRES_ABSENCE_OF, OSDiObjectProperty.IS_TRIGGERED_BY, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION,
		OSDiObjectProperty.OVERRIDES_PATHWAY, OSDiObjectProperty.HAS_TRANSITION_RISK, OSDiObjectProperty.HAS_FREQUENCY, OSDiObjectProperty.HAS_DURATION,
		OSDiObjectProperty.HAS_RISK_MODIFIER, OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE };

	/** The suffix of the copy of a pathway towards a sub-progression for one of its parents */
	private static String copySuffix(IRI parent) {
		return "_In_" + parent.getShortForm();
	}

	/** True if a pathway is the copy of another one towards a sub-progression for one of its parents */
	private boolean isCopyForParent(IRI pathway, IRI element) {
		return parents(element).stream().anyMatch(parent -> pathway.toString().endsWith(copySuffix(parent)));
	}

	/** True if a pathway requires any of the parents of its element by itself, not because of the normalization */
	private boolean declaresParent(IRI pathway, List<IRI> parents) {
		return wrap.getValues(pathway, OSDiObjectProperty.REQUIRES).stream()
			.anyMatch(required -> parents.contains(required) && !isDerived(wrap, pathway, OSDiObjectProperty.REQUIRES, required));
	}

	/**
	 * A8: the pathways towards a sub-progression require its parent. A sub-progression with several parents appears in the context of any of
	 * them, once (decided in phase 7): each pathway towards it requires the first parent, and a copy of the pathway for each of the other parents
	 * requires that parent and overrides the pathway and the previous copies, so that its risk applies once when several parents are present. A
	 * pathway that already requires any of the parents only applies with them, so it is left as it is
	 */
	private void normalizeSubProgressionConditions() {
		for (IRI element : elements) {
			final List<IRI> parents = new ArrayList<>(new TreeSet<>(parents(element)));
			if (parents.isEmpty()) {
				continue;
			}
			final Set<IRI> bases = pathwaysTowards(element);
			bases.removeIf(pathway -> isCopyForParent(pathway, element));
			final Map<IRI, List<IRI>> copies = new TreeMap<>();
			for (IRI base : bases) {
				// Already canonical: it only applies in the context that it declares
				if (declaresParent(base, parents)) {
					copies.put(base, List.of());
					continue;
				}
				assertTriple(base, OSDiObjectProperty.REQUIRES, parents.get(0), ProgressionShortForm.A8, element);
				final List<IRI> previous = new ArrayList<>(List.of(base));
				for (IRI parent : parents.subList(1, parents.size())) {
					final IRI copy = derivePathwayTowards(element, base, copySuffix(parent), OSDiClass.PATHWAY, ProgressionShortForm.A8);
					for (OSDiObjectProperty property : COPIED_PROPERTIES) {
						for (IRI value : wrap.getValues(base, property)) {
							if (!(OSDiObjectProperty.REQUIRES.equals(property) && parents.contains(value))) {
								assertTriple(copy, property, value, ProgressionShortForm.A8, base);
							}
						}
					}
					assertTriple(copy, OSDiObjectProperty.REQUIRES, parent, ProgressionShortForm.A8, element);
					for (IRI overridden : previous) {
						assertTriple(copy, OSDiObjectProperty.OVERRIDES_PATHWAY, overridden, ProgressionShortForm.A8, element);
					}
					previous.add(copy);
				}
				copies.put(base, previous.subList(1, previous.size()));
			}
			// The pathways that override a pathway also override its copies
			for (IRI pathway : pathwaysTowards(element)) {
				for (IRI base : bases) {
					if (wrap.getValues(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY).contains(base) && !copies.get(base).contains(pathway)) {
						for (IRI copy : copies.get(base)) {
							if (!copy.equals(pathway)) {
								assertTriple(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY, copy, ProgressionShortForm.A8, element);
							}
						}
					}
				}
			}
		}
	}

	/** A5: requiring an acute manifestation is being triggered by it */
	private void normalizeAcuteRequirements() {
		for (IRI pathway : allPathways()) {
			if (!wrap.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty()) {
				continue;
			}
			final Set<IRI> acutes = new TreeSet<>();
			for (IRI required : wrap.getValues(pathway, OSDiObjectProperty.REQUIRES)) {
				if (isAcute(required)) {
					acutes.add(required);
				}
			}
			// The validator ensures that there is at most one (V10)
			single(acutes).ifPresent(acute -> assertTriple(pathway, OSDiObjectProperty.IS_TRIGGERED_BY, acute, ProgressionShortForm.A5, pathway));
		}
	}

	/** A3 and A16: the risk modifiers and the ages of an element apply to every pathway towards it */
	private void normalizeModifiersAndAges() {
		for (IRI element : elements) {
			final Set<IRI> towards = pathwaysTowards(element);
			for (IRI modifier : wrap.getValues(element, OSDiObjectProperty.HAS_RISK_MODIFIER)) {
				for (IRI pathway : towards) {
					assertTriple(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER, modifier, ProgressionShortForm.A3, element);
				}
			}
			for (OSDiObjectProperty age : new OSDiObjectProperty[] { OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE }) {
				// The validator ensures that the element and its pathways do not both declare the same age (V15)
				for (IRI value : wrap.getValues(element, age)) {
					for (IRI pathway : towards) {
						assertTriple(pathway, age, value, ProgressionShortForm.A16, element);
					}
				}
			}
		}
	}

	/** A9: E supersedes F */
	private void normalizeSupersedes() {
		for (IRI superseding : elements) {
			for (IRI superseded : wrap.getValues(superseding, OSDiObjectProperty.SUPERSEDES_CLINICAL_PROGRESSION)) {
				for (IRI pathway : pathwaysTowards(superseding)) {
					assertTriple(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, superseded, ProgressionShortForm.A9, superseding);
				}
				// In a symmetric pair, the latest one replaces the previous one, without blocking
				if (!supersedes(superseded, superseding)) {
					for (IRI pathway : pathwaysTowards(superseded)) {
						assertTriple(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF, superseding, ProgressionShortForm.A9, superseding);
					}
				}
			}
		}
	}

	/** A8: the pathways that end a parent also end its sub-progressions */
	private void normalizeSubProgressionEnds() {
		for (IRI pathway : allPathways()) {
			if (wrap.isInstanceOf(pathway, OSDiClass.DEATH_TRANSITION)) {
				continue;
			}
			final Set<IRI> ended = new TreeSet<>(wrap.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			ended.addAll(wrap.getValues(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION));
			final Deque<IRI> pending = new ArrayDeque<>(ended);
			final Set<IRI> origins = wrap.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN);
			while (!pending.isEmpty()) {
				final IRI parent = pending.pop();
				for (IRI child : wrap.getValues(parent, OSDiObjectProperty.HAS_SUB_PROGRESSION)) {
					if (ended.add(child)) {
						pending.push(child);
						if (!origins.contains(child)) {
							assertTriple(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, child, ProgressionShortForm.A8, parent);
						}
					}
				}
			}
		}
	}

	/** A20: an initial proportion is declared from the population and from the element */
	private void normalizeInitialProportions() {
		final Set<IRI> populations = itemsOfClass(OSDiClass.POPULATION);
		final Set<IRI> declaredByPopulations = new TreeSet<>();
		for (IRI population : populations) {
			declaredByPopulations.addAll(wrap.getValues(population, OSDiObjectProperty.HAS_INITIAL_PROPORTION));
		}
		// From the element: the population is the only one of the model (otherwise, V14)
		final Optional<IRI> population = single(populations);
		final List<IRI[]> pending = new ArrayList<>();
		for (IRI element : elements) {
			for (IRI param : wrap.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
				if (!declaredByPopulations.contains(param) && population.isPresent()) {
					pending.add(new IRI[] { population.get(), param, element });
				}
			}
		}
		// From the population: the element is the only one the parameter belongs to (otherwise, V14)
		for (IRI param : declaredByPopulations) {
			final Set<IRI> owners = new TreeSet<>();
			boolean declaredByElement = false;
			for (IRI element : elements) {
				declaredByElement |= wrap.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION).contains(param);
			}
			for (IRI owner : wrap.getValues(param, OSDiObjectProperty.IS_PARAMETER_OF)) {
				if (elements.contains(owner)) {
					owners.add(owner);
				}
			}
			if (!declaredByElement && owners.size() == 1) {
				pending.add(new IRI[] { owners.iterator().next(), param, param });
			}
		}
		for (IRI[] triple : pending) {
			assertTriple(triple[0], OSDiObjectProperty.HAS_INITIAL_PROPORTION, triple[1], ProgressionShortForm.A20, triple[2]);
		}
	}

	@Override
	public String toString() {
		return "Progression normalizer of " + modelIRI;
	}
}

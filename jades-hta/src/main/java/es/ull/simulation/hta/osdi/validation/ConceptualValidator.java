package es.ull.simulation.hta.osdi.validation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Validates the knowledge of a model of OSDi, independently of the type of model to generate (phase 4 of docs/archive/osdi-1.4-transitions-plan.md).
 * It detects incoherences of the knowledge (errors, which must always be rejected) and knowledge that is probably incomplete or redundant
 * (warnings); see {@link ConceptualRule}. It does not know any generator: whether a type of model can represent coherent knowledge is the
 * concern of the generators and of the adequacy analysis.
 * <p>
 * The individual of the model (and its class, e.g., DecisionTreeModel) is only used to delimit the knowledge that goes together: the items
 * that the model includes (includesModelItem). The class of the model is ignored, so the report is the same whatever the type of model to
 * generate. The validator reads the asserted triples of the ontology directly, instead of the wrappers of the generators, so it can be applied
 * before them, even to knowledge that the wrappers would reject.
 * </p>
 * @author Iván Castilla Rodríguez
 */
public final class ConceptualValidator {
	private final OSDiWrapper wrap;
	private final IRI modelIRI;
	/** The ontology as the model sees it: other models may share its items */
	private final ModelKnowledge knowledge;
	private final ValidationReport report;
	/** The items included in the model */
	private final Set<IRI> items;
	/** The clinical progression elements of the model */
	private final Set<IRI> elements = new TreeSet<>();
	/** The pathways of the model (death transitions included) */
	private final Set<IRI> pathways = new TreeSet<>();
	/** For each pathway, the elements whose risk characterization it is */
	private final Map<IRI, Set<IRI>> destinations = new HashMap<>();

	private ConceptualValidator(OSDiWrapper wrap, IRI modelIRI) {
		this.wrap = wrap;
		this.modelIRI = modelIRI;
		this.knowledge = new ModelKnowledge(wrap, modelIRI);
		this.report = new ValidationReport(modelIRI);
		this.items = new HashSet<>(knowledge.getValues(modelIRI, OSDiObjectProperty.INCLUDES_MODEL_ITEM));
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				elements.add(item);
			}
			else if (wrap.isInstanceOf(item, OSDiClass.PATHWAY)) {
				pathways.add(item);
			}
		}
		for (IRI element : elements) {
			for (IRI risk : knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
				if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
					pathways.add(risk);
					destinations.computeIfAbsent(risk, k -> new TreeSet<>()).add(element);
				}
			}
		}
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.DISEASE)) {
				pathways.addAll(knowledge.getValues(item, OSDiObjectProperty.HAS_DEATH_TRANSITION));
			}
		}
	}

	/**
	 * Validates the knowledge of a model
	 * @param wrap The wrapper of the ontology
	 * @param modelIRI The individual of the model, which delimits the knowledge to validate (its class is ignored)
	 * @return The report with the diagnostics
	 */
	public static ValidationReport validate(OSDiWrapper wrap, IRI modelIRI) {
		final ConceptualValidator validator = new ConceptualValidator(wrap, modelIRI);
		validator.checkCombinationRules();
		validator.checkSubProgressionCycles();
		validator.checkSequentialRules();
		validator.checkBaseRisks();
		validator.checkAbsenceContradictions();
		validator.checkOverrideCycles();
		validator.checkTriggeringEvents();
		validator.checkAlternativeContexts();
		validator.checkAlternativeProportions();
		validator.checkInitialProportionRelations();
		validator.checkAgeWindows();
		validator.checkDevelopments();
		validator.checkRisksOfOtherModels();
		validator.checkInterventionEffects();
		validator.checkInitialProportions();
		validator.checkTimeReferences();
		validator.checkReachability();
		validator.checkUnconditionalPathways();
		validator.checkDeathTransitions();
		validator.checkDeprecatedRuleMembers();
		validator.checkProportionsAsRisks();
		validator.checkExclusiveInitialProportions();
		validator.checkInitialProportionTypes();
		return validator.report;
	}

	/**
	 * Validates the knowledge of a model
	 * @param modelWrapper The model, which delimits the knowledge to validate (its type is ignored)
	 * @return The report with the diagnostics
	 */
	public static ValidationReport validate(ModelWrapper modelWrapper) {
		return validate(modelWrapper.getOSDiWrapper(), modelWrapper.getIndividualIRI());
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void add(ConceptualRule rule, String message, IRI... individuals) {
		report.add(new Diagnostic(rule, message, List.of(individuals)));
	}

	private static String name(IRI iri) {
		return iri.getShortForm();
	}

	/**
	 * Returns true if a class is one of the combination rules, whose instances are only considered if they combine clinical progression
	 * elements (a ProgressionCombinationRule is inferred from its members in OSDi 1.4, see OSDiWrapper#isProgressionCombinationRule)
	 */
	private static boolean isRuleClass(OSDiClass clazz) {
		return clazz == OSDiClass.PROGRESSION_COMBINATION_RULE || clazz == OSDiClass.ALTERNATIVE_COMBINATION_RULE
			|| clazz == OSDiClass.SEQUENTIAL_COMBINATION_RULE || clazz == OSDiClass.COEXISTENT_COMBINATION_RULE;
	}

	private Set<IRI> rulesOfClass(OSDiClass clazz) {
		final Set<IRI> rules = new TreeSet<>();
		for (IRI item : items) {
			if (isRuleClass(clazz) ? wrap.isProgressionCombinationRule(item) && (clazz == OSDiClass.PROGRESSION_COMBINATION_RULE || wrap.isInstanceOf(item, clazz))
					: wrap.isInstanceOf(item, clazz)) {
				rules.add(item);
			}
		}
		return rules;
	}

	private Set<IRI> members(IRI rule) {
		return new TreeSet<>(knowledge.getValues(rule, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT));
	}

	/** True if a supersedes b, declared with supersedesClinicalProgression or with its inverse */
	private boolean supersedes(IRI a, IRI b) {
		return knowledge.getValues(a, OSDiObjectProperty.SUPERSEDES_CLINICAL_PROGRESSION).contains(b)
			|| knowledge.getValues(b, OSDiObjectProperty.IS_SUPERSEDED_BY_CLINICAL_PROGRESSION).contains(a);
	}

	/** The sub-progressions of an element, declared from the parent or from the child */
	private Set<IRI> subProgressions(IRI element) {
		final Set<IRI> children = new TreeSet<>(knowledge.getValues(element, OSDiObjectProperty.HAS_SUB_PROGRESSION));
		for (IRI candidate : elements) {
			if (knowledge.getValues(candidate, OSDiObjectProperty.IS_SUB_PROGRESSION_OF).contains(element)) {
				children.add(candidate);
			}
		}
		return children;
	}

	/** The parents of an element as a sub-progression */
	private Set<IRI> parents(IRI element) {
		final Set<IRI> parents = new TreeSet<>(knowledge.getValues(element, OSDiObjectProperty.IS_SUB_PROGRESSION_OF));
		for (IRI candidate : elements) {
			if (knowledge.getValues(candidate, OSDiObjectProperty.HAS_SUB_PROGRESSION).contains(element)) {
				parents.add(candidate);
			}
		}
		return parents;
	}

	/** The risk parameters (not pathways) of an element */
	private Set<IRI> riskParameters(IRI element) {
		final Set<IRI> params = new TreeSet<>();
		for (IRI risk : knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (!wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
				params.add(risk);
			}
		}
		return params;
	}

	/** The pathways towards an element */
	private Set<IRI> pathwaysTowards(IRI element) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI risk : knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
				result.add(risk);
			}
		}
		return result;
	}

	/**
	 * The base risk of a pathway: its hasTransitionRisk or, for compatibility, its only asserted hasParameter
	 * @return the base risks found (more than one, or none, is reported by V7)
	 */
	private Set<IRI> baseRisksOfPathway(IRI pathway) {
		final Set<IRI> transitionRisks = knowledge.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
		if (!transitionRisks.isEmpty()) {
			return new TreeSet<>(transitionRisks);
		}
		return new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.HAS_PARAMETER));
	}

	/**
	 * How a pathway happens: its base risk (see {@link #baseRisksOfPathway(IRI)}), its frequency of episodes or the time in its origin
	 * @return the parameters found (more than one, or none in a pathway that is not triggered by an event, is reported by V7)
	 */
	private Set<IRI> waysOfPathway(IRI pathway) {
		final Set<IRI> result = baseRisksOfPathway(pathway);
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_FREQUENCY));
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_DURATION));
		return result;
	}

	private OSDiDataItemType dataItemType(IRI parameter) {
		final Set<IRI> types = knowledge.getValues(parameter, OSDiObjectProperty.HAS_DATA_ITEM_TYPE);
		return types.isEmpty() ? OSDiDataItemType.DI_UNDEFINED : OSDiDataItemType.fromIndividualIRI(types.iterator().next());
	}

	/** The conditions of a pathway that require something present or past: required elements and interventions, origin, history and triggering event */
	private Set<IRI> positiveConditions(IRI pathway) {
		final Set<IRI> result = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES));
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF));
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY));
		return result;
	}

	/** All the conditions of a pathway: the positive ones, the absence of elements and the lack of history */
	private Set<IRI> conditions(IRI pathway) {
		final Set<IRI> result = positiveConditions(pathway);
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF));
		result.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF));
		return result;
	}

	/** The next steps of each member of a sequential rule, declared with hasNext or with its inverse */
	private Map<IRI, Set<IRI>> nextSteps(Set<IRI> members) {
		final Map<IRI, Set<IRI>> next = new HashMap<>();
		for (IRI member : members) {
			for (IRI other : knowledge.getValues(member, OSDiObjectProperty.HAS_NEXT)) {
				if (members.contains(other)) {
					next.computeIfAbsent(member, k -> new TreeSet<>()).add(other);
				}
			}
			for (IRI other : knowledge.getValues(member, OSDiObjectProperty.HAS_PREVIOUS)) {
				if (members.contains(other)) {
					next.computeIfAbsent(other, k -> new TreeSet<>()).add(member);
				}
			}
		}
		return next;
	}

	// ------------------------------------------------------------------------------------------------ rules

	/** V17 */
	private void checkRisksOfOtherModels() {
		for (IRI element : elements) {
			if (!knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION).isEmpty()) {
				continue;
			}
			final Set<IRI> ofOthers = new TreeSet<>(knowledge.getValuesOfOtherModels(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION));
			if (!ofOthers.isEmpty()) {
				add(ConceptualRule.V17, name(element) + " declares pathways or risks, but the model does not include any of them: "
					+ ofOthers.stream().map(ConceptualValidator::name).toList() + " only belong to other models. Include the ones that apply (includedByModel or"
					+ " includesModelItem) or, if the element is always present in this model, a pathway with a duration of zero.", element);
			}
		}
	}

	/** V1 and V2 */
	private void checkCombinationRules() {
		final Set<IRI> alternatives = rulesOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE);
		final Set<IRI> coexistents = rulesOfClass(OSDiClass.COEXISTENT_COMBINATION_RULE);
		for (IRI alternative : alternatives) {
			final List<IRI> altMembers = new ArrayList<>(members(alternative));
			for (IRI coexistent : coexistents) {
				final Set<IRI> shared = members(coexistent);
				shared.retainAll(altMembers);
				if (shared.size() > 1) {
					final List<IRI> involved = new ArrayList<>(shared);
					involved.add(alternative);
					involved.add(coexistent);
					add(ConceptualRule.V1, "The elements " + shared.stream().map(ConceptualValidator::name).toList() + " are alternatives (" + name(alternative)
						+ ") and coexist (" + name(coexistent) + ") at the same time. Keep only the rule that describes the knowledge.", involved.toArray(IRI[]::new));
				}
			}
			for (int i = 0; i < altMembers.size(); i++) {
				for (int j = 0; j < altMembers.size(); j++) {
					if (i != j && supersedes(altMembers.get(i), altMembers.get(j))) {
						add(ConceptualRule.V2, name(altMembers.get(i)) + " supersedes " + name(altMembers.get(j)) + ", but both are members of the alternative combination rule "
							+ name(alternative) + ". Alternatives are fixed when entering the context; that some individuals progress from one to the other is a pathway with origin.",
							altMembers.get(i), altMembers.get(j), alternative);
					}
				}
			}
		}
	}

	/** V3 */
	private void checkSubProgressionCycles() {
		final Set<IRI> reported = new HashSet<>();
		for (IRI start : elements) {
			// Depth-first search of a path from the children of start back to start
			final List<IRI> path = findPath(start, start, new HashSet<>());
			if (path != null && !reported.contains(start)) {
				reported.addAll(path);
				add(ConceptualRule.V3, "The sub-progressions form a cycle: " + path.stream().map(ConceptualValidator::name).toList() + ". An element cannot be part of itself.",
					path.toArray(IRI[]::new));
			}
		}
	}

	private List<IRI> findPath(IRI from, IRI target, Set<IRI> visited) {
		for (IRI child : subProgressions(from)) {
			if (child.equals(target)) {
				final List<IRI> path = new ArrayList<>();
				path.add(from);
				return path;
			}
			if (visited.add(child)) {
				final List<IRI> rest = findPath(child, target, visited);
				if (rest != null) {
					rest.add(0, from);
					return rest;
				}
			}
		}
		return null;
	}

	/** V4 and V6 */
	private void checkSequentialRules() {
		for (IRI rule : rulesOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			final Set<IRI> members = members(rule);
			final Set<IRI> firsts = knowledge.getValues(rule, OSDiObjectProperty.HAS_FIRST);
			if (firsts.isEmpty()) {
				add(ConceptualRule.V4, "The sequential combination rule " + name(rule) + " does not declare its first step (hasFirst).", rule);
			}
			for (IRI first : firsts) {
				if (!members.contains(first)) {
					add(ConceptualRule.V4, "The first step " + name(first) + " of the sequential combination rule " + name(rule) + " is not one of its members (affectsProgressionElement).", rule, first);
				}
			}
			final Map<IRI, Set<IRI>> next = nextSteps(members);
			final Map<IRI, Set<IRI>> previous = new HashMap<>();
			for (Map.Entry<IRI, Set<IRI>> entry : next.entrySet()) {
				if (entry.getValue().size() > 1) {
					add(ConceptualRule.V4, "In the sequential combination rule " + name(rule) + ", " + name(entry.getKey()) + " has several next steps: "
						+ entry.getValue().stream().map(ConceptualValidator::name).toList() + ". Branches are pathways, not a sequence.", rule, entry.getKey());
				}
				for (IRI step : entry.getValue()) {
					previous.computeIfAbsent(step, k -> new TreeSet<>()).add(entry.getKey());
					if (supersedes(entry.getKey(), step) && !supersedes(step, entry.getKey())) {
						add(ConceptualRule.V4, "In the sequential combination rule " + name(rule) + ", " + name(step) + " follows " + name(entry.getKey()) + ", but "
							+ name(entry.getKey()) + " supersedes it.", rule, entry.getKey(), step);
					}
					for (IRI pathway : pathwaysTowards(step)) {
						if (knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN).contains(entry.getKey())) {
							add(ConceptualRule.V6, "The transition from " + name(entry.getKey()) + " to " + name(step) + " is declared by the sequential combination rule " + name(rule)
								+ " and by the pathway " + name(pathway) + ". Declare it only once.", rule, pathway, entry.getKey(), step);
						}
					}
				}
			}
			for (Map.Entry<IRI, Set<IRI>> entry : previous.entrySet()) {
				if (entry.getValue().size() > 1) {
					add(ConceptualRule.V4, "In the sequential combination rule " + name(rule) + ", " + name(entry.getKey()) + " follows several steps: "
						+ entry.getValue().stream().map(ConceptualValidator::name).toList() + ".", rule, entry.getKey());
				}
			}
		}
	}

	/** V7 */
	private void checkBaseRisks() {
		for (IRI element : elements) {
			final Set<IRI> params = riskParameters(element);
			if (params.size() > 1) {
				add(ConceptualRule.V7, name(element) + " has several risk parameters " + params.stream().map(ConceptualValidator::name).toList()
					+ ". Declare a single base risk (hasRiskCharacterization) and the relative parameters with hasRiskModifier.", element);
			}
			checkModifiers(element, params);
		}
		for (IRI pathway : pathways) {
			final Set<IRI> transitionRisks = knowledge.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final Set<IRI> base = baseRisksOfPathway(pathway);
			final Set<IRI> ways = waysOfPathway(pathway);
			if (ways.isEmpty()) {
				// A pathway triggered by an event without risk always happens upon the event
				if (knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty()) {
					add(ConceptualRule.V7, "The pathway " + name(pathway) + " has no risk. Declare it with hasTransitionRisk, hasFrequency or hasDuration, or declare the event"
						+ " that triggers it (isTriggeredBy).", pathway);
				}
			}
			else if (base.size() > 1) {
				add(ConceptualRule.V7, "The pathway " + name(pathway) + (transitionRisks.isEmpty() ? " has several parameters " : " has several transition risks ")
					+ base.stream().map(ConceptualValidator::name).toList() + ". Declare a single base risk with hasTransitionRisk and the relative parameters with hasRiskModifier.", pathway);
			}
			else if (ways.size() > 1) {
				add(ConceptualRule.V7, "The pathway " + name(pathway) + " declares how it happens in several ways " + ways.stream().map(ConceptualValidator::name).toList()
					+ ". Declare only one: a transition risk (hasTransitionRisk), a frequency (hasFrequency) or a time in its origin (hasDuration); competing ways are several pathways.", pathway);
			}
			checkModifiers(pathway, ways);
		}
	}

	private void checkModifiers(IRI owner, Set<IRI> base) {
		final Set<IRI> modifiers = knowledge.getValues(owner, OSDiObjectProperty.HAS_RISK_MODIFIER);
		if (!modifiers.isEmpty() && base.isEmpty()) {
			add(ConceptualRule.V7, name(owner) + " declares risk modifiers but no base risk to modify.", owner);
		}
		for (IRI modifier : modifiers) {
			final OSDiDataItemType type = dataItemType(modifier);
			if (!type.isRelative()) {
				add(ConceptualRule.V7, "The risk modifier " + name(modifier) + " of " + name(owner) + " is not relative (" + type.getShortName()
					+ "). A modifier must be a relative risk, a hazard ratio, an odds ratio or a factor.", owner, modifier);
			}
		}
	}

	/** V8 */
	private void checkAbsenceContradictions() {
		for (IRI pathway : pathways) {
			final Set<IRI> present = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES));
			present.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			present.addAll(knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY));
			final Set<IRI> history = new TreeSet<>(present);
			history.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF));
			history.retainAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF));
			for (IRI element : history) {
				add(ConceptualRule.V8, "The pathway " + name(pathway) + " requires the history of " + name(element) + " (requiresHistoryOf, or its presence) and also no"
					+ " history of it (requiresNoHistoryOf), so it can never apply.", pathway, element);
			}
			present.retainAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF));
			for (IRI element : present) {
				add(ConceptualRule.V8, "The pathway " + name(pathway) + " requires " + name(element) + " (requires, hasOrigin or isTriggeredBy) and also its absence"
					+ " (requiresAbsenceOf), so it can never apply.", pathway, element);
			}
		}
	}

	/** V9 */
	private void checkOverrideCycles() {
		final Set<IRI> reported = new HashSet<>();
		for (IRI start : pathways) {
			final List<IRI> path = findOverridePath(start, start, new HashSet<>());
			if (path != null && !reported.contains(start)) {
				reported.addAll(path);
				add(ConceptualRule.V9, "The precedences between pathways (overridesPathway) form a cycle: " + path.stream().map(ConceptualValidator::name).toList()
					+ ". A pathway cannot take precedence over itself.", path.toArray(IRI[]::new));
			}
		}
	}

	private List<IRI> findOverridePath(IRI from, IRI target, Set<IRI> visited) {
		for (IRI overridden : new TreeSet<>(knowledge.getValues(from, OSDiObjectProperty.OVERRIDES_PATHWAY))) {
			if (overridden.equals(target)) {
				final List<IRI> path = new ArrayList<>();
				path.add(from);
				return path;
			}
			if (visited.add(overridden)) {
				final List<IRI> rest = findOverridePath(overridden, target, visited);
				if (rest != null) {
					rest.add(0, from);
					return rest;
				}
			}
		}
		return null;
	}

	/** V10 */
	private void checkTriggeringEvents() {
		for (IRI pathway : pathways) {
			final Set<IRI> events = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY));
			for (IRI required : knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES)) {
				if (wrap.isInstanceOf(required, OSDiClass.ACUTE_MANIFESTATION)) {
					events.add(required);
				}
			}
			if (events.size() > 1) {
				final List<IRI> involved = new ArrayList<>();
				involved.add(pathway);
				involved.addAll(events);
				add(ConceptualRule.V10, "The pathway " + name(pathway) + " has several triggering events " + events.stream().map(ConceptualValidator::name).toList()
					+ " (isTriggeredBy, and requiring an acute manifestation, which is a short form of it). A pathway is evaluated once per occurrence of a single event.",
					involved.toArray(IRI[]::new));
			}
		}
	}

	/** V11 */
	private void checkAlternativeContexts() {
		for (IRI rule : rulesOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
			final Map<Set<IRI>, Set<IRI>> byContext = new HashMap<>();
			for (IRI member : members(rule)) {
				byContext.computeIfAbsent(parents(member), k -> new TreeSet<>()).add(member);
			}
			if (byContext.size() > 1) {
				final List<String> description = new ArrayList<>();
				for (Map.Entry<Set<IRI>, Set<IRI>> entry : byContext.entrySet()) {
					description.add(entry.getValue().stream().map(ConceptualValidator::name).toList() + " in "
						+ (entry.getKey().isEmpty() ? "the disease" : entry.getKey().stream().map(ConceptualValidator::name).toList().toString()));
				}
				description.sort(null);
				final List<IRI> involved = new ArrayList<>();
				involved.add(rule);
				involved.addAll(members(rule));
				add(ConceptualRule.V11, "The members of the alternative combination rule " + name(rule) + " are in different contexts: " + String.join("; ", description)
					+ ". The context of a rule is the common parent of its members (hasSubProgression) or, if they have none, the disease.", involved.toArray(IRI[]::new));
			}
		}
	}

	/** V12 */
	private void checkAlternativeProportions() {
		final Set<IRI> alternatives = rulesOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE);
		for (IRI element : elements) {
			if (!knowledge.getValues(element, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP).isEmpty()) {
				final List<IRI> rules = alternatives.stream().filter(rule -> members(rule).contains(element)).toList();
				if (rules.size() != 1) {
					add(ConceptualRule.V12, name(element) + " declares a proportion within group (hasProportionWithinGroup), but it is a member of "
						+ (rules.isEmpty() ? "no alternative combination rule" : "several alternative combination rules " + rules.stream().map(ConceptualValidator::name).toList())
						+ ". The proportion of an element is that of the single alternative rule it belongs to.", element);
				}
			}
		}
		for (IRI rule : alternatives) {
			final List<IRI> withoutProportion = new ArrayList<>();
			for (IRI member : members(rule)) {
				final Set<IRI> proportions = new TreeSet<>(knowledge.getValues(member, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP));
				proportions.addAll(riskParameters(member));
				if (proportions.isEmpty()) {
					withoutProportion.add(member);
				}
				else if (proportions.size() > 1) {
					add(ConceptualRule.V12, "The member " + name(member) + " of the alternative combination rule " + name(rule) + " declares several proportions "
						+ proportions.stream().map(ConceptualValidator::name).toList() + " (hasProportionWithinGroup, or a risk parameter, which is its short form).", rule, member);
				}
			}
			final boolean nullProgression = wrap.getNullOption(rule).orElse(false);
			if (withoutProportion.size() > 1) {
				add(ConceptualRule.V12, "Several members of the alternative combination rule " + name(rule) + " declare no proportion: "
					+ withoutProportion.stream().map(ConceptualValidator::name).toList() + ". At most one member may lack it, and takes the rest.", rule);
			}
			else if (withoutProportion.size() == 1 && nullProgression) {
				add(ConceptualRule.V12, "The member " + name(withoutProportion.get(0)) + " of the alternative combination rule " + name(rule) + " declares no proportion, but the"
					+ " rule has a null progression (hasNullProgression), which already takes the rest.", rule, withoutProportion.get(0));
			}
		}
	}

	/** V14 */
	private void checkInitialProportionRelations() {
		final Set<IRI> populations = rulesOfClass(OSDiClass.POPULATION);
		final Map<IRI, Set<IRI>> elementsOfParam = new TreeMap<>();
		final Map<IRI, Set<IRI>> populationsOfParam = new TreeMap<>();
		for (IRI element : elements) {
			for (IRI param : knowledge.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
				elementsOfParam.computeIfAbsent(param, k -> new TreeSet<>()).add(element);
			}
		}
		for (IRI population : populations) {
			for (IRI param : knowledge.getValues(population, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
				populationsOfParam.computeIfAbsent(param, k -> new TreeSet<>()).add(population);
				final Set<IRI> owners = elementsOfParam.computeIfAbsent(param, k -> new TreeSet<>());
				// Declared only from the population: its element is the one the parameter belongs to (isParameterOf)
				for (IRI owner : knowledge.getValues(param, OSDiObjectProperty.IS_PARAMETER_OF)) {
					if (elements.contains(owner)) {
						owners.add(owner);
					}
				}
			}
		}
		final Map<IRI, Map<IRI, Set<IRI>>> paramsOfElementAndPopulation = new TreeMap<>();
		for (Map.Entry<IRI, Set<IRI>> entry : elementsOfParam.entrySet()) {
			final IRI param = entry.getKey();
			final Set<IRI> owners = entry.getValue();
			Set<IRI> pops = populationsOfParam.getOrDefault(param, Set.of());
			if (owners.size() > 1) {
				final List<IRI> involved = new ArrayList<>(owners);
				involved.add(0, param);
				add(ConceptualRule.V14, "The parameter " + name(param) + " is the initial proportion of several elements " + owners.stream().map(ConceptualValidator::name).toList()
					+ ". Each element needs its own initial proportion.", involved.toArray(IRI[]::new));
			}
			else if (owners.isEmpty()) {
				add(ConceptualRule.V14, "The initial proportion " + name(param) + " of the population " + pops.stream().map(ConceptualValidator::name).toList()
					+ " is not related to any clinical progression element. Declare it also from the element (hasInitialProportion).", param);
			}
			if (pops.isEmpty()) {
				if (populations.size() > 1) {
					final List<IRI> involved = new ArrayList<>(owners);
					involved.add(0, param);
					add(ConceptualRule.V14, "The initial proportion " + name(param) + " of " + owners.stream().map(ConceptualValidator::name).toList()
						+ " is declared only from the element, and the model has several populations " + populations.stream().map(ConceptualValidator::name).toList()
						+ ". Declare it also from its population (hasInitialProportion).", involved.toArray(IRI[]::new));
				}
				pops = populations.size() == 1 ? populations : Set.of();
			}
			if (owners.size() == 1) {
				for (IRI population : pops) {
					paramsOfElementAndPopulation.computeIfAbsent(owners.iterator().next(), k -> new TreeMap<>()).computeIfAbsent(population, k -> new TreeSet<>()).add(param);
				}
			}
		}
		for (Map.Entry<IRI, Map<IRI, Set<IRI>>> entry : paramsOfElementAndPopulation.entrySet()) {
			for (Map.Entry<IRI, Set<IRI>> byPopulation : entry.getValue().entrySet()) {
				if (byPopulation.getValue().size() > 1) {
					final List<IRI> involved = new ArrayList<>(byPopulation.getValue());
					involved.add(0, byPopulation.getKey());
					involved.add(0, entry.getKey());
					add(ConceptualRule.V14, name(entry.getKey()) + " has several initial proportions in the population " + name(byPopulation.getKey()) + ": "
						+ byPopulation.getValue().stream().map(ConceptualValidator::name).toList() + ".", involved.toArray(IRI[]::new));
				}
			}
		}
	}

	/** V15 */
	private void checkAgeWindows() {
		for (IRI element : elements) {
			for (OSDiObjectProperty age : new OSDiObjectProperty[] { OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE }) {
				if (knowledge.getValues(element, age).isEmpty()) {
					continue;
				}
				for (IRI pathway : pathwaysTowards(element)) {
					// The copies of the ages of the element (A16), which the normalization of another model that shares the element may have asserted
					// in the same wrapper, are not declared ages
					if (knowledge.getValues(pathway, age).stream().anyMatch(value -> !wrap.isDerived(pathway, age, value))) {
						add(ConceptualRule.V15, name(element) + " and the pathway " + name(pathway) + " towards it both declare " + age.getShortName()
							+ ". The ages of an element apply to every pathway towards it: declare the age in only one of them.", element, pathway);
					}
				}
			}
		}
	}

	/** True if an individual is a development (OSDi-A22) */
	private boolean isDevelopment(IRI individual) {
		return wrap.isInstanceOf(individual, OSDiClass.DEVELOPMENT);
	}

	/** True if a pathway leads to a development */
	private boolean leadsToDevelopment(IRI pathway) {
		return destinations.getOrDefault(pathway, Set.of()).stream().anyMatch(this::isDevelopment);
	}

	/**
	 * The values of a property declared by an individual, without the copies that the normalization of another model that shares the individual
	 * may have asserted in the same wrapper
	 */
	private Set<IRI> declared(IRI subject, OSDiObjectProperty property) {
		final Set<IRI> result = new TreeSet<>();
		for (IRI value : knowledge.getValues(subject, property)) {
			if (!wrap.isDerived(subject, property, value)) {
				result.add(value);
			}
		}
		return result;
	}

	/** The types of risk that are measured in time, which a development cannot have (OSDi-A22) */
	private static final Set<OSDiDataItemType> TEMPORAL_RISK_TYPES = Set.of(OSDiDataItemType.DI_RATE, OSDiDataItemType.DI_INCIDENCE, OSDiDataItemType.DI_TIME_TO_EVENT);

	/**
	 * True if a risk has a time reference: a rate, an incidence, a time to event, or any risk with a reference period. Other types that are not a
	 * risk (e.g., a relative risk) are reported by other rules
	 */
	private boolean hasTimeReference(IRI param) {
		return TEMPORAL_RISK_TYPES.contains(dataItemType(param)) || !knowledge.getValues(param, OSDiObjectProperty.HAS_REFERENCE_PERIOD).isEmpty();
	}

	/** The properties that give a temporal component to an element or to a pathway, which a development cannot have (OSDi-A22) */
	private static final OSDiObjectProperty[] TEMPORAL_PROPERTIES = { OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE,
		OSDiObjectProperty.HAS_DURATION, OSDiObjectProperty.HAS_FREQUENCY };

	/** The conditions of a pathway towards a development that may only involve other developments (OSDi-A22) */
	private static final OSDiObjectProperty[] CONDITIONS_ON_DEVELOPMENTS = { OSDiObjectProperty.REQUIRES, OSDiObjectProperty.REQUIRES_HISTORY_OF,
		OSDiObjectProperty.REQUIRES_ABSENCE_OF, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF };

	/** V16 */
	private void checkDevelopments() {
		final String reason = " A development is a form of presentation of the disease, with no temporal component (OSDi-A22).";
		final Set<IRI> developments = new TreeSet<>(elements.stream().filter(this::isDevelopment).toList());
		for (IRI development : developments) {
			for (OSDiObjectProperty property : TEMPORAL_PROPERTIES) {
				if (!declared(development, property).isEmpty()) {
					add(ConceptualRule.V16, "The development " + name(development) + " declares " + property.getShortName() + "." + reason, development);
				}
			}
			for (IRI param : riskParameters(development)) {
				if (hasTimeReference(param)) {
					add(ConceptualRule.V16, "The risk " + name(param) + " of the development " + name(development) + " (" + dataItemType(param).getShortName()
						+ ") has a time reference. The risk of a development is the proportion of its context that presents it: use DI_Proportion." + reason,
						development, param);
				}
			}
			for (IRI pathway : pathwaysTowards(development)) {
				checkPathwayTowardsDevelopment(pathway, development, reason);
			}
		}
		for (IRI superseding : elements) {
			for (IRI superseded : elements) {
				if (!superseding.equals(superseded) && (developments.contains(superseding) || developments.contains(superseded)) && supersedes(superseding, superseded)) {
					add(ConceptualRule.V16, name(superseding) + " supersedes " + name(superseded) + ", but a development neither supersedes nor is superseded." + reason,
						superseding, superseded);
				}
			}
		}
		for (IRI item : items) {
			for (IRI ended : declared(item, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION)) {
				if (developments.contains(ended)) {
					add(ConceptualRule.V16, name(item) + " ends the development " + name(ended) + ", but nothing ends a development." + reason, item, ended);
				}
			}
		}
		for (IRI rule : rulesOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			for (IRI member : members(rule)) {
				if (developments.contains(member)) {
					add(ConceptualRule.V16, "The development " + name(member) + " is a step of the sequential combination rule " + name(rule) + "." + reason, rule, member);
				}
			}
		}
	}

	private void checkPathwayTowardsDevelopment(IRI pathway, IRI development, String reason) {
		final String towards = "The pathway " + name(pathway) + " towards the development " + name(development);
		for (OSDiObjectProperty property : new OSDiObjectProperty[] { OSDiObjectProperty.HAS_ORIGIN, OSDiObjectProperty.IS_TRIGGERED_BY }) {
			if (!declared(pathway, property).isEmpty()) {
				add(ConceptualRule.V16, towards + " declares " + property.getShortName() + "." + reason, pathway, development);
			}
		}
		for (OSDiObjectProperty property : TEMPORAL_PROPERTIES) {
			if (!declared(pathway, property).isEmpty()) {
				add(ConceptualRule.V16, towards + " declares " + property.getShortName() + "." + reason, pathway, development);
			}
		}
		for (IRI param : baseRisksOfPathway(pathway)) {
			if (hasTimeReference(param)) {
				add(ConceptualRule.V16, towards + " has the risk " + name(param) + " (" + dataItemType(param).getShortName() + "), which has a time reference."
					+ " Use DI_Proportion." + reason, pathway, development, param);
			}
		}
		for (OSDiObjectProperty property : CONDITIONS_ON_DEVELOPMENTS) {
			for (IRI condition : declared(pathway, property)) {
				if (wrap.isInstanceOf(condition, OSDiClass.CLINICAL_PROGRESSION_ELEMENT) && !isDevelopment(condition)) {
					add(ConceptualRule.V16, towards + " depends on " + name(condition) + " (" + property.getShortName() + "), which is not a development and happens"
						+ " in time. A pathway towards a development may only depend on other developments." + reason, pathway, development, condition);
				}
			}
		}
	}

	/** W1 */
	private void checkInterventionEffects() {
		for (IRI pathway : pathways) {
			for (IRI required : knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES)) {
				if (!wrap.isInstanceOf(required, OSDiClass.INTERVENTION)) {
					continue;
				}
				for (IRI element : destinations.getOrDefault(pathway, Set.of())) {
					final Set<IRI> risks = new TreeSet<>(riskParameters(element));
					for (IRI other : pathwaysTowards(element)) {
						risks.addAll(baseRisksOfPathway(other));
					}
					for (IRI effect : knowledge.getValues(required, OSDiObjectProperty.HAS_EFFECT)) {
						for (IRI affected : knowledge.getValues(effect, OSDiObjectProperty.AFFECTS)) {
							if (risks.contains(affected)) {
								add(ConceptualRule.W1, "The pathway " + name(pathway) + " towards " + name(element) + " requires the intervention " + name(required)
									+ ", which also has the effect " + name(effect) + " on the risk " + name(affected) + ". The effect of the intervention may be counted twice.",
									pathway, required, effect);
							}
						}
					}
				}
			}
		}
	}

	/** Elements with an initial proportion, declared from the element or from a population */
	private Set<IRI> elementsWithInitialProportion() {
		final Set<IRI> result = new TreeSet<>();
		for (IRI element : elements) {
			if (!knowledge.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION).isEmpty()) {
				result.add(element);
			}
		}
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.POPULATION)) {
				for (IRI param : knowledge.getValues(item, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
					for (IRI owner : knowledge.getValues(param, OSDiObjectProperty.IS_PARAMETER_OF)) {
						if (elements.contains(owner)) {
							result.add(owner);
						}
					}
				}
			}
		}
		return result;
	}

	/** V13 */
	private void checkInitialProportions() {
		final Set<IRI> withProportion = elementsWithInitialProportion();
		for (IRI rule : rulesOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
			final Set<IRI> members = members(rule);
			final List<IRI> without = members.stream().filter(member -> !withProportion.contains(member)).toList();
			// Without initial proportions, the individuals already in the context are distributed by the proportions within the rule
			if (without.size() == members.size()) {
				continue;
			}
			final boolean nullProgression = wrap.getNullOption(rule).orElse(false);
			if (without.size() > 1) {
				add(ConceptualRule.V13, "Some members of the alternative combination rule " + name(rule) + " declare an initial proportion, but several do not: "
					+ without.stream().map(ConceptualValidator::name).toList() + ". At most one member may lack it, and takes the rest.", rule);
			}
			else if (without.size() == 1 && nullProgression) {
				add(ConceptualRule.V13, "The member " + name(without.get(0)) + " of the alternative combination rule " + name(rule) + " declares no initial proportion, but"
					+ " the other members do and the rule has a null progression (hasNullProgression), which already takes the rest.", rule, without.get(0));
			}
		}
	}

	/** W3, which does not apply to developments: they have no time reference by definition (OSDi-A22) */
	private void checkTimeReferences() {
		for (IRI element : elements) {
			if (isDevelopment(element)) {
				continue;
			}
			for (IRI param : riskParameters(element)) {
				checkTimeReference(param, element);
			}
		}
		for (IRI pathway : pathways) {
			if (leadsToDevelopment(pathway)) {
				continue;
			}
			// A pathway triggered by an event has a probability per event (isTriggeredBy)
			boolean perEpisode = !knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty();
			for (IRI required : knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES)) {
				perEpisode |= wrap.isInstanceOf(required, OSDiClass.ACUTE_MANIFESTATION);
			}
			// A probability without period of a pathway that requires an acute manifestation is a probability per episode (C5, C8a)
			if (!perEpisode) {
				for (IRI param : baseRisksOfPathway(pathway)) {
					checkTimeReference(param, pathway);
				}
			}
		}
	}

	private void checkTimeReference(IRI param, IRI owner) {
		final OSDiDataItemType type = dataItemType(param);
		if (OSDiDataItemType.DI_PREVALENCE.equals(type)) {
			add(ConceptualRule.W3, "The risk " + name(param) + " of " + name(owner) + " is a prevalence, which is not a risk but an initial proportion (hasInitialProportion).", owner, param);
		}
		else if ((OSDiDataItemType.DI_PROBABILITY.equals(type) || OSDiDataItemType.DI_INCIDENCE.equals(type))
			&& knowledge.getValues(param, OSDiObjectProperty.HAS_REFERENCE_PERIOD).isEmpty()) {
			add(ConceptualRule.W3, "The risk " + name(param) + " of " + name(owner) + " (" + type.getShortName() + ") declares no reference period (hasReferencePeriod)."
				+ " Declare the period, or use DI_LifetimeProbability or DI_Rate if that is what it measures.", owner, param);
		}
	}

	/** W4 */
	private void checkReachability() {
		final Set<IRI> withProportion = elementsWithInitialProportion();
		final Map<IRI, Set<IRI>> previousSteps = new HashMap<>();
		for (IRI rule : rulesOfClass(OSDiClass.SEQUENTIAL_COMBINATION_RULE)) {
			for (Map.Entry<IRI, Set<IRI>> entry : nextSteps(members(rule)).entrySet()) {
				for (IRI step : entry.getValue()) {
					previousSteps.computeIfAbsent(step, k -> new TreeSet<>()).add(entry.getKey());
				}
			}
		}
		final Set<IRI> reachable = new LinkedHashSet<>();
		boolean changed = true;
		while (changed) {
			changed = false;
			for (IRI element : elements) {
				if (!reachable.contains(element) && canAppear(element, reachable, withProportion, previousSteps)) {
					reachable.add(element);
					changed = true;
				}
			}
		}
		for (IRI element : elements) {
			if (!reachable.contains(element)) {
				add(ConceptualRule.W4, name(element) + " cannot appear in any context: the conditions of all its pathways depend on elements that cannot appear,"
					+ " or on interventions that the model does not include; or it is a step of a sequence without risk whose previous step has no duration.", element);
			}
		}
	}

	private boolean canAppear(IRI element, Set<IRI> reachable, Set<IRI> withProportion, Map<IRI, Set<IRI>> previousSteps) {
		final Set<IRI> parents = parents(element);
		if (!parents.isEmpty() && parents.stream().noneMatch(parent -> reachable.contains(parent))) {
			return false;
		}
		// An initial proportion, or a proportion within an alternative combination rule
		if (withProportion.contains(element) || !knowledge.getValues(element, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP).isEmpty()) {
			return true;
		}
		// A step of a sequence after the first one is entered from the previous step: with its own risk, which is that of the transition, or,
		// without risk, when the duration of the previous step expires (C6)
		final Set<IRI> previous = previousSteps.getOrDefault(element, Set.of());
		final boolean ownRisk = !riskParameters(element).isEmpty();
		if (previous.stream().anyMatch(step -> reachable.contains(step) && (ownRisk || !knowledge.getValues(step, OSDiObjectProperty.HAS_DURATION).isEmpty()))) {
			return true;
		}
		if (previous.isEmpty() && !riskParameters(element).isEmpty()) {
			return true;
		}
		final Set<IRI> towards = pathwaysTowards(element);
		if (towards.isEmpty()) {
			// Without risk: always present in its context or default member of an alternative rule (C4)
			return previous.isEmpty();
		}
		for (IRI pathway : towards) {
			boolean applicable = true;
			// The absence of an element, or the lack of its history, does not prevent a pathway from applying in some context
			for (IRI condition : positiveConditions(pathway)) {
				if (wrap.isInstanceOf(condition, OSDiClass.INTERVENTION)) {
					applicable &= items.contains(condition);
				}
				else if (wrap.isInstanceOf(condition, OSDiClass.DISEASE)) {
					// Triggered by the onset of the disease, i.e., by entering its context
					applicable &= items.contains(condition);
				}
				else {
					applicable &= reachable.contains(condition);
				}
			}
			if (applicable) {
				return true;
			}
		}
		return false;
	}

	/** W5 */
	private void checkUnconditionalPathways() {
		for (IRI element : elements) {
			if (riskParameters(element).isEmpty()) {
				continue;
			}
			for (IRI pathway : pathwaysTowards(element)) {
				if (conditions(pathway).isEmpty()) {
					add(ConceptualRule.W5, "The pathway " + name(pathway) + " towards " + name(element) + " has no conditions (requires, requiresHistoryOf, requiresNoHistoryOf, requiresAbsenceOf, hasOrigin, isTriggeredBy), so it always"
						+ " applies and the risk parameter of " + name(element) + " never applies.", pathway, element);
				}
			}
		}
	}

	/** W6 */
	private void checkDeathTransitions() {
		for (IRI pathway : pathways) {
			if (!wrap.isInstanceOf(pathway, OSDiClass.DEATH_TRANSITION)) {
				continue;
			}
			final Set<IRI> from = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			from.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES));
			from.addAll(knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY));
			for (IRI element : from) {
				for (IRI effect : knowledge.getValues(element, OSDiObjectProperty.HAS_EFFECT)) {
					if (wrap.isInstanceOf(effect, OSDiClass.LIFE_EXPECTANCY_REDUCTION_EFFECT) || wrap.isInstanceOf(effect, OSDiClass.INCREASED_MORTALITY_RATE_EFFECT)) {
						add(ConceptualRule.W6, name(element) + " has the effect " + name(effect) + " on the mortality and the death transition " + name(pathway)
							+ " from it. If both describe the same mortality, it is counted twice.", element, effect, pathway);
					}
				}
			}
		}
	}

	/** W7 */
	private void checkDeprecatedRuleMembers() {
		for (IRI rule : rulesOfClass(OSDiClass.PROGRESSION_COMBINATION_RULE)) {
			if (!knowledge.getValues(rule, OSDiObjectProperty.HAS_PROGRESSION_ELEMENT).isEmpty()) {
				add(ConceptualRule.W7, "The combination rule " + name(rule) + " declares elements with hasProgressionElement, which is deprecated: declare its members with"
					+ " affectsProgressionElement.", rule);
			}
		}
	}

	/** W8, which does not apply to developments: the proportion is the preferred type of their risk (OSDi-A22) */
	private void checkProportionsAsRisks() {
		final Set<IRI> members = new TreeSet<>();
		for (IRI rule : rulesOfClass(OSDiClass.ALTERNATIVE_COMBINATION_RULE)) {
			members.addAll(members(rule));
		}
		for (IRI element : elements) {
			if (!members.contains(element) && !isDevelopment(element)) {
				for (IRI param : riskParameters(element)) {
					checkProportionAsRisk(param, element);
				}
			}
		}
		for (IRI pathway : pathways) {
			if (leadsToDevelopment(pathway)) {
				continue;
			}
			for (IRI param : baseRisksOfPathway(pathway)) {
				checkProportionAsRisk(param, pathway);
			}
		}
	}

	private void checkProportionAsRisk(IRI param, IRI owner) {
		if (OSDiDataItemType.DI_PROPORTION.equals(dataItemType(param))) {
			add(ConceptualRule.W8, "The risk " + name(param) + " of " + name(owner) + " is a proportion (DI_Proportion), which as a risk means a lifetime probability."
				+ " If it distributes the individuals among alternatives (e.g., the kind of an event), declare an alternative combination rule with hasProportionWithinGroup;"
				+ " if it is a lifetime probability, use DI_LifetimeProbability.", owner, param);
		}
	}

	/** W9 */
	private void checkExclusiveInitialProportions() {
		final Set<IRI> withProportion = elementsWithInitialProportion();
		for (IRI superseding : withProportion) {
			for (IRI superseded : withProportion) {
				if (!superseding.equals(superseded) && supersedes(superseding, superseded) && !supersedes(superseded, superseding)) {
					add(ConceptualRule.W9, name(superseding) + " supersedes " + name(superseded) + ", and both have an initial proportion. The initial proportions are"
						+ " independent within their context, so some individuals would start with both. If they exclude each other at the start, declare it with an"
						+ " alternative combination rule.", superseding, superseded);
				}
			}
		}
	}

	/** W10 */
	private void checkInitialProportionTypes() {
		final Set<IRI> params = new TreeSet<>();
		for (IRI element : elements) {
			params.addAll(knowledge.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION));
		}
		for (IRI population : rulesOfClass(OSDiClass.POPULATION)) {
			params.addAll(knowledge.getValues(population, OSDiObjectProperty.HAS_INITIAL_PROPORTION));
		}
		for (IRI param : params) {
			final OSDiDataItemType type = dataItemType(param);
			if (!OSDiDataItemType.DI_PREVALENCE.equals(type) && !OSDiDataItemType.DI_PROPORTION.equals(type)) {
				add(ConceptualRule.W10, "The initial proportion " + name(param) + " is not a prevalence (" + type.getShortName() + "). An initial proportion is the point"
					+ " prevalence at the start: declare it as DI_Prevalence.", param);
			}
		}
	}

	@Override
	public String toString() {
		return "Conceptual validator of " + modelIRI;
	}
}

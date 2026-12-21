package es.ull.simulation.hta.osdi.adequacy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Finds the features of the knowledge of a model ({@link KnowledgeFeature}) on the canonical form of its progression (phase 6 of
 * docs/archive/osdi-1.4-transitions-plan.md). The model is first normalized with the {@link ProgressionNormalizer}, which validates it, and then only
 * the canonical pathways are read: the pathways towards the elements of the model, its exit transitions and the death transitions of its
 * diseases. Alternative combination rules and initial proportions, which are not pathways, are read too (F1). The class of the model is
 * ignored: the features are the same whatever the type of model to generate.
 * <p>
 * Pathways triggered by an event (isTriggeredBy) do not compete with others: they are evaluated at the moment of the event.
 * </p>
 * @author Iván Castilla Rodríguez
 */
public final class FeatureExtractor {
	/** What the extractor reads of a canonical pathway */
	private static final class CanonicalPathway {
		final IRI iri;
		final boolean death;
		final Set<IRI> destinations;
		final Set<IRI> origins;
		final Set<IRI> requires;
		final Set<IRI> absences;
		final Set<IRI> histories;
		final Set<IRI> noHistories;
		final Set<IRI> triggers;
		final Set<IRI> ends;
		final Set<IRI> overrides;
		final Set<IRI> durations;
		final Set<IRI> parameters;
		final Set<IRI> ages;
		/** The elements that must be absent: the ones whose absence it requires and its destinations, if they are chronic */
		final Set<IRI> blocked;

		CanonicalPathway(ModelKnowledge knowledge, IRI iri, Set<IRI> destinations) {
			final OSDiWrapper wrap = knowledge.getOSDiWrapper();
			this.iri = iri;
			this.death = wrap.isInstanceOf(iri, OSDiClass.DEATH_TRANSITION);
			this.destinations = destinations;
			this.origins = values(knowledge, iri, OSDiObjectProperty.HAS_ORIGIN);
			this.requires = values(knowledge, iri, OSDiObjectProperty.REQUIRES);
			this.absences = values(knowledge, iri, OSDiObjectProperty.REQUIRES_ABSENCE_OF);
			this.histories = values(knowledge, iri, OSDiObjectProperty.REQUIRES_HISTORY_OF);
			this.noHistories = values(knowledge, iri, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF);
			this.triggers = values(knowledge, iri, OSDiObjectProperty.IS_TRIGGERED_BY);
			this.ends = values(knowledge, iri, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION);
			this.overrides = values(knowledge, iri, OSDiObjectProperty.OVERRIDES_PATHWAY);
			this.durations = values(knowledge, iri, OSDiObjectProperty.HAS_DURATION);
			this.parameters = values(knowledge, iri, OSDiObjectProperty.HAS_TRANSITION_RISK);
			this.parameters.addAll(knowledge.getValues(iri, OSDiObjectProperty.HAS_FREQUENCY));
			this.parameters.addAll(durations);
			this.parameters.addAll(knowledge.getValues(iri, OSDiObjectProperty.HAS_RISK_MODIFIER));
			this.ages = values(knowledge, iri, OSDiObjectProperty.HAS_ONSET_AGE);
			this.ages.addAll(knowledge.getValues(iri, OSDiObjectProperty.HAS_END_AGE));
			this.blocked = new TreeSet<>(absences);
			for (IRI destination : destinations) {
				if (!wrap.isInstanceOf(destination, OSDiClass.ACUTE_MANIFESTATION)) {
					blocked.add(destination);
				}
			}
		}

		private static Set<IRI> values(ModelKnowledge knowledge, IRI iri, OSDiObjectProperty property) {
			return new TreeSet<>(knowledge.getValues(iri, property));
		}

		boolean isTriggered() {
			return !triggers.isEmpty();
		}

		/** The elements that must be present: the required ones and the origin */
		Set<IRI> presences() {
			final Set<IRI> result = new TreeSet<>(requires);
			result.addAll(origins);
			return result;
		}

		/** The elements that end when the pathway happens: its origin and the ones it ends explicitly */
		Set<IRI> ended() {
			final Set<IRI> result = new TreeSet<>(origins);
			result.addAll(ends);
			return result;
		}
	}

	private final OSDiWrapper wrap;
	/** The ontology as the model sees it: other models may share its items */
	private final ModelKnowledge knowledge;
	private final FeatureReport report;
	/** The items included in the model */
	private final Set<IRI> items;
	/** The clinical progression elements of the model */
	private final Set<IRI> elements = new TreeSet<>();
	/** The canonical pathways of the model, by IRI */
	private final TreeMap<IRI, CanonicalPathway> pathways = new TreeMap<>();

	private FeatureExtractor(OSDiWrapper wrap, IRI modelIRI) {
		this.wrap = wrap;
		this.knowledge = new ModelKnowledge(wrap, modelIRI);
		this.report = new FeatureReport(modelIRI);
		this.items = new TreeSet<>(knowledge.getValues(modelIRI, OSDiObjectProperty.INCLUDES_MODEL_ITEM));
		final TreeMap<IRI, Set<IRI>> destinations = new TreeMap<>();
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				elements.add(item);
			}
			else if (wrap.isInstanceOf(item, OSDiClass.EXIT_TRANSITION) || wrap.isInstanceOf(item, OSDiClass.DEATH_TRANSITION)) {
				destinations.putIfAbsent(item, new TreeSet<>());
			}
			else if (wrap.isInstanceOf(item, OSDiClass.DISEASE)) {
				for (IRI death : knowledge.getValues(item, OSDiObjectProperty.HAS_DEATH_TRANSITION)) {
					destinations.putIfAbsent(death, new TreeSet<>());
				}
			}
		}
		for (IRI element : elements) {
			for (IRI risk : knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
				if (wrap.isInstanceOf(risk, OSDiClass.PATHWAY)) {
					destinations.computeIfAbsent(risk, k -> new TreeSet<>()).add(element);
				}
			}
		}
		destinations.forEach((iri, towards) -> pathways.put(iri, new CanonicalPathway(knowledge, iri, towards)));
	}

	/**
	 * Finds the features of the knowledge of a model. The model is normalized first (in memory), so its knowledge must be coherent
	 * @param wrap The wrapper of the ontology
	 * @param modelIRI The individual of the model, which delimits the knowledge to analyze (its class is ignored)
	 * @return The features found, with their evidence
	 * @throws MalformedOSDiModelException If the conceptual validator finds errors in the knowledge
	 */
	public static FeatureReport extract(OSDiWrapper wrap, IRI modelIRI) throws MalformedOSDiModelException {
		ProgressionNormalizer.normalize(wrap, modelIRI);
		final FeatureExtractor extractor = new FeatureExtractor(wrap, modelIRI);
		extractor.findInitialHeterogeneity();
		extractor.findCompetingRisks();
		extractor.findChainedTransitions();
		extractor.findCycles();
		extractor.findRecurrentEvents();
		extractor.findHistoryDependence();
		extractor.findAgeDependence();
		extractor.findTimeInState();
		extractor.findIndividualAttributes();
		extractor.findDeathTransitions();
		return extractor.report;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void add(KnowledgeFeature feature, String message, IRI... individuals) {
		report.add(new FeatureOccurrence(feature, message, List.of(individuals)));
	}

	private static String name(IRI iri) {
		return iri.getShortForm();
	}

	private boolean isAcute(IRI element) {
		return wrap.isInstanceOf(element, OSDiClass.ACUTE_MANIFESTATION);
	}

	private static boolean intersect(Set<IRI> a, Set<IRI> b) {
		return !Collections.disjoint(a, b);
	}

	/**
	 * True if the conditions of two pathways cannot hold at the same time: presence and absence, or history and no history, of an element. A
	 * pathway towards a chronic element only applies while the element is absent
	 */
	private static boolean incompatible(CanonicalPathway p, CanonicalPathway q) {
		return intersect(p.presences(), q.blocked) || intersect(q.presences(), p.blocked)
			|| intersect(p.histories, q.noHistories) || intersect(q.histories, p.noHistories);
	}

	/** True if a pathway prevents another one when it happens: it requires the absence of its destination, or it ends an element that the other requires */
	private static boolean prevents(CanonicalPathway p, CanonicalPathway q) {
		return intersect(q.absences, p.destinations) || intersect(p.ended(), q.presences());
	}

	// ------------------------------------------------------------------------------------------------ features

	/** F1: an alternative combination rule with several outcomes, or an initial proportion */
	private void findInitialHeterogeneity() {
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.ALTERNATIVE_COMBINATION_RULE) && wrap.isProgressionCombinationRule(item)) {
				final int members = knowledge.getValues(item, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT).size();
				final boolean nullProgression = wrap.getNullOption(item).orElse(false);
				if (members + (nullProgression ? 1 : 0) >= 2) {
					add(KnowledgeFeature.F1, "The alternative combination rule " + name(item) + " has " + members + " members"
						+ (nullProgression ? " and a null progression" : ""), item);
				}
			}
		}
		for (IRI element : elements) {
			for (IRI param : knowledge.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION)) {
				add(KnowledgeFeature.F1, name(element) + " has an initial proportion", element, param);
			}
		}
	}

	/** F2: two pathways that are not triggered compete for the same individual */
	private void findCompetingRisks() {
		final List<CanonicalPathway> candidates = new ArrayList<>();
		for (CanonicalPathway p : pathways.values()) {
			if (!p.isTriggered()) {
				candidates.add(p);
			}
		}
		for (int i = 0; i < candidates.size(); i++) {
			final CanonicalPathway p = candidates.get(i);
			for (int j = i + 1; j < candidates.size(); j++) {
				final CanonicalPathway q = candidates.get(j);
				if (incompatible(p, q)) {
					continue;
				}
				if (intersect(p.origins, q.origins)) {
					add(KnowledgeFeature.F2, name(p.iri) + " and " + name(q.iri) + " leave the same origin", p.iri, q.iri);
				}
				else if (intersect(p.destinations, q.destinations) && !p.overrides.contains(q.iri) && !q.overrides.contains(p.iri)) {
					add(KnowledgeFeature.F2, name(p.iri) + " and " + name(q.iri) + " lead to the same element without precedence between them", p.iri, q.iri);
				}
				else if (prevents(p, q) || prevents(q, p)) {
					add(KnowledgeFeature.F2, "When one of " + name(p.iri) + " and " + name(q.iri) + " happens, the other one can no longer happen", p.iri, q.iri);
				}
				else if (p.death || q.death) {
					add(KnowledgeFeature.F2, "The death transition " + name(p.death ? p.iri : q.iri) + " competes with " + name(p.death ? q.iri : p.iri), p.iri, q.iri);
				}
			}
		}
	}

	/** F3: a pathway with origin towards an element */
	private void findChainedTransitions() {
		for (CanonicalPathway p : pathways.values()) {
			if (!p.origins.isEmpty() && !p.destinations.isEmpty()) {
				add(KnowledgeFeature.F3, name(p.iri) + " leads from " + names(p.origins) + " to " + names(p.destinations), p.iri);
			}
		}
	}

	/**
	 * F4: a chronic element that may end and appear again. A pathway towards it can happen again unless it requires no history of it, the
	 * absence of the element reached by the pathway that ended it, or something that this pathway also ended; and, if it has an origin, the
	 * origin must be able to be present again (e.g., in a sequence that only moves forward, a step does not appear again, because the previous
	 * step cannot appear again while the individual is in the sequence)
	 */
	private void findCycles() {
		for (CanonicalPathway p : pathways.values()) {
			final Set<IRI> ended = p.ended();
			for (IRI element : ended) {
				if (isAcute(element)) {
					continue;
				}
				final Set<IRI> others = new TreeSet<>(ended);
				others.remove(element);
				for (CanonicalPathway q : pathways.values()) {
					if (q != p && q.destinations.contains(element) && !intersect(q.presences(), others)
						&& canHappenAgain(q, element, p.destinations, new HashSet<>())) {
						add(KnowledgeFeature.F4, name(element) + " ends through " + name(p.iri) + " and may appear again through " + name(q.iri),
							element, p.iri, q.iri);
					}
				}
			}
		}
	}

	/**
	 * True if a pathway towards an element that has ended may happen again, while some elements are present: it does not require no history of
	 * the element nor the absence of the elements present, and its origin, if any, is present or may appear again
	 * @param q The pathway
	 * @param element The element that has ended
	 * @param present The elements that are present
	 * @param visited The elements already explored, to stop at cycles
	 */
	private boolean canHappenAgain(CanonicalPathway q, IRI element, Set<IRI> present, Set<IRI> visited) {
		if (q.noHistories.contains(element) || intersect(q.absences, present)) {
			return false;
		}
		if (q.origins.isEmpty()) {
			return true;
		}
		for (IRI origin : q.origins) {
			if (present.contains(origin)) {
				return true;
			}
			if (visited.add(origin)) {
				for (CanonicalPathway r : pathways.values()) {
					if (r.destinations.contains(origin) && canHappenAgain(r, origin, present, visited)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** F5: a pathway that is not triggered towards an acute manifestation, without requiring no history of it */
	private void findRecurrentEvents() {
		for (CanonicalPathway p : pathways.values()) {
			if (p.isTriggered()) {
				continue;
			}
			for (IRI element : p.destinations) {
				if (isAcute(element) && !p.noHistories.contains(element)) {
					add(KnowledgeFeature.F5, name(p.iri) + " may produce several episodes of " + name(element), p.iri, element);
				}
			}
		}
	}

	/** F6: a pathway that requires the history, or the lack of history, of an element other than its destination */
	private void findHistoryDependence() {
		for (CanonicalPathway p : pathways.values()) {
			final Set<IRI> histories = new TreeSet<>(p.histories);
			histories.addAll(p.noHistories);
			histories.removeAll(p.destinations);
			for (IRI element : histories) {
				add(KnowledgeFeature.F6, name(p.iri) + " depends on the history of " + name(element), p.iri, element);
			}
		}
	}

	/** F7: a pathway restricted to an age window */
	private void findAgeDependence() {
		for (CanonicalPathway p : pathways.values()) {
			if (!p.ages.isEmpty()) {
				add(KnowledgeFeature.F7, name(p.iri) + " only applies within an age window", p.iri);
			}
		}
	}

	/**
	 * F8: a pathway with a duration other than zero. The exit transition of an acute episode (a pathway without destination that is not a death)
	 * whose end does not change anything is not a dependence on the time spent in a state: e.g., the duration of an episode whose payoffs are
	 * one-time and that no pathway depends on (see {@link #endMatters(IRI, CanonicalPathway)}). The end of a chronic element is a change of state
	 */
	private void findTimeInState() {
		final IRI zero = wrap.toIRI(ProgressionNormalizer.DURATION_ZERO);
		for (CanonicalPathway p : pathways.values()) {
			if (p.destinations.isEmpty() && !p.death) {
				final Set<IRI> ended = new TreeSet<>(p.origins);
				ended.addAll(p.ends);
				if (!ended.isEmpty() && ended.stream().allMatch(element -> wrap.isInstanceOf(element, OSDiClass.ACUTE_MANIFESTATION) && !endMatters(element, p))) {
					continue;
				}
			}
			for (IRI duration : p.durations) {
				if (!duration.equals(zero)) {
					add(KnowledgeFeature.F8, name(p.iri) + " happens after a time in its origin (" + name(duration) + ")", p.iri, duration);
				}
			}
		}
	}

	/**
	 * True if the end of a clinical progression element (by an exit transition) changes anything: another pathway starts from it or requires its presence or its absence;
	 * it has annual costs or utilities, or effects, which stop when it ends; or one of its strategies (declared, or that an intervention assigns
	 * to it) has annual costs or guidelines. One-time payoffs, and conditions on its history, do not depend on when it ends.
	 */
	private boolean endMatters(IRI element, CanonicalPathway exit) {
		for (CanonicalPathway other : pathways.values()) {
			if (other != exit && other.origins.contains(element) || other.requires.contains(element) || other.absences.contains(element)) {
				return true;
			}
		}
		if (!knowledge.getValues(element, OSDiObjectProperty.HAS_EFFECT).isEmpty() || hasAnnualPayoffs(element)) {
			return true;
		}
		final Set<IRI> strategies = new TreeSet<>(knowledge.getValues(element, OSDiObjectProperty.HAS_STRATEGY));
		for (IRI item : items) {
			if (wrap.isInstanceOf(item, OSDiClass.STRATEGY_REPLACEMENT_EFFECT) && knowledge.getValues(item, OSDiObjectProperty.AFFECTS).contains(element)) {
				strategies.addAll(knowledge.getValues(item, OSDiObjectProperty.HAS_REPLACEMENT_STRATEGY));
			}
		}
		for (IRI strategy : strategies) {
			final Set<IRI> all = new TreeSet<>(knowledge.getValues(strategy, OSDiObjectProperty.HAS_COMBINED_ITEM));
			all.add(strategy);
			for (IRI s : all) {
				if (hasAnnualPayoffs(s) || !knowledge.getValues(s, OSDiObjectProperty.HAS_GUIDELINE).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	/** True if an item has a cost or a utility that is not one-time (appliesOneTime is false or not declared) */
	private boolean hasAnnualPayoffs(IRI item) {
		final Set<IRI> payoffs = new TreeSet<>(knowledge.getValues(item, OSDiObjectProperty.HAS_COST));
		payoffs.addAll(knowledge.getValues(item, OSDiObjectProperty.HAS_UTILITY));
		return payoffs.stream().anyMatch(p -> !wrap.getBooleanValue(p, OSDiDataProperty.APPLIES_ONE_TIME).orElse(false));
	}

	/** F9: the risk, frequency, duration or a risk modifier of a pathway depends on an attribute of the individual */
	private void findIndividualAttributes() {
		for (CanonicalPathway p : pathways.values()) {
			for (IRI param : p.parameters) {
				if (dependsOnAttribute(param)) {
					add(KnowledgeFeature.F9, "A parameter of " + name(p.iri) + " depends on attributes of the individual (" + name(param) + ")", p.iri, param);
				}
			}
		}
	}

	/**
	 * True if a parameter is the value of an attribute, or depends (transitively) on an attribute. A calculated parameter that does not declare
	 * what it depends on is assumed to depend on attributes, to be safe
	 */
	private boolean dependsOnAttribute(IRI param) {
		final Set<IRI> visited = new HashSet<>();
		final Deque<IRI> pending = new ArrayDeque<>(List.of(param));
		while (!pending.isEmpty()) {
			final IRI current = pending.pop();
			if (!visited.add(current)) {
				continue;
			}
			if (wrap.isInstanceOf(current, OSDiClass.ATTRIBUTE) || wrap.isInstanceOf(current, OSDiClass.ATTRIBUTE_VALUE_PARAMETER)) {
				return true;
			}
			final Set<IRI> dependencies = knowledge.getValues(current, OSDiObjectProperty.DEPENDS_ON);
			if (dependencies.isEmpty() && wrap.isInstanceOf(current, OSDiClass.CALCULATED_PARAMETER)) {
				return true;
			}
			pending.addAll(dependencies);
		}
		return false;
	}

	/** F10: a death transition */
	private void findDeathTransitions() {
		for (CanonicalPathway p : pathways.values()) {
			if (p.death) {
				add(KnowledgeFeature.F10, name(p.iri) + " is a death transition", p.iri);
			}
		}
	}

	private static String names(Set<IRI> iris) {
		return String.join(", ", iris.stream().map(i -> i.getShortForm()).toList());
	}

	@Override
	public String toString() {
		return "Feature extractor of " + report.getModelIRI();
	}
}

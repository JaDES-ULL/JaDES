package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * How a clinical progression element appears in a decision tree, read from the canonical pathways towards it (phase 7 of
 * docs/archive/osdi-1.4-transitions-plan.md): the model must be normalized first (see {@link es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer}).
 * The members of an alternative combination rule appear according to their proportion within the rule (hasProportionWithinGroup), not through
 * pathways; only the frequency of their next episodes is read here.
 * <p>
 * In a branch of the tree, the path is the history: the history of the branch are the elements of the nodes from the root, and the elements
 * present are those of the history that no later node of the branch has ended (see {@link BranchRisk#ends()}). A pathway applies in a branch
 * if the elements it requires (requires, hasOrigin) are present, the elements whose history it requires (requiresHistoryOf, or the acute
 * manifestation that triggers it) are in the history, and the elements whose absence (requiresAbsenceOf) or lack of history
 * (requiresNoHistoryOf) it requires are not. The absence is evaluated over the
 * whole life of the branch, so the temporal order is lost (an approximation of competing risks, F2). The pathways overridden by another
 * applicable pathway (overridesPathway) do not apply (decision C3). Then (see {@link #evaluate(Set)}):
 * </p>
 * <ul>
 * <li>No pathway applies: the element does not appear in the branch.</li>
 * <li>A pathway with a duration of zero, or with only a frequency, applies: the element is always present in the branch (A7, A15).</li>
 * <li>Otherwise, the element appears with the probability of the applicable pathways, which are independent competing risks:
 * 1 - (1 - p1) * ... * (1 - pn) (decision C2). It is exact with constant risks within the same window.</li>
 * </ul>
 * <p>
 * An initial proportion p0 of the element (hasInitialProportion, a point prevalence at the start, A20) is the probability that the element is
 * already present at time 0. A decision tree applies the payoffs of an element from the start, whether it is prevalent or incident, so the
 * element is present in the branch with probability p0 + (1 - p0) * P = 1 - (1 - p0) * (1 - P), with P the probability of the applicable
 * pathways: the initial proportion acts as one more competing risk (phase 7.4).
 * </p>
 * <p>
 * The episodes of an acute manifestation with a frequency, after a first episode (the pathway requires the history of the element: A21, or an
 * acute member of an alternative rule), are not a way of appearing: they only multiply the payoffs of the node.
 * </p>
 * @param element The clinical progression element
 * @param pathways The pathways through which the element appears
 * @param frequency The parameter of the frequency of the episodes of the element, if any
 * @param recurrence True if the episodes with the frequency are the next ones, after a first episode
 * @param initialProportion The initial proportion of the element, if any: a proportion within its context, so it only applies where one of its
 * contexts is present
 * @param windowOnset The onset age of the window of appearance of the element, if the element declares no onset age but its pathways do: all of
 * them must share it. A chronic element may appear within the window of its pathways and last for life, after it (e.g., a feature that becomes
 * apparent in the second year of life and is irreversible)
 * @param windowEnd The end age of the window of appearance of the element, if the element declares no end age but its pathways do: all of them must
 * share it
 * @param contexts The parents of the element (hasSubProgression), which are its context: the element only appears where one of them is present.
 * Its pathways already require them (OSDi-A8); the initial proportion of a sub-development is a proportion within them (OSDi-A22, P-73)
 * @author Iván Castilla Rodríguez
 */
record CanonicalProgressionRisk(IRI element, List<TreePathway> pathways, Optional<IRI> frequency, boolean recurrence, Optional<IRI> initialProportion,
		Optional<IRI> windowOnset, Optional<IRI> windowEnd, Set<IRI> contexts) {

	/**
	 * A pathway through which an element appears, as a decision tree reads it
	 * @param iri The pathway
	 * @param presences The elements that must be present (requires, hasOrigin)
	 * @param histories The elements that must be in the history (requiresHistoryOf, isTriggeredBy)
	 * @param absences The elements that must be absent (requiresAbsenceOf) or not in the history (requiresNoHistoryOf)
	 * @param overrides The pathways it overrides
	 * @param ends The elements it ends, other than the element itself: its origin and those of endsClinicalProgression
	 * @param always True if the element is always present when the pathway applies
	 * @param risk The probability of the pathway, if it is not always present
	 * @param modifiers The risk modifiers of the pathway (hasRiskModifier)
	 * @param trigger The episodes of the acute manifestation with a frequency that triggers the pathway, if any
	 */
	record TreePathway(IRI iri, Set<IRI> presences, Set<IRI> histories, Set<IRI> absences, Set<IRI> overrides, Set<IRI> ends, boolean always, Optional<IRI> risk,
		Set<IRI> modifiers, Optional<RecurrentTrigger> trigger) {
	}

	/**
	 * The episodes of an acute manifestation with a frequency that trigger a pathway towards a chronic element (phase 7.6)
	 * @param frequency The frequency of the episodes
	 * @param firstEpisode True if the first episode happens according to the risk of the acute manifestation, and the next ones according to the
	 * frequency (A21 or an acute member of an alternative rule); false if all of them happen with the frequency (A15)
	 */
	record RecurrentTrigger(IRI frequency, boolean firstEpisode) {
	}

	/**
	 * A risk of an applicable pathway, with its modifiers
	 * @param risk The risk
	 * @param modifiers The risk modifiers (hasRiskModifier)
	 * @param trigger The episodes of the acute manifestation with a frequency that triggers the pathway, if any: the risk is per episode
	 */
	record PathwayRisk(IRI risk, Set<IRI> modifiers, Optional<RecurrentTrigger> trigger) {
	}

	/** How an element appears in a branch */
	enum Kind {
		/** The element does not appear in the branch */
		NEVER,
		/** The element is always present in the branch */
		ALWAYS,
		/** The element appears with a probability */
		CHANCE
	}

	/**
	 * How an element appears in a branch
	 * @param kind How the element appears
	 * @param risks The risks of the applicable pathways (competing risks), if the element appears with a probability
	 * @param ends The elements that the applicable pathways end
	 */
	record BranchRisk(Kind kind, List<PathwayRisk> risks, Set<IRI> ends) {
	}

	/**
	 * Reads the canonical pathways towards an element
	 * @param knowledge The knowledge of the model, already normalized
	 * @param element The element
	 * @return How the element appears in the tree
	 * @throws UnsupportedOSDiFeatureException If a pathway towards the element is not supported in decision trees yet
	 */
	static CanonicalProgressionRisk of(ModelKnowledge knowledge, IRI element) throws UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = knowledge.getOSDiWrapper();
		final IRI zero = wrap.toIRI(ProgressionNormalizer.DURATION_ZERO);
		final List<TreePathway> pathways = new ArrayList<>();
		IRI frequency = null;
		boolean recurrence = false;
		// The ages of the pathways, for each age that the element does not declare: they must be the same in all of them (the window of appearance)
		final java.util.Map<OSDiObjectProperty, Set<IRI>> window = new java.util.EnumMap<>(OSDiObjectProperty.class);
		for (IRI pathway : knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (!wrap.isInstanceOf(pathway, OSDiClass.PATHWAY)) {
				continue;
			}
			final Set<IRI> presences = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES));
			presences.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			final Set<IRI> histories = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF));
			Optional<RecurrentTrigger> recurrentTrigger = Optional.empty();
			for (IRI trigger : knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY)) {
				if (wrap.isInstanceOf(trigger, OSDiClass.DISEASE)) {
					continue;
				}
				final CanonicalProgressionRisk triggerRisk = of(knowledge, trigger);
				if (triggerRisk.frequency().isPresent()) {
					// Every episode of the acute manifestation may trigger the pathway
					if (wrap.isInstanceOf(element, OSDiClass.ACUTE_MANIFESTATION)) {
						throw unsupported(pathway, element, "an acute manifestation triggered by the episodes of an acute manifestation with a frequency (" + trigger.getShortForm()
							+ "); a discrete event simulation models it better");
					}
					recurrentTrigger = Optional.of(new RecurrentTrigger(triggerRisk.frequency().get(), triggerRisk.recurrence()));
				}
				histories.add(trigger);
			}
			final Set<IRI> absences = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF));
			absences.addAll(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF));
			// The window of a pathway is that of its element (its ages, which the normalization copies to its pathways, A16). If the element does not
			// declare an age, its pathways may declare it, as long as all of them share the same window of appearance
			for (OSDiObjectProperty age : new OSDiObjectProperty[] { OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE }) {
				final Set<IRI> elementAge = knowledge.getValues(element, age);
				final Set<IRI> pathwayAge = knowledge.getValues(pathway, age);
				if (!elementAge.isEmpty()) {
					if (!pathwayAge.equals(elementAge)) {
						throw unsupported(pathway, element, "a pathway with ages (" + age.getShortName() + ") different from those of its element");
					}
				}
				else if (window.containsKey(age) && !window.get(age).equals(pathwayAge)) {
					throw unsupported(pathway, element, "a pathway whose window of appearance (" + age.getShortName() + ") differs from that of other pathways towards the same element");
				}
				else {
					window.put(age, pathwayAge);
				}
			}
			final Set<IRI> durations = knowledge.getValues(pathway, OSDiObjectProperty.HAS_DURATION);
			final Set<IRI> risks = knowledge.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final Set<IRI> frequencies = knowledge.getValues(pathway, OSDiObjectProperty.HAS_FREQUENCY);
			if (!durations.isEmpty() && !durations.equals(Set.of(zero))) {
				throw unsupported(pathway, element, "a pathway with a duration (hasDuration)");
			}
			final Set<IRI> ends = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION));
			ends.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			ends.remove(element);
			final Set<IRI> overrides = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY));
			final Set<IRI> modifiers = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER));
			if (frequencies.size() == 1 && risks.isEmpty() && durations.isEmpty() && histories.contains(element)) {
				// The next episodes of an acute manifestation, after the first one
				if (frequency != null) {
					throw unsupported(pathway, element, "several pathways with a frequency");
				}
				frequency = frequencies.iterator().next();
				recurrence = true;
				continue;
			}
			// The lack of history of the element itself only means that the pathway gives its first appearance
			absences.remove(element);
			if (presences.contains(element) || histories.contains(element)) {
				throw unsupported(pathway, element, "a pathway that requires the element itself");
			}
			if (frequencies.size() == 1 && risks.isEmpty() && durations.isEmpty()) {
				// An acute manifestation with episodes with a frequency (A15): always present where the pathway applies
				if (frequency != null) {
					throw unsupported(pathway, element, "several pathways with a frequency");
				}
				frequency = frequencies.iterator().next();
				pathways.add(new TreePathway(pathway, presences, histories, absences, overrides, ends, true, Optional.empty(), modifiers, recurrentTrigger));
			}
			else if (durations.equals(Set.of(zero)) && risks.isEmpty() && frequencies.isEmpty()) {
				pathways.add(new TreePathway(pathway, presences, histories, absences, overrides, ends, true, Optional.empty(), modifiers, recurrentTrigger));
			}
			else if (risks.size() == 1 && durations.isEmpty() && frequencies.isEmpty()) {
				pathways.add(new TreePathway(pathway, presences, histories, absences, overrides, ends, false, Optional.of(risks.iterator().next()), modifiers, recurrentTrigger));
			}
			else {
				throw unsupported(pathway, element, "a pathway that does not happen by a risk, a frequency or a duration of zero");
			}
		}
		final Set<IRI> initialProportions = knowledge.getValues(element, OSDiObjectProperty.HAS_INITIAL_PROPORTION);
		final Optional<IRI> initialProportion = initialProportions.isEmpty() ? Optional.empty() : Optional.of(initialProportions.iterator().next());
		final Optional<IRI> windowOnset = window.getOrDefault(OSDiObjectProperty.HAS_ONSET_AGE, Set.of()).stream().findFirst();
		final Optional<IRI> windowEnd = window.getOrDefault(OSDiObjectProperty.HAS_END_AGE, Set.of()).stream().findFirst();
		final Set<IRI> contexts = new TreeSet<>(knowledge.getSubjects(OSDiObjectProperty.HAS_SUB_PROGRESSION, element));
		return new CanonicalProgressionRisk(element, pathways, Optional.ofNullable(frequency), recurrence, initialProportion, windowOnset, windowEnd, contexts);
	}

	private static UnsupportedOSDiFeatureException unsupported(IRI pathway, IRI element, String what) {
		return new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " towards " + element.getShortForm() + " is " + what
			+ ", which is not supported in decision trees yet.");
	}

	/**
	 * Returns the elements that the conditions of the pathways mention: they must be decided before the element in a branch of the tree
	 * @return the elements that the conditions of the pathways mention
	 */
	Set<IRI> dependencies() {
		final Set<IRI> result = positiveDependencies();
		for (TreePathway pathway : pathways) {
			result.addAll(pathway.absences());
		}
		result.remove(element);
		return result;
	}

	/**
	 * Returns the elements that the pathways require (present or in the history)
	 * @return the elements that the pathways require
	 */
	Set<IRI> positiveDependencies() {
		// The context of the element is decided before it
		final Set<IRI> result = new TreeSet<>(contexts);
		for (TreePathway pathway : pathways) {
			result.addAll(pathway.presences());
			result.addAll(pathway.histories());
		}
		result.remove(element);
		return result;
	}

	/**
	 * Returns how the element appears in a branch of the tree
	 * @param present The elements present in the branch (and the disease)
	 * @param history The elements in the history of the branch, present or ended (and the disease)
	 * @return How the element appears in the branch
	 */
	BranchRisk evaluate(Set<IRI> present, Set<IRI> history) {
		final List<TreePathway> applicable = new ArrayList<>();
		for (TreePathway pathway : pathways) {
			if (present.containsAll(pathway.presences()) && history.containsAll(pathway.histories()) && pathway.absences().stream().noneMatch(history::contains)) {
				applicable.add(pathway);
			}
		}
		final Set<IRI> overridden = new TreeSet<>();
		applicable.forEach(pathway -> overridden.addAll(pathway.overrides()));
		applicable.removeIf(pathway -> overridden.contains(pathway.iri()));
		final Set<IRI> ends = new TreeSet<>();
		applicable.forEach(pathway -> ends.addAll(pathway.ends()));
		if (applicable.stream().anyMatch(pathway -> pathway.always())) {
			return new BranchRisk(Kind.ALWAYS, List.of(), ends);
		}
		final List<PathwayRisk> risks = new ArrayList<>(applicable.stream().map(pathway -> new PathwayRisk(pathway.risk().get(), pathway.modifiers(), pathway.trigger())).toList());
		// The initial proportion: the element is already present at the start, if it is in its context
		if (contexts.isEmpty() || contexts.stream().anyMatch(present::contains)) {
			initialProportion.ifPresent(p0 -> risks.add(new PathwayRisk(p0, Set.of(), Optional.empty())));
		}
		if (risks.isEmpty()) {
			return new BranchRisk(Kind.NEVER, List.of(), Set.of());
		}
		return new BranchRisk(Kind.CHANCE, risks, ends);
	}
}

/**
 * 
 */
package es.ull.simulation.hta.osdi.des.factories;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;
import org.slf4j.Logger;

import es.ull.simulation.hta.osdi.des.CanonicalPathwayCondition;
import es.ull.simulation.hta.osdi.des.DESStrategyPayoffs;
import es.ull.simulation.hta.osdi.des.DeathCostPayoff;
import es.ull.simulation.hta.osdi.des.OSDiDESModel;
import es.ull.simulation.hta.osdi.des.OSDiDiseaseProgression;
import es.ull.simulation.hta.osdi.des.OSDiHazardCalculator;
import es.ull.simulation.hta.osdi.des.OSDiManifestationPathway;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelKnowledge;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

/**
 * Creates the pathways of a discrete event simulation model from the canonical pathways of OSDi (phase 8.1 of docs/archive/osdi-1.4-transitions-plan.md):
 * the model has been normalized (see {@link es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer}), so every way of reaching a progression is
 * a pathway towards it, with its conditions (see {@link CanonicalPathwayCondition}) and its risk (hasTransitionRisk, with its modifiers).
 * <p>
 * The pathways that the DES does not read yet are ignored with a warning, as the DES did before with the knowledge it did not read: those with
 * origin, a duration or a triggering event (phases 8.3 to 8.5). The hazard of each pathway is computed by {@link OSDiHazardCalculator} (phase 8.2). The elements they end (endsClinicalProgression) are still handled by
 * the exclusions of the disease (supersedesClinicalProgression) until phase 8.3.
 * </p>
 * @author Iván Castilla Rodríguez
 * @author David Prieto González
 */
public interface DiseaseProgressionRiskFactory extends DESModelComponentFactory {
	static final Logger log = org.slf4j.LoggerFactory.getLogger(DiseaseProgressionRiskFactory.class);

	/**
	 * Creates the pathways of the discrete event simulation model towards a progression, one per canonical pathway towards it
	 * @param model The model
	 * @param progression The progression
	 * @return The pathways towards the progression
	 * @throws MalformedOSDiModelException If a pathway is malformed
	 * @throws UnsupportedOSDiFeatureException If a pathway is not supported
	 */
	public static ArrayList<DiseaseProgressionPathway> getPathwayInstances(OSDiDESModel model, OSDiDiseaseProgression progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = model.getOwlWrapper();
		final ModelKnowledge knowledge = model.getModelWrapper().getKnowledge();
		final Disease disease = progression.getDisease();
		final IRI element = progression.getProgressionWrapper().getIndividualIRI();
		final Map<IRI, OSDiManifestationPathway> created = new TreeMap<>();
		final Map<IRI, CanonicalPathwayCondition> conditions = new TreeMap<>();
		for (IRI pathway : new TreeSet<>(knowledge.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION))) {
			if (!wrap.isInstanceOf(pathway, OSDiClass.PATHWAY)) {
				continue;
			}
			final Set<IRI> risks = knowledge.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final Set<IRI> frequencies = knowledge.getValues(pathway, OSDiObjectProperty.HAS_FREQUENCY);
			final Set<IRI> durations = knowledge.getValues(pathway, OSDiObjectProperty.HAS_DURATION);
			final boolean zero = durations.contains(wrap.toIRI(es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer.DURATION_ZERO));
			final Set<IRI> triggers = knowledge.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY);
			final String unread = (risks.size() + frequencies.size() + durations.size() != 1) ? "no single risk, frequency or duration" : null;
			if (unread != null) {
				log.warn("The pathway " + pathway.getShortForm() + " towards " + progression.name() + " has " + unread + ", which the DES does not read yet: it is ignored.");
				continue;
			}
			final Set<DiseaseProgression> presences = new TreeSet<>();
			final Set<String> interventions = new TreeSet<>();
			final Set<IRI> requiredItems = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES));
			// The origin must be present, and it ends when the pathway happens (phase 8.3)
			requiredItems.addAll(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
			// The element that triggers the pathway is not a condition of presence (an acute manifestation is never in the state): it triggers it (C5)
			requiredItems.removeAll(triggers);
			for (IRI required : requiredItems) {
				if (wrap.isInstanceOf(required, OSDiClass.INTERVENTION)) {
					interventions.add(required.getShortForm());
				}
				else if (!wrap.isInstanceOf(required, OSDiClass.DISEASE)) {
					presences.add(getProgression(wrap, disease, required, pathway));
				}
			}
			final Set<DiseaseProgression> histories = getProgressions(wrap, disease, knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF), pathway);
			final Set<DiseaseProgression> absences = getProgressions(wrap, disease, knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF), pathway);
			final Set<DiseaseProgression> noHistories = getProgressions(wrap, disease, knowledge.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF), pathway);
			// A development appears when the patient enters its context, with its risk as the proportion of the context that presents it (OSDi-A22).
			// The conceptual validator rejects its temporal features (V16)
			if (DiseaseProgression.Type.DEVELOPMENT.equals(progression.getType()) && !risks.isEmpty()) {
				if (risks.size() != 1 || !knowledge.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER).isEmpty()) {
					throw new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " towards the development " + progression.name()
						+ " must have a single risk without modifiers in discrete event simulation models.");
				}
				final ParameterWrapper proportion = getParameter(model, risks.iterator().next(), pathway);
				final CanonicalPathwayCondition own = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
				final OSDiManifestationPathway path = new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
					progression, OSDiHazardCalculator.instant(progression), new es.ull.simulation.hta.osdi.des.DevelopmentCondition(pathway.getShortForm(), progression,
						proportion.getShortName(), own), new ArrayList<>(java.util.List.of(proportion)));
				created.put(pathway, path);
				conditions.put(pathway, own);
				continue;
			}
			// A pathway triggered by an event happens at the moment of the event with its probability per event (C5, phase 8.5)
			if (!triggers.isEmpty()) {
				if (risks.size() != 1 || !knowledge.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER).isEmpty()) {
					throw new UnsupportedOSDiFeatureException("The triggered pathway " + pathway.getShortForm() + " must have a single risk without modifiers in discrete event simulation models.");
				}
				final ParameterWrapper probability = getParameter(model, risks.iterator().next(), pathway);
				final CanonicalPathwayCondition own = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
				final OSDiManifestationPathway path = new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
					progression, OSDiHazardCalculator.instant(progression), new es.ull.simulation.hta.osdi.des.TriggeredCondition(pathway.getShortForm(),
						getProgression(wrap, disease, triggers.iterator().next(), pathway), progression, probability.getShortName(), own), new ArrayList<>(java.util.List.of(probability)));
				addEndedProgressions(knowledge, disease, path, pathway);
				created.put(pathway, path);
				conditions.put(pathway, own);
				continue;
			}
			// A pathway with a duration of zero happens as soon as it applies (A7, phase 8.4)
			if (zero) {
				final CanonicalPathwayCondition condition = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
				final ArrayList<ParameterWrapper> ageWrappers = new ArrayList<>();
				final OSDiHazardCalculator.Ages ages = getAges(model, pathway, ageWrappers);
				final OSDiManifestationPathway path = new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
					progression, OSDiHazardCalculator.instant(progression, ages), condition, ageWrappers);
				addEndedProgressions(knowledge, disease, path, pathway);
				created.put(pathway, path);
				conditions.put(pathway, condition);
				continue;
			}
			// A pathway that happens after a time in its origin (phase 8.3)
			if (!durations.isEmpty()) {
				final Set<IRI> origins = knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN);
				if (origins.size() != 1) {
					throw new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " has a duration but not a single origin, which discrete event simulation models do not support.");
				}
				final ParameterWrapper duration = getParameter(model, durations.iterator().next(), pathway);
				final ArrayList<ParameterWrapper> durationWrappers = new ArrayList<>(java.util.List.of(duration));
				final CanonicalPathwayCondition condition = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
				final OSDiManifestationPathway path = new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
					progression, new es.ull.simulation.hta.osdi.des.DurationTimeToEventCalculator(getProgression(wrap, disease, origins.iterator().next(), pathway), duration.getShortName()),
					condition, durationWrappers);
				addEndedProgressions(knowledge, disease, path, pathway);
				created.put(pathway, path);
				conditions.put(pathway, condition);
				continue;
			}
			// The risk (or the frequency of the episodes), its reference period and its modifiers (phase 8.2)
			final boolean frequency = risks.isEmpty();
			final ParameterWrapper risk = getParameter(model, (frequency ? frequencies : risks).iterator().next(), pathway);
			final ArrayList<ParameterWrapper> riskWrappers = new ArrayList<>();
			riskWrappers.add(risk);
			final Set<IRI> periods = knowledge.getValues(risk.getIndividualIRI(), OSDiObjectProperty.HAS_REFERENCE_PERIOD);
			final ParameterWrapper period = periods.isEmpty() ? null : getParameter(model, periods.iterator().next(), pathway);
			if (period != null) {
				riskWrappers.add(period);
			}
			final ArrayList<ParameterWrapper> modifiers = new ArrayList<>();
			for (IRI modifier : new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER))) {
				modifiers.add(getParameter(model, modifier, pathway));
			}
			riskWrappers.addAll(modifiers);
			final TimeToEventCalculator tte = OSDiHazardCalculator.create(progression, risk, frequency, period, modifiers, getAges(model, pathway, riskWrappers));
			final CanonicalPathwayCondition condition = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
			final OSDiManifestationPathway path = new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
				progression, tte, condition, riskWrappers);
			addEndedProgressions(knowledge, disease, path, pathway);
			created.put(pathway, path);
			conditions.put(pathway, condition);
		}
		// The pathways overridden by an applicable pathway do not apply (decision C3)
		for (Map.Entry<IRI, OSDiManifestationPathway> entry : created.entrySet()) {
			for (IRI overridden : knowledge.getValues(entry.getKey(), OSDiObjectProperty.OVERRIDES_PATHWAY)) {
				if (conditions.containsKey(overridden) && conditions.containsKey(entry.getKey())) {
					conditions.get(overridden).addOverrider(conditions.get(entry.getKey()));
				}
			}
		}
		return new ArrayList<>(created.values());
	}

	/**
	 * Adds to a pathway of the DES the progressions that leave the state of the patient when it happens: its origin and the elements it ends
	 * (endsClinicalProgression, which includes those of supersedesClinicalProgression and of the parents of sub-progressions, phase 8.3)
	 */
	private static void addEndedProgressions(ModelKnowledge knowledge, Disease disease, DiseaseProgressionPathway path, IRI pathway) throws UnsupportedOSDiFeatureException {
		final Set<IRI> ended = new TreeSet<>(knowledge.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN));
		ended.addAll(knowledge.getValues(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION));
		for (IRI element : ended) {
			final DiseaseProgression progression = disease.getDiseaseProgression(element.getShortForm());
			if (progression != null) {
				path.addEndedProgression(progression);
			}
		}
	}

	/**
	 * Creates the pathways towards the members of the alternative combination rules of the model (phase 8.4, A17): a member appears as soon as the
	 * patient is in the context of the rule (the common parent of its members, or the disease) if it is the member chosen for the patient,
	 * according to the proportions of the members (see {@link es.ull.simulation.hta.osdi.des.AlternativeMemberCondition})
	 * @param model The model
	 * @param disease The disease
	 * @throws MalformedOSDiModelException If a rule is malformed
	 * @throws UnsupportedOSDiFeatureException If a member is not a progression of the disease
	 */
	public static void createAlternativeInstances(OSDiDESModel model, Disease disease) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = model.getOwlWrapper();
		final ModelKnowledge knowledge = model.getModelWrapper().getKnowledge();
		for (IRI rule : new TreeSet<>(knowledge.getValues(model.getModelWrapper().getIndividualIRI(), OSDiObjectProperty.INCLUDES_MODEL_ITEM))) {
			if (!wrap.isInstanceOf(rule, OSDiClass.ALTERNATIVE_COMBINATION_RULE) || !wrap.isProgressionCombinationRule(rule)) {
				continue;
			}
			final java.util.List<IRI> memberIRIs = new ArrayList<>(new TreeSet<>(knowledge.getValues(rule, OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT)));
			if (memberIRIs.isEmpty()) {
				continue;
			}
			// The context: the common parent of the members (the conceptual validator ensures that it is the same, V11), or the disease
			DiseaseProgression context = null;
			for (IRI candidate : knowledge.getSubjects(OSDiObjectProperty.HAS_SUB_PROGRESSION, memberIRIs.get(0))) {
				context = getProgression(wrap, disease, candidate, rule);
			}
			final java.util.List<DiseaseProgression> members = new ArrayList<>();
			final java.util.List<String> proportions = new ArrayList<>();
			// The parameters of the proportions are registered by the pathways of the members, when the model creates its parameters
			final ArrayList<ParameterWrapper> proportionParams = new ArrayList<>();
			for (IRI memberIRI : memberIRIs) {
				members.add(getProgression(wrap, disease, memberIRI, rule));
				final Set<IRI> proportion = knowledge.getValues(memberIRI, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP);
				if (proportion.isEmpty()) {
					proportions.add(null);
				}
				else {
					final ParameterWrapper param = getParameter(model, proportion.iterator().next(), rule);
					proportionParams.add(param);
					proportions.add(param.getShortName());
				}
			}
			final es.ull.simulation.hta.osdi.des.AlternativeMemberCondition.Choice choice = new es.ull.simulation.hta.osdi.des.AlternativeMemberCondition.Choice(rule.getShortForm(), members, proportions);
			for (DiseaseProgression member : members) {
				new OSDiManifestationPathway(model, rule.getShortForm() + "_" + member.name(), "Member " + member.name() + " of the alternative combination rule " + rule.getShortForm(),
					(OSDiDiseaseProgression) member, OSDiHazardCalculator.instant(member), new es.ull.simulation.hta.osdi.des.AlternativeMemberCondition(context, member, choice),
					new ArrayList<>(proportionParams));
			}
		}
	}

	/**
	 * Creates the death transitions of the disease (DeathTransition, phase 8.5). A death transition with a risk competes with the death of the
	 * patient: it happens with its hazard (see {@link OSDiHazardCalculator}) while its conditions hold. A triggered one (e.g., an instant death
	 * effect, A6) happens at the moment of the event that triggers it with its probability (see {@link es.ull.simulation.hta.osdi.des.TriggeredCondition}).
	 * @param model The model
	 * @param disease The disease
	 * @throws MalformedOSDiModelException If a death transition is malformed
	 * @throws UnsupportedOSDiFeatureException If a death transition is not supported
	 */
	public static void createDeathInstances(OSDiDESModel model, Disease disease) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = model.getOwlWrapper();
		final ModelKnowledge knowledge = model.getModelWrapper().getKnowledge();
		final IRI diseaseIRI = wrap.toIRI(disease.name());
		for (IRI death : new TreeSet<>(knowledge.getValues(diseaseIRI, OSDiObjectProperty.HAS_DEATH_TRANSITION))) {
			final Set<IRI> risks = knowledge.getValues(death, OSDiObjectProperty.HAS_TRANSITION_RISK);
			if (risks.size() != 1) {
				throw new MalformedOSDiModelException("The death transition " + death.getShortForm() + " must have a single risk (hasTransitionRisk).");
			}
			final ParameterWrapper risk = getParameter(model, risks.iterator().next(), death);
			final Set<IRI> triggers = knowledge.getValues(death, OSDiObjectProperty.IS_TRIGGERED_BY);
			final Set<IRI> required = new TreeSet<>(knowledge.getValues(death, OSDiObjectProperty.REQUIRES));
			required.addAll(knowledge.getValues(death, OSDiObjectProperty.HAS_ORIGIN));
			required.removeAll(triggers);
			final Set<DiseaseProgression> presences = new TreeSet<>();
			final Set<String> interventions = new TreeSet<>();
			for (IRI item : required) {
				if (wrap.isInstanceOf(item, OSDiClass.INTERVENTION)) {
					interventions.add(item.getShortForm());
				}
				else if (!wrap.isInstanceOf(item, OSDiClass.DISEASE)) {
					presences.add(getProgression(wrap, disease, item, death));
				}
			}
			final CanonicalPathwayCondition own = new CanonicalPathwayCondition(model, presences,
				getProgressions(wrap, disease, knowledge.getValues(death, OSDiObjectProperty.REQUIRES_HISTORY_OF), death),
				getProgressions(wrap, disease, knowledge.getValues(death, OSDiObjectProperty.REQUIRES_ABSENCE_OF), death),
				getProgressions(wrap, disease, knowledge.getValues(death, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF), death), interventions);
			final ArrayList<ParameterWrapper> params = new ArrayList<>(java.util.List.of(risk));
			final es.ull.simulation.hta.progression.DiseaseProgressionExit exit;
			if (!triggers.isEmpty()) {
				final IRI trigger = triggers.iterator().next();
				if (wrap.isInstanceOf(trigger, OSDiClass.DISEASE)) {
					throw new UnsupportedOSDiFeatureException("The death transition " + death.getShortForm() + " is triggered by the disease, which discrete event simulation models do not support.");
				}
				exit = new es.ull.simulation.hta.progression.DiseaseProgressionExit(model, death.getShortForm(), "Death transition " + death.getShortForm(), disease,
					OSDiHazardCalculator.instant(model), new es.ull.simulation.hta.osdi.des.TriggeredCondition(death.getShortForm(), getProgression(wrap, disease, trigger, death), null,
						risk.getShortName(), own));
			}
			else {
				final Set<IRI> periods = knowledge.getValues(risk.getIndividualIRI(), OSDiObjectProperty.HAS_REFERENCE_PERIOD);
				final ParameterWrapper period = periods.isEmpty() ? null : getParameter(model, periods.iterator().next(), death);
				if (period != null) {
					params.add(period);
				}
				final ArrayList<ParameterWrapper> modifiers = new ArrayList<>();
				for (IRI modifier : new TreeSet<>(knowledge.getValues(death, OSDiObjectProperty.HAS_RISK_MODIFIER))) {
					modifiers.add(getParameter(model, modifier, death));
				}
				params.addAll(modifiers);
				final OSDiHazardCalculator.Ages ages = getAges(model, death, params);
				exit = new es.ull.simulation.hta.progression.DiseaseProgressionExit(model, death.getShortForm(), "Death transition " + death.getShortForm(), disease,
					OSDiHazardCalculator.create(model, null, risk, false, period, modifiers, ages), own);
			}
			for (ParameterWrapper param : params) {
				model.addParameter(ParameterFactory.getParameterInstance(model, param, es.ull.simulation.hta.params.ParameterGroup.RISK));
			}
			addDeathCosts(model, death, exit);
		}
	}

	/**
	 * Reads the costs of a death transition, which are paid once, at the death, by the patients who die from it, as in the tree. The annual ones are
	 * ignored with a warning: the patient has no life left to pay them
	 */
	private static void addDeathCosts(OSDiDESModel model, IRI death, es.ull.simulation.hta.progression.DiseaseProgressionExit exit) throws MalformedOSDiModelException {
		final ArrayList<ParameterWrapper> costs = new ArrayList<>();
		final ArrayList<String> ignored = new ArrayList<>();
		for (IRI item : new TreeSet<>(model.getModelWrapper().getKnowledge().getValues(death, OSDiObjectProperty.HAS_COST))) {
			final ParameterWrapper cost = getParameter(model, item, death);
			if (DESStrategyPayoffs.appliesOneTime(model.getModelWrapper(), cost)) {
				costs.add(cost);
				model.addParameter(ParameterFactory.getParameterInstance(model, cost, es.ull.simulation.hta.params.ParameterGroup.COST));
			}
			else {
				ignored.add(cost.getShortName());
			}
		}
		if (!ignored.isEmpty()) {
			log.warn("The death transition " + death.getShortForm() + " defines annual costs (" + ignored + "), which are ignored: its costs apply once, at the death.");
		}
		if (!costs.isEmpty()) {
			exit.setDeathPayoff(new DeathCostPayoff(costs));
		}
	}

	/**
	 * Creates the transitions out of a progression without a new one (ExitTransition, phase 8.3): when they happen, their origin and the
	 * elements they end leave the state of the patient. They happen after a time in their origin (hasDuration) or with a risk
	 * @param model The model
	 * @param disease The disease
	 * @throws MalformedOSDiModelException If a transition is malformed
	 * @throws UnsupportedOSDiFeatureException If a transition is not supported
	 */
	public static void createExitInstances(OSDiDESModel model, Disease disease) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = model.getOwlWrapper();
		final ModelKnowledge knowledge = model.getModelWrapper().getKnowledge();
		for (IRI exit : new TreeSet<>(knowledge.getValues(model.getModelWrapper().getIndividualIRI(), OSDiObjectProperty.INCLUDES_MODEL_ITEM))) {
			if (!wrap.isInstanceOf(exit, OSDiClass.EXIT_TRANSITION)) {
				continue;
			}
			final Set<IRI> origins = knowledge.getValues(exit, OSDiObjectProperty.HAS_ORIGIN);
			if (origins.size() != 1) {
				throw new MalformedOSDiModelException("The exit transition " + exit.getShortForm() + " must have a single origin.");
			}
			final DiseaseProgression origin = getProgression(wrap, disease, origins.iterator().next(), exit);
			final Set<DiseaseProgression> presences = getProgressions(wrap, disease, knowledge.getValues(exit, OSDiObjectProperty.REQUIRES), exit);
			presences.add(origin);
			final CanonicalPathwayCondition condition = new CanonicalPathwayCondition(model, presences,
				getProgressions(wrap, disease, knowledge.getValues(exit, OSDiObjectProperty.REQUIRES_HISTORY_OF), exit),
				getProgressions(wrap, disease, knowledge.getValues(exit, OSDiObjectProperty.REQUIRES_ABSENCE_OF), exit),
				getProgressions(wrap, disease, knowledge.getValues(exit, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF), exit), new TreeSet<>());
			final Set<IRI> durations = knowledge.getValues(exit, OSDiObjectProperty.HAS_DURATION);
			final Set<IRI> risks = knowledge.getValues(exit, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final TimeToEventCalculator tte;
			final ArrayList<ParameterWrapper> params = new ArrayList<>();
			if (durations.size() == 1 && risks.isEmpty()) {
				final ParameterWrapper duration = getParameter(model, durations.iterator().next(), exit);
				params.add(duration);
				tte = new es.ull.simulation.hta.osdi.des.DurationTimeToEventCalculator(origin, duration.getShortName());
			}
			else if (risks.size() == 1 && durations.isEmpty()) {
				final ParameterWrapper risk = getParameter(model, risks.iterator().next(), exit);
				params.add(risk);
				tte = OSDiHazardCalculator.create(origin, risk, false, null, java.util.List.of(), OSDiHazardCalculator.Ages.OF_THE_DESTINATION);
			}
			else {
				throw new MalformedOSDiModelException("The exit transition " + exit.getShortForm() + " must happen by a single duration or risk.");
			}
			final es.ull.simulation.hta.progression.DiseaseProgressionExit desExit = new es.ull.simulation.hta.progression.DiseaseProgressionExit(model, exit.getShortForm(),
				"Exit transition " + exit.getShortForm(), origin, tte, condition);
			addEndedProgressions(knowledge, disease, desExit, exit);
			for (ParameterWrapper param : params) {
				model.addParameter(ParameterFactory.getParameterInstance(model, param, es.ull.simulation.hta.params.ParameterGroup.RISK));
			}
		}
	}

	/**
	 * Returns the progression of the model that corresponds to an element of a condition of a pathway
	 * @throws UnsupportedOSDiFeatureException If the element is not a progression of the disease
	 */
	private static DiseaseProgression getProgression(OSDiWrapper wrap, Disease disease, IRI element, IRI pathway) throws UnsupportedOSDiFeatureException {
		final DiseaseProgression progression = disease.getDiseaseProgression(element.getShortForm());
		if (progression == null) {
			throw new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " depends on " + element.getShortForm() + ", which is not a progression of the disease.");
		}
		return progression;
	}

	private static Set<DiseaseProgression> getProgressions(OSDiWrapper wrap, Disease disease, Set<IRI> elements, IRI pathway) throws UnsupportedOSDiFeatureException {
		final Set<DiseaseProgression> result = new TreeSet<>();
		for (IRI element : elements) {
			result.add(getProgression(wrap, disease, element, pathway));
		}
		return result;
	}

	/**
	 * Returns the window of ages of a pathway or a death transition in the canonical form: its own ages, or those of its element (A16)
	 * @param model The model
	 * @param pathway The pathway or death transition
	 * @param params The parameters of the pathway, to which those of its ages are added so that they are registered in the model
	 * @throws MalformedOSDiModelException If an age is not a parameter of the model
	 */
	private static OSDiHazardCalculator.Ages getAges(OSDiDESModel model, IRI pathway, java.util.List<ParameterWrapper> params) throws MalformedOSDiModelException {
		return new OSDiHazardCalculator.Ages(getAge(model, pathway, OSDiObjectProperty.HAS_ONSET_AGE, params), getAge(model, pathway, OSDiObjectProperty.HAS_END_AGE, params));
	}

	private static String getAge(OSDiDESModel model, IRI pathway, OSDiObjectProperty property, java.util.List<ParameterWrapper> params) throws MalformedOSDiModelException {
		final Set<IRI> ages = model.getModelWrapper().getKnowledge().getValues(pathway, property);
		if (ages.isEmpty()) {
			return null;
		}
		final ParameterWrapper age = getParameter(model, ages.iterator().next(), pathway);
		params.add(age);
		return age.getShortName();
	}

	private static ParameterWrapper getParameter(OSDiDESModel model, IRI parameter, IRI pathway) throws MalformedOSDiModelException {
		try {
			final IModelItemWrapper item = model.getModelWrapper().getModelItem(parameter).orElse(null);
			if (!(item instanceof ParameterWrapper param)) {
				throw new MalformedOSDiModelException("The parameter " + parameter.getShortForm() + " of the pathway " + pathway.getShortForm() + " is not a parameter of the model.");
			}
			param.initialize();
			return param;
		} catch (UnsupportedOSDiFeatureException e) {
			throw new MalformedOSDiModelException("The parameter " + parameter.getShortForm() + " of the pathway " + pathway.getShortForm() + " cannot be read: " + e.getMessage());
		}
	}

	/**
	 * Creates a proper name for the second-order parameter that represents the probability associated to this pathway. To ensure unique name, and as a rule of thumb, 
	 * if the name of the pathway instance already includes the name of the destination manifestation, uses the name of the pathway instance. Otherwise, suffixes the 
	 * name of the destination manifestation to the name of the pathway instance. In any case, includes a prefix to indicate that the parameter is a probability. 
	 * @param manifestation The destination manifestation for this pathway
	 * @param pathwayName The name of the pathway instance in the ontology
	 * @return a proper name for the second-order parameter that represents the probability associated to this pathway
	 */
	public static String getProbString(DiseaseProgression manifestation, String pathwayName) {
		if (pathwayName.contains(manifestation.name())) {
			return pathwayName; 
		}
		else {
			return pathwayName + "_" + manifestation.name(); 			
		}
	}

	/**
	 * Creates a proper description for the second-order parameter that represents the probability associated to this pathway.  
	 * @param manifestation The destination manifestation for this pathway
	 * @param pathwayName The name of the pathway instance in the ontology
	 * @return a proper description for the second-order parameter that represents the probability associated to this pathway
	 */
	public static String getDescriptionString(DiseaseProgression manifestation, String pathwayName) {
		return "Probability of developing " + manifestation + " due to " + pathwayName; 
	}
}

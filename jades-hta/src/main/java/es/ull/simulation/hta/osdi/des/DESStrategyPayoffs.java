package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.AdverseEventWrapper;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiDataProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForCost;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SpecificInformationForUtility;
import es.ull.simulation.hta.osdi.ontology.ResourceUsageSKOSCategory;
import es.ull.simulation.hta.osdi.ontology.StrategyReplacements;
import es.ull.simulation.hta.osdi.ontology.StrategyType;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper.Outcome;
import es.ull.simulation.hta.params.Discount;

/**
 * The payoffs of the strategies of the health conditions in each arm of a discrete event simulation model (decision D2 of docs/archive/osdi-1.3-design.md).
 * As in decision trees:
 * <ul>
 * <li>The strategies of a health condition in an arm are its own strategies after the strategy replacements of the intervention of the arm, by type
 * (see {@link StrategyReplacements#replaceByType(Set, Set)}).</li>
 * <li>The costs and utilities of the treatment and follow-up strategies (those with the categories TreatmentCat or FollowUpCat) are added to those of
 * their health condition: the own costs of the strategy and those of the health technologies it uses, and its utilities.</li>
 * </ul>
 * The payoffs follow the schedule of their health condition: for the disease, annual payoffs from time 0 and one-time payoffs at time 0; for a chronic
 * manifestation, stage or development, annual payoffs while the patient has it and one-time payoffs at its onset (at time 0 if it is the target of the
 * interventions; a development appears when the patient enters its context, OSDi-A22);
 * for an acute manifestation, one-time payoffs with each episode, and annual payoffs are ignored with a warning. Every cost and utility is used, not
 * only the first one. A utility that is not a disutility is converted into the disutility "base utility - utility", as the rest of utilities.
 * <p>
 * The strategies with outcomes (StrategyOutcome or failsIf) and the rules of alternative strategies of a health condition form its course in the arm
 * (P-21, see {@link Course}), which each patient follows (see {@link OSDiPatientProcess}); their payoffs are not included in the fixed payoffs of the
 * health condition. The strategies with adverse events are also part of the course, since each application draws its adverse events, and so are the
 * strategies whose health technologies follow a guideline (of the technology or, if it has none, of the strategy; see {@link StrategyCosts}), since
 * the cost of each application of the technology needs its own window of time (P-21). The detection strategies are used by the detection
 * interventions (see {@link OSDiDetectionIntervention}).
 * </p>
 */
public final class DESStrategyPayoffs {
	private final static OSDiLogger log = OSDiLogger.getLogger(DESStrategyPayoffs.class);

	/**
	 * The payoffs of the strategies of a health condition in an arm
	 * @param oneTimeCosts The one-time costs
	 * @param annualCosts The annual costs
	 * @param oneTimeUtilities The one-time utilities
	 * @param annualUtilities The annual utilities
	 */
	public record Payoffs(List<ParameterWrapper> oneTimeCosts, List<ParameterWrapper> annualCosts, List<ParameterWrapper> oneTimeUtilities, List<ParameterWrapper> annualUtilities) {
		/** No payoffs */
		public static final Payoffs NONE = new Payoffs(List.of(), List.of(), List.of(), List.of());

		/**
		 * Returns the payoffs of a health condition or intervention beyond the first one of each type, which the core of the DES uses through its
		 * standard parameters (e.g., StandardParameter.ANNUAL_COST): several costs or utilities of the same type are added, as in decision trees (P-18)
		 * @param oneTimeCosts The one-time costs, the first of which is not included
		 * @param annualCosts The annual costs, the first of which is not included
		 * @param oneTimeUtilities The one-time utilities, the first of which is not included
		 * @param annualUtilities The annual utilities, the first of which is not included
		 * @return The payoffs beyond the first one of each type
		 */
		public static Payoffs beyondTheFirst(java.util.Collection<ParameterWrapper> oneTimeCosts, java.util.Collection<ParameterWrapper> annualCosts,
			java.util.Collection<ParameterWrapper> oneTimeUtilities, java.util.Collection<ParameterWrapper> annualUtilities) {
			final Payoffs payoffs = new Payoffs(skipFirst(oneTimeCosts), skipFirst(annualCosts), skipFirst(oneTimeUtilities), skipFirst(annualUtilities));
			return (payoffs.oneTimeCosts().isEmpty() && payoffs.annualCosts().isEmpty() && payoffs.oneTimeUtilities().isEmpty() && payoffs.annualUtilities().isEmpty()) ? NONE : payoffs;
		}

		private static List<ParameterWrapper> skipFirst(java.util.Collection<ParameterWrapper> params) {
			return params.stream().skip(1).toList();
		}

		/**
		 * Returns true if there are annual costs or utilities
		 * @return true if there are annual costs or utilities
		 */
		public boolean hasAnnualPayoffs() {
			return !annualCosts.isEmpty() || !annualUtilities.isEmpty();
		}

		/**
		 * Returns true if there are one-time costs or utilities
		 * @return true if there are one-time costs or utilities
		 */
		public boolean hasOneTimePayoffs() {
			return !oneTimeCosts.isEmpty() || !oneTimeUtilities.isEmpty();
		}

		/**
		 * Returns the annual cost of the strategies during a period, discounted
		 */
		public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
			double cost = 0.0;
			for (ParameterWrapper param : annualCosts) {
				cost += discountRate.applyDiscount(getValue(pat, param), initYear, endYear);
			}
			return cost;
		}

		/**
		 * Returns the annual cost of the strategies during a period, discounted and broken down by year
		 */
		public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate, double[] previous) {
			final double[] result = previous.clone();
			for (ParameterWrapper param : annualCosts) {
				final double[] values = discountRate.applyAnnualDiscount(getValue(pat, param), initYear, endYear);
				for (int i = 0; i < Math.min(result.length, values.length); i++) {
					result[i] += values[i];
				}
			}
			return result;
		}

		/**
		 * Returns the one-time cost of the strategies at a moment, discounted
		 */
		public double getStartingCost(Patient pat, double time, Discount discountRate) {
			double cost = 0.0;
			for (ParameterWrapper param : oneTimeCosts) {
				cost += discountRate.applyPunctualDiscount(getValue(pat, param), time);
			}
			return cost;
		}

		/**
		 * Returns the annual disutility of the strategies
		 */
		public double getAnnualDisutility(Patient pat) {
			double disutility = 0.0;
			for (ParameterWrapper param : annualUtilities) {
				disutility += getDisutility(pat, param);
			}
			return disutility;
		}

		/**
		 * Returns the one-time disutility (QALY loss) of the strategies
		 */
		public double getStartingDisutility(Patient pat) {
			double disutility = 0.0;
			for (ParameterWrapper param : oneTimeUtilities) {
				disutility += getDisutility(pat, param);
			}
			return disutility;
		}

		private static double getValue(Patient pat, ParameterWrapper param) {
			return pat.getSimulation().getModel().getParameterValue(param.getShortName(), pat);
		}

		private static double getDisutility(Patient pat, ParameterWrapper param) {
			final double value = getValue(pat, param);
			if (param.getSpecificInformation() instanceof SpecificInformationForUtility info && info.isDisutility()) {
				return value;
			}
			return pat.getSimulation().getModel().getPopulation().getBaseUtility(pat) - value;
		}
	}

	/**
	 * The course of the strategies of a health condition in an arm (P-21): the strategies with outcomes that it applies together, and the rules of
	 * alternative strategies whose choice the patient follows. Each episode of the health condition (the disease at the start; a chronic
	 * manifestation, stage or development at its onset; each episode of an acute manifestation) starts the course (see {@link OSDiPatientProcess}).
	 * @param strategies The strategies with outcomes that the health condition applies together
	 * @param choices The rules of alternative strategies of the health condition that the strategy replacements of the arm keep
	 * @param withoutOutcomes The strategies without outcomes, but with adverse events or guidelines, that the health condition applies together: their
	 * other payoffs are those of the health condition, and the course only draws their adverse events and applies the costs of their guidelines
	 */
	public record Course(List<StrategyWrapper> strategies, List<NextStrategy> choices, List<StrategyWrapper> withoutOutcomes) {
		/** No course */
		public static final Course NONE = new Course(List.of(), List.of(), List.of());

		/**
		 * Returns true if the course has neither strategies with outcomes, adverse events or guidelines nor rules of alternative strategies
		 * @return true if the course is empty
		 */
		public boolean isEmpty() {
			return strategies.isEmpty() && choices.isEmpty() && withoutOutcomes.isEmpty();
		}
	}

	/** How long the effects of an adverse event on parameters last, according to the element it is an occurrence of (isOccurrenceOf, OSDi-D13) */
	public enum EffectDuration {
		/** While the episode of the strategy that caused it lasts: an occurrence of an acute manifestation, or of nothing */
		EPISODE,
		/** For the rest of the life: an occurrence of a chronic element without duration */
		LIFE,
		/** For the duration of the chronic element it is an occurrence of */
		DURATION
	}

	/**
	 * An adverse event of a strategy of a course (OSDi-D8, OSDi-D13)
	 * @param wrapper The adverse event
	 * @param risk Its probability per application of the strategy
	 * @param payoffs Its one-time payoffs (its annual payoffs are ignored, with a warning)
	 * @param instantDeath The probability that it causes death (InstantDeathEffect), if any
	 * @param effectDuration How long its effects on parameters last
	 * @param duration The duration of its effects, if effectDuration is DURATION
	 * @param strategies The strategies that treat it
	 */
	public record AdverseEvent(AdverseEventWrapper wrapper, ParameterWrapper risk, Payoffs payoffs, Optional<ParameterWrapper> instantDeath, EffectDuration effectDuration,
		Optional<ParameterWrapper> duration, List<StrategyWrapper> strategies) {
	}

	/** The payoffs of the strategies of each health condition (by IRI) in each arm */
	private final Map<Intervention, Map<IRI, Payoffs>> payoffsByArm;
	/** The course of the strategies of each health condition (by IRI) in each arm, if it is not empty */
	private final Map<Intervention, Map<IRI, Course>> coursesByArm;
	/** The payoffs of each strategy of the courses, by IRI, as they apply to an acute manifestation (true) or to the rest (false) */
	private final Map<Boolean, Map<IRI, Payoffs>> payoffsByStrategy;
	/** The outcomes of each strategy of the courses, by IRI */
	private final Map<IRI, List<Outcome>> outcomesByStrategy;
	/** The one-time payoffs of each explicit outcome of the courses, by IRI */
	private final Map<IRI, Payoffs> payoffsByOutcome;
	/** The adverse events of each strategy of the courses, by IRI */
	private final Map<IRI, List<AdverseEvent>> adverseEventsByStrategy;
	/** The effects of the outcomes and adverse events of the courses on parameters, with the outcomes and adverse events that cause each of them */
	private final Map<EffectWrapper, Set<IRI>> courseEffects;
	/** The costs of the health technologies that follow a guideline in each strategy of the courses, by IRI */
	private final Map<IRI, List<GuidelineCost>> guidelineCostsByStrategy;
	/** The effects of the outcomes and adverse events of the courses on mortality (increased mortality rates and life expectancy reductions), with the
	 * outcomes and adverse events that cause each of them */
	private final Map<EffectWrapper, Set<IRI>> mortalityEffects;
	/** The probability that each explicit outcome of the courses causes the death (InstantDeathEffect), by IRI */
	private final Map<IRI, ParameterWrapper> outcomeDeaths;
	/** The time horizon of the experiment, in years, if declared */
	private final OptionalDouble timeHorizon;
	/** The effects of the strategies themselves on parameters (P-40, OSDi-D16), with the arms and health conditions whose strategies cause each of
	 * them */
	private final Map<EffectWrapper, Set<StrategyEffectCause>> strategyEffects;

	/**
	 * A cause of an effect of a strategy (P-40, OSDi-D16): the strategy applies to the patients of an arm while they present a health condition
	 * @param arm The intervention of the arm, which does not replace the strategy
	 * @param healthCondition The IRI of the health condition whose strategy causes the effect
	 */
	public record StrategyEffectCause(Intervention arm, IRI healthCondition) implements Comparable<StrategyEffectCause> {
		@Override
		public int compareTo(StrategyEffectCause other) {
			final int cmp = Integer.compare(arm.ordinal(), other.arm.ordinal());
			return (cmp != 0) ? cmp : healthCondition.compareTo(other.healthCondition);
		}
	}

	private DESStrategyPayoffs(Builder builder) {
		this.payoffsByArm = builder.payoffsByArm;
		this.coursesByArm = builder.coursesByArm;
		this.payoffsByStrategy = builder.payoffsByStrategy;
		this.outcomesByStrategy = builder.outcomesByStrategy;
		this.payoffsByOutcome = builder.payoffsByOutcome;
		this.adverseEventsByStrategy = builder.adverseEventsByStrategy;
		this.courseEffects = builder.courseEffects;
		this.guidelineCostsByStrategy = builder.guidelineCostsByStrategy;
		this.mortalityEffects = builder.mortalityEffects;
		this.outcomeDeaths = builder.outcomeDeaths;
		this.timeHorizon = builder.timeHorizon;
		this.strategyEffects = builder.strategyEffects;
	}

	/**
	 * Returns the course of the strategies of a health condition in the arm of an intervention (P-21)
	 * @param intervention The intervention of the arm
	 * @param healthCondition The IRI of the health condition
	 * @return The course of the strategies of the health condition in the arm; {@link Course#NONE} if it has none
	 */
	public Course getCourse(Intervention intervention, IRI healthCondition) {
		final Map<IRI, Course> arm = coursesByArm.get(intervention);
		if (arm == null) {
			return Course.NONE;
		}
		return arm.getOrDefault(healthCondition, Course.NONE);
	}

	/**
	 * Returns true if some health condition has a course of strategies in the arm of an intervention (P-21)
	 * @param intervention The intervention of the arm
	 * @return true if some health condition has a course of strategies in the arm
	 */
	public boolean hasCourses(Intervention intervention) {
		final Map<IRI, Course> arm = coursesByArm.get(intervention);
		return arm != null && !arm.isEmpty();
	}

	/**
	 * Returns true if the one-time payoffs of a health condition in the arm of an intervention are deferred until its course settles, since its
	 * outcomes may change them (decision A of P-21, see {@link OSDiPatientProcess})
	 * @param intervention The intervention of the arm
	 * @param healthCondition The IRI of the health condition
	 * @return true if the health condition has a course of strategies in the arm
	 */
	public boolean defersOneTimePayoffs(Intervention intervention, IRI healthCondition) {
		return !getCourse(intervention, healthCondition).isEmpty();
	}

	/**
	 * Returns the payoffs of a strategy of a course, whatever its categories
	 * @param strategy The strategy
	 * @param acute Whether it treats an acute manifestation, so its annual payoffs are ignored
	 * @return The payoffs of the strategy
	 */
	public Payoffs getStrategyPayoffs(StrategyWrapper strategy, boolean acute) {
		return payoffsByStrategy.get(acute).getOrDefault(strategy.getIndividualIRI(), Payoffs.NONE);
	}

	/**
	 * Returns the outcomes of a strategy of a course
	 * @param strategy The strategy
	 * @return The outcomes of the strategy; empty if it has none
	 */
	public List<Outcome> getOutcomes(StrategyWrapper strategy) {
		return outcomesByStrategy.getOrDefault(strategy.getIndividualIRI(), List.of());
	}

	/**
	 * Returns the one-time payoffs of an outcome of a course (its annual payoffs are ignored, with a warning)
	 * @param outcome The outcome
	 * @return The one-time payoffs of the outcome
	 */
	public Payoffs getOutcomePayoffs(Outcome outcome) {
		return outcome.wrapper().map(w -> payoffsByOutcome.getOrDefault(w.getIndividualIRI(), Payoffs.NONE)).orElse(Payoffs.NONE);
	}

	/**
	 * Returns the adverse events of a strategy of a course
	 * @param strategy The strategy
	 * @return The adverse events of the strategy; empty if it has none
	 */
	public List<AdverseEvent> getAdverseEvents(StrategyWrapper strategy) {
		return adverseEventsByStrategy.getOrDefault(strategy.getIndividualIRI(), List.of());
	}

	/**
	 * Returns the costs of the health technologies of a strategy of a course that follow a guideline
	 * @param strategy The strategy
	 * @return The costs that follow a guideline; empty if it has none
	 */
	public List<GuidelineCost> getGuidelineCosts(StrategyWrapper strategy) {
		return guidelineCostsByStrategy.getOrDefault(strategy.getIndividualIRI(), List.of());
	}

	/**
	 * Returns the effects of the outcomes and adverse events of the courses on mortality (increased mortality rates and life expectancy reductions),
	 * with the outcomes and adverse events that cause each of them
	 * @return The effects on mortality, with their causes
	 */
	public Map<EffectWrapper, Set<IRI>> getMortalityEffects() {
		return mortalityEffects;
	}

	/**
	 * Returns true if an outcome or adverse event causes an effect on mortality
	 * @param cause The IRI of the outcome or adverse event
	 * @return true if it causes an effect on mortality
	 */
	public boolean causesMortalityEffect(IRI cause) {
		return mortalityEffects.values().stream().anyMatch(causes -> causes.contains(cause));
	}

	/**
	 * Returns the probability that an outcome of a course causes the death when it happens (InstantDeathEffect)
	 * @param outcome The outcome
	 * @return The probability of death, if the outcome has an instant death effect
	 */
	public Optional<ParameterWrapper> getOutcomeDeath(Outcome outcome) {
		return outcome.wrapper().map(w -> outcomeDeaths.get(w.getIndividualIRI()));
	}

	/**
	 * Returns the effects of the outcomes and adverse events of the courses on parameters, with the outcomes and adverse events that cause each of them
	 * @return The effects of the outcomes and adverse events, with their causes
	 */
	public Map<EffectWrapper, Set<IRI>> getCourseEffects() {
		return courseEffects;
	}

	/**
	 * Returns the effects of the strategies themselves on parameters (P-40, OSDi-D16), with their causes: they apply to the patients of an arm while
	 * they present a health condition whose strategies in the arm include the strategy (from the diagnosis, if the condition is latent)
	 * @return The effects of the strategies, with their causes
	 */
	public Map<EffectWrapper, Set<StrategyEffectCause>> getStrategyEffects() {
		return strategyEffects;
	}

	/**
	 * Returns true if some strategy of the model has an effect on parameters (P-40), so the risks must be recomputed when a strategy starts
	 * @return true if some strategy of the model has an effect on parameters
	 */
	public boolean hasStrategyEffects() {
		return !strategyEffects.isEmpty();
	}

	/**
	 * Returns the time horizon of the experiment, used to convert the times to event of the outcomes without evaluation time
	 * @return The time horizon of the experiment, in years, if declared
	 */
	public OptionalDouble getTimeHorizon() {
		return timeHorizon;
	}

	/**
	 * Returns the payoffs of the strategies of a health condition in the arm of an intervention
	 * @param intervention The intervention of the arm
	 * @param healthCondition The IRI of the health condition
	 * @return The payoffs of the strategies of the health condition in the arm
	 */
	public Payoffs get(Intervention intervention, IRI healthCondition) {
		final Map<IRI, Payoffs> arm = payoffsByArm.get(intervention);
		if (arm == null) {
			return Payoffs.NONE;
		}
		return arm.getOrDefault(healthCondition, Payoffs.NONE);
	}

	/**
	 * Collects the payoffs of the strategies of the disease and its progressions in each arm of the model
	 * @param model The model, whose interventions are already created
	 * @param diseaseWrapper The disease of the model
	 * @return The payoffs of the strategies in each arm
	 * @throws MalformedOSDiModelException If the ontology is malformed (e.g., an intervention declares strategies or two replacements of the same health condition)
	 * @throws UnsupportedOSDiFeatureException If a strategy has an adverse event, a guideline or an outcome that the DES does not simulate (see {@link Builder})
	 */
	public static DESStrategyPayoffs build(OSDiDESModel model, DiseaseWrapper diseaseWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		checkStrategyEffects(model.getModelWrapper());
		final List<HealthConditionWrapper> healthConditions = new ArrayList<>();
		healthConditions.add(diseaseWrapper);
		healthConditions.addAll(diseaseWrapper.getManifestations());
		healthConditions.addAll(diseaseWrapper.getStages());
		healthConditions.addAll(diseaseWrapper.getDevelopments());
		final Builder builder = new Builder(model.getModelWrapper());
		for (Intervention intervention : model.getRegisteredInterventions()) {
			final OSDiIntervention osdiIntervention = (OSDiIntervention) intervention;
			final Map<IRI, Set<StrategyWrapper>> replacements = StrategyReplacements.of(osdiIntervention.getInterventionWrapper());
			final Map<IRI, Payoffs> arm = new HashMap<>();
			final Map<IRI, Course> armCourses = new HashMap<>();
			for (HealthConditionWrapper healthCondition : healthConditions) {
				final Set<StrategyWrapper> armReplacements = replacements.get(healthCondition.getIndividualIRI());
				final Set<StrategyWrapper> strategies = StrategyReplacements.replaceByType(healthCondition.getStrategiesTogether(), armReplacements);
				final Set<StrategyWrapper> fixed = new TreeSet<>();
				final List<StrategyWrapper> withOutcomes = new ArrayList<>();
				final List<StrategyWrapper> withoutOutcomes = new ArrayList<>();
				for (StrategyWrapper strategy : strategies) {
					if (!StrategyReplacements.isDetection(strategy) && strategy.hasOutcomes()) {
						withOutcomes.add(strategy);
					}
					else {
						fixed.add(strategy);
						if (!StrategyReplacements.isDetection(strategy) && (strategy.hasAdverseEvents() || (isCharged(model.getModelWrapper(), strategy) && hasGuidelineCosts(strategy)))) {
							withoutOutcomes.add(strategy);
						}
						builder.addStrategyEffects(healthCondition, strategy, intervention);
					}
				}
				final Payoffs payoffs = collect(model.getModelWrapper(), healthCondition, fixed, builder.warned);
				if (payoffs != Payoffs.NONE) {
					arm.put(healthCondition.getIndividualIRI(), payoffs);
				}
				final List<NextStrategy> choices = new ArrayList<>();
				for (NextStrategy choice : healthCondition.getStrategyChoices()) {
					final List<StrategyWrapper> members = choice.alternatives().stream().map(NextStrategy.Alternative::strategy).toList();
					for (StrategyWrapper member : members) {
						checkWithoutEffects(model.getModelWrapper(), member, "is chosen by the rule of alternative strategies " + choice.name());
						if (StrategyReplacements.isDetection(member)) {
							throw new UnsupportedOSDiFeatureException("The rule of alternative strategies " + choice.name() + " of " + healthCondition.getShortName() + " includes the detection strategy "
								+ member.getShortName() + ". Rules of alternative detection strategies are not supported in discrete event simulation models.");
						}
					}
					if (!StrategyReplacements.replacesAny(members, armReplacements)) {
						choices.add(choice);
					}
				}
				final Course course = new Course(List.copyOf(withOutcomes), List.copyOf(choices), List.copyOf(withoutOutcomes));
				if (!course.isEmpty()) {
					builder.addCourse(healthCondition, course);
					armCourses.put(healthCondition.getIndividualIRI(), course);
				}
			}
			builder.payoffsByArm.put(intervention, arm);
			builder.coursesByArm.put(intervention, armCourses);
		}
		return new DESStrategyPayoffs(builder);
	}

	/**
	 * Returns the effects of a strategy itself (hasEffect)
	 */
	private static Set<EffectWrapper> getEffectsOf(ModelWrapper modelWrapper, StrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		return modelWrapper.getWrappersForPropertyAs(strategy.getIndividualIRI(), OSDiObjectProperty.HAS_EFFECT, EffectWrapper.class);
	}

	/**
	 * Checks the effects of the strategies themselves (P-40, OSDi-D16): only general effects on parameters of the treatment and follow-up strategies
	 * without outcomes are supported
	 */
	private static void checkStrategyEffects(ModelWrapper modelWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		for (StrategyWrapper strategy : modelWrapper.getModelItemsByClassAs(OSDiClass.STRATEGY, StrategyWrapper.class, false)) {
			final Set<EffectWrapper> effects = getEffectsOf(modelWrapper, strategy);
			if (effects.isEmpty()) {
				continue;
			}
			// TODO(P-40): support the effects of detection strategies and strategies with outcomes, and their effects on mortality and instant death
			if (StrategyReplacements.isDetection(strategy)) {
				throw new UnsupportedOSDiFeatureException("The detection strategy " + strategy.getShortName() + " has the effects " + names(effects)
					+ ". The effects of detection strategies are not supported yet in discrete event simulation models.");
			}
			if (strategy.hasOutcomes()) {
				throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " has outcomes and the effects " + names(effects)
					+ ". The effects of strategies with outcomes are not supported yet in discrete event simulation models; those of their outcomes are.");
			}
			for (EffectWrapper effect : effects) {
				if (!EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
					throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " has the effect " + effect.getShortName() + " (" + effect.getEffectType()
						+ "). Only the general effects of strategies on parameters are supported in discrete event simulation models.");
				}
			}
		}
	}

	/**
	 * Checks that a strategy that does not apply as a strategy of a health condition (e.g., chosen by a rule or after an outcome) has no effects
	 * (P-40, OSDi-D16)
	 * @param modelWrapper The model
	 * @param strategy The strategy
	 * @param how How the strategy applies, for the message
	 */
	private static void checkWithoutEffects(ModelWrapper modelWrapper, StrategyWrapper strategy, String how) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Set<EffectWrapper> effects = getEffectsOf(modelWrapper, strategy);
		// TODO(P-40): support the effects of the strategies of a course (chosen by rules, after outcomes or adverse events), while they are applied
		if (!effects.isEmpty()) {
			throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " " + how + " and has the effects " + names(effects)
				+ ". Only the effects of the strategies of a health condition are supported in discrete event simulation models.");
		}
	}

	private static List<String> names(Set<EffectWrapper> effects) {
		return effects.stream().map(EffectWrapper::getShortName).toList();
	}

	/**
	 * Collects the information of the courses of the strategies while the payoffs are built, and checks that their strategies and outcomes are supported
	 */
	private static final class Builder {
		private final ModelWrapper modelWrapper;
		private final Set<String> warned = new TreeSet<>();
		private final Map<Intervention, Map<IRI, Payoffs>> payoffsByArm = new HashMap<>();
		private final Map<Intervention, Map<IRI, Course>> coursesByArm = new HashMap<>();
		private final Map<Boolean, Map<IRI, Payoffs>> payoffsByStrategy = Map.of(true, new HashMap<>(), false, new HashMap<>());
		private final Map<IRI, List<Outcome>> outcomesByStrategy = new HashMap<>();
		private final Map<IRI, Payoffs> payoffsByOutcome = new HashMap<>();
		private final Map<IRI, List<AdverseEvent>> adverseEventsByStrategy = new HashMap<>();
		private final Map<EffectWrapper, Set<IRI>> courseEffects = new TreeMap<>();
		private final Map<EffectWrapper, Set<StrategyEffectCause>> strategyEffects = new TreeMap<>();
		private final Map<IRI, List<GuidelineCost>> guidelineCostsByStrategy = new HashMap<>();
		private final Map<EffectWrapper, Set<IRI>> mortalityEffects = new TreeMap<>();
		private final Map<IRI, ParameterWrapper> outcomeDeaths = new HashMap<>();
		private final OptionalDouble timeHorizon;

		private Builder(ModelWrapper modelWrapper) {
			this.modelWrapper = modelWrapper;
			this.timeHorizon = modelWrapper.getExperimentWrapper().getDeclaredTimeHorizon();
		}

		/**
		 * Adds the effects of a strategy of a health condition in an arm (P-40, OSDi-D16): they apply while the patients of the arm present the
		 * health condition. The strategies of an acute manifestation, whose episodes last no time, cannot have effects yet.
		 */
		private void addStrategyEffects(HealthConditionWrapper healthCondition, StrategyWrapper strategy, Intervention intervention) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final Set<EffectWrapper> effects = getEffectsOf(modelWrapper, strategy);
			if (effects.isEmpty()) {
				return;
			}
			// TODO(P-40): support the effects of the strategies of acute manifestations
			if (isAcute(healthCondition)) {
				throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " of the acute manifestation " + healthCondition.getShortName() + " has the effects "
					+ names(effects) + ". The effects of the strategies of acute manifestations are not supported yet in discrete event simulation models.");
			}
			for (EffectWrapper effect : effects) {
				strategyEffects.computeIfAbsent(effect, e -> new TreeSet<>()).add(new StrategyEffectCause(intervention, healthCondition.getIndividualIRI()));
			}
		}

		/**
		 * Adds the course of a health condition: the payoffs and outcomes of every strategy it may reach, through the rules of alternative strategies
		 * and the strategies that follow the outcomes
		 */
		private void addCourse(HealthConditionWrapper healthCondition, Course course) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final boolean acute = isAcute(healthCondition);
			final Set<IRI> ofTheCondition = new TreeSet<>();
			course.withoutOutcomes().forEach(strategy -> ofTheCondition.add(strategy.getIndividualIRI()));
			final Map<IRI, StrategyWrapper> pending = new LinkedHashMap<>();
			course.strategies().forEach(strategy -> pending.put(strategy.getIndividualIRI(), strategy));
			for (NextStrategy choice : course.choices()) {
				choice.alternatives().forEach(alternative -> pending.put(alternative.strategy().getIndividualIRI(), alternative.strategy()));
			}
			course.withoutOutcomes().forEach(strategy -> pending.put(strategy.getIndividualIRI(), strategy));
			while (!pending.isEmpty()) {
				final StrategyWrapper strategy = pending.remove(pending.keySet().iterator().next());
				if (!ofTheCondition.contains(strategy.getIndividualIRI())) {
					checkWithoutEffects(modelWrapper, strategy, "is applied in the course of " + healthCondition.getShortName() + " (after an outcome, an adverse event or a rule)");
				}
				if (payoffsByStrategy.get(acute).containsKey(strategy.getIndividualIRI())) {
					continue;
				}
				final List<ParameterWrapper> oneTimeCosts = new ArrayList<>();
				final List<ParameterWrapper> annualCosts = new ArrayList<>();
				final List<ParameterWrapper> oneTimeUtilities = new ArrayList<>();
				final List<ParameterWrapper> annualUtilities = new ArrayList<>();
				final List<GuidelineCost> guidelineCosts = new ArrayList<>();
				addStrategyPayoffs(modelWrapper, healthCondition, strategy, acute, warned, oneTimeCosts, annualCosts, oneTimeUtilities, annualUtilities, guidelineCosts);
				guidelineCostsByStrategy.put(strategy.getIndividualIRI(), List.copyOf(guidelineCosts));
				payoffsByStrategy.get(acute).put(strategy.getIndividualIRI(), new Payoffs(oneTimeCosts, annualCosts, oneTimeUtilities, annualUtilities));
				if (!outcomesByStrategy.containsKey(strategy.getIndividualIRI())) {
					final List<Outcome> outcomes = strategy.getOutcomes();
					checkOutcomes(strategy, outcomes);
					outcomesByStrategy.put(strategy.getIndividualIRI(), outcomes);
				}
				for (Outcome outcome : outcomesByStrategy.get(strategy.getIndividualIRI())) {
					outcome.next().alternatives().forEach(alternative -> pending.put(alternative.strategy().getIndividualIRI(), alternative.strategy()));
				}
				if (!adverseEventsByStrategy.containsKey(strategy.getIndividualIRI())) {
					adverseEventsByStrategy.put(strategy.getIndividualIRI(), readAdverseEvents(strategy));
				}
				for (AdverseEvent adverseEvent : adverseEventsByStrategy.get(strategy.getIndividualIRI())) {
					adverseEvent.strategies().forEach(treatment -> pending.put(treatment.getIndividualIRI(), treatment));
				}
			}
		}

		/**
		 * Reads the adverse events of a strategy, and checks that they are supported (OSDi-D8, OSDi-D13)
		 */
		private List<AdverseEvent> readAdverseEvents(StrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final List<AdverseEvent> adverseEvents = new ArrayList<>();
			for (AdverseEventWrapper wrapper : strategy.getAdverseEvents()) {
				final ParameterWrapper risk = wrapper.getRisk();
				// TODO(P-33): support times to event in the risks of the adverse events
				if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(risk.getDataItemType())) {
					throw new UnsupportedOSDiFeatureException("The risk of the adverse event " + wrapper.getShortName() + " of the strategy " + strategy.getShortName()
						+ " is a time to event, which is not supported: it must be a probability per application of the strategy.");
				}
				checkProbability(risk, "The risk of the adverse event " + wrapper.getShortName() + " of the strategy " + strategy.getShortName());
				final List<ParameterWrapper> oneTimeCosts = new ArrayList<>();
				final List<ParameterWrapper> ignored = new ArrayList<>();
				for (ParameterWrapper cost : wrapper.getCosts()) {
					(appliesOneTime(modelWrapper, cost) ? oneTimeCosts : ignored).add(cost);
				}
				final List<ParameterWrapper> oneTimeUtilities = new ArrayList<>();
				for (ParameterWrapper utility : wrapper.getUtilities()) {
					(appliesOneTime(modelWrapper, utility) ? oneTimeUtilities : ignored).add(utility);
				}
				if (!ignored.isEmpty() && warned.add("ANNUAL " + wrapper.getShortName())) {
					log.warn("The adverse event " + wrapper.getShortName() + " defines annual costs or utilities (" + ignored + "), which are ignored: the payoffs of an adverse event apply once, when it happens.");
				}
				Optional<ParameterWrapper> instantDeath = Optional.empty();
				for (EffectWrapper effect : wrapper.getEffects()) {
					if (EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
						courseEffects.computeIfAbsent(effect, e -> new TreeSet<>()).add(wrapper.getIndividualIRI());
					}
					else if (EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType())) {
						instantDeath = Optional.of(effect.getEffectMagnitude());
					}
					else if (isMortalityEffect(effect)) {
						addMortalityEffect(effect, wrapper.getIndividualIRI(), "adverse event " + wrapper.getShortName());
					}
					else {
						throw new UnsupportedOSDiFeatureException("The adverse event " + wrapper.getShortName() + " has the effect " + effect.getShortName() + " (" + effect.getEffectType()
							+ "), which is not supported in discrete event simulation models.");
					}
				}
				// The effects last what the element the adverse event is an occurrence of specifies
				EffectDuration effectDuration = EffectDuration.EPISODE;
				Optional<ParameterWrapper> duration = Optional.empty();
				if (wrapper.getOccurrenceOf().isPresent() && wrapper.getOccurrenceOf().get() instanceof ClinicalProgressionWrapper occurrence
						&& !ClinicalProgressionType.ACUTE_MANIFESTATION.equals(occurrence.getClinicalProgressionType())) {
					duration = modelWrapper.getWrapperForPropertyAs(occurrence.getIndividualIRI(), OSDiObjectProperty.HAS_DURATION, ParameterWrapper.class);
					effectDuration = duration.isPresent() ? EffectDuration.DURATION : EffectDuration.LIFE;
				}
				adverseEvents.add(new AdverseEvent(wrapper, risk, new Payoffs(oneTimeCosts, List.of(), oneTimeUtilities, List.of()), instantDeath, effectDuration, duration,
					List.copyOf(wrapper.getStrategies())));
			}
			return adverseEvents;
		}

		/**
		 * Checks that a parameter is a probability
		 */
		private static void checkProbability(ParameterWrapper param, String name) throws UnsupportedOSDiFeatureException {
			switch (param.getDataItemType()) {
				case OSDiDataItemType.DI_PROBABILITY:
				case OSDiDataItemType.DI_LIFETIME_PROBABILITY:
				case OSDiDataItemType.DI_PROPORTION:
				case OSDiDataItemType.DI_INCIDENCE:
				case OSDiDataItemType.DI_PREVALENCE:
				case OSDiDataItemType.DI_BIRTH_PREVALENCE:
				case OSDiDataItemType.DI_SENSITIVITY:
				case OSDiDataItemType.DI_SPECIFICITY:
					return;
				default:
					throw new UnsupportedOSDiFeatureException(name + " has the data type " + param.getDataItemType() + ", which cannot be used as a probability.");
			}
		}

		/**
		 * Checks that the outcomes of a strategy are supported, and collects their payoffs and effects
		 */
		private void checkOutcomes(StrategyWrapper strategy, List<Outcome> outcomes) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
			final Optional<Outcome> conditionedFailure = outcomes.stream().filter(o -> o.failureCondition().isPresent()).findFirst();
			if (conditionedFailure.isPresent()) {
				if (!(conditionedFailure.get().failureCondition().get() instanceof ClinicalProgressionWrapper) && !(conditionedFailure.get().failureCondition().get() instanceof AdverseEventWrapper)) {
					throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " fails if " + conditionedFailure.get().failureCondition().get().getShortName()
						+ " appears, but only the appearance of a manifestation, stage, development or adverse event can make a strategy fail in discrete event simulation models.");
				}
				for (Outcome outcome : outcomes) {
					// The success of a strategy that fails if a health condition appears has no time: it lasts while the failure does not happen
					if (outcome != conditionedFailure.get() && (outcome.next().isPresent() || outcome.resolves())) {
						throw new UnsupportedOSDiFeatureException("The strategy " + strategy.getShortName() + " fails if " + conditionedFailure.get().failureCondition().get().getShortName()
							+ " appears, and its success is followed by another strategy or resolves the health condition. The success of such a strategy has no time in discrete event "
							+ "simulation models, so it can be followed neither by another strategy nor by the resolution of the health condition.");
					}
				}
			}
			for (Outcome outcome : outcomes) {
				if (outcome.risk().isPresent()) {
					checkRisk(strategy, outcome);
				}
				if (outcome.evaluationTime().isEmpty() && outcome.failureCondition().isEmpty() && warned.add("NO EVALUATION TIME " + outcome.name())) {
					log.warn("The outcome " + outcome.name() + " does not define an evaluation time. It is assumed to happen at the start of the strategy " + strategy.getShortName() + ".");
				}
				if (outcome.wrapper().isEmpty() || payoffsByOutcome.containsKey(outcome.wrapper().get().getIndividualIRI())) {
					continue;
				}
				final IRI outcomeIRI = outcome.wrapper().get().getIndividualIRI();
				final List<ParameterWrapper> oneTimeCosts = new ArrayList<>();
				final List<ParameterWrapper> ignored = new ArrayList<>();
				for (ParameterWrapper cost : outcome.wrapper().get().getCosts()) {
					(appliesOneTime(modelWrapper, cost) ? oneTimeCosts : ignored).add(cost);
				}
				final List<ParameterWrapper> oneTimeUtilities = new ArrayList<>();
				for (ParameterWrapper utility : outcome.wrapper().get().getUtilities()) {
					(appliesOneTime(modelWrapper, utility) ? oneTimeUtilities : ignored).add(utility);
				}
				if (!ignored.isEmpty()) {
					log.warn("The outcome " + outcome.name() + " defines annual costs or utilities (" + ignored + "), which are ignored: the payoffs of an outcome apply once, when it happens.");
				}
				payoffsByOutcome.put(outcomeIRI, new Payoffs(oneTimeCosts, List.of(), oneTimeUtilities, List.of()));
				for (EffectWrapper effect : outcome.wrapper().get().getEffects()) {
					if (EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
						courseEffects.computeIfAbsent(effect, e -> new TreeSet<>()).add(outcomeIRI);
					}
					else if (EffectType.INSTANT_DEATH_EFFECT.equals(effect.getEffectType())) {
						outcomeDeaths.put(outcomeIRI, effect.getEffectMagnitude());
					}
					else if (isMortalityEffect(effect)) {
						addMortalityEffect(effect, outcomeIRI, "outcome " + outcome.name());
					}
					else {
						throw new UnsupportedOSDiFeatureException("The outcome " + outcome.name() + " has the effect " + effect.getShortName() + " (" + effect.getEffectType()
							+ "), which is not supported in discrete event simulation models.");
					}
				}
			}
		}

		/**
		 * Returns true if an effect changes the mortality: an increased mortality rate or a life expectancy reduction
		 */
		private static boolean isMortalityEffect(EffectWrapper effect) {
			return EffectType.MORTALITY_RATE_EFFECT.equals(effect.getEffectType()) || EffectType.LIFE_EXPECTANCY_REDUCTION_EFFECT.equals(effect.getEffectType());
		}

		/**
		 * Adds an effect of an outcome or adverse event on mortality, which applies while its cause is active. Until P-23, the DES only brings the
		 * death forward, so a warning reports that the death is neither delayed when the effect stops nor by a beneficial effect
		 */
		private void addMortalityEffect(EffectWrapper effect, IRI cause, String causeName) {
			mortalityEffects.computeIfAbsent(effect, e -> new TreeSet<>()).add(cause);
			// TODO(P-23): delay the death when an effect on mortality stops, or when it is beneficial
			if (warned.add("MORTALITY " + effect.getShortName() + "@" + cause)) {
				log.warn("The effect " + effect.getShortName() + " of the " + causeName + " on mortality applies while the " + causeName + " is active, but the discrete event "
					+ "simulation only brings the death forward: it is not delayed when the effect stops, nor by a beneficial effect (P-23).");
			}
		}

		/**
		 * Checks that the risk of an outcome is a probability, or a time to event that can be converted into a probability
		 */
		private void checkRisk(StrategyWrapper strategy, Outcome outcome) throws UnsupportedOSDiFeatureException {
			final ParameterWrapper risk = outcome.risk().get();
			final OSDiDataItemType type = risk.getDataItemType();
			if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(type)) {
				if (outcome.evaluationTime().isEmpty() && timeHorizon.isEmpty()) {
					throw new UnsupportedOSDiFeatureException("The risk of the outcome " + outcome.name() + " of the strategy " + strategy.getShortName() + " is a time to event, "
						+ "but neither the outcome defines an evaluation time (hasEvaluationTime) nor the experiment a time horizon (hasTimeHorizon), so it cannot be converted into a probability.");
				}
				return;
			}
			switch (type) {
				case OSDiDataItemType.DI_PROBABILITY:
				case OSDiDataItemType.DI_LIFETIME_PROBABILITY:
				case OSDiDataItemType.DI_PROPORTION:
				case OSDiDataItemType.DI_INCIDENCE:
				case OSDiDataItemType.DI_PREVALENCE:
				case OSDiDataItemType.DI_BIRTH_PREVALENCE:
				case OSDiDataItemType.DI_SENSITIVITY:
				case OSDiDataItemType.DI_SPECIFICITY:
					return;
				default:
					throw new UnsupportedOSDiFeatureException("The risk of the outcome " + outcome.name() + " of the strategy " + strategy.getShortName() + " has the data type " + type
						+ ", which cannot be used as the probability of an outcome.");
			}
		}
	}

	/**
	 * Returns true if a health condition is an acute manifestation
	 */
	static boolean isAcute(HealthConditionWrapper healthCondition) {
		return healthCondition instanceof ClinicalProgressionWrapper progression && ClinicalProgressionType.ACUTE_MANIFESTATION.equals(progression.getClinicalProgressionType());
	}

	/**
	 * Collects the payoffs of the treatment and follow-up strategies of a health condition in an arm, and checks that they are supported
	 */
	private static Payoffs collect(ModelWrapper modelWrapper, HealthConditionWrapper healthCondition, Set<StrategyWrapper> strategies, Set<String> warned) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<ParameterWrapper> oneTimeCosts = new ArrayList<>();
		final List<ParameterWrapper> annualCosts = new ArrayList<>();
		final List<ParameterWrapper> oneTimeUtilities = new ArrayList<>();
		final List<ParameterWrapper> annualUtilities = new ArrayList<>();
		final boolean acute = isAcute(healthCondition);
		for (StrategyWrapper strategy : strategies) {
			// Detection strategies are used by the detection interventions
			if (StrategyType.SCREENING_STRATEGY.equals(strategy.getStrategyType()) || StrategyType.DIAGNOSIS_STRATEGY.equals(strategy.getStrategyType())) {
				continue;
			}
			if (!isCharged(modelWrapper, strategy)) {
				continue;
			}
			// The costs that follow a guideline are applied by the course of the health condition
			addStrategyPayoffs(modelWrapper, healthCondition, strategy, acute, warned, oneTimeCosts, annualCosts, oneTimeUtilities, annualUtilities, new ArrayList<>());
		}
		if (oneTimeCosts.isEmpty() && annualCosts.isEmpty() && oneTimeUtilities.isEmpty() && annualUtilities.isEmpty()) {
			return Payoffs.NONE;
		}
		return new Payoffs(oneTimeCosts, annualCosts, oneTimeUtilities, annualUtilities);
	}

	/**
	 * Returns true if the payoffs of a strategy without outcomes are added to those of its health condition: if it is a treatment or follow-up strategy
	 */
	private static boolean isCharged(ModelWrapper modelWrapper, StrategyWrapper strategy) {
		final Set<ResourceUsageSKOSCategory> categories = modelWrapper.getOSDiWrapper().getInferredSKOSCategories(strategy.getIndividualIRI());
		return categories.contains(ResourceUsageSKOSCategory.TREATMENT) || categories.contains(ResourceUsageSKOSCategory.FOLLOW_UP);
	}

	/**
	 * Returns true if some health technology of a strategy follows a guideline (its own or that of the strategy), so its costs apply per application
	 */
	private static boolean hasGuidelineCosts(StrategyWrapper strategy) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<GuidelineCost> guidelineCosts = new ArrayList<>();
		StrategyCosts.collect(strategy, new ArrayList<>(), guidelineCosts);
		return !guidelineCosts.isEmpty();
	}

	/**
	 * Adds the costs (its own and those of its health technologies) and utilities of a strategy, whatever its categories, to the one-time or annual
	 * ones. The annual ones are ignored, with a warning, if the strategy treats an acute manifestation. The costs of the health technologies that
	 * follow a guideline (that of the technology or, if it has none, that of the strategy) are costs per application, added to guidelineCosts
	 * (see {@link StrategyCosts}).
	 * @throws UnsupportedOSDiFeatureException If a guideline uses features that are not supported yet (see {@link StrategyCosts})
	 */
	private static void addStrategyPayoffs(ModelWrapper modelWrapper, HealthConditionWrapper healthCondition, StrategyWrapper strategy, boolean acute, Set<String> warned,
			List<ParameterWrapper> oneTimeCosts, List<ParameterWrapper> annualCosts, List<ParameterWrapper> oneTimeUtilities, List<ParameterWrapper> annualUtilities,
			List<GuidelineCost> guidelineCosts) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<ParameterWrapper> costs = new ArrayList<>();
		StrategyCosts.collect(strategy, costs, guidelineCosts);
		final List<ParameterWrapper> annual = new ArrayList<>();
		for (ParameterWrapper cost : costs) {
			if (appliesOneTime(modelWrapper, cost)) {
				oneTimeCosts.add(cost);
			}
			else {
				annual.add(cost);
			}
		}
		final List<ParameterWrapper> annualUtility = new ArrayList<>();
		for (ParameterWrapper utility : strategy.getUtilities()) {
			if (appliesOneTime(modelWrapper, utility)) {
				oneTimeUtilities.add(utility);
			}
			else {
				annualUtility.add(utility);
			}
		}
		if (acute) {
			if ((!annual.isEmpty() || !annualUtility.isEmpty()) && warned.add(strategy.getShortName() + "@" + healthCondition.getShortName())) {
				final List<ParameterWrapper> ignored = new ArrayList<>(annual);
				ignored.addAll(annualUtility);
				log.warn("The strategy " + strategy.getShortName() + " of the acute manifestation " + healthCondition.getShortName() + " defines annual costs or utilities (" + ignored
					+ "), which are ignored: the strategy applies with each episode, so only its one-time costs and utilities apply.");
			}
		}
		else {
			annualCosts.addAll(annual);
			annualUtilities.addAll(annualUtility);
		}
	}

	/**
	 * Returns true if a cost or utility applies once (appliesOneTime)
	 */
	public static boolean appliesOneTime(ModelWrapper modelWrapper, ParameterWrapper param) {
		if (param.getSpecificInformation() instanceof SpecificInformationForCost info) {
			return info.appliesOneTime();
		}
		if (param.getSpecificInformation() instanceof SpecificInformationForUtility info) {
			return info.appliesOneTime();
		}
		return modelWrapper.getOSDiWrapper().getBooleanValue(param.getIndividualIRI(), OSDiDataProperty.APPLIES_ONE_TIME).orElse(false);
	}
}

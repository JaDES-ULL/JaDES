package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.PatientProcess;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.decisiontree.StrategyCosts.GuidelineCost;
import es.ull.simulation.hta.osdi.ontology.AdverseEventWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.HealthConditionWrapper;
import es.ull.simulation.hta.osdi.ontology.NextStrategy;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper;
import es.ull.simulation.hta.osdi.ontology.StrategyWrapper.Outcome;
import es.ull.simulation.hta.outcomes.ActiveItemsCombiner;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.model.DiscreteEvent;
import es.ull.simulation.model.TimeUnit;

/**
 * The courses of the strategies that a patient follows in a discrete event simulation model (P-21, see {@link DESStrategyPayoffs.Course}). Each episode
 * of a health condition with a course in the arm of the patient starts it: the disease at the start of the simulation; a chronic manifestation, stage or
 * development at its onset; an acute manifestation with each episode.
 * <ul>
 * <li>The strategies with outcomes of the health condition start with the episode, and the patient chooses one of the strategies of each of its rules of
 * alternative strategies, with their proportions (none, with the null option).</li>
 * <li>One of the outcomes of a strategy happens at its evaluation time since the start of the strategy (at its start, if it has none): each outcome has
 * the probability of its risk (a time to event T is the probability 1 - e^(-τ/T), where τ is the evaluation time or, without it, the time horizon), and
 * the outcome without risk takes the rest. A strategy that fails if a health condition appears (failsIf) fails when the health condition appears while
 * the strategy is applied; otherwise, it succeeds while the episode lasts.</li>
 * <li>The strategy, or one of the alternative strategies, that follows the outcome starts when it happens. Cycles are allowed.</li>
 * <li>The annual payoffs of a strategy with outcomes apply from its start until its outcome, if the outcome is followed by another strategy or resolves
 * the health condition, and while the health condition lasts otherwise. Those of a strategy without outcomes apply from its start while the health
 * condition lasts. The annual payoffs of the strategies of an acute manifestation are ignored.</li>
 * <li>If the outcome resolves the health condition, the health condition leaves the state of the patient, and so does whatever has it as its context,
 * unless another context is still present, in cascade (see {@link OSDiDESModel#getContexts(DiseaseProgression)}). A manifestation or stage may appear
 * again through its pathways; a development does not, since it is drawn once on entering its context. Resolving the disease cures the patient
 * (see {@link Patient#cure()}). The course of the resolved health condition goes on.</li>
 * <li>The episode of a health condition that ends otherwise (naturally, or because its context was resolved) stops its course.</li>
 * </ul>
 * The costs of the health technologies that follow a guideline apply per application, as in decision trees (see {@link GuidelineWindow}): with a
 * frequency, as an annual cost within the window of the guideline, while the strategy is applied; without it, once, at the start of the guideline.
 * The windows of the strategies of an acute manifestation do not stop with the episode, but with the outcome of the strategy that stops it.
 * The effects of the outcomes on parameters and on mortality apply while the episode where they happened lasts. An effect on mortality that starts
 * brings the death forward, if it is earlier, but the death is not delayed when it stops, nor by a beneficial effect (P-23). An outcome with an
 * instant death effect kills the patient when it happens, with the probability of its magnitude. The one-time payoffs of a health condition with a
 * course (its own and those of its strategies and outcomes) are deferred until its course settles, i.e., when no outcome is pending, the episode ends,
 * the patient dies or the simulation ends, so that they are valued with the effects of the outcomes of the episode (decision A of P-21). They are
 * accounted and discounted at the moment when each of them applies.
 * <p>
 * In a newborn screening model, the disease and its developments are latent (P-22, OSDi-D15): the courses of their strategies start when the patient
 * is diagnosed (see {@link #diagnosed()}) or, for a development that appears later, at its onset. Their one-time payoffs are those of their
 * strategies, from that moment: the own one-time payoffs of a latent development are not deferred, since they apply at its onset, even before the
 * diagnosis.
 * </p>
 */
public final class OSDiPatientProcess implements PatientProcess {
	/** The maximum number of steps of the courses of an episode at the same moment, to stop the cycles that would never advance the time */
	private static final int MAX_STEPS_AT_THE_SAME_TIME = 10000;
	private final OSDiDESModel model;
	private final DESStrategyPayoffs payoffs;
	private final Patient pat;
	private final Intervention arm;
	/** The episodes that have not finished */
	private final List<Episode> episodes = new ArrayList<>();
	/** The number of episodes of each health condition, to identify the random numbers of each one */
	private final Map<IRI, Integer> nEpisodes = new HashMap<>();
	/** The adverse events whose effects last for the rest of the life */
	private final Set<IRI> lifeAdverseEvents = new HashSet<>();
	/** The adverse events whose effects last for a duration, and have not expired yet (once per occurrence) */
	private final List<IRI> timedAdverseEvents = new ArrayList<>();
	/** The annual payoffs of the strategies of acute manifestations that follow a guideline, which do not stop with the episode */
	private final List<Annual> detached = new ArrayList<>();
	/** True once an adverse event has caused the death of the patient, which happens with an event at the same moment */
	private boolean dying = false;
	/** True once the patient has started, so that a diagnosis opens the episodes of the latent health conditions (see {@link #diagnosed()}) */
	private boolean started = false;

	/**
	 * Creates the process of a patient
	 * @param model The model
	 * @param pat The patient
	 */
	public OSDiPatientProcess(OSDiDESModel model, Patient pat) {
		this.model = model;
		this.payoffs = model.getStrategyPayoffs();
		this.pat = pat;
		this.arm = pat.getIntervention();
	}

	/**
	 * A one-time payoff that applies at a moment
	 */
	private interface Deferred {
		double getCost(Discount discountRate);

		double getDisutility();

		double getTime();
	}

	/**
	 * The one-time payoffs of a set of strategy payoffs at a moment
	 */
	private record DeferredPayoffs(Patient pat, DESStrategyPayoffs.Payoffs source, double time) implements Deferred {
		@Override
		public double getCost(Discount discountRate) {
			return source.getStartingCost(pat, time, discountRate);
		}

		@Override
		public double getDisutility() {
			return source.getStartingDisutility(pat);
		}

		@Override
		public double getTime() {
			return time;
		}
	}

	/**
	 * The one-time payoffs of the onset of a progression
	 */
	private record DeferredOnset(Patient pat, OSDiDiseaseProgression progression, double time) implements Deferred {
		@Override
		public double getCost(Discount discountRate) {
			return progression.getOnsetCost(pat, time, discountRate);
		}

		@Override
		public double getDisutility() {
			return progression.getOnsetDisutility(pat);
		}

		@Override
		public double getTime() {
			return time;
		}
	}

	/**
	 * The one-time payoffs of an episode, valued when its course settles
	 */
	private record EpisodePayoff(List<Deferred> deferred) implements OneTimePayoff {
		@Override
		public double getCost(Patient pat, Discount discountRate) {
			double cost = 0.0;
			for (Deferred item : deferred) {
				cost += item.getCost(discountRate);
			}
			return cost;
		}

		@Override
		public double getQALYs(Patient pat, Discount discountRate) {
			double qalys = 0.0;
			for (Deferred item : deferred) {
				qalys -= discountRate.applyPunctualDiscount(item.getDisutility(), item.getTime());
			}
			return qalys;
		}
	}

	/**
	 * The cost of a health technology that follows a guideline with a frequency: r applications per year of the cost per application c, i.e., an
	 * annual cost r * c, within a window of time (as in decision trees, see {@link GuidelineCost})
	 * @param unitCost The cost per application (c)
	 * @param rate The number of applications per year (r)
	 * @param from The start of the window, in years
	 * @param to The end of the window, in years; infinite if it only ends with the strategy
	 */
	private record GuidelineWindow(ParameterWrapper unitCost, double rate, double from, double to) {
		private double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
			final double start = Math.max(initYear, from);
			final double end = Math.min(endYear, to);
			if (end <= start) {
				return 0.0;
			}
			return discountRate.applyDiscount(rate * pat.getSimulation().getModel().getParameterValue(unitCost.getShortName(), pat), start, end);
		}
	}

	/**
	 * The cost of the applications of a health technology that follows a guideline without frequency: N * c at a moment
	 */
	private record GuidelineOnce(Patient pat, ParameterWrapper unitCost, double count, double time) implements Deferred {
		@Override
		public double getCost(Discount discountRate) {
			return discountRate.applyPunctualDiscount(count * pat.getSimulation().getModel().getParameterValue(unitCost.getShortName(), pat), time);
		}

		@Override
		public double getDisutility() {
			return 0.0;
		}

		@Override
		public double getTime() {
			return time;
		}
	}

	/**
	 * The annual payoffs of a strategy, and the costs of its guidelines, from a moment until another one or, if open, until now
	 */
	private static final class Annual {
		private final DESStrategyPayoffs.Payoffs source;
		private final double from;
		private final List<GuidelineWindow> windows;
		private double to = Double.NaN;

		private Annual(DESStrategyPayoffs.Payoffs source, double from, List<GuidelineWindow> windows) {
			this.source = source;
			this.from = from;
			this.windows = windows;
		}

		private boolean isOpen() {
			return Double.isNaN(to);
		}

		private void close(double time) {
			if (isOpen()) {
				to = time;
			}
		}

		private double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
			final double start = Math.max(initYear, from);
			final double end = isOpen() ? endYear : Math.min(endYear, to);
			if (end <= start) {
				return 0.0;
			}
			double cost = source.getCostWithinPeriod(pat, start, end, discountRate);
			for (GuidelineWindow window : windows) {
				cost += window.getCostWithinPeriod(pat, start, end, discountRate);
			}
			return cost;
		}
	}

	/**
	 * An episode of a health condition with a course
	 */
	private final class Episode {
		private final HealthConditionWrapper healthCondition;
		/** The progression of the episode; null for the disease */
		private final OSDiDiseaseProgression progression;
		private final boolean acute;
		private final int index;
		/** True while the health condition is in the state of the patient (always false for an acute manifestation) */
		private boolean present;
		private final List<Deferred> deferred = new ArrayList<>();
		/** The explicit outcomes that happened in the episode */
		private final Set<IRI> outcomes = new HashSet<>();
		/** The adverse events that happened in the episode, whose effects last while the episode does */
		private final Set<IRI> adverseEvents = new HashSet<>();
		/** The annual payoffs of the strategies of the episode */
		private final List<Annual> annual = new ArrayList<>();
		/** The strategies whose outcome is pending */
		private final List<Run> runs = new ArrayList<>();
		private long lastStepTs = -1;
		private int stepsAtTheSameTime = 0;

		private Episode(HealthConditionWrapper healthCondition, OSDiDiseaseProgression progression) {
			this.healthCondition = healthCondition;
			this.progression = progression;
			this.acute = DESStrategyPayoffs.isAcute(healthCondition);
			this.index = nEpisodes.merge(healthCondition.getIndividualIRI(), 1, Integer::sum);
			this.present = !acute;
		}

		private String key(String path) {
			return "COURSE_" + healthCondition.getShortName() + "_" + index + "_" + path;
		}

		/**
		 * Counts a step of the course, and stops the cycles that never advance the time
		 */
		private void step() {
			final long ts = pat.getTs();
			if (ts == lastStepTs) {
				if (++stepsAtTheSameTime > MAX_STEPS_AT_THE_SAME_TIME) {
					throw new IllegalStateException("The course of the strategies of " + healthCondition.getShortName() + " applied more than " + MAX_STEPS_AT_THE_SAME_TIME
						+ " strategies at the same moment. Its chain of strategies has a cycle whose outcomes have no evaluation time, so the time never advances.");
				}
			}
			else {
				lastStepTs = ts;
				stepsAtTheSameTime = 0;
			}
		}
	}

	/**
	 * A strategy with outcomes of an episode, whose outcome is pending
	 */
	private final class Run {
		private final Episode episode;
		private final StrategyWrapper strategy;
		/** The position of the strategy in the course, which identifies its random numbers, the same in every arm (common random numbers) */
		private final String path;
		/** The annual payoffs of the strategy; null if it has none */
		private final Annual annual;
		/** The progression whose appearance makes the strategy fail (failsIf), if it is waiting for it */
		private DiseaseProgression failureCondition = null;
		/** The adverse event whose appearance makes the strategy fail (failsIf), if it is waiting for it */
		private IRI failureAdverseEvent = null;
		private Outcome failure = null;
		private DiscreteEvent event = null;

		private Run(Episode episode, StrategyWrapper strategy, String path, Annual annual) {
			this.episode = episode;
			this.strategy = strategy;
			this.path = path;
			this.annual = annual;
		}

		private void cancel() {
			if (event != null) {
				event.cancel();
			}
		}
	}

	/**
	 * The event of an outcome of a strategy
	 */
	private final class OutcomeEvent extends DiscreteEvent {
		private final Run run;
		private final Outcome outcome;

		private OutcomeEvent(long ts, Run run, Outcome outcome) {
			super(ts);
			this.run = run;
			this.outcome = outcome;
		}

		@Override
		public void event() {
			if (!pat.isDead()) {
				outcomeHappened(run, outcome);
			}
		}
	}

	/**
	 * The event that ends the effects of an adverse event that last for a duration
	 */
	private final class ExpiryEvent extends DiscreteEvent {
		private final IRI adverseEvent;

		private ExpiryEvent(long ts, IRI adverseEvent) {
			super(ts);
			this.adverseEvent = adverseEvent;
		}

		@Override
		public void event() {
			if (!pat.isDead()) {
				// The listeners account for the period until now before the effects stop
				pat.updatePayoffs();
				timedAdverseEvents.remove(adverseEvent);
			}
		}
	}

	/**
	 * The event of the applications of a guideline without frequency that start later than the strategy: they apply if the strategy is still applied
	 */
	private final class GuidelineEvent extends DiscreteEvent {
		private final Episode episode;
		private final Annual annual;
		private final GuidelineOnce once;

		private GuidelineEvent(long ts, Episode episode, Annual annual, GuidelineOnce once) {
			super(ts);
			this.episode = episode;
			this.annual = annual;
			this.once = once;
		}

		@Override
		public void event() {
			if (!pat.isDead() && annual.isOpen() && (detached.contains(annual) || episodes.contains(episode))) {
				pat.addPayoff(new EpisodePayoff(List.of(once)));
			}
		}
	}

	/**
	 * The event that starts a course after the onset of a health condition, so that the course does not run within the events of the patient
	 */
	private final class StartEvent extends DiscreteEvent {
		private final Episode episode;

		private StartEvent(long ts, Episode episode) {
			super(ts);
			this.episode = episode;
		}

		@Override
		public void event() {
			if (!pat.isDead() && episodes.contains(episode)) {
				startCourse(episode);
			}
		}
	}

	private double now() {
		return model.simulationTimeToYears(TimeUnit.DAY.convert(pat.getTs(), pat.getSimulation().getTimeUnit()));
	}

	private double getValue(ParameterWrapper param) {
		return model.getParameterValue(param.getShortName(), pat);
	}

	@Override
	public void patientStarted(Patient pat) {
		started = true;
		// In a newborn screening model, the course of the disease starts at the diagnosis
		if (!pat.getDisease().equals(model.HEALTHY) && (!model.getDetection().isActive() || pat.isDiagnosed())) {
			openDisease();
		}
		// The progressions that the patient presents at the start were notified before the process was created
		for (DiseaseProgression progression : new ArrayList<>(pat.getState())) {
			progressionStarted(pat, progression);
		}
	}

	@Override
	public void progressionStarted(Patient pat, DiseaseProgression progression) {
		// The strategies that fail if this progression appears
		for (Episode episode : new ArrayList<>(episodes)) {
			for (Run run : episode.runs) {
				if (progression.equals(run.failureCondition)) {
					run.failureCondition = null;
					run.event = new OutcomeEvent(pat.getTs(), run, run.failure);
					pat.scheduleProcessEvent(run.event);
				}
			}
		}
		if (progression instanceof OSDiDiseaseProgression osdiProgression
				&& payoffs.defersOneTimePayoffs(arm, osdiProgression.getProgressionWrapper().getIndividualIRI())) {
			if (!osdiProgression.isLatent()) {
				final Episode episode = new Episode(osdiProgression.getProgressionWrapper(), osdiProgression);
				episode.deferred.add(new DeferredOnset(pat, osdiProgression, now()));
				open(episode);
			}
			// The course of a latent development starts at its onset only if the patient is already diagnosed
			else if (pat.isDiagnosed()) {
				openLatentDevelopment(osdiProgression);
			}
		}
	}

	/**
	 * Starts the courses of the latent health conditions of a newborn screening model when the patient is diagnosed: those of the disease and of the
	 * developments in the state. Before the patient starts, it does nothing, since {@link #patientStarted(Patient)} opens them.
	 */
	void diagnosed() {
		if (!started) {
			return;
		}
		openDisease();
		for (DiseaseProgression progression : new ArrayList<>(pat.getState())) {
			if (progression instanceof OSDiDiseaseProgression osdiProgression && osdiProgression.isLatent()
					&& payoffs.defersOneTimePayoffs(arm, osdiProgression.getProgressionWrapper().getIndividualIRI())) {
				openLatentDevelopment(osdiProgression);
			}
		}
	}

	/**
	 * Opens the episode of the disease, if it has a course: its one-time payoffs are those of its strategies, now
	 */
	private void openDisease() {
		final OSDiDisease disease = (OSDiDisease) pat.getDisease();
		final IRI iri = disease.getDiseaseWrapper().getIndividualIRI();
		if (payoffs.defersOneTimePayoffs(arm, iri)) {
			final Episode episode = new Episode(disease.getDiseaseWrapper(), null);
			episode.deferred.add(new DeferredPayoffs(pat, payoffs.get(arm, iri), now()));
			open(episode);
		}
	}

	/**
	 * Opens the episode of a latent development with a course: its one-time payoffs are those of its strategies, now (its own ones were paid at its
	 * onset, see {@link OSDiDiseaseProgression#isLatent()})
	 */
	private void openLatentDevelopment(OSDiDiseaseProgression development) {
		final Episode episode = new Episode(development.getProgressionWrapper(), development);
		episode.deferred.add(new DeferredPayoffs(pat, payoffs.get(arm, development.getProgressionWrapper().getIndividualIRI()), now()));
		open(episode);
	}

	@Override
	public void progressionEnded(Patient pat, DiseaseProgression progression) {
		for (Episode episode : new ArrayList<>(episodes)) {
			if (episode.present && progression.equals(episode.progression)) {
				finish(episode);
			}
		}
	}

	@Override
	public void beforeDeath(Patient pat) {
		for (Episode episode : new ArrayList<>(episodes)) {
			finish(episode);
		}
	}

	@Override
	public Collection<OneTimePayoff> getPendingPayoffs(Patient pat) {
		final List<OneTimePayoff> pending = new ArrayList<>();
		for (Episode episode : episodes) {
			if (!episode.deferred.isEmpty()) {
				pending.add(new EpisodePayoff(List.copyOf(episode.deferred)));
			}
		}
		return pending;
	}

	@Override
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		double cost = 0.0;
		for (Episode episode : episodes) {
			for (Annual annual : episode.annual) {
				cost += annual.getCostWithinPeriod(pat, initYear, endYear, discountRate);
			}
		}
		for (Annual annual : detached) {
			cost += annual.getCostWithinPeriod(pat, initYear, endYear, discountRate);
		}
		return cost;
	}

	@Override
	public void addMortalityModifiers(Patient pat, ActiveItemsCombiner<String> increasedMortalityRates, ActiveItemsCombiner<String> lifeExpectancyReductions) {
		for (Map.Entry<EffectWrapper, Set<IRI>> entry : payoffs.getMortalityEffects().entrySet()) {
			if (isActive(entry.getValue())) {
				final EffectWrapper effect = entry.getKey();
				final double value = getValue(effect.getEffectMagnitude());
				if (EffectType.MORTALITY_RATE_EFFECT.equals(effect.getEffectType())) {
					increasedMortalityRates.add(effect.getShortName(), value);
				}
				else {
					lifeExpectancyReductions.add(effect.getShortName(), value);
				}
			}
		}
	}

	@Override
	public double getAnnualDisutility(Patient pat) {
		double disutility = 0.0;
		for (Episode episode : episodes) {
			for (Annual annual : episode.annual) {
				if (annual.isOpen()) {
					disutility += annual.source.getAnnualDisutility(pat);
				}
			}
		}
		return disutility;
	}

	/**
	 * Returns true if one of the causes of an effect is active for a patient (see {@link #isActive(Set)}), whose courses of strategies may be followed
	 * by its process together with the detection of the disease (see {@link CompositePatientProcess})
	 * @param pat A patient
	 * @param causes The IRIs of the outcomes and adverse events that cause the effect
	 * @return true if one of the causes is active
	 */
	static boolean isActive(Patient pat, Set<IRI> causes) {
		if (pat.getProcess() instanceof OSDiPatientProcess process) {
			return process.isActive(causes);
		}
		if (pat.getProcess() instanceof CompositePatientProcess composite) {
			for (PatientProcess process : composite.processes()) {
				if (process instanceof OSDiPatientProcess courses && courses.isActive(causes)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Returns true if one of the causes of an effect is active, so the effect applies: an outcome that happened in an episode that has not
	 * finished, or an adverse event whose effects have not stopped (see {@link DESStrategyPayoffs.EffectDuration})
	 * @param causes The IRIs of the outcomes and adverse events that cause the effect
	 * @return true if one of the causes is active
	 */
	public boolean isActive(Set<IRI> causes) {
		for (IRI adverseEvent : lifeAdverseEvents) {
			if (causes.contains(adverseEvent)) {
				return true;
			}
		}
		for (IRI adverseEvent : timedAdverseEvents) {
			if (causes.contains(adverseEvent)) {
				return true;
			}
		}
		for (Episode episode : episodes) {
			for (IRI outcome : episode.outcomes) {
				if (causes.contains(outcome)) {
					return true;
				}
			}
			for (IRI adverseEvent : episode.adverseEvents) {
				if (causes.contains(adverseEvent)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Opens an episode: its course starts with an event at the current moment
	 */
	private void open(Episode episode) {
		episodes.add(episode);
		pat.scheduleProcessEvent(new StartEvent(pat.getTs(), episode));
	}

	/**
	 * Starts the course of an episode: its strategies with outcomes, and the strategies chosen from its rules of alternative strategies
	 */
	private void startCourse(Episode episode) {
		final DESStrategyPayoffs.Course course = payoffs.getCourse(arm, episode.healthCondition.getIndividualIRI());
		int i = 0;
		for (StrategyWrapper strategy : course.strategies()) {
			start(episode, strategy, Integer.toString(i++));
		}
		for (NextStrategy choice : course.choices()) {
			final String path = Integer.toString(i++);
			final Optional<StrategyWrapper> chosen = choose(choice, episode.key(path + "_CHOICE"));
			if (chosen.isPresent()) {
				start(episode, chosen.get(), path);
			}
		}
		// The strategies without outcomes of the health condition only apply their guidelines and draw their adverse events: their other payoffs are
		// those of the health condition
		for (StrategyWrapper strategy : course.withoutOutcomes()) {
			if (!dying) {
				episode.step();
				final Annual annual = applyGuidelines(episode, strategy, DESStrategyPayoffs.Payoffs.NONE);
				if (annual != null && !episode.acute) {
					episode.annual.add(annual);
				}
				drawAdverseEvents(episode, strategy, Integer.toString(i++));
			}
		}
		checkSettled(episode);
	}

	/**
	 * Chooses one of the alternative strategies of a rule, with their proportions (or none, with the null option)
	 */
	private Optional<StrategyWrapper> choose(NextStrategy next, String key) {
		if (!next.isPresent()) {
			return Optional.empty();
		}
		if (!next.isRule()) {
			return next.single();
		}
		final double rnd = pat.getRandomNumber(key);
		double accumulated = 0.0;
		Optional<StrategyWrapper> rest = Optional.empty();
		for (NextStrategy.Alternative alternative : next.alternatives()) {
			if (alternative.proportion().isPresent()) {
				accumulated += getValue(alternative.proportion().get());
				if (rnd < accumulated) {
					return Optional.of(alternative.strategy());
				}
			}
			else {
				rest = Optional.of(alternative.strategy());
			}
		}
		// The strategy without proportion, or the null option, takes the rest
		return rest;
	}

	/**
	 * Starts a strategy in an episode: its one-time payoffs apply now, and its annual payoffs from now. If it has outcomes, one of them is drawn
	 * and scheduled, unless it fails if a health condition appears
	 */
	private void start(Episode episode, StrategyWrapper strategy, String path) {
		if (dying) {
			return;
		}
		episode.step();
		final double now = now();
		final DESStrategyPayoffs.Payoffs strategyPayoffs = payoffs.getStrategyPayoffs(strategy, episode.acute);
		if (strategyPayoffs.hasOneTimePayoffs()) {
			episode.deferred.add(new DeferredPayoffs(pat, strategyPayoffs, now));
		}
		Annual annual = applyGuidelines(episode, strategy, strategyPayoffs);
		if (annual == null && strategyPayoffs.hasAnnualPayoffs()) {
			pat.updatePayoffs();
			annual = new Annual(strategyPayoffs, now, List.of());
		}
		if (annual != null && !episode.acute) {
			episode.annual.add(annual);
		}
		final List<Outcome> outcomes = payoffs.getOutcomes(strategy);
		if (outcomes.isEmpty()) {
			drawAdverseEvents(episode, strategy, path);
			return;
		}
		final Run run = new Run(episode, strategy, path, annual);
		final Optional<Outcome> conditionedFailure = outcomes.stream().filter(o -> o.failureCondition().isPresent()).findFirst();
		if (conditionedFailure.isPresent()) {
			run.failure = conditionedFailure.get();
			final HealthConditionWrapper failureCondition = conditionedFailure.get().failureCondition().get();
			episode.runs.add(run);
			if (failureCondition instanceof AdverseEventWrapper) {
				// The adverse events of the strategy itself may make it fail (OSDi-D8)
				run.failureAdverseEvent = failureCondition.getIndividualIRI();
				drawAdverseEvents(episode, strategy, path);
				return;
			}
			final DiseaseProgression condition = model.getDiseaseProgression(failureCondition.getShortName());
			if (pat.getState().contains(condition)) {
				run.event = new OutcomeEvent(pat.getTs(), run, run.failure);
				pat.scheduleProcessEvent(run.event);
			}
			else {
				run.failureCondition = condition;
			}
			drawAdverseEvents(episode, strategy, path);
			return;
		}
		// The adverse events of each application of the strategy happen at its start, before its outcome (OSDi-D8)
		if (drawAdverseEvents(episode, strategy, path)) {
			return;
		}
		final Optional<Outcome> outcome = draw(outcomes, episode.key(path + "_OUTCOME"));
		// Without an outcome without risk, the strategy may have no outcome, and it is applied while the episode lasts
		if (outcome.isEmpty()) {
			return;
		}
		final double evaluationTime = outcome.get().evaluationTime().map(this::getValue).orElse(0.0);
		run.event = new OutcomeEvent(pat.getTs() + pat.getSimulation().getTimeUnit().convert(evaluationTime, TimeUnit.YEAR), run, outcome.get());
		episode.runs.add(run);
		pat.scheduleProcessEvent(run.event);
	}

	/**
	 * Applies the guidelines of the health technologies of a strategy that starts now, as decision trees do (see {@link GuidelineCost}). A guideline
	 * starts now or, in a sequential composite guideline, when the previous sub-guideline ends; plus its start offset; and not before its minimum
	 * application age. With a frequency, it ends at the earliest of its maximum application age (excluded), its start plus its duration and its
	 * start plus its count divided by its rate, and always when the strategy stops. Without a frequency, its N applications (its count, 1 by default)
	 * apply once, at its start, if it is before its maximum application age and the strategy is still applied.
	 * @param episode The episode of the strategy
	 * @param strategy The strategy
	 * @param strategyPayoffs The annual payoffs of the strategy, if they apply with the guidelines; {@link DESStrategyPayoffs.Payoffs#NONE} otherwise
	 * @return The annual payoffs of the strategy with the windows of its guidelines, or null if it has no guidelines; those of an acute
	 * manifestation are registered apart, since they do not stop with the episode
	 */
	private Annual applyGuidelines(Episode episode, StrategyWrapper strategy, DESStrategyPayoffs.Payoffs strategyPayoffs) {
		final List<GuidelineCost> costs = payoffs.getGuidelineCosts(strategy);
		if (costs.isEmpty()) {
			return null;
		}
		final double now = now();
		final List<GuidelineWindow> windows = new ArrayList<>();
		final List<GuidelineOnce> later = new ArrayList<>();
		final Map<GuidelineCost, Span> spans = new HashMap<>();
		for (GuidelineCost cost : costs) {
			final Span span = getSpan(cost, now, spans);
			if (cost.frequency().isPresent()) {
				if (span.end() > span.start()) {
					windows.add(new GuidelineWindow(cost.unitCost(), getRate(cost), span.start(), span.end()));
				}
			}
			else if (span.start() < span.limit()) {
				final GuidelineOnce once = new GuidelineOnce(pat, cost.unitCost(), cost.count().map(this::getValue).orElse(1.0), span.start());
				if (span.start() <= now) {
					episode.deferred.add(once);
				}
				else {
					later.add(once);
				}
			}
		}
		pat.updatePayoffs();
		final Annual annual = new Annual(strategyPayoffs, now, List.copyOf(windows));
		if (episode.acute && (!windows.isEmpty() || !later.isEmpty())) {
			detached.add(annual);
		}
		for (GuidelineOnce once : later) {
			pat.scheduleProcessEvent(new GuidelineEvent(pat.getTs() + pat.getSimulation().getTimeUnit().convert(once.time() - now, TimeUnit.YEAR), episode, annual, once));
		}
		return annual;
	}

	/**
	 * Returns the number of applications per year of a guideline with a frequency: the frequency times 8760 divided by the period, in hours (without
	 * period, the frequency is already annual)
	 */
	private double getRate(GuidelineCost cost) {
		final double frequency = getValue(cost.frequency().get());
		return cost.period().isPresent() ? frequency * 8760.0 / getValue(cost.period().get()) : frequency;
	}

	/**
	 * The window of a guideline, in years since the start of the simulation
	 * @param start Its start (its first application)
	 * @param end Its end, when the next sub-guideline of a sequence starts: its start, if it has no frequency
	 * @param limit Its maximum application age (excluded), or infinite: a guideline without frequency only applies if it starts before it
	 */
	private record Span(double start, double end, double limit) {
	}

	/**
	 * Returns the window of a guideline of a strategy that starts now (see {@link #applyGuidelines})
	 */
	private Span getSpan(GuidelineCost cost, double now, Map<GuidelineCost, Span> spans) {
		final Span known = spans.get(cost);
		if (known != null) {
			return known;
		}
		final double initAge = pat.getInitAge();
		final double base = cost.previous().isPresent() ? getSpan(cost.previous().get(), now, spans).end() : now;
		double start = base + cost.startOffset().map(this::getValue).orElse(0.0);
		if (cost.minAge().isPresent()) {
			start = Math.max(start, getValue(cost.minAge().get()) - initAge);
		}
		final double limit = cost.maxAge().isPresent() ? getValue(cost.maxAge().get()) - initAge : Double.POSITIVE_INFINITY;
		double end = start;
		if (cost.frequency().isPresent()) {
			final double rate = getRate(cost);
			end = limit;
			if (cost.duration().isPresent()) {
				end = Math.min(end, start + getValue(cost.duration().get()));
			}
			if (cost.count().isPresent()) {
				end = Math.min(end, start + getValue(cost.count().get()) / rate);
			}
			end = Math.max(start, end);
		}
		final Span span = new Span(start, end, limit);
		spans.put(cost, span);
		return span;
	}

	/**
	 * Draws the adverse events of an application of a strategy, each one independently with its risk. An adverse event that happens applies its
	 * one-time payoffs now and its effects from now, for as long as the element it is an occurrence of specifies; may cause the death of the patient
	 * now; makes fail the strategies that fail if it appears; and starts the strategies that treat it.
	 * @return true if an adverse event causes the death of the patient
	 */
	private boolean drawAdverseEvents(Episode episode, StrategyWrapper strategy, String path) {
		final List<DESStrategyPayoffs.AdverseEvent> adverseEvents = payoffs.getAdverseEvents(strategy);
		for (int i = 0; i < adverseEvents.size(); i++) {
			final DESStrategyPayoffs.AdverseEvent adverseEvent = adverseEvents.get(i);
			final String key = path + "_AE" + i;
			if (pat.getRandomNumber(episode.key(key)) >= getValue(adverseEvent.risk())) {
				continue;
			}
			final IRI iri = adverseEvent.wrapper().getIndividualIRI();
			if (adverseEvent.payoffs().hasOneTimePayoffs()) {
				episode.deferred.add(new DeferredPayoffs(pat, adverseEvent.payoffs(), now()));
			}
			// The listeners account for the period until now before the effects start
			pat.updatePayoffs();
			switch (adverseEvent.effectDuration()) {
				case LIFE:
					lifeAdverseEvents.add(iri);
					break;
				case DURATION:
					timedAdverseEvents.add(iri);
					final double duration = getValue(adverseEvent.duration().get());
					pat.scheduleProcessEvent(new ExpiryEvent(pat.getTs() + pat.getSimulation().getTimeUnit().convert(duration, TimeUnit.YEAR), iri));
					break;
				default:
					episode.adverseEvents.add(iri);
					break;
			}
			if (payoffs.causesMortalityEffect(iri)) {
				pat.readjustDeath();
			}
			if (adverseEvent.instantDeath().isPresent() && pat.getRandomNumber(episode.key(key + "_DEATH")) < getValue(adverseEvent.instantDeath().get())) {
				dying = true;
				pat.bringDeathForward(pat.getTs());
				return true;
			}
			// The strategies that fail if the adverse event appears
			for (Episode other : episodes) {
				for (Run run : other.runs) {
					if (iri.equals(run.failureAdverseEvent)) {
						run.failureAdverseEvent = null;
						run.event = new OutcomeEvent(pat.getTs(), run, run.failure);
						pat.scheduleProcessEvent(run.event);
					}
				}
			}
			final List<StrategyWrapper> treatments = adverseEvent.strategies();
			for (int j = 0; j < treatments.size(); j++) {
				start(episode, treatments.get(j), key + "." + j);
			}
			if (dying) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Draws the outcome of a strategy: each outcome with the probability of its risk, and the outcome without risk with the rest
	 */
	private Optional<Outcome> draw(List<Outcome> outcomes, String key) {
		final double rnd = pat.getRandomNumber(key);
		double accumulated = 0.0;
		Optional<Outcome> rest = Optional.empty();
		for (Outcome outcome : outcomes) {
			if (outcome.risk().isPresent()) {
				accumulated += getProbability(outcome);
				if (rnd < accumulated) {
					return Optional.of(outcome);
				}
			}
			else {
				rest = Optional.of(outcome);
			}
		}
		return rest;
	}

	/**
	 * Returns the probability of an outcome. A time to event T is the probability 1 - e^(-τ/T), where τ is the evaluation time of the outcome or,
	 * without it, the time horizon of the experiment.
	 */
	private double getProbability(Outcome outcome) {
		final ParameterWrapper risk = outcome.risk().get();
		final double value = getValue(risk);
		if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(risk.getDataItemType())) {
			final double period = outcome.evaluationTime().isPresent() ? getValue(outcome.evaluationTime().get()) : payoffs.getTimeHorizon().getAsDouble();
			return 1.0 - Math.exp(-period / value);
		}
		return value;
	}

	/**
	 * The outcome of a strategy happens: its one-time payoffs apply now, and its effects from now; the annual payoffs of the strategy stop if the
	 * outcome is followed by another strategy or resolves the health condition; the health condition is resolved, if so; and the next strategy starts
	 */
	private void outcomeHappened(Run run, Outcome outcome) {
		final Episode episode = run.episode;
		if (dying || !episodes.contains(episode) || !episode.runs.remove(run)) {
			return;
		}
		final double now = now();
		// The listeners account for the period until now before the payoffs change
		pat.updatePayoffs();
		if (run.annual != null && (outcome.next().isPresent() || outcome.resolves())) {
			run.annual.close(now);
		}
		if (outcome.wrapper().isPresent()) {
			episode.outcomes.add(outcome.wrapper().get().getIndividualIRI());
			final DESStrategyPayoffs.Payoffs outcomePayoffs = payoffs.getOutcomePayoffs(outcome);
			if (outcomePayoffs.hasOneTimePayoffs()) {
				episode.deferred.add(new DeferredPayoffs(pat, outcomePayoffs, now));
			}
			final Optional<ParameterWrapper> death = payoffs.getOutcomeDeath(outcome);
			if (death.isPresent() && pat.getRandomNumber(episode.key(run.path + "_OUTCOME_DEATH")) < getValue(death.get())) {
				dying = true;
				pat.bringDeathForward(pat.getTs());
				return;
			}
			if (payoffs.causesMortalityEffect(outcome.wrapper().get().getIndividualIRI())) {
				pat.readjustDeath();
			}
		}
		if (outcome.resolves()) {
			resolve(episode);
		}
		final Optional<StrategyWrapper> next = choose(outcome.next(), episode.key(run.path + "_NEXT"));
		if (next.isPresent()) {
			start(episode, next.get(), run.path + ".next");
		}
		checkSettled(episode);
	}

	/**
	 * Resolves the health condition of an episode: it leaves the state of the patient, and so does whatever has it as its context, unless another
	 * context is still present, in cascade. Resolving the disease cures the patient. The episodes of the progressions that leave the state finish,
	 * but the course of the resolved health condition goes on.
	 */
	private void resolve(Episode episode) {
		final double now = now();
		episode.present = false;
		// The annual payoffs of the strategies that apply while the health condition lasts stop
		for (Annual annual : episode.annual) {
			annual.close(now);
		}
		if (episode.progression == null) {
			for (Episode other : new ArrayList<>(episodes)) {
				if (other != episode) {
					finish(other);
				}
			}
			pat.cure();
			return;
		}
		final Set<DiseaseProgression> ended = getContextClosure(episode.progression);
		for (Episode other : new ArrayList<>(episodes)) {
			if (other != episode && other.present && ended.contains(other.progression)) {
				finish(other);
			}
		}
		pat.endProgressions(ended);
	}

	/**
	 * Returns the progressions that leave the state of the patient when a progression is resolved: the progression itself, and whatever has it as its
	 * context, unless another context is still present, in cascade
	 */
	private Set<DiseaseProgression> getContextClosure(DiseaseProgression resolved) {
		final Set<DiseaseProgression> ended = new LinkedHashSet<>();
		ended.add(resolved);
		boolean changed = true;
		while (changed) {
			changed = false;
			for (DiseaseProgression progression : pat.getState()) {
				if (ended.contains(progression)) {
					continue;
				}
				final Set<DiseaseProgression> contexts = model.getContexts(progression);
				if (!contexts.isEmpty() && contexts.stream().anyMatch(ended::contains)
						&& contexts.stream().noneMatch(context -> !ended.contains(context) && pat.getState().contains(context))) {
					ended.add(progression);
					changed = true;
				}
			}
		}
		return ended;
	}

	/**
	 * Settles the course of an episode if no outcome is pending; then, the episode finishes if the health condition is no longer present
	 */
	private void checkSettled(Episode episode) {
		if (episode.runs.isEmpty()) {
			settle(episode);
			if (!episode.present) {
				finish(episode);
			}
		}
	}

	/**
	 * Values the one-time payoffs of an episode, with the effects of its outcomes
	 */
	private void settle(Episode episode) {
		if (!episode.deferred.isEmpty()) {
			final List<Deferred> deferred = List.copyOf(episode.deferred);
			episode.deferred.clear();
			pat.addPayoff(new EpisodePayoff(deferred));
		}
	}

	/**
	 * Finishes an episode: its pending outcomes are cancelled, its annual payoffs stop, its one-time payoffs are valued and the effects of its
	 * outcomes stop
	 */
	private void finish(Episode episode) {
		if (!episodes.contains(episode)) {
			return;
		}
		final double now = now();
		for (Run run : episode.runs) {
			run.cancel();
		}
		episode.runs.clear();
		pat.updatePayoffs();
		for (Annual annual : episode.annual) {
			annual.close(now);
		}
		episode.present = false;
		settle(episode);
		episodes.remove(episode);
	}
}

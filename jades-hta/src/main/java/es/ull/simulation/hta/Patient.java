/**
 * 
 */
package es.ull.simulation.hta;

import java.util.ArrayDeque;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

import es.ull.simulation.hta.info.PatientInfo;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.outcomes.ActiveItemsCombiner;
import es.ull.simulation.hta.outcomes.DisutilityCombinationMethod;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.outcomes.PayoffKeys;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.populations.Population;
import es.ull.simulation.hta.progression.CumulativeHazard;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionEventPair;
import es.ull.simulation.hta.progression.DiseaseProgressionEvents;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;
import es.ull.simulation.model.DiscreteEvent;
import es.ull.simulation.model.IEventSource;
import es.ull.simulation.model.TimeUnit;
import es.ull.simulation.model.VariableStoreSimulationObject;
import es.ull.simulation.model.engine.SimulationEngine;

/**
 * A patient with Diabetes Mellitus. The patient is initially characterized with an age, sex, HbA1c level, and an intervention.
 * Depending on the effect of the intervention, HbA1c level may change. The effect of the intervention itself can be lifelong or restricted 
 * to a time period.
 * The patient may progress to several chronic complications (see {@link ChronicComplication}), or may develop acute complications 
 * (see {@link AcuteComplication}).
 * @author Iván Castilla Rodríguez
 *
 */
public class Patient extends VariableStoreSimulationObject implements IEventSource {
	public enum PREDEFINED_RANDOM_VALUE_TYPE {
		ONSET,
		DIAGNOSE,
		DEATH;
		public String getKey(Patient pat, DiseaseProgression progression) {
			return name() + progression.name() + pat.getNDiseaseProgressions(progression);
		}
	}
	
	private final static String OBJ_TYPE_ID = "PAT";
	/** The original patient, this one was cloned from */ 
	private final Patient clonedFrom;
	/** The specific intervention assigned to the patient */
	protected final Intervention intervention;
	/** The timestamp when this patient enters the simulation */
	protected long startTs;
	/** True if the patient is dead */
	private boolean dead; 
	/** The timestamp when the patient died, whatever the cause (e.g., a death transition, which cancels the scheduled death event); Long.MAX_VALUE while alive */
	private long deathTs = Long.MAX_VALUE;
	/** True if the patient has been diagnosed of his/her disease */
	private boolean diagnosed;
	/** The detailed state of the patient */
	private final TreeSet<DiseaseProgression> state;
	/** Sex of the patient: 0 for men, 1 for women */
	private final int sex;
	/** Initial age of the patient (stored as years) */
	private final double initAge;	
	/** Initial age of the patient (stored as simulation time units) */
	private final long simulInitAge;
	/** {@link Disease} of the patient or {@link Disease.HEALTHY} in case the patient is healthy (also after a cure, see {@link #cure()}) */ 
	private Disease disease;
	/** The {@link Disease} of the patient at the start, which its clones replicate even if the patient is cured */
	private final Disease initialDisease;
	/** The process that the model attaches to this patient (see {@link PatientProcess}) */
	private PatientProcess process = PatientProcess.NONE;
	
	// Events
	/** Events that this patient has suffered related to each disease progression */
	private final TreeMap<DiseaseProgression, ArrayDeque<DiseaseProgressionEvent>> progressionEvents;
	/** Next events scheduled for each disease progression */
	private final TreeMap<DiseaseProgression, DiseaseProgressionEvent> nextProgressionEvents;
	/** The state of each pathway, when the disease schedules its progression by cumulative hazard (see {@link Disease#usesCumulativeHazard()}) */
	private final java.util.HashMap<DiseaseProgressionPathway, CumulativeHazard> cumulativeHazards = new java.util.HashMap<>();
	/** The pathway that would cause the scheduled event of each progression (scheduling by cumulative hazard) */
	private final java.util.HashMap<DiseaseProgression, DiseaseProgressionPathway> scheduledPathways = new java.util.HashMap<>();
	/** The scheduled transitions out of a progression (scheduling by cumulative hazard) */
	private final java.util.HashMap<es.ull.simulation.hta.progression.DiseaseProgressionExit, ExitEvent> nextExitEvents = new java.util.HashMap<>();
	/** Death event */ 
	protected DeathEvent deathEvent = null;
	/** Population this patient belongs to */
	private final Population population;

	/** Common random numbers shared among the instances of this patient evaluated for different interventions.
	 * They ensure that the differences among interventions depend on what the intervention modifies and not on
	 * random numbers */
	private final PatientCommonRandomNumbers commonRN;

	/**
	 * Creates a new patient
	 * @param simul Simulation this patient belongs to
	 * @param intervention Intervention assigned to this patient
	 * @param population Population this patient belongs to
	 */
	public Patient(final DiseaseProgressionSimulation simul, final Intervention intervention, final Population population) {
		super(simul, simul.getPatientCounter(), OBJ_TYPE_ID);
		this.intervention = intervention;
		this.clonedFrom = null;
		this.dead = false;
		this.population = population;
		this.diagnosed = population.isDiagnosedFromStart(this);
		this.state = new TreeSet<>();
		this.sex = population.getSex(this);
		this.initAge = population.getInitAge(this);
		this.simulInitAge = simul.getTimeUnit().convert(initAge, TimeUnit.YEAR);
		this.disease = population.getDisease(this);
		this.initialDisease = disease;
		progressionEvents = new TreeMap<>();
		nextProgressionEvents = new TreeMap<>();
		commonRN = new PatientCommonRandomNumbers();
	}

	/**
	 * Creates a patient who replicates another patient.
	 * @param simul Simulation this patient belongs to
	 * @param original Original patient
	 * @param intervention Intervention assigned to this patient
	 */
	public Patient(DiseaseProgressionSimulation simul, Patient original, Intervention intervention) {
		super(simul, original.id, OBJ_TYPE_ID);
		this.intervention = intervention;
		this.clonedFrom = original;		
		this.dead = false;
		this.state = new TreeSet<>();
		this.population = original.population;
		this.diagnosed = population.isDiagnosedFromStart(this);
		this.sex = original.sex;
		this.initAge = original.initAge;
		this.simulInitAge = original.simulInitAge;
		this.disease = original.initialDisease;
		this.initialDisease = original.initialDisease;
		this.commonRN = original.commonRN;
		progressionEvents = new TreeMap<>();
		nextProgressionEvents = new TreeMap<>();
	}

	/**
	 * Returns the key of the common random number of the threshold of an attempt of a pathway
	 */
	private static String getHazardKey(DiseaseProgressionPathway path, int attempt) {
		return "HAZARD_" + path.name() + "_" + attempt;
	}

	/**
	 * Returns the state of a pathway of this patient for the scheduling by cumulative hazard, creating its first attempt if needed. The
	 * threshold of an attempt is -ln(u), with u a common random number of the patient for the pathway and the attempt
	 * @param path A pathway
	 * @return the state of the pathway of this patient
	 */
	public CumulativeHazard getCumulativeHazard(DiseaseProgressionPathway path) {
		CumulativeHazard hazard = cumulativeHazards.get(path);
		if (hazard == null) {
			hazard = new CumulativeHazard(-Math.log(getRandomNumber(getHazardKey(path, 0))), getTs());
			cumulativeHazards.put(path, hazard);
		}
		return hazard;
	}

	/**
	 * Starts a new attempt of a pathway of this patient, after the progression it leads to happened
	 * @param path A pathway
	 */
	public void restartCumulativeHazard(DiseaseProgressionPathway path) {
		final CumulativeHazard hazard = getCumulativeHazard(path);
		hazard.accumulate(getTs(), simul.getTimeUnit().getConversionFactor(TimeUnit.YEAR));
		hazard.restart(-Math.log(getRandomNumber(getHazardKey(path, hazard.getAttempt() + 1))), getTs());
	}

	/**
	 * Recomputes the progression of this patient: cancels the scheduled events that no longer apply and schedules the new ones. It must be called
	 * whenever the risks of the patient change, e.g., when an intervention or a strategy starts or ends, so that diseases that schedule their
	 * progression by cumulative hazard take into account the change (see {@link Disease#usesCumulativeHazard()})
	 */
	public void recomputeProgression() {
		final DiseaseProgressionEvents progs = getDisease().getProgression(this);
		for (DiseaseProgression st: progs.getCancelEvents()) {
			nextProgressionEvents.get(st).cancel();
			nextProgressionEvents.remove(st);
		}
		applyProgression(progs);
		updateExits();
	}

	/**
	 * Records the pathway that would cause the scheduled event of a progression (scheduling by cumulative hazard)
	 * @param progression A progression
	 * @param path The pathway, or null if no event is scheduled
	 */
	public void setScheduledPathway(DiseaseProgression progression, DiseaseProgressionPathway path) {
		if (path == null) {
			scheduledPathways.remove(progression);
		}
		else {
			scheduledPathways.put(progression, path);
		}
	}

	/**
	 * Schedules, reschedules or cancels the transitions out of a progression (only when the disease schedules its progression by cumulative hazard)
	 */
	private void updateExits() {
		if (!getDisease().usesCumulativeHazard()) {
			return;
		}
		for (java.util.Map.Entry<es.ull.simulation.hta.progression.DiseaseProgressionExit, Long> entry : getDisease().getExitTimes(this).entrySet()) {
			final ExitEvent previous = nextExitEvents.get(entry.getKey());
			final long prevTime = (previous == null) ? Long.MAX_VALUE : previous.getTs();
			if (prevTime != entry.getValue()) {
				if (previous != null) {
					previous.cancel();
					nextExitEvents.remove(entry.getKey());
				}
				if (entry.getValue() != Long.MAX_VALUE) {
					final ExitEvent ev = new ExitEvent(entry.getKey(), entry.getValue());
					nextExitEvents.put(entry.getKey(), ev);
					simul.scheduleEvent(ev);
				}
			}
		}
	}

	/**
	 * The event of a transition out of a progression without a new one (phase 8.3 of docs/archive/osdi-1.4-transitions-plan.md): its origin and the
	 * progressions it ends leave the state of the patient
	 */
	public class ExitEvent extends DiscreteEvent {
		private final es.ull.simulation.hta.progression.DiseaseProgressionExit exit;

		public ExitEvent(es.ull.simulation.hta.progression.DiseaseProgressionExit exit, long ts) {
			super(ts);
			this.exit = exit;
		}

		@Override
		public void event() {
			nextExitEvents.remove(exit);
			// A death transition: the patient dies
			if (exit.isDeath()) {
				if (deathEvent != null) {
					deathEvent.cancel();
				}
				if (exit.getDeathPayoff() != OneTimePayoff.NONE) {
					addPayoff(exit.getDeathPayoff());
				}
				setDead(null);
				return;
			}
			// The listeners are notified while the progressions are still in the state, so that they account for them until now (P-78)
			final java.util.List<DiseaseProgression> ended = new java.util.ArrayList<>();
			for (DiseaseProgression progression : exit.getEndedProgressions()) {
				if (Patient.this.state.contains(progression) && !ended.contains(progression)) {
					ended.add(progression);
					simul.notifyInfo(new PatientInfo(simul, Patient.this, progression, this.getTs(), true));
				}
			}
			Patient.this.state.removeAll(ended);
			for (DiseaseProgression progression : ended) {
				process.progressionEnded(Patient.this, progression);
			}
			getDisease().exitHappened(Patient.this, exit);
			recomputeProgression();
		}
	}

	public List<Double> getRandomNumbers(String key, int n) {
		return commonRN.draw(key, n);
	}

	public double getRandomNumber(String key) {
		return commonRN.draw(key);
	}

	public List<Double> getRandomNumbersForIncidence(DiseaseProgression progression, int n) {
		return getRandomNumbers(PREDEFINED_RANDOM_VALUE_TYPE.ONSET.getKey(this, progression), n);
	}

	public double getRandomNumberForIncidence(DiseaseProgression progression) {
		return getRandomNumber(PREDEFINED_RANDOM_VALUE_TYPE.ONSET.getKey(this, progression));
	}

	@Override
	public DiseaseProgressionSimulation getSimulation() {
		return (DiseaseProgressionSimulation)super.getSimulation();
	}
	/**
	 * Returns the disease of the patient
	 * @return the disease of the patient
	 */
	public Disease getDisease() {
		return disease;
	}

	/**
	 * Returns the disease that the patient had when it started the simulation, which does not change if the disease is resolved later
	 * @return the disease that the patient had when it started the simulation
	 */
	public Disease getInitialDisease() {
		return initialDisease;
	}

	/**
	 * Returns the disease whose diagnosis a notification of {@link PatientInfo.Type#DIAGNOSIS} refers to, which pays its diagnosis cost and
	 * disutility: the disease of the patient or, for a healthy patient (a false positive of a screening test, who is not diagnosed but pays the
	 * diagnosis that discards the disease), the only disease of the model. If the model has several diseases, the screened one is unknown, and
	 * {@link HTAModel#HEALTHY} is returned (no diagnosis cost).
	 * @return the disease whose diagnosis a notification of a diagnosis of the patient refers to
	 */
	public Disease getDiseaseOfDiagnosis() {
		final HTAModel model = getSimulation().getModel();
		if (!model.HEALTHY.equals(disease)) {
			return disease;
		}
		Disease screened = disease;
		for (Disease candidate : model.getRegisteredDiseases()) {
			if (!model.HEALTHY.equals(candidate)) {
				if (!model.HEALTHY.equals(screened)) {
					return disease;
				}
				screened = candidate;
			}
		}
		return screened;
	}

	/**
	 * Returns the process that the model attached to this patient (see {@link HTAModel#createPatientProcess(Patient)})
	 * @return the process of this patient
	 */
	public PatientProcess getProcess() {
		return process;
	}

	/**
	 * Ends some chronic progressions of this patient, e.g., because a strategy resolves them: they leave its state, and its progression is
	 * recomputed, so they may appear again through their pathways. The process of the patient, which usually calls this method, is not informed.
	 * @param progressions The progressions to end; those not in the state of the patient are ignored
	 */
	public void endProgressions(java.util.Collection<DiseaseProgression> progressions) {
		final java.util.List<DiseaseProgression> ended = new java.util.ArrayList<>();
		for (DiseaseProgression progression : progressions) {
			if (state.contains(progression) && !ended.contains(progression)) {
				ended.add(progression);
			}
		}
		// The listeners are notified while the progressions are still in the state, so that they account for them until now
		for (DiseaseProgression progression : ended) {
			simul.notifyInfo(new PatientInfo(simul, this, progression, getTs(), true));
		}
		if (!ended.isEmpty()) {
			state.removeAll(ended);
			recomputeProgression();
		}
	}

	/**
	 * Cures the disease of this patient, e.g., because a strategy resolves it: every progression leaves its state, every scheduled progression
	 * and transition is cancelled, and the patient becomes healthy ({@link HTAModel#HEALTHY}), so the disease stops applying its payoffs, effects,
	 * risks and death transitions. The death already scheduled is not delayed (see {@link #readjustDeath(DiseaseProgression)}). The process of the
	 * patient, which usually calls this method, is not informed.
	 */
	public void cure() {
		for (DiseaseProgressionEvent event : nextProgressionEvents.values()) {
			event.cancel();
		}
		nextProgressionEvents.clear();
		for (ExitEvent exitEvent : nextExitEvents.values()) {
			exitEvent.cancel();
		}
		nextExitEvents.clear();
		scheduledPathways.clear();
		// The listeners are notified while the progressions are still in the state, so that they account for them until now
		for (DiseaseProgression progression : state) {
			simul.notifyInfo(new PatientInfo(simul, this, progression, getTs(), true));
		}
		state.clear();
		disease = getSimulation().getModel().HEALTHY;
	}

	/**
	 * Adds one-time payoffs that the process of the patient values on its own (see {@link OneTimePayoff}), notifying them to the listeners now
	 * @param payoff The payoffs
	 */
	public void addPayoff(OneTimePayoff payoff) {
		simul.notifyInfo(new PatientInfo(simul, this, payoff, getTs()));
	}

	/**
	 * Brings the death of this patient forward to a moment, e.g., because an adverse event of a strategy causes it; a later moment is ignored
	 * @param ts The moment of the death
	 */
	public void bringDeathForward(long ts) {
		if (deathEvent != null && ts < deathEvent.getTs()) {
			deathEvent.cancel();
			deathEvent = new DeathEvent(ts);
			simul.scheduleEvent(deathEvent);
		}
	}

	/**
	 * Recomputes the time to death of this patient with its current mortality modifiers, e.g., because its process starts an effect on mortality,
	 * and brings the death forward if it is earlier. A later death is ignored: the death is never delayed (P-23)
	 */
	public void readjustDeath() {
		final TimeToEventCalculator deathCalculator = population.getDeathCharacterization();
		bringDeathForward(this.getTs() + simul.getTimeUnit().convert(deathCalculator.getTimeToEvent(this), deathCalculator.getTimeUnit()));
	}

	/**
	 * Notifies the listeners that the annual payoffs of this patient are about to change (e.g., because its process stops the annual costs of a
	 * strategy), so that they account for the period until now with the current ones. Nothing is added by itself.
	 */
	public void updatePayoffs() {
		simul.notifyInfo(new PatientInfo(simul, this, OneTimePayoff.NONE, getTs()));
	}

	/**
	 * Schedules an event of the process of this patient
	 * @param event The event
	 */
	public void scheduleProcessEvent(DiscreteEvent event) {
		simul.scheduleEvent(event);
	}

	/**
	 * Returns true if the patient currently has a specified disease; false otherwise
	 * @param disease One {@link Disease}
	 * @return True if the patient currently has a specified disease; false otherwise
	 */
	public boolean hasDisease(Disease disease) {
		return getDisease().equals(disease);
	}

	/**
	 * Returns true if the patient is currently healthy; false otherwise
	 * @return True if the patient is currently healthy; false otherwise
	 */
	public boolean isHealthy() {
		return ((DiseaseProgressionSimulation) simul).getModel().HEALTHY.equals(getDisease());
	}
	
	/**
	 * Returns the state of the patient as regards to the detailed progression of main chronic manifestations and stages
	 * @return the state of the patient as regards to the detailed progression of main chronic manifestations and stages
	 */
	public TreeSet<DiseaseProgression> getState() {
		return state;
	}
	
	/**
	 * Returns true if this patient starts in the simulation with the specified progression
	 * @param progression A progression
	 * @return true if this patient starts in the simulation with the specified progression
	 */
	public boolean startsWithDiseaseProgression(DiseaseProgression progression) {
		return commonRN.draw(PREDEFINED_RANDOM_VALUE_TYPE.ONSET.getKey(this, progression)) < progression.getUsedParameterValue(StandardParameter.DISEASE_PROGRESSION_INITIAL_PROPORTION, this);
	}

	/**
	 * Returns true if the acute onset of a progression produces the death of the patient 
	 * @param progression A progression
	 * @return True if the acute onset of the progression produces the death of the patient
	 */
	public boolean deadsByDiseaseProgression(DiseaseProgression progression) {
		return commonRN.draw(PREDEFINED_RANDOM_VALUE_TYPE.DEATH.getKey(this, progression)) < progression.getUsedParameterValue(StandardParameter.DISEASE_PROGRESSION_RISK_OF_DEATH, this);
	}
	
	/**
	 * Returns true if the acute onset of a progression leads to the diagnosis of the patient 
	 * @param progression A progression
	 * @return True if the acute onset of a progression leads to the diagnosis of the patient
	 */
	public boolean isDiagnosedByDiseaseProgression(DiseaseProgression progression) {
		return commonRN.draw(PREDEFINED_RANDOM_VALUE_TYPE.DIAGNOSE.getKey(this, progression)) < progression.getUsedParameterValue(StandardParameter.DISEASE_PROGRESSION_PROBABILITY_OF_DIAGNOSIS, this);
	}
	
	@Override
	public void notifyEnd() {
        simul.scheduleEvent(onDestroy(simul.getSimulationEngine().getTs()));
	}

	@Override
	protected void assignSimulation(SimulationEngine simul) {
		// Nothing to do
	}
	
	/**
	 * Returns the identifier of the intervention applied to this patient
	 * @return the identifier of the intervention applied to this patient
	 */
	public int getnIntervention() {
		return intervention.ordinal();
	}

	/**
	 * Returns the intervention applied to this patient
	 * @return the intervention applied to this patient
	 */
	public Intervention getIntervention() {
		return intervention;
	}
	
	/**
	 * Returns the patient this patient was cloned from; null if this is an original patient
	 * @return the patient this patient was cloned from; null if this is an original patient
	 */
	public Patient getClonedFrom() {
		return clonedFrom;
	}

	/**
	 * Returns the timestamp when the patient was added to the simulation
	 * @return the timestamp when the patient was added to the simulation
	 */
	public long getStartTs() {
		return startTs;
	}

	/**
	 * Returns true if the patient is dead; false otherwise
	 * @return true if the patient is dead; false otherwise
	 */
	public boolean isDead() {
		return dead;
	}

	/**
	 * Sets the patient as dead
	 */
	public void setDead(DiseaseProgression cause) {
		process.beforeDeath(this);
		// Cancel all events that cannot happen now but the one that causes the death
		for (final DiseaseProgression progression : nextProgressionEvents.keySet()) {
			if (!progression.equals(cause)) {
				final DiseaseProgressionEvent event = nextProgressionEvents.get(progression);
				if (event.getTs() >= getTs()) {
					event.cancel();
				}
			}
		}
		nextProgressionEvents.clear();
		for (ExitEvent exitEvent : nextExitEvents.values()) {
			if (exitEvent.getTs() >= getTs()) {
				exitEvent.cancel();
			}
		}
		nextExitEvents.clear();
		this.dead = true;
		this.deathTs = getTs();
		simul.notifyInfo(new PatientInfo(simul, this, PatientInfo.Type.DEATH, cause, getTs()));
		notifyEnd();
	}

	/**
	 * @return the diagnosed
	 */
	public boolean isDiagnosed() {
		return diagnosed;
	}

	/**
	 * @param diagnosed the diagnosed to set
	 */
	public void setDiagnosed(boolean diagnosed) {
		this.diagnosed = diagnosed;
	}

	@Override
	public DiscreteEvent onCreate(long ts) {
		return new StartEvent(this, ts);
	}

	@Override
	public DiscreteEvent onDestroy(long ts) {
		return new DiscreteEvent.DefaultFinalizeEvent(this, ts);
	}

	/**
	 * Returns the initial age assigned to the patient
	 * @return The initial age assigned to the patient
	 */
	public double getInitAge() {
		return initAge;
	}

	/**
	 * Returns the current age of the patient
	 * @return The current age of the patient
	 */
	public double getAge() {
		return initAge + getSimulation().getModel().simulationTimeToYears(simul.getSimulationEngine().getTs() - startTs);
	}
	
	
	/**
	 * Returns the sex assigned to the patient (0: male; 1: female)
	 * @return The sex assigned to the patient (0: male; 1: female)
	 */
	public int getSex() {
		return sex;
	}

	/**
	 * Returns the utility currently associated to this patient
	 * @param method Method used to compute the combined disutility of the items that contribute to the final QALE for this period
	 * @return the utility currently associated to this patient
	 */
	public double getUtilityValue(DisutilityCombinationMethod method) {
		final HTAModel model = getSimulation().getModel();
		// Uses the base disutility for the disease if available
		final ActiveItemsCombiner<String> du = new ActiveItemsCombiner<>(method,
			PayoffKeys.getKey(model, getDisease(), StandardParameter.ANNUAL_DISUTILITY, StandardParameter.ANNUAL_UTILITY), getDisease().getAnnualDisutility(this));
		for (final DiseaseProgression progression : state) {
			// Progressions sharing the same utility parameter are considered only once if the method requires so
			du.add(PayoffKeys.getKey(model, progression, StandardParameter.ANNUAL_DISUTILITY, StandardParameter.ANNUAL_UTILITY), progression.getAnnualDisutility(this));
		}
		// ...plus the disutility of the process of the patient (e.g., that of the strategies that treat its health conditions)
		du.add(null, process.getAnnualDisutility(this));
		final double totalDu = method.combine(du.getValue(), intervention.getAnnualDisutility(this));
		return population.getBaseUtility(this) - totalDu;
	}
	
	/**
	 * Returns the predicted age at death of the patient. If not yet predicted, returns Double.MAX_VALUE.
	 * This age is susceptible to change during the simulation. 
	 * @return the predicted age at death of the patient
	 */
	public double getAgeAtDeath() {
		final long timeToDeath = getTimeToDeath();
		return (timeToDeath == Long.MAX_VALUE) ? Double.MAX_VALUE : initAge + getSimulation().getModel().simulationTimeToYears(timeToDeath);
	}
	
	/**
	 * Returns the predicted time to death of the patient (in simulation time units), or the time when the patient died. If not yet predicted, returns
	 * Long.MAX_VALUE.
	 * @return the predicted time to death of the patient (in simulation time units)
	 */
	public long getTimeToDeath() {
		if (dead) {
			return deathTs;
		}
		return (deathEvent == null) ? Long.MAX_VALUE : deathEvent.getTs();
	}

	/**
	 * Returns the timestamp when certain progression complication started  
	 * @param progression A progression
	 * @return the timestamp when certain progression complication started
	 */
	public long getTimeToDiseaseProgression(DiseaseProgression progression) {
		if (!progressionEvents.containsKey(progression)) 
			return Long.MAX_VALUE;
		if (progressionEvents.get(progression).size() == 0)
			return Long.MAX_VALUE;
		return progressionEvents.get(progression).peekLast().getTs(); 
	}
	
	/**
	 * Returns the timestamp when the next progression of the specified type is planned to start  
	 * @param progression A progression
	 * @return the timestamp when the next progression of the specified type is planned to start
	 */
	public long getTimeToNextDiseaseProgression(DiseaseProgression progression) {
		if (!nextProgressionEvents.containsKey(progression)) 
			return Long.MAX_VALUE;
		return nextProgressionEvents.get(progression).getTs(); 
	}
	
	/**
	 * Returns the number of events of this progression already suffered by the patient.
	 * If the progression is chronic, this method returns at most 1; otherwise, it can return an arbitrary value >= 0 
	 * @param progression A progression
	 * @return The number of events of this progression already suffered by the patient
	 */
	public int getNDiseaseProgressions(DiseaseProgression progression) {
		if (!progressionEvents.containsKey(progression))
			return 0;
		return progressionEvents.get(progression).size(); 		
	}
	
	/**
	 * Recomputes time to death in case the risk increases
	 * @param progression Manifestation that (potentially) induces a change in the risk of death
	 * TODO(P-23): death is only brought forward; a progression that ends does not delay it
	 */
	private void readjustDeath(DiseaseProgression progression) {
		final TimeToEventCalculator deathCalculator = population.getDeathCharacterization();
		final long newTimeToDeath = this.getTs() + simul.getTimeUnit().convert(deathCalculator.getTimeToEvent(this), deathCalculator.getTimeUnit());

		if (newTimeToDeath < deathEvent.getTs()) {
			deathEvent.cancel();
			deathEvent = new DeathEvent(newTimeToDeath, progression);
			simul.scheduleEvent(deathEvent);
		}		
	}
	
	/**
	 * Applies the indicated progression to the patient, adding the new events
	 * @param progs ManifestationPathway of the disease for this patient
	 */
	private void applyProgression(DiseaseProgressionEvents progs) {
		for (DiseaseProgressionEventPair pr : progs.getNewEvents()) {
			final DiseaseProgressionEvent ev = new DiseaseProgressionEvent(pr); 
			nextProgressionEvents.put(pr.getDiseaseProgression(), ev);
			simul.scheduleEvent(ev);
		}
	}
	
	/**
	 * Returns true if certain progression is hindered by the current state of the patient  
	 * @param newProgression New stage, manifestation... to which the patient may progress
	 * @return True if certain progression is hindered by the current state of the patient
	 */
	public boolean mustBeExcluded(DiseaseProgression newProgression) {
		for (DiseaseProgression progression : state) {
			final TreeSet<DiseaseProgression> excluded = getDisease().getExcluded(progression);
			if (excluded.contains(newProgression))
				return true;
		}
		return false;
	}
	
	protected void startAction() {
		startTs = this.getTs();
		simul.notifyInfo(new PatientInfo(simul, this, PatientInfo.Type.START, getTs()));

		// Assign death event
		final TimeToEventCalculator deathCalculator = population.getDeathCharacterization();
		final long timeToDeath = this.getTs() + simul.getTimeUnit().convert(deathCalculator.getTimeToEvent(this), deathCalculator.getTimeUnit());
		deathEvent = new DeathEvent(timeToDeath);
		simul.scheduleEvent(deathEvent);
		
		for (DiseaseProgression progression : getDisease().getInitialStage(this)) {
			ArrayDeque<DiseaseProgressionEvent> events = new ArrayDeque<>();
			events.add(new DiseaseProgressionEvent(new DiseaseProgressionEventPair(progression, 0)));				
			// I was scheduling these events in the usual way, but they were not executed before the next loop and progression fails
			progressionEvents.put(progression, events);
			// This should never happen
			if (Patient.this.state.contains(progression)) {
				error("Health state already assigned!! " + progression.name());
			}
			else {
				simul.notifyInfo(new PatientInfo(simul, this, progression, getTs()));
				Patient.this.state.add(progression);
				
				// Recompute time to death in case the risk increases
				readjustDeath(progression);
			}
		}
		// Assign progression events
		final DiseaseProgressionEvents progs = getDisease().getProgression(this);
		if (progs.getCancelEvents().size() > 0)
			error("Cancel complications at start?");
		applyProgression(progs);
		updateExits();
		// Schedules events related to the intervention
		for (DiscreteEvent ev : intervention.getEvents(this)) {
			simul.scheduleEvent(ev);
		}
		// The process of the patient starts once its initial state is assigned
		process = getSimulation().getModel().createPatientProcess(this);
		process.patientStarted(this);
	}

	/**
	 * Returns the value associated to the specified attribute modified depending on the patient
	 * @param attribute The name of the attribute
	 * @return the value associated to the specified attribute
	 */
	public Number getAttributeValue(String attribute) {
		return getSimulation().getModel().getParameterValue(attribute, this);
	}

	/**
	 * The first event of the patient that initializes everything and computes initial time to events.
	 * @author Iván Castilla Rodríguez
	 *
	 */
	private class StartEvent extends DiscreteEvent.DefaultStartEvent {

		public StartEvent(IEventSource source, long ts) {
			super(source, ts);
		}
		
		@Override
		public void event() {
			super.event();
			startAction();
		}
		
	}
	
	/**
	 * An event related to the progression to a new manifestation, stage... Updates the state of the patient and recomputes 
	 * time to develop other progressions in case the risks change.
	 * @author Iván Castilla Rodríguez
	 *
	 */
	public class DiseaseProgressionEvent extends DiscreteEvent {
		private final DiseaseProgressionEventPair progress;

		public DiseaseProgressionEvent(DiseaseProgressionEventPair progress) {
			super(progress.getTimeToEvent());
			this.progress = progress;
		}

		@Override
		public void event() {
			final DiseaseProgression progression = progress.getDiseaseProgression();
			if (Patient.this.state.contains(progression)) {
				error("Health state already assigned!! " + progression.name());
			}
			else if (mustBeExcluded(progression)) {
				this.cancel();
			}
			else {
				updateProgressionEvents();
				// The pathways towards the progression start a new attempt (only when scheduling by cumulative hazard)
				getDisease().progressionHappened(Patient.this, progression);
				simul.notifyInfo(new PatientInfo(simul, Patient.this, progression, this.getTs()));
				if (!DiseaseProgression.Type.ACUTE_MANIFESTATION.equals(progression.getType())) {
					Patient.this.state.add(progression);
					// Removes chronic progressions excluded by the new one
					for (DiseaseProgression excluded : getDisease().getExcluded(progression)) {
						if (Patient.this.state.remove(excluded)) {
							simul.notifyInfo(new PatientInfo(simul, Patient.this, excluded, this.getTs(), true));
							process.progressionEnded(Patient.this, excluded);
						}
					}
				}
				// Removes the progressions that the pathway that caused the event ends: its origin and others (scheduling by cumulative hazard)
				final DiseaseProgressionPathway fired = scheduledPathways.remove(progression);
				if (fired != null) {
					for (DiseaseProgression ended : fired.getEndedProgressions()) {
						if (!ended.equals(progression) && Patient.this.state.remove(ended)) {
							simul.notifyInfo(new PatientInfo(simul, Patient.this, ended, this.getTs(), true));
							process.progressionEnded(Patient.this, ended);
						}
					}
				}
				process.progressionStarted(Patient.this, progression);

				// If not already diagnosed, checks whether this progression leads to a diagnosis
				if (!isDiagnosed()) {
					if (isDiagnosedByDiseaseProgression(progression)) {
						setDiagnosed(true);
						simul.notifyInfo(new PatientInfo(simul, Patient.this, PatientInfo.Type.DIAGNOSIS, progression, this.getTs()));
					}					
				}				
				if (deadsByDiseaseProgression(progression)) {
					deathEvent.cancel();
					setDead(progression);
				}
				else {
					// Recompute time to death in case the risk increases
					readjustDeath(progression);
					// Update complications
					recomputeProgression();
				}
			}
		}
		
		private void updateProgressionEvents() {
			final DiseaseProgression progression = progress.getDiseaseProgression();
			// Add the event to the list of progression events
			ArrayDeque<DiseaseProgressionEvent> events = null;
			if (progressionEvents.get(progression) == null) {
				events = new ArrayDeque<>();
			}
			else {
				events = progressionEvents.get(progression);
			}
			events.add(this);
			progressionEvents.put(progression, events);
			// ...and remove it from the list of next events
			nextProgressionEvents.remove(progression);
		}
		
		@Override
		public String toString() {
			return Patient.DiseaseProgressionEvent.class.getSimpleName() + "\t" + progress.getDiseaseProgression().name() + "[" + progress.getTimeToEvent() + "]";
		}

	}

	/**
	 * The event of the death of the patient.  
	 * @author Ivan Castilla Rodriguez
	 *
	 */
	public final class DeathEvent extends DiscreteEvent {
		/** Cause of the death; null if non-specific */
		final DiseaseProgression cause;
		
		public DeathEvent(long ts) {
			this(ts, null);
		}

		public DeathEvent(long ts, DiseaseProgression cause) {
			super(ts);
			this.cause = cause;
		}

		@Override
		public void event() {
			setDead(cause);
		}
	
		@Override
		public boolean cancel() {
			if (super.cancel()) {
				deathEvent = null;
				return true;
			}
			return false;
		}
	}
}

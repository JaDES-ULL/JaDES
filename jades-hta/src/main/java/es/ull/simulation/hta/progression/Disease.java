/**
 * 
 */
package es.ull.simulation.hta.progression;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.HTAModelComponent;
import es.ull.simulation.hta.Named;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.PrettyPrintable;
import es.ull.simulation.hta.outcomes.CostProducer;
import es.ull.simulation.hta.outcomes.PayoffKeys;
import es.ull.simulation.hta.outcomes.UtilityProducer;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.params.ParameterTemplate;
import es.ull.simulation.hta.params.StandardParameter;

/**
 * A disease defines the progression of a patient. Includes several manifestations and defines how such manifestations are related to each other.
 * The disease also defines whether the onset of a chronic manifestation excludes other manifestations. By default, any chronic manifestation
 * excludes the "asymptomatic" chronic manifestation.
 * By default, the progression is driven by @link {@link DiseaseProgressionPathway manifestation pathways}, but it can be changed by modifying the
 * {@link #getProgression(Patient)} method. 
 * @author Iván Castilla Rodríguez
 */
public class Disease extends HTAModelComponent implements Comparable<Disease>, PrettyPrintable, CostProducer, UtilityProducer {
	/** An index to be used when this class is used in TreeMaps or other ordered structures. The order is unique among the
	 * diseases defined to be used within a simulation */ 
	private int ord = -1;
	
	/** Progressions related to this disease */
	protected final TreeMap<String, DiseaseProgression> progressions;
	/** Disease progression that exclude another disease progression (generally, because they are more advance stages of the same condition */
	protected final TreeMap<DiseaseProgression, TreeSet<DiseaseProgression>> exclusions;	
	/** A collection of manifestations with a specific label */
	protected final TreeMap<Named, ArrayList<DiseaseProgression>> labeledProgressions;
	/** A collection of developments associated to the disease */
	protected final ArrayList<Development> developments;

	/**
	 * Creates a submodel for a disease.
	 */
	public Disease(HTAModel model, String name, String description) {
		super(model, name, description);
		this.progressions = new TreeMap<>();
		this.exclusions = new TreeMap<>();
		this.labeledProgressions = new TreeMap<>();
		this.developments = new ArrayList<>();
		if (!model.register(this))
			throw new IllegalArgumentException("Disease " + name + " already registered");
		registerUsedParameter(StandardParameter.ANNUAL_COST);
		registerUsedParameter(StandardParameter.DISEASE_DIAGNOSIS_COST);
		registerUsedParameter(StandardParameter.TREATMENT_COST);
		registerUsedParameter(StandardParameter.FOLLOW_UP_COST);
		registerUsedParameter(StandardParameter.ANNUAL_DISUTILITY);
		registerUsedParameter(StandardParameter.ANNUAL_UTILITY);
		// The effects of the disease on the mortality apply to every patient with the disease (P-77)
		registerUsedParameter(StandardParameter.INCREASED_MORTALITY_RATE);
		registerUsedParameter(StandardParameter.LIFE_EXPECTANCY_REDUCTION);
	}
	
	/**
	 * Returns the order assigned to this stage in a simulation.
	 * @return the order assigned to this stage in a simulation
	 */
	public int ordinal() {
		return ord;
	}
	
	/**
	 * Assigns the order that this stage have in a simulation
	 * @param ord order that this stage have in a simulation
	 */
	public void setOrder(int ord) {
		if (this.ord == -1)
			this.ord = ord;
	}

	@Override
	public int compareTo(Disease o) {
		if (ord > o.ord)
			return 1;
		if (ord < o.ord)
			return -1;
		return 0;
	}

	/**
	 * Adds a development to this disease.
	 * @param New development associated to this disease
	 * @return The development added
	 */
	public Development addDevelopment(Development development) {
		developments.add(development);
		return development;
	}
	
	/**
	 * Adds a progression to this disease. 
	 * @param progression New progression associated to this disease
	 * @return The disease progression added
	 */
	public DiseaseProgression addDiseaseProgression(DiseaseProgression progression) {
		progressions.put(progression.name(), progression);
		TreeSet<DiseaseProgression> excManif = new TreeSet<>();
		exclusions.put(progression, excManif);
		return progression;
	}
	
	/**
	 * Assigns a label to a manifestation
	 * @param label ÇA label that identifies related manifestations
	 * @param manif A manifestation of the disease
	 */
	public void assignLabel(Named label, DiseaseProgression manif) {
		if (!labeledProgressions.containsKey(label))
			labeledProgressions.put(label, new ArrayList<>());
		labeledProgressions.get(label).add(manif);
		manif.addLabel(label);
	}
	
	/**
	 * Returns the manifestations labeled with label; an empty list in case the label has no related manifestations
	 * @param label A label that identifies related manifestations
	 * @return the manifestations labeled with label; an empty list in case the label has no related manifestations
	 */
	public ArrayList<DiseaseProgression> getLabeledManifestations(Named label) {
		if (!labeledProgressions.containsKey(label))
			return new ArrayList<>();
		return labeledProgressions.get(label); 
	}
	
	/**
	 * Adds a new rule of exclusion for a manifestation, that precludes a patient from experiencing the "excluded" manifestation at the same time.
	 * @param manif The "exclusive" manifestation
	 * @param excluded The "excluded" manifestation
	 * @return This disease
	 */
	public Disease addExclusion(DiseaseProgression manif, DiseaseProgression excluded) {
		exclusions.get(manif).add(excluded);
		return this;
	}
	
	/**
	 * Adds a new rule of exclusion for a manifestation, that precludes a patient from experiencing the "excluded" manifestations at the same time.
	 * @param manif The "exclusive" manifestation
	 * @param excluded The collection of "excluded" manifestations
	 * @return This disease
	 */
	public Disease addExclusion(DiseaseProgression manif, Collection<DiseaseProgression> excluded) {
		for (DiseaseProgression exc : excluded)
			exclusions.get(manif).add(exc);
		return this;
	}
	
	/**
	 * Returns how this patient will progress from its current state with regards to this
	 * chronic complication. The progress can include removal of events already scheduled, modification of 
	 * previously scheduled events and new events.
	 * @param pat A patient
	 * @return how this patient will progress from its current state with regards to this
	 * chronic complication
	 */
	/**
	 * Returns true if this disease schedules its progression by cumulative hazard (see {@link CumulativeHazard}): each pathway keeps the hazard
	 * accumulated since the start of its attempt, and the scheduled events are recomputed after each change, so the risks may increase or
	 * decrease, a pathway whose condition stops holding cancels its event, and competing pathways towards the same progression add their
	 * hazards. Otherwise, a scheduled event only changes if the new time is earlier ("the risk only gets worse"), as in the models written before
	 * phase 8 of docs/archive/osdi-1.4-transitions-plan.md.
	 * @return true if this disease schedules its progression by cumulative hazard
	 */
	public boolean usesCumulativeHazard() {
		return false;
	}

	/** The transitions out of a progression without a new one (only scheduled by cumulative hazard) */
	private final java.util.ArrayList<DiseaseProgressionExit> exits = new java.util.ArrayList<>();

	/**
	 * Adds a transition out of a progression without a new one
	 * @param exit The transition
	 */
	public void addExit(DiseaseProgressionExit exit) {
		exits.add(exit);
	}

	/**
	 * Returns the moments of the transitions out of a progression of a patient, scheduled by cumulative hazard: Long.MAX_VALUE if they do not apply
	 * @param pat A patient
	 * @return the moment of each transition out of a progression
	 */
	public java.util.Map<DiseaseProgressionExit, Long> getExitTimes(Patient pat) {
		final java.util.Map<DiseaseProgressionExit, Long> times = new java.util.LinkedHashMap<>();
		final long limit = pat.getTimeToDeath();
		final long now = pat.getTs();
		final double unitsPerYear = pat.getSimulation().getTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		for (DiseaseProgressionExit exit : exits) {
			final boolean inOrigin = exit.getOrigin() == null || pat.getState().contains(exit.getOrigin());
			final long time = scheduleByCumulativeHazard(pat, exit, inOrigin && exit.applies(pat), now, unitsPerYear);
			times.put(exit, (time >= limit) ? Long.MAX_VALUE : time);
		}
		return times;
	}

	/**
	 * Accumulates the hazard of a pathway of a patient and returns the moment of its event
	 * @param pat A patient
	 * @param path The pathway
	 * @param applies True if the pathway applies now
	 * @param now The current moment
	 * @param unitsPerYear The number of simulation units in a year
	 * @return The moment of the event of the pathway, or Long.MAX_VALUE
	 */
	private long scheduleByCumulativeHazard(Patient pat, DiseaseProgressionPathway path, boolean applies, long now, double unitsPerYear) {
		final CumulativeHazard hazard = pat.getCumulativeHazard(path);
		hazard.accumulate(now, unitsPerYear);
		long time;
		if (path.getTimeToEventCalculator() instanceof es.ull.simulation.hta.progression.calculator.HazardBasedTimeToEventCalculator calc) {
			// The window of ages where the hazard applies, in simulation units
			final double onset = calc.getOnsetAge(pat);
			final double end = calc.getEndAge(pat);
			final long windowStart = Double.isFinite(onset) ? pat.getStartTs() + Math.round((onset - pat.getInitAge()) * unitsPerYear) : Long.MIN_VALUE;
			final long windowEnd = Double.isFinite(end) ? pat.getStartTs() + Math.round((end - pat.getInitAge()) * unitsPerYear) : Long.MAX_VALUE;
			final double value = applies ? calc.getHazard(pat) : 0.0;
			if (Double.isNaN(value)) {
				throw new IllegalStateException("The hazard of the pathway " + path.name() + " is not a number for the patient " + pat.getIdentifier()
					+ ": a parameter or attribute of its risk is not defined.");
			}
			time = hazard.schedule(value, unitsPerYear, windowStart, windowEnd);
		}
		else {
			hazard.schedule(0.0, unitsPerYear);
			if (!applies) {
				hazard.clearFixedTime();
				time = Long.MAX_VALUE;
			}
			else {
				// The time drawn for the attempt is kept while the pathway applies
				if (hazard.getFixedTime() == null) {
					hazard.setFixedTime(path.getTimeToEvent(pat, Long.MAX_VALUE));
				}
				time = hazard.getFixedTime();
			}
		}
		return (time < now) ? now : time;
	}

	/**
	 * Informs this disease that a progression of a patient happened: the pathways towards it start a new attempt (only when the progression is
	 * scheduled by cumulative hazard)
	 * @param pat A patient
	 * @param progression The progression that happened
	 */
	public void progressionHappened(Patient pat, DiseaseProgression progression) {
		if (usesCumulativeHazard()) {
			for (DiseaseProgressionPathway path : progression.getPathways()) {
				pat.restartCumulativeHazard(path);
			}
		}
	}

	/**
	 * Informs this disease that a transition out of a progression of a patient happened: it starts a new attempt
	 * @param pat A patient
	 * @param exit The transition that happened
	 */
	public void exitHappened(Patient pat, DiseaseProgressionExit exit) {
		pat.restartCumulativeHazard(exit);
	}

	/**
	 * Returns how a patient progresses from its current state, scheduling by cumulative hazard (see {@link #usesCumulativeHazard()}). For each
	 * progression that the patient may suffer (not in its state, or acute), each pathway accumulates its hazard since the last update and, if its
	 * condition holds, schedules its event with its current hazard; the earliest pathway wins. The scheduled event of the progression is replaced
	 * whenever its time changes, earlier or later, and cancelled if no pathway applies.
	 * @param pat A patient
	 * @return how the patient progresses from its current state
	 */
	private DiseaseProgressionEvents getProgressionByCumulativeHazard(Patient pat) {
		final DiseaseProgressionEvents prog = new DiseaseProgressionEvents();
		final long limit = pat.getTimeToDeath();
		final long now = pat.getTs();
		final double unitsPerYear = pat.getSimulation().getTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		final TreeSet<DiseaseProgression> state = pat.getState();
		for (final DiseaseProgression destManif : progressions.values()) {
			final boolean candidate = !state.contains(destManif);
			long newTime = Long.MAX_VALUE;
			DiseaseProgressionPathway winner = null;
			for (DiseaseProgressionPathway path : destManif.getPathways()) {
				final long time = scheduleByCumulativeHazard(pat, path, candidate && path.applies(pat), now, unitsPerYear);
				if (time < newTime) {
					newTime = time;
					winner = path;
				}
			}
			// The pathway that would cause the event, whose ended progressions leave the state when it happens
			pat.setScheduledPathway(destManif, winner);
			if (newTime >= limit) {
				newTime = Long.MAX_VALUE;
			}
			final long prevTime = pat.getTimeToNextDiseaseProgression(destManif);
			if (newTime != prevTime) {
				if (prevTime != Long.MAX_VALUE) {
					prog.addCancelEvent(destManif);
				}
				if (newTime != Long.MAX_VALUE) {
					prog.addNewEvent(destManif, newTime);
				}
			}
		}
		return prog;
	}

	public DiseaseProgressionEvents getProgression(Patient pat) {
		if (usesCumulativeHazard()) {
			return getProgressionByCumulativeHazard(pat);
		}
		final DiseaseProgressionEvents prog = new DiseaseProgressionEvents();
		long limit = pat.getTimeToDeath();
		final TreeSet<DiseaseProgression> state = pat.getState();  
		for (final DiseaseProgression destManif : progressions.values()) {
			if (!state.contains(destManif)) {
				long prevTime = pat.getTimeToNextDiseaseProgression(destManif);
				long newTime = destManif.getTimeTo(pat, limit);
				// TODO(P-47): this condition only works if the state of the patient can only get worse (models written in Java; OSDi models use the cumulative hazard scheduler)
				// OLD COMMENT: We are working with competitive risks. Hence, if the new time to event is lower than the previously scheduled, we rescheduled
				if (newTime < prevTime) {
					// If there was a former pending event
					if (prevTime != Long.MAX_VALUE)
						prog.addCancelEvent(destManif);
					prog.addNewEvent(destManif, newTime);
				}
			}
		}
		return prog;
	}
	
	/**
	 * Adds progression actions in case they are needed. First checks if the new time to event is valid. Then checks
	 * if there was a previously scheduled event and adds a "cancel" action. Finally, adds a "new" action for the new time.
	 * @param prog Current progression of the patient
	 * @param stage Chronic complication stage
	 * @param timeToEvent New time to event
	 * @param previousTimeToEvent Previous time to event
	 */
	public void adjustProgression(DiseaseProgressionEvents prog, DiseaseProgression stage, long timeToEvent, long previousTimeToEvent) {
		// Check previously scheduled events
		if (timeToEvent != Long.MAX_VALUE) {
			if (previousTimeToEvent < Long.MAX_VALUE) {
				prog.addCancelEvent(stage);
			}
			prog.addNewEvent(stage, timeToEvent);
		}
	}
	
	/**
	 * Returns the initial set of stages (one or more) that the patient will start with when this complication appears. 
	 * @param pat A patient
	 * @return the initial set of stages that the patient will start with when this complication appears
	 */
	public TreeSet<DiseaseProgression> getInitialStage(Patient pat) {
		final TreeSet<DiseaseProgression> init = new TreeSet<>();
		final TreeSet<DiseaseProgression> excluded = new TreeSet<>();
		for (final DiseaseProgression manif : progressions.values()) {
			if (pat.startsWithDiseaseProgression(manif)) {
				init.add(manif);
				excluded.addAll(getExcluded(manif));
			}
		}
		// Check and remove exclusive manifestations
		for (final DiseaseProgression manifExcluded : excluded) {
			init.remove(manifExcluded);
		}		
		return init;
		
	}

	/**
	 * Returns the cost associated to the current state of the patient and during the defined period
	 * @param pat A patient
	 * @param initYear Starting time of the period (in years)
	 * @param endYear Ending time of the period
	 * @param discountRate The discount rate to apply to the cost
	 * @return the annual cost associated to the current state of the patient and during the defined period
	 */
	public double getCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		// The disease may involve a non-specific cost
		double cost =  discountRate.applyDiscount(getUsedParameterValue(StandardParameter.ANNUAL_COST, pat), initYear, endYear);;
		// ... plus costs related to each manifestation (counting only once those shared, if required by the combination method)
		final Set<String> costKeys = createAnnualCostKeys();
		for (final DiseaseProgression manif : pat.getState()) {
			if (!isRepeatedAnnualCost(costKeys, manif)) {
				cost +=  manif.getCostWithinPeriod(pat, initYear, endYear, discountRate);
			}
		}
		// ... plus specific treatment or follow-up costs 
		if (pat.isDiagnosed())
			cost += getTreatmentAndFollowUpCosts(pat, initYear, endYear, discountRate);
		return cost;
	}
	
	/**
	 * Creates the set of keys of the annual cost parameters already accounted for when computing the cost of a patient. It starts with the key 
	 * of the annual cost of the disease itself, if defined.
	 * @return The set of keys of the annual cost parameters already accounted for
	 */
	private Set<String> createAnnualCostKeys() {
		final Set<String> keys = new TreeSet<>();
		final String key = PayoffKeys.getKey(getModel(), this, StandardParameter.ANNUAL_COST);
		if (key != null) {
			keys.add(key);
		}
		return keys;
	}

	/**
	 * Checks whether the annual cost of a disease progression must be ignored because it is defined by a cost parameter already accounted for and 
	 * the cost combination method counts shared items once. Registers the key of the progression's annual cost otherwise.
	 * @param keys The keys of the annual cost parameters already accounted for
	 * @param progression A disease progression
	 * @return true if the annual cost of the progression must be ignored
	 */
	private boolean isRepeatedAnnualCost(Set<String> keys, DiseaseProgression progression) {
		final String key = PayoffKeys.getKey(getModel(), progression, StandardParameter.ANNUAL_COST);
		if (key == null) {
			return false;
		}
		return !keys.add(key) && getModel().getCostCombinationMethod().countsSharedItemsOnce();
	}

	@Override
	public double[] getAnnualizedCostWithinPeriod(Patient pat, double initYear, double endYear, Discount discountRate) {
		final double []result = discountRate.applyAnnualDiscount(getUsedParameterValue(StandardParameter.ANNUAL_COST, pat), initYear, endYear);;
		final Set<String> costKeys = createAnnualCostKeys();
		for (final DiseaseProgression manif : pat.getState()) {
			if (!isRepeatedAnnualCost(costKeys, manif)) {
				final double[] partial = manif.getAnnualizedCostWithinPeriod(pat, initYear, endYear, discountRate);
				for (int i = 0; i < result.length; i++)
					result[i] += partial[i];
			}
		}
		if (pat.isDiagnosed()) {
			final double[] partial = getAnnualizedTreatmentAndFollowUpCosts(pat, initYear, endYear, discountRate);
			for (int i = 0; i < result.length; i++)
				result[i] += partial[i];
		}
		return result;
	}

	/**
	 * Returns the one-time cost that this disease applies when the patient starts the simulation (e.g., the one-time costs of its strategies). By
	 * default, 0. The diagnosis cost is applied when the patient is diagnosed instead (see {@link #getStartingCost(Patient, double, Discount)}).
	 * @param pat A patient
	 * @param time Specific time when the cost is applied (in years)
	 * @param discountRate The discount rate to apply to the cost
	 * @return the one-time cost that this disease applies when the patient starts the simulation
	 */
	public double getStartOfSimulationCost(Patient pat, double time, Discount discountRate) {
		return 0.0;
	}

	/**
	 * Returns the one-time disutility (QALY loss) that this disease applies when the patient starts the simulation (e.g., the one-time utilities of
	 * its strategies). By default, 0.
	 * @param pat A patient
	 * @return the one-time disutility that this disease applies when the patient starts the simulation
	 */
	public double getStartOfSimulationDisutility(Patient pat) {
		return 0.0;
	}

	/**
	 * Returns the diagnosis cost for this disease
	 * @param pat A patient
	 * @param time Specific time when the cost is applied (in years)
	 * @param discountRate The discount rate to apply to the cost
	 * @return the diagnosis cost for this disease
	 */
	@Override
	public double getStartingCost(Patient pat, double time, Discount discountRate) {
		return discountRate.applyPunctualDiscount(getUsedParameterValue(StandardParameter.DISEASE_DIAGNOSIS_COST, pat), time);
	}

	@Override
	public double getTreatmentAndFollowUpCosts(Patient pat, double initYear, double endYear, Discount discountRate) {
		// If common costs are defined, uses them
		final double annualCost = getUsedParameterValue(StandardParameter.TREATMENT_COST, pat) + getUsedParameterValue(StandardParameter.FOLLOW_UP_COST, pat);
		return discountRate.applyDiscount(annualCost, initYear, endYear);
	}

	@Override
	public double[] getAnnualizedTreatmentAndFollowUpCosts(Patient pat, double initYear, double endYear, Discount discountRate) {
		final double annualCost = getUsedParameterValue(StandardParameter.TREATMENT_COST, pat) + getUsedParameterValue(StandardParameter.FOLLOW_UP_COST, pat);
		return discountRate.applyAnnualDiscount(annualCost, initYear, endYear);
	}

	@Override
	public double getAnnualDisutility(Patient pat) {
		return getUsedParameterValue(StandardParameter.ANNUAL_DISUTILITY, pat);
	}

	@Override
	public double getStartingDisutility(Patient pat) {
		return 0.0;
	}
	
	@Override
	public double getUsedParameterValue(ParameterTemplate param, Patient pat) {
		if (StandardParameter.ANNUAL_DISUTILITY.equals(param)) {
			return forceUtilityParameterValue(param, StandardParameter.ANNUAL_UTILITY, pat);
		}
		else if (StandardParameter.ANNUAL_UTILITY.equals(param)) {
			return forceUtilityParameterValue(param, StandardParameter.ANNUAL_DISUTILITY, pat);
		}
		return super.getUsedParameterValue(param, pat);
	}

	/** 
	 * Returns the number of stages used to model this complication
	 * @return the number of stages used to model this complication
	 */
	public int getNManifestations() {
		return progressions.size();
	}
	
	/**
	 * Returns the manifestations used to model this disease
	 * @return An array containing the manifestations used to model this disease 
	 */
	public DiseaseProgression[] getDiseaseProgressions() {
		final DiseaseProgression[] array = new DiseaseProgression[progressions.size()];
		return (DiseaseProgression[]) progressions.values().toArray(array);
	}
	
	/**
	 * Returns a specific disease progression identified by a short description
	 * @param name Short description of the disease progression used as id 
	 * @return a specific disease progression identified by a short description
	 */
	public DiseaseProgression getDiseaseProgression(String name) {
		return progressions.get(name);
	}
	
	/**
	 * Returns the disease progressions that are excluded by the specified disease progression, i.e. can not happen at the same time    
	 * @param progression A disease progression that may exclude others
	 * @return the disease progressions excluded by the specified disease progression
	 */
	public TreeSet<DiseaseProgression> getExcluded(DiseaseProgression progression) {
		return exclusions.get(progression);
	}
	
	@Override
	public String prettyPrint(String linePrefix) {
		final StringBuilder str = new StringBuilder(linePrefix).append("Disease: ").append(name()).append(System.lineSeparator());
		if (!"".equals(getDescription()))
			str.append(linePrefix + "\t").append(getDescription()).append(System.lineSeparator());
		if (developments.size() > 0) {
			str.append(linePrefix).append("DEVELOPMENTS").append(System.lineSeparator());
			for (Development development : developments) {
				str.append(development.prettyPrint(linePrefix + "\t"));
			}
		}
		if (progressions.size() > 0) {
			str.append(linePrefix).append("MANIFESTATIONS").append(System.lineSeparator());
			for (DiseaseProgression manif : progressions.values())
				str.append(manif.prettyPrint(linePrefix + "\t"));
			if (exclusions.size() > 0) {
				str.append(linePrefix).append("EXCLUSIONS").append(System.lineSeparator());				
				for (DiseaseProgression manif : exclusions.keySet()) {
					str.append(linePrefix).append(manif).append(": ");
					for (DiseaseProgression excluded : exclusions.get(manif))
						str.append(excluded).append("\t");
					str.append(System.lineSeparator());
				}
			}
		}
		return str.toString();
	}
}

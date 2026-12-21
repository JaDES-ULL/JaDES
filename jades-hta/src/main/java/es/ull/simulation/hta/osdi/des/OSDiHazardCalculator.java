package es.ull.simulation.hta.osdi.des;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.calculator.HazardBasedTimeToEventCalculator;
import es.ull.simulation.model.TimeUnit;

/**
 * The hazard of a canonical pathway of OSDi in a discrete event simulation model (phase 8.2 of docs/archive/osdi-1.4-transitions-plan.md), which the
 * scheduling by cumulative hazard uses (see {@link es.ull.simulation.hta.progression.Disease#usesCumulativeHazard()}). First, the risk modifiers
 * apply to the value x of the risk, in order, as the magnitude of an effect does: a relative risk or a hazard ratio m multiplies a rate or a time
 * to event's hazard (x * m) and, on a probability, the underlying constant rate (1 - (1 - x)^m); an odds ratio on a probability gives
 * x * m / (1 - x + x * m); a factor gives x * m. Then, the hazard (events per year) depends on how the pathway happens:
 * <ul>
 * <li>a rate (DI_Rate), or a frequency of episodes: x;</li>
 * <li>a probability p over a reference period T (DI_Probability with hasReferencePeriod): -ln(1 - p) / T; without period, it is an annual
 * probability (the conceptual validator warns, W3);</li>
 * <li>a mean time to event T (DI_TimeToEvent, assumed exponential): 1 / T;</li>
 * <li>a lifetime probability p (DI_LifetimeProbability; also a proportion used as a risk, DI_Proportion, W8): a constant hazard in its window,
 * -ln(1 - p) / W, so that the event happens in the window with probability p. W goes from the age of the patient (or the onset age) when the
 * pathway applies for the first time to the end age or the expected age at death, and it is fixed for the patient at that moment.</li>
 * </ul>
 * The hazard only applies between the onset and end ages of the pathway, which are its own or those of its destination, copied by the normalization
 * (A16). A pathway created without ages ({@link Ages#OF_THE_DESTINATION}) uses those of its destination.
 * @author Iván Castilla Rodríguez
 */
public class OSDiHazardCalculator implements HazardBasedTimeToEventCalculator {
	/** How the pathway happens */
	enum Kind {
		RATE, PERIOD_PROBABILITY, TIME_TO_EVENT, LIFETIME_PROBABILITY, INSTANT
	}

	/**
	 * The window of ages of a pathway
	 * @param onset The name of the parameter of its onset age, or null if the pathway does not declare it
	 * @param end The name of the parameter of its end age, or null if the pathway does not declare it
	 */
	public record Ages(String onset, String end) {
		/** The pathway does not declare its ages: those of its destination, if any, are used */
		public static final Ages OF_THE_DESTINATION = new Ages(null, null);
	}

	/**
	 * Creates the hazard of a pathway that happens as soon as it applies (a duration of zero, A7, or a member of an alternative rule, phase
	 * 8.4): an infinite hazard, within the ages of the destination, so it happens when the pathway starts to apply or at the onset age
	 * @param destination The destination of the pathway
	 * @return The hazard of the pathway
	 */
	public static OSDiHazardCalculator instant(DiseaseProgression destination) {
		return instant(destination, Ages.OF_THE_DESTINATION);
	}

	/**
	 * Creates the hazard of a pathway that happens as soon as it applies, within its own window of ages
	 * @param destination The destination of the pathway
	 * @param ages The window of ages of the pathway
	 * @return The hazard of the pathway
	 */
	public static OSDiHazardCalculator instant(DiseaseProgression destination, Ages ages) {
		return new OSDiHazardCalculator(destination.getModel(), destination, null, Kind.INSTANT, null, List.of(), List.of(), ages);
	}

	private final DiseaseProgression destination;
	private final es.ull.simulation.hta.HTAModel model;
	private final String risk;
	private final Kind kind;
	private final String period;
	private final List<String> modifiers;
	private final List<OSDiDataItemType> modifierTypes;
	private final Ages ages;
	/** The hazard of a lifetime probability of each patient, fixed when the pathway applies for the first time */
	private final Map<Patient, Double> lifetimeHazards = new WeakHashMap<>();

	private OSDiHazardCalculator(es.ull.simulation.hta.HTAModel model, DiseaseProgression destination, String risk, Kind kind, String period, List<String> modifiers,
		List<OSDiDataItemType> modifierTypes, Ages ages) {
		this.model = model;
		this.destination = destination;
		this.risk = risk;
		this.kind = kind;
		this.period = period;
		this.modifiers = modifiers;
		this.modifierTypes = modifierTypes;
		this.ages = ages;
	}

	/**
	 * Creates the hazard of a canonical pathway
	 * @param destination The destination of the pathway
	 * @param risk The risk of the pathway (hasTransitionRisk), or its frequency (hasFrequency)
	 * @param frequency True if the risk is the frequency of the episodes of an acute manifestation
	 * @param period The reference period of the risk, if it is a probability with a period
	 * @param modifiers The risk modifiers of the pathway
	 * @param ages The window of ages of the pathway
	 * @return The hazard of the pathway
	 * @throws UnsupportedOSDiFeatureException If the type of the risk or of a modifier is not supported
	 */
	public static OSDiHazardCalculator create(DiseaseProgression destination, ParameterWrapper risk, boolean frequency, ParameterWrapper period, List<ParameterWrapper> modifiers,
		Ages ages) throws UnsupportedOSDiFeatureException {
		return create(destination.getModel(), destination, risk, frequency, period, modifiers, ages);
	}

	/**
	 * Creates the hazard of an infinite instant transition, i.e., one that happens as soon as it applies, without a destination (a triggered death
	 * transition, phase 8.5)
	 * @param model The model
	 * @return The hazard of the transition
	 */
	public static OSDiHazardCalculator instant(es.ull.simulation.hta.HTAModel model) {
		return new OSDiHazardCalculator(model, null, null, Kind.INSTANT, null, List.of(), List.of(), Ages.OF_THE_DESTINATION);
	}

	/**
	 * Creates the hazard of a canonical pathway, which may have no destination (a death transition, phase 8.5)
	 * @param model The model
	 * @param destination The destination of the pathway, or null for a death transition (which only has a window of ages if it declares it)
	 * @param risk The risk of the pathway, or its frequency
	 * @param frequency True if the risk is the frequency of the episodes of an acute manifestation
	 * @param period The reference period of the risk, if it is a probability with a period
	 * @param modifiers The risk modifiers of the pathway
	 * @param ages The window of ages of the pathway
	 * @return The hazard of the pathway
	 * @throws UnsupportedOSDiFeatureException If the type of the risk or of a modifier is not supported
	 */
	public static OSDiHazardCalculator create(es.ull.simulation.hta.HTAModel model, DiseaseProgression destination, ParameterWrapper risk, boolean frequency, ParameterWrapper period,
		List<ParameterWrapper> modifiers, Ages ages) throws UnsupportedOSDiFeatureException {
		final String target = (destination == null) ? "death" : destination.name();
		final OSDiDataItemType type = risk.getDataItemType();
		final Kind kind;
		if (frequency || OSDiDataItemType.DI_RATE.equals(type)) {
			kind = Kind.RATE;
		}
		else if (OSDiDataItemType.DI_PROBABILITY.equals(type)) {
			kind = Kind.PERIOD_PROBABILITY;
		}
		else if (OSDiDataItemType.DI_TIME_TO_EVENT.equals(type)) {
			kind = Kind.TIME_TO_EVENT;
		}
		else if (OSDiDataItemType.DI_LIFETIME_PROBABILITY.equals(type) || OSDiDataItemType.DI_PROPORTION.equals(type)) {
			kind = Kind.LIFETIME_PROBABILITY;
		}
		else {
			throw new UnsupportedOSDiFeatureException("The risk " + risk.getShortName() + " towards " + target + " has a data item type (" + type
				+ ") that discrete event simulation models do not support as a risk.");
		}
		final boolean probability = Kind.PERIOD_PROBABILITY.equals(kind) || Kind.LIFETIME_PROBABILITY.equals(kind);
		final List<String> names = new java.util.ArrayList<>();
		final List<OSDiDataItemType> types = new java.util.ArrayList<>();
		for (ParameterWrapper modifier : modifiers) {
			final OSDiDataItemType modifierType = modifier.getDataItemType();
			final boolean supported = OSDiDataItemType.DI_RELATIVE_RISK.equals(modifierType) || OSDiDataItemType.DI_HAZARD_RATIO.equals(modifierType)
				|| (OSDiDataItemType.DI_FACTOR.equals(modifierType) && !Kind.TIME_TO_EVENT.equals(kind)) || (OSDiDataItemType.DI_ODDS_RATIO.equals(modifierType) && probability);
			if (!supported) {
				throw new UnsupportedOSDiFeatureException("The risk modifier " + modifier.getShortName() + " (" + modifierType + ") of the risk " + risk.getShortName() + " (" + type
					+ ") is not supported in discrete event simulation models.");
			}
			names.add(modifier.getShortName());
			types.add(modifierType);
		}
		return new OSDiHazardCalculator(model, destination, risk.getShortName(), kind, (period == null) ? null : period.getShortName(), names, types, ages);
	}

	@Override
	public TimeUnit getTimeUnit() {
		return TimeUnit.YEAR;
	}

	/**
	 * Not used: the scheduling by cumulative hazard asks for the hazard
	 */
	@Override
	public double getTimeToEvent(Patient pat) {
		final double hazard = getHazard(pat);
		return (hazard > 0.0) ? -Math.log(pat.getRandomNumber("HAZARD_TIME")) / hazard : Double.NaN;
	}

	@Override
	public double getHazard(Patient pat) {
		if (Kind.INSTANT.equals(kind)) {
			return Double.POSITIVE_INFINITY;
		}
		double x = model.getParameterValue(risk, pat);
		double rateFactor = 1.0;
		for (int i = 0; i < modifiers.size(); i++) {
			final double m = model.getParameterValue(modifiers.get(i), pat);
			switch (modifierTypes.get(i)) {
				case DI_ODDS_RATIO -> x = x * m / (1.0 - x + x * m);
				case DI_FACTOR -> x = x * m;
				default -> rateFactor *= m;
			}
		}
		final double base;
		switch (kind) {
			case RATE -> base = x;
			case TIME_TO_EVENT -> base = (x > 0.0) ? 1.0 / x : 0.0;
			case PERIOD_PROBABILITY -> {
				final double t = (period == null) ? 1.0 : model.getParameterValue(period, pat);
				base = (x <= 0.0) ? 0.0 : (x >= 1.0) ? Double.POSITIVE_INFINITY : -Math.log(1.0 - x) / t;
			}
			default -> base = getLifetimeHazard(pat, x);
		}
		return base * rateFactor;
	}

	/**
	 * Returns the constant hazard of a lifetime probability in its window, fixed for the patient the first time it is requested
	 */
	private double getLifetimeHazard(Patient pat, double p) {
		final Double fixed = lifetimeHazards.get(pat);
		if (fixed != null) {
			return fixed;
		}
		final double start = Math.max(pat.getAge(), getOnsetAge(pat));
		final double end = Math.min(pat.getAgeAtDeath(), getEndAge(pat));
		final double hazard = (p <= 0.0 || end <= start) ? 0.0 : (p >= 1.0) ? Double.POSITIVE_INFINITY : -Math.log(1.0 - p) / (end - start);
		lifetimeHazards.put(pat, hazard);
		return hazard;
	}

	@Override
	public double getOnsetAge(Patient pat) {
		if (ages.onset() != null) {
			return model.getParameterValue(ages.onset(), pat);
		}
		return (destination == null) ? Double.NEGATIVE_INFINITY : destination.getUsedParameterValue(StandardParameter.DISEASE_PROGRESSION_ONSET_AGE, pat);
	}

	@Override
	public double getEndAge(Patient pat) {
		if (ages.end() != null) {
			return model.getParameterValue(ages.end(), pat);
		}
		return (destination == null) ? Double.POSITIVE_INFINITY : destination.getUsedParameterValue(StandardParameter.DISEASE_PROGRESSION_END_AGE, pat);
	}
}

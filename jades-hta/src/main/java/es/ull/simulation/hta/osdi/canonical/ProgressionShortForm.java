package es.ull.simulation.hta.osdi.canonical;

/**
 * The short forms of the progression of a disease in OSDi, which the {@link ProgressionNormalizer} expresses in the canonical form: the pathway
 * (phase 5 of docs/archive/osdi-1.4-transitions-plan.md, table 5.1). Most short forms make the common case easy to declare for a user; a program that
 * uses the ontology only needs the canonical form.
 * @author Iván Castilla Rodríguez
 */
public enum ProgressionShortForm {
	/** The risk parameter of an element: a pathway without origin towards it, within its context */
	A1("Risk parameter of an element"),
	/** A pathway with a single parameter (hasParameter) and without hasTransitionRisk, as in OSDi 1.3 */
	A2("Parameter of a pathway as its transition risk"),
	/** The risk modifiers of an element modify the risk of every pathway towards it */
	A3("Risk modifier of an element"),
	/** The pathways of an element take precedence over the pathway of its risk parameter (decision C3) */
	A4("Risk parameter and pathways of the same element"),
	/** Requiring an acute manifestation is being triggered by it (decision C5) */
	A5("Acute manifestation required by a pathway"),
	/** An instant death effect is a death transition triggered by the onset of its element (decision C9) */
	A6("Instant death effect"),
	/** An element without risk is always present in its context: a pathway with a duration of zero that requires no history of the element, so that it happens once, as soon as it applies (decision C4) */
	A7("Element without risk"),
	/** The pathways towards a sub-progression require its parent, and the pathways that end the parent also end the sub-progression */
	A8("Sub-progression"),
	/** E supersedes F: every pathway towards E ends F and, in a one-way pair, every pathway towards F requires the absence of E (decision C7) */
	A9("Supersedes"),
	/** Origin of a pathway: kept as canonical (it requires and ends the origin) */
	A10("Origin of a pathway"),
	/**
	 * The steps of a sequential combination rule: a pathway from each step to the next one, with the risk of the next one (decision C6); the
	 * pathways that enter the sequence require the absence of the other steps (the individual is in at most one step at a time)
	 */
	A11("Steps of a sequential combination rule"),
	/** The duration of a step whose next step has no risk: a deterministic pathway to the next step (decision C6) */
	A12("Duration of a step followed by a step without risk"),
	/** The duration of a step whose next step has a risk, or of the last step: an exit transition from the sequence (decision C6) */
	A13("Duration of a step followed by a step with risk, or of the last step"),
	/** The duration of an element out of a sequence: an exit transition from it when the duration expires */
	A14("Duration of an element"),
	/**
	 * The frequency of an acute manifestation without risk: a pathway towards it with that frequency. For a member of an alternative combination
	 * rule, the first episode is the one of the rule, so the pathway requires its history (the next episodes)
	 */
	A15("Frequency of an acute manifestation"),
	/** The age window of an element applies to every pathway towards it */
	A16("Ages of an element"),
	/** The risk parameter of a member of an alternative combination rule is its proportion within the rule (decision A17) */
	A17("Risk parameter of a member of an alternative combination rule"),
	/** Inverse properties (isSubProgressionOf, hasPrevious, isSupersededByClinicalProgression) */
	A18("Inverse property"),
	/** hasProgressionElement with a combination rule as subject (deprecated) */
	A19("Members of a combination rule declared with hasProgressionElement"),
	/** An initial proportion is declared from the population and from the element (decision A20) */
	A20("Initial proportion declared from only one side"),
	/** An acute manifestation with a risk and a frequency: the first episode according to the risk (requiring no history of it) and the next ones according to the frequency (requiring its history; decision 3b of phase 5) */
	A21("Acute manifestation with a risk and a frequency");

	private final String description;

	private ProgressionShortForm(String description) {
		this.description = description;
	}

	/**
	 * Returns a short description of the short form
	 * @return a short description of the short form
	 */
	public String getDescription() {
		return description;
	}
}

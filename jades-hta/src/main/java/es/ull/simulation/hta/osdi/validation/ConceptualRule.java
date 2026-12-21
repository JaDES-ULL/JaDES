package es.ull.simulation.hta.osdi.validation;

/**
 * The rules of the conceptual validator of OSDi ({@link ConceptualValidator}), as defined in phase 4 of docs/archive/osdi-1.4-transitions-plan.md.
 * Errors (V) are incoherences of the knowledge, which are always rejected, whatever the type of model to generate. Warnings (W) point to
 * knowledge that is probably incomplete or redundant. None of them depends on a type of model. V5 of the plan was removed: since OSDi 1.3.1,
 * isSubProgressionOf is the inverse of hasSubProgression, so the only possible contradiction is a cycle (V3). W2 was replaced by V13 in phase 5:
 * the initial proportions of the members of an alternative combination rule (prevalent cases) may differ from their proportions within the rule
 * (incident cases), so declaring both is not redundant.
 * @author Iván Castilla Rodríguez
 */
public enum ConceptualRule {
	/** The same pair of elements belongs to an alternative and to a coexistent combination rule */
	V1(Severity.ERROR, "The same pair of elements belongs to an alternative and to a coexistent combination rule"),
	/** Two members of an alternative combination rule supersede each other (decision C10) */
	V2(Severity.ERROR, "Two members of an alternative combination rule supersede one another"),
	/** A cycle of sub-progressions (hasSubProgression or isSubProgressionOf) */
	V3(Severity.ERROR, "Cycle of sub-progressions"),
	/** A sequential combination rule is not a sequence: hasNext branches, hasFirst is missing or is not a member, or a one-way supersedes goes against hasNext */
	V4(Severity.ERROR, "Malformed sequential combination rule"),
	/** The same transition is declared twice: as consecutive steps of a sequential rule and as a pathway with origin */
	V6(Severity.ERROR, "Transition declared both by a sequential combination rule and by a pathway with origin"),
	/**
	 * An element or a pathway does not have exactly one base risk, or a risk modifier is not relative or has no base risk. A pathway happens
	 * according to exactly one transition risk, frequency or duration, or to none if it is triggered by an event (isTriggeredBy)
	 */
	V7(Severity.ERROR, "Base risk not uniquely defined, or invalid risk modifier"),
	/**
	 * A pathway requires an element (requires, hasOrigin or isTriggeredBy) and also its absence (requiresAbsenceOf); or it requires the history of
	 * an element (requiresHistoryOf, or its presence) and also no history of it (requiresNoHistoryOf)
	 */
	V8(Severity.ERROR, "Pathway with contradictory conditions on the same element"),
	/** A cycle of precedences between pathways (overridesPathway) */
	V9(Severity.ERROR, "Cycle of precedences between pathways"),
	/** A pathway has several triggering events: isTriggeredBy and the acute manifestations it requires (requiring one is a short form of being triggered by it) */
	V10(Severity.ERROR, "Pathway with several triggering events"),
	/** The members of an alternative combination rule do not share their context: the same parents (hasSubProgression), or none (the disease) */
	V11(Severity.ERROR, "Members of an alternative combination rule in different contexts"),
	/**
	 * The proportions within an alternative combination rule do not define how the individuals are distributed: a proportion within group of an
	 * element that is not a member of exactly one alternative rule; a member with two proportions (hasProportionWithinGroup and a risk parameter,
	 * its short form); several members without proportion; or a member without proportion in a rule with a null progression
	 */
	V12(Severity.ERROR, "Proportions of an alternative combination rule that do not define a distribution"),
	/**
	 * The initial proportions of the members of an alternative combination rule do not define how the individuals already in the context at
	 * the start are distributed: some members declare them, and several do not, or one does not in a rule with a null progression
	 */
	V13(Severity.ERROR, "Initial proportions of an alternative combination rule that do not define a distribution"),
	/**
	 * An initial proportion does not relate a single element with a single population: the parameter is the initial proportion of several
	 * elements, or of none; it is declared only from the element, and the model has several populations; or an element has two initial
	 * proportions in the same population
	 */
	V14(Severity.ERROR, "Initial proportion not related to a single element and a single population"),
	/**
	 * An element and a pathway towards it declare the same age (hasOnsetAge or hasEndAge): the age window of an element applies to every pathway
	 * towards it, so the effective window would be ambiguous
	 */
	V15(Severity.ERROR, "Age window declared both by an element and by a pathway towards it"),
	/**
	 * A development has a temporal component (OSDi-A22): a risk with a time reference (only DI_Proportion, DI_LifetimeProbability and
	 * DI_Probability without reference period are accepted); an onset or end age, a duration or a frequency; a pathway towards it with origin,
	 * triggered, with a temporal property, or that depends on an element that is not a development; it is ended or superseded by another
	 * element, or supersedes one; or it is a step of a sequential combination rule
	 */
	V16(Severity.ERROR, "Development with a temporal component"),
	/**
	 * An element declares pathways or risk parameters, but all of them belong only to other models of the ontology (includedByModel): the model
	 * would read it as an element without risk, which is always present in its context (decision C4)
	 */
	V17(Severity.ERROR, "Element whose pathways and risks belong only to other models"),
	/** The effect of an intervention may be counted twice: a pathway requires it, and it also has an effect on the risk of the same element */
	W1(Severity.WARNING, "Effect of an intervention possibly counted twice"),
	/** A risk does not declare its time reference (decision C8) */
	W3(Severity.WARNING, "Risk without time reference"),
	/** An element cannot appear in any context (decision C4) */
	W4(Severity.WARNING, "Unreachable element"),
	/** A pathway without conditions always applies, so the risk parameter of its element never applies (decision C3) */
	W5(Severity.WARNING, "Pathway without conditions hides the risk parameter of its element"),
	/** An element with a life expectancy reduction or an increased mortality rate also has a death transition from it (decision C9) */
	W6(Severity.WARNING, "Mortality possibly counted twice"),
	/** hasProgressionElement with a progression combination rule as subject, deprecated since OSDi 1.3.1 */
	W7(Severity.WARNING, "Members of a combination rule declared with hasProgressionElement"),
	/**
	 * A proportion (DI_Proportion) is the risk of a pathway, or of an element that is not a member of an alternative combination rule: it is
	 * probably a distribution among alternatives expressed as risks (decision A17)
	 */
	W8(Severity.WARNING, "Proportion used as a risk outside an alternative combination rule"),
	/**
	 * E supersedes F in a single direction, and both have an initial proportion: the initial proportions are independent within their context
	 * (decision A20), so some individuals would start with both
	 */
	W9(Severity.WARNING, "Initial proportions of elements that exclude each other"),
	/** An initial proportion is not a point prevalence (DI_Prevalence); DI_Proportion is accepted for compatibility */
	W10(Severity.WARNING, "Initial proportion that is not a prevalence");

	/** The severity of a rule */
	public enum Severity {
		/** An incoherence of the knowledge: always rejected */
		ERROR,
		/** Knowledge that is probably incomplete or redundant: reported */
		WARNING
	}

	private final Severity severity;
	private final String description;

	private ConceptualRule(Severity severity, String description) {
		this.severity = severity;
		this.description = description;
	}

	/**
	 * Returns the severity of the rule
	 * @return the severity of the rule
	 */
	public Severity getSeverity() {
		return severity;
	}

	/**
	 * Returns a short description of the rule
	 * @return a short description of the rule
	 */
	public String getDescription() {
		return description;
	}
}

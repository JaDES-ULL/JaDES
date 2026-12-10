package es.ull.simulation.hta.osdi.adequacy;

/**
 * The features of the knowledge of a model of OSDi that determine which types of model can represent it (phase 6 of
 * docs/archive/osdi-1.4-transitions-plan.md). They are detected on the canonical form of the progression by the {@link FeatureExtractor}, so they do
 * not depend on the short forms the user chose, nor on the type of model requested.
 * @author Iván Castilla Rodríguez
 */
public enum KnowledgeFeature {
	/** An alternative combination rule with several outcomes, or an initial proportion */
	F1("Initial heterogeneity (alternatives, initial proportions)"),
	/** Two pathways that are not triggered compete for the same individual */
	F2("Competing risks"),
	/** A pathway with origin towards an element */
	F3("Chained transitions (with origin)"),
	/** A chronic element that may end and appear again */
	F4("Backward transitions or cycles"),
	/** An acute manifestation that may have several episodes */
	F5("Recurrent acute events"),
	/** A pathway that depends on the history of an element other than its destination */
	F6("Dependence on history"),
	/** A pathway restricted to an age window */
	F7("Risks that depend on age"),
	/** A pathway that depends on the time spent in its origin */
	F8("Dependence on the time spent in a state"),
	/** A pathway whose risk depends on an attribute of the individual */
	F9("Continuous individual attributes"),
	/** A death transition, with absolute mortality */
	F10("Death as a transition");

	private final String description;

	private KnowledgeFeature(String description) {
		this.description = description;
	}

	/**
	 * Returns a short description of the feature
	 * @return a short description of the feature
	 */
	public String getDescription() {
		return description;
	}
}

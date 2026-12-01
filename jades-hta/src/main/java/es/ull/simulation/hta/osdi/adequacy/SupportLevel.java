package es.ull.simulation.hta.osdi.adequacy;

/**
 * How a type of model represents a feature of the knowledge ({@link KnowledgeFeature})
 * @author Iván Castilla Rodríguez
 */
public enum SupportLevel {
	/** The type of model represents the feature as it is */
	SUPPORTED,
	/** The type of model represents the feature with an assumption, which changes the results */
	APPROXIMATED,
	/** The type of model cannot represent the feature */
	UNSUPPORTED
}

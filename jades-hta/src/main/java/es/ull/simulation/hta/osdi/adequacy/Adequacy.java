package es.ull.simulation.hta.osdi.adequacy;

/**
 * Whether a type of model can represent the knowledge of a model
 * @author Iván Castilla Rodríguez
 */
public enum Adequacy {
	/** The type of model represents every feature of the knowledge as it is */
	ADEQUATE,
	/** The type of model represents every feature of the knowledge, but approximates some of them */
	ADEQUATE_WITH_APPROXIMATIONS,
	/** The type of model cannot represent some feature of the knowledge */
	NOT_ADEQUATE
}

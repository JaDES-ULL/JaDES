package es.ull.simulation.hta.osdi.adequacy;

/**
 * How a type of model represents a feature of the knowledge
 * @param level The level of support
 * @param assumption How the type of model represents the feature (the assumption, if it is approximated), or why it cannot; may be empty
 * @author Iván Castilla Rodríguez
 */
public record FeatureSupport(SupportLevel level, String assumption) {

	/**
	 * The feature is supported as it is
	 * @return a full support
	 */
	public static FeatureSupport supported() {
		return new FeatureSupport(SupportLevel.SUPPORTED, "");
	}

	/**
	 * The feature is supported as it is, in a specific way
	 * @param how How the type of model represents the feature
	 * @return a full support
	 */
	public static FeatureSupport supported(String how) {
		return new FeatureSupport(SupportLevel.SUPPORTED, how);
	}

	/**
	 * The feature is approximated
	 * @param assumption The assumption of the approximation
	 * @return an approximation
	 */
	public static FeatureSupport approximated(String assumption) {
		return new FeatureSupport(SupportLevel.APPROXIMATED, assumption);
	}

	/**
	 * The feature is not supported
	 * @return no support
	 */
	public static FeatureSupport unsupported() {
		return new FeatureSupport(SupportLevel.UNSUPPORTED, "");
	}

	@Override
	public String toString() {
		return assumption.isEmpty() ? level.toString() : level + " (" + assumption + ")";
	}
}

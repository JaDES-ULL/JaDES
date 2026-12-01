package es.ull.simulation.hta.osdi.adequacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The verdict of the adequacy of a type of model for the knowledge of a model
 * @param profile The profile of the type of model
 * @param adequacy The verdict
 * @param approximated The occurrences of the features that the type of model approximates
 * @param unsupported The occurrences of the features that the type of model cannot represent
 * @author Iván Castilla Rodríguez
 */
public record ProfileAssessment(GeneratorProfile profile, Adequacy adequacy, List<FeatureOccurrence> approximated, List<FeatureOccurrence> unsupported) {

	public ProfileAssessment {
		approximated = List.copyOf(approximated);
		unsupported = List.copyOf(unsupported);
	}

	/**
	 * Assesses a type of model for the features of the knowledge of a model
	 * @param profile The profile of the type of model
	 * @param features The features of the knowledge
	 * @return the verdict
	 */
	static ProfileAssessment assess(GeneratorProfile profile, FeatureReport features) {
		final List<FeatureOccurrence> approximated = new ArrayList<>();
		final List<FeatureOccurrence> unsupported = new ArrayList<>();
		for (FeatureOccurrence occurrence : features.getOccurrences()) {
			switch (profile.getSupport(occurrence.feature()).level()) {
				case APPROXIMATED -> approximated.add(occurrence);
				case UNSUPPORTED -> unsupported.add(occurrence);
				case SUPPORTED -> { }
			}
		}
		final Adequacy adequacy = !unsupported.isEmpty() ? Adequacy.NOT_ADEQUATE
			: !approximated.isEmpty() ? Adequacy.ADEQUATE_WITH_APPROXIMATIONS : Adequacy.ADEQUATE;
		return new ProfileAssessment(profile, adequacy, approximated, unsupported);
	}

	/**
	 * Returns the features that the type of model approximates
	 * @return the features that the type of model approximates
	 */
	public Set<KnowledgeFeature> getApproximatedFeatures() {
		final Set<KnowledgeFeature> result = new TreeSet<>();
		approximated.forEach(o -> result.add(o.feature()));
		return result;
	}

	/**
	 * Returns the features that the type of model cannot represent
	 * @return the features that the type of model cannot represent
	 */
	public Set<KnowledgeFeature> getUnsupportedFeatures() {
		final Set<KnowledgeFeature> result = new TreeSet<>();
		unsupported.forEach(o -> result.add(o.feature()));
		return result;
	}

	@Override
	public String toString() {
		final StringBuilder str = new StringBuilder(profile.getName());
		if (!profile.isGeneratorAvailable()) {
			str.append(" (informative: there is no generator yet)");
		}
		str.append(": ").append(adequacy);
		for (KnowledgeFeature feature : getUnsupportedFeatures()) {
			str.append(System.lineSeparator()).append("  - not supported: ").append(feature).append(" (").append(feature.getDescription()).append(")");
			unsupported.stream().filter(o -> o.feature() == feature).forEach(o -> str.append(System.lineSeparator()).append("      ").append(o.message()));
		}
		for (KnowledgeFeature feature : getApproximatedFeatures()) {
			str.append(System.lineSeparator()).append("  - approximated: ").append(feature).append(" (").append(feature.getDescription()).append("), assuming ")
				.append(profile.getSupport(feature).assumption());
			approximated.stream().filter(o -> o.feature() == feature).forEach(o -> str.append(System.lineSeparator()).append("      ").append(o.message()));
		}
		return str.toString();
	}
}

package es.ull.simulation.hta.osdi.adequacy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.semanticweb.owlapi.model.IRI;

/**
 * The adequacy of each type of model for the knowledge of a model, made by the {@link AdequacyAnalyzer}. It is meant to be shown with each
 * generated model, and it lets the user choose the type of model after the analysis.
 * @author Iván Castilla Rodríguez
 */
public final class AdequacyReport {
	private final FeatureReport features;
	private final Map<GeneratorProfile, ProfileAssessment> assessments;

	AdequacyReport(FeatureReport features, List<GeneratorProfile> profiles) {
		this.features = features;
		final Map<GeneratorProfile, ProfileAssessment> map = new LinkedHashMap<>();
		for (GeneratorProfile profile : profiles) {
			map.put(profile, ProfileAssessment.assess(profile, features));
		}
		this.assessments = Collections.unmodifiableMap(map);
	}

	/**
	 * Returns the model whose knowledge was analyzed
	 * @return the model whose knowledge was analyzed
	 */
	public IRI getModelIRI() {
		return features.getModelIRI();
	}

	/**
	 * Returns the features of the knowledge, with their evidence
	 * @return the features of the knowledge
	 */
	public FeatureReport getFeatures() {
		return features;
	}

	/**
	 * Returns the verdict for a type of model
	 * @param profile The profile of the type of model
	 * @return the verdict for the type of model
	 */
	public ProfileAssessment get(GeneratorProfile profile) {
		final ProfileAssessment assessment = assessments.get(profile);
		if (assessment == null) {
			throw new IllegalArgumentException("The type of model " + profile + " was not analyzed");
		}
		return assessment;
	}

	/**
	 * Returns the verdicts of all the types of model analyzed, in the order of the analysis
	 * @return the verdicts of all the types of model analyzed
	 */
	public List<ProfileAssessment> getAssessments() {
		return List.copyOf(assessments.values());
	}

	/**
	 * Returns the types of model that can represent the knowledge (with approximations or without them), in the order of the analysis
	 * @return the types of model that can represent the knowledge
	 */
	public List<GeneratorProfile> getAdequateProfiles() {
		return assessments.values().stream().filter(a -> a.adequacy() != Adequacy.NOT_ADEQUATE).map(a -> a.profile()).toList();
	}

	@Override
	public String toString() {
		final StringBuilder str = new StringBuilder("Adequacy of the types of model for the knowledge of ").append(getModelIRI().getShortForm());
		for (ProfileAssessment assessment : assessments.values()) {
			str.append(System.lineSeparator()).append(assessment);
		}
		return str.toString();
	}
}

package es.ull.simulation.hta.osdi.adequacy;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.IRI;

/**
 * The features of the knowledge of a model, found by the {@link FeatureExtractor}, with their evidence
 * @author Iván Castilla Rodríguez
 */
public final class FeatureReport {
	/** The model whose knowledge was analyzed */
	private final IRI modelIRI;
	/** The occurrences of the features, in the order in which they were found */
	private final List<FeatureOccurrence> occurrences = new ArrayList<>();

	/**
	 * Creates an empty report for a model
	 * @param modelIRI The model whose knowledge is analyzed
	 */
	FeatureReport(IRI modelIRI) {
		this.modelIRI = modelIRI;
	}

	/**
	 * Adds an occurrence of a feature
	 * @param occurrence The occurrence
	 */
	void add(FeatureOccurrence occurrence) {
		occurrences.add(occurrence);
	}

	/**
	 * Returns the model whose knowledge was analyzed
	 * @return the model whose knowledge was analyzed
	 */
	public IRI getModelIRI() {
		return modelIRI;
	}

	/**
	 * Returns the features present in the knowledge
	 * @return the features present in the knowledge
	 */
	public Set<KnowledgeFeature> getFeatures() {
		final Set<KnowledgeFeature> features = EnumSet.noneOf(KnowledgeFeature.class);
		occurrences.forEach(o -> features.add(o.feature()));
		return features;
	}

	/**
	 * Returns true if a feature is present in the knowledge
	 * @param feature The feature
	 * @return true if the feature is present in the knowledge
	 */
	public boolean has(KnowledgeFeature feature) {
		return occurrences.stream().anyMatch(o -> o.feature() == feature);
	}

	/**
	 * Returns all the occurrences of the features
	 * @return all the occurrences of the features
	 */
	public List<FeatureOccurrence> getOccurrences() {
		return List.copyOf(occurrences);
	}

	/**
	 * Returns the occurrences of a feature
	 * @param feature The feature
	 * @return the occurrences of the feature
	 */
	public List<FeatureOccurrence> getOccurrences(KnowledgeFeature feature) {
		return occurrences.stream().filter(o -> o.feature() == feature).toList();
	}

	@Override
	public String toString() {
		if (occurrences.isEmpty()) {
			return "No features of the knowledge of the model " + modelIRI.getShortForm();
		}
		return occurrences.stream().map(o -> o.toString()).collect(Collectors.joining(System.lineSeparator()));
	}
}

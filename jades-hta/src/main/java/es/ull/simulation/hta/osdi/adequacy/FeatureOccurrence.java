package es.ull.simulation.hta.osdi.adequacy;

import java.util.List;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.IRI;

/**
 * An occurrence of a feature in the knowledge of a model: the evidence of why the feature is present
 * @param feature The feature
 * @param message Why the feature is present
 * @param individuals The individuals that cause the feature (pathways, elements, combination rules or parameters of the canonical form)
 * @author Iván Castilla Rodríguez
 */
public record FeatureOccurrence(KnowledgeFeature feature, String message, List<IRI> individuals) {

	public FeatureOccurrence {
		individuals = List.copyOf(individuals);
	}

	@Override
	public String toString() {
		return feature + " (" + feature.getDescription() + "): " + message + " ["
			+ individuals.stream().map(i -> i.getShortForm()).collect(Collectors.joining(", ")) + "]";
	}
}

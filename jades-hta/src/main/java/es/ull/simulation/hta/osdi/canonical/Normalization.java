package es.ull.simulation.hta.osdi.canonical;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;

/**
 * The result of normalizing a model to the canonical form ({@link ProgressionNormalizer}): what was added to the ontology, and where it comes
 * from. The generators use it to refer, in their messages, to what the user declared instead of to the derived individuals.
 * @author Iván Castilla Rodríguez
 */
public final class Normalization {
	/**
	 * An individual created by the normalization
	 * @param individual The new individual
	 * @param clazz Its class
	 * @param form The short form it expresses
	 * @param source The individual that the user declared
	 */
	public record DerivedIndividual(IRI individual, OSDiClass clazz, ProgressionShortForm form, IRI source) {}

	/**
	 * A triple added by the normalization
	 * @param subject The subject
	 * @param property The object property
	 * @param object The object
	 * @param form The short form it expresses
	 * @param source The individual that the user declared
	 */
	public record DerivedTriple(IRI subject, OSDiObjectProperty property, IRI object, ProgressionShortForm form, IRI source) {}

	private final IRI modelIRI;
	private final Map<IRI, DerivedIndividual> individuals = new LinkedHashMap<>();
	private final List<DerivedTriple> triples = new ArrayList<>();

	Normalization(IRI modelIRI) {
		this.modelIRI = modelIRI;
	}

	void add(DerivedIndividual individual) {
		individuals.put(individual.individual(), individual);
	}

	void add(DerivedTriple triple) {
		triples.add(triple);
	}

	/**
	 * Returns the model that was normalized
	 * @return the model that was normalized
	 */
	public IRI getModelIRI() {
		return modelIRI;
	}

	/**
	 * Returns the individuals created by the normalization, in order of creation
	 * @return the individuals created by the normalization
	 */
	public List<DerivedIndividual> getDerivedIndividuals() {
		return List.copyOf(individuals.values());
	}

	/**
	 * Returns the triples added by the normalization, in order of addition
	 * @return the triples added by the normalization
	 */
	public List<DerivedTriple> getDerivedTriples() {
		return Collections.unmodifiableList(triples);
	}

	/**
	 * Returns the individual that the user declared, from which a derived individual comes
	 * @param individual An individual
	 * @return the individual that the user declared, or an empty optional if the individual was not created by the normalization
	 */
	public Optional<IRI> sourceOf(IRI individual) {
		return Optional.ofNullable(individuals.get(individual)).map(DerivedIndividual::source);
	}

	/**
	 * Returns true if the normalization did not change the ontology, i.e., the model was already in canonical form
	 * @return true if the normalization did not change the ontology
	 */
	public boolean isEmpty() {
		return individuals.isEmpty() && triples.isEmpty();
	}

	@Override
	public String toString() {
		final StringBuilder str = new StringBuilder("Normalization of " + modelIRI.getShortForm() + ": " + individuals.size() + " individuals and " + triples.size() + " triples");
		for (DerivedIndividual individual : individuals.values()) {
			str.append(System.lineSeparator()).append("  ").append(individual.form()).append(" ").append(individual.individual().getShortForm())
				.append(" (").append(individual.clazz().getShortName()).append(") from ").append(individual.source().getShortForm());
		}
		for (DerivedTriple triple : triples) {
			str.append(System.lineSeparator()).append("  ").append(triple.form()).append(" ").append(triple.subject().getShortForm()).append(" ")
				.append(triple.property().getShortName()).append(" ").append(triple.object().getShortForm()).append(" from ").append(triple.source().getShortForm());
		}
		return str.toString();
	}
}

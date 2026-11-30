package es.ull.simulation.hta.osdi.validation;

import java.util.List;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.IRI;

/**
 * A finding of the conceptual validator: the rule that it breaks, an explanation of the specific case and the individuals involved.
 * @param rule The rule
 * @param message An explanation of the specific case, with the names of the individuals and how to fix it
 * @param individuals The IRIs of the individuals involved
 * @author Iván Castilla Rodríguez
 */
public record Diagnostic(ConceptualRule rule, String message, List<IRI> individuals) {

	/**
	 * Creates a diagnostic
	 * @param rule The rule
	 * @param message An explanation of the specific case
	 * @param individuals The IRIs of the individuals involved
	 */
	public Diagnostic {
		individuals = List.copyOf(individuals);
	}

	@Override
	public String toString() {
		return rule.getSeverity() + " " + rule + " " + message + " [" + individuals.stream().map(iri -> iri.getShortForm()).collect(Collectors.joining(", ")) + "]";
	}
}

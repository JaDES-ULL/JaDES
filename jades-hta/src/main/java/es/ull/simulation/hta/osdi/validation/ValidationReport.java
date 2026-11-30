package es.ull.simulation.hta.osdi.validation;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;

/**
 * The result of validating the knowledge of a model with the {@link ConceptualValidator}. It neither throws exceptions nor logs anything by
 * itself: the caller decides what to do with the diagnostics (e.g., {@link #throwIfErrors()} before generating a model).
 * @author Iván Castilla Rodríguez
 */
public final class ValidationReport {
	/** The model whose knowledge was validated */
	private final IRI modelIRI;
	/** The diagnostics, in the order in which they were found */
	private final List<Diagnostic> diagnostics = new ArrayList<>();

	/**
	 * Creates an empty report for a model
	 * @param modelIRI The model whose knowledge is validated
	 */
	ValidationReport(IRI modelIRI) {
		this.modelIRI = modelIRI;
	}

	/**
	 * Adds a diagnostic to the report
	 * @param diagnostic The diagnostic
	 */
	void add(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
	}

	/**
	 * Returns the model whose knowledge was validated
	 * @return the model whose knowledge was validated
	 */
	public IRI getModelIRI() {
		return modelIRI;
	}

	/**
	 * Returns all the diagnostics
	 * @return all the diagnostics
	 */
	public List<Diagnostic> getDiagnostics() {
		return List.copyOf(diagnostics);
	}

	/**
	 * Returns the diagnostics of a rule
	 * @param rule The rule
	 * @return the diagnostics of the rule
	 */
	public List<Diagnostic> getDiagnostics(ConceptualRule rule) {
		return diagnostics.stream().filter(d -> d.rule() == rule).toList();
	}

	/**
	 * Returns the rules that the knowledge breaks
	 * @return the rules that the knowledge breaks
	 */
	public Set<ConceptualRule> getRules() {
		final Set<ConceptualRule> rules = EnumSet.noneOf(ConceptualRule.class);
		diagnostics.forEach(d -> rules.add(d.rule()));
		return rules;
	}

	/**
	 * Returns the diagnostics that are errors (incoherences of the knowledge)
	 * @return the diagnostics that are errors
	 */
	public List<Diagnostic> errors() {
		return diagnostics.stream().filter(d -> d.rule().getSeverity() == ConceptualRule.Severity.ERROR).toList();
	}

	/**
	 * Returns the diagnostics that are warnings
	 * @return the diagnostics that are warnings
	 */
	public List<Diagnostic> warnings() {
		return diagnostics.stream().filter(d -> d.rule().getSeverity() == ConceptualRule.Severity.WARNING).toList();
	}

	/**
	 * Returns true if the knowledge has some incoherence
	 * @return true if the knowledge has some incoherence
	 */
	public boolean hasErrors() {
		return !errors().isEmpty();
	}

	/**
	 * Throws an exception with all the errors of the report, if there is any
	 * @throws MalformedOSDiModelException If the knowledge has some incoherence
	 */
	public void throwIfErrors() throws MalformedOSDiModelException {
		if (hasErrors()) {
			throw new MalformedOSDiModelException("The knowledge of the model " + modelIRI.getShortForm() + " is incoherent:" + System.lineSeparator()
				+ errors().stream().map(d -> d.toString()).collect(Collectors.joining(System.lineSeparator())));
		}
	}

	@Override
	public String toString() {
		if (diagnostics.isEmpty()) {
			return "No conceptual diagnostics for the model " + modelIRI.getShortForm();
		}
		return diagnostics.stream().map(d -> d.toString()).collect(Collectors.joining(System.lineSeparator()));
	}
}

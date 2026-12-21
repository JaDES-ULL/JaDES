package es.ull.simulation.hta.osdi.ontology;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;

/**
 * The knowledge of an ontology as a model sees it (ADR-024). The models of an ontology may share individuals (e.g., a manifestation with a risk
 * for each published study), so a relation of a shared individual may have values that only belong to other models. The values that belong to
 * a model are the ones that it includes (includesModelItem, or its inverse includedByModel, which {@link OSDiWrapper} makes consistent when it
 * loads the ontology). Every reader of the relations among the items of a model must use this class (or the wrappers of {@link ModelWrapper})
 * instead of {@link OSDiWrapper#getValues(IRI, OSDiObjectProperty)}, which returns the values of all the models.
 * <ul>
 * <li>A value included only in other models is ignored.</li>
 * <li>A value that no model includes is kept: some individuals are common knowledge (e.g., Constant_Duration0, the attributes), and an item that
 * nobody includes by mistake must still be detected.</li>
 * <li>A triple that the normalization derived for other models is ignored, unless it was also derived for this one.</li>
 * </ul>
 * @author Iván Castilla Rodríguez
 */
public final class ModelKnowledge {
	private final OSDiWrapper wrap;
	private final IRI modelIRI;

	/**
	 * Creates the view of an ontology from a model
	 * @param wrap The wrapper of the ontology
	 * @param modelIRI The individual of the model
	 */
	public ModelKnowledge(OSDiWrapper wrap, IRI modelIRI) {
		this.wrap = Objects.requireNonNull(wrap);
		this.modelIRI = Objects.requireNonNull(modelIRI);
	}

	/**
	 * Returns the wrapper of the whole ontology
	 * @return the wrapper of the whole ontology
	 */
	public OSDiWrapper getOSDiWrapper() {
		return wrap;
	}

	/**
	 * Returns the individual of the model
	 * @return the individual of the model
	 */
	public IRI getModelIRI() {
		return modelIRI;
	}

	/**
	 * Returns the values of an object property of an individual that this model sees
	 * @param individual The individual
	 * @param property The object property
	 * @return The values, in a new set that can be modified; empty if there are none
	 */
	public Set<IRI> getValues(IRI individual, OSDiObjectProperty property) {
		final Set<IRI> result = new HashSet<>();
		for (IRI value : wrap.getValues(individual, property)) {
			if (!belongsOnlyToOtherModels(value) && !wrap.isDerivedOnlyForOtherModels(modelIRI, individual, property, value)) {
				result.add(value);
			}
		}
		return result;
	}

	/**
	 * Returns the values of an object property of an individual that are declared in the ontology but belong only to other models. The triples
	 * derived by the normalization are not declared, so they do not count
	 * @param individual The individual
	 * @param property The object property
	 * @return The values that this model does not see, in a new set; empty if there are none
	 */
	public Set<IRI> getValuesOfOtherModels(IRI individual, OSDiObjectProperty property) {
		final Set<IRI> result = new HashSet<>();
		for (IRI value : wrap.getValues(individual, property)) {
			if (belongsOnlyToOtherModels(value) && !wrap.isDerived(individual, property, value)) {
				result.add(value);
			}
		}
		return result;
	}

	/**
	 * Returns the individuals that have a value for an object property, both seen by this model (e.g., the parents of a sub-progression)
	 * @param property The object property
	 * @param value The value
	 * @return The subjects, in a new set; empty if there are none
	 */
	public Set<IRI> getSubjects(OSDiObjectProperty property, IRI value) {
		final Set<IRI> result = new HashSet<>();
		for (IRI subject : wrap.getSubjectsForObjectProperty(property)) {
			if (!belongsOnlyToOtherModels(subject) && getValues(subject, property).contains(value)) {
				result.add(subject);
			}
		}
		return result;
	}

	/** True if some models include an individual, but not this one */
	private boolean belongsOnlyToOtherModels(IRI individual) {
		final Set<IRI> models = wrap.getValues(individual, OSDiObjectProperty.INCLUDED_BY_MODEL);
		return !models.isEmpty() && !models.contains(modelIRI);
	}

	@Override
	public String toString() {
		return "Knowledge of " + modelIRI.getShortForm();
	}
}

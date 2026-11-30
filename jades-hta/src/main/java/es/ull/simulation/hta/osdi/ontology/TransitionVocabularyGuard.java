package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

/**
 * Rejects the models that use the vocabulary of transitions of OSDi 1.4 (phase 3 of docs/plan_OSDi_1.4_transiciones.md) in a generator that
 * does not read it yet. Ignoring that vocabulary would silently change the meaning of the knowledge, so the generators reject it explicitly
 * until they support it (phases 7 and 8 of the plan, which remove the corresponding checks).
 * @author Iván Castilla Rodríguez
 */
public final class TransitionVocabularyGuard {
	/** Properties of pathways and clinical progression elements that the generators do not read yet */
	private static final OSDiObjectProperty[] PROPERTIES = { OSDiObjectProperty.HAS_ORIGIN, OSDiObjectProperty.HAS_TRANSITION_RISK,
		OSDiObjectProperty.REQUIRES_HISTORY_OF, OSDiObjectProperty.HAS_RISK_MODIFIER, OSDiObjectProperty.HAS_DEATH_TRANSITION,
		OSDiObjectProperty.HAS_REFERENCE_PERIOD };

	private TransitionVocabularyGuard() {
	}

	/**
	 * Throws an exception if the model uses the vocabulary of transitions of OSDi 1.4
	 * @param modelWrapper The model
	 * @param generator The name of the generator, in plural (e.g., "decision trees"), for the message
	 * @throws UnsupportedOSDiFeatureException If the model uses the vocabulary of transitions of OSDi 1.4
	 */
	public static void rejectIfUsed(ModelWrapper modelWrapper, String generator) throws UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
		final Set<IRI> items = new TreeSet<>(modelWrapper.getModelItemIRIs());
		// Pathways are not always included in the model: they are reached from the elements whose risk they characterize
		for (IRI item : modelWrapper.getModelItemIRIs()) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				items.addAll(wrap.getValues(item, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION));
			}
		}
		final List<String> uses = new ArrayList<>();
		for (IRI item : items) {
			for (OSDiObjectProperty property : PROPERTIES) {
				if (!wrap.getValues(item, property).isEmpty()) {
					uses.add(property.getShortName() + " (" + item.getShortForm() + ")");
				}
			}
			if (wrap.isInstanceOf(item, OSDiClass.DEATH_TRANSITION)) {
				uses.add(OSDiClass.DEATH_TRANSITION.getShortName() + " (" + item.getShortForm() + ")");
			}
			if (wrap.isInstanceOf(item, OSDiClass.PATHWAY) && !wrap.getValues(item, OSDiObjectProperty.HAS_FREQUENCY).isEmpty()) {
				uses.add(OSDiObjectProperty.HAS_FREQUENCY.getShortName() + " of a pathway (" + item.getShortForm() + ")");
			}
			for (IRI type : wrap.getValues(item, OSDiObjectProperty.HAS_DATA_ITEM_TYPE)) {
				final OSDiDataItemType dataItemType = OSDiDataItemType.fromIndividualIRI(type);
				if (OSDiDataItemType.DI_LIFETIME_PROBABILITY.equals(dataItemType) || OSDiDataItemType.DI_RATE.equals(dataItemType)) {
					uses.add(dataItemType.getShortName() + " (" + item.getShortForm() + ")");
				}
			}
		}
		if (!uses.isEmpty()) {
			throw new UnsupportedOSDiFeatureException("The model " + modelWrapper.getIndividualIRI().getShortForm() + " uses vocabulary of OSDi 1.4 that " + generator
				+ " do not support yet: " + String.join(", ", uses) + ".");
		}
	}
}

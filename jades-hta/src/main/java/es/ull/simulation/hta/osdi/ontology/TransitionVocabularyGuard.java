package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer;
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
		OSDiObjectProperty.HAS_REFERENCE_PERIOD, OSDiObjectProperty.IS_TRIGGERED_BY, OSDiObjectProperty.REQUIRES_ABSENCE_OF, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF,
		OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION, OSDiObjectProperty.OVERRIDES_PATHWAY };
	/** Properties that the generators already read for other subjects, but not for pathways */
	private static final OSDiObjectProperty[] PATHWAY_PROPERTIES = { OSDiObjectProperty.HAS_FREQUENCY, OSDiObjectProperty.HAS_DURATION,
		OSDiObjectProperty.HAS_ONSET_AGE, OSDiObjectProperty.HAS_END_AGE };

	private TransitionVocabularyGuard() {
	}

	/**
	 * Throws an exception if the model uses the vocabulary of transitions of OSDi 1.4
	 * @param modelWrapper The model
	 * @param generator The name of the generator, in plural (e.g., "decision trees"), for the message
	 * @throws UnsupportedOSDiFeatureException If the model uses the vocabulary of transitions of OSDi 1.4
	 */
	public static void rejectIfUsed(ModelWrapper modelWrapper, String generator) throws UnsupportedOSDiFeatureException {
		rejectIfUsed(modelWrapper, generator, Set.of());
	}

	/**
	 * Throws an exception if the model uses the vocabulary of transitions of OSDi 1.4 that a generator does not read yet
	 * @param modelWrapper The model
	 * @param generator The name of the generator, in plural (e.g., "decision trees"), for the message
	 * @param supported The properties that the generator already reads
	 * @throws UnsupportedOSDiFeatureException If the model uses the vocabulary of transitions of OSDi 1.4 that the generator does not read yet
	 */
	public static void rejectIfUsed(ModelWrapper modelWrapper, String generator, Set<OSDiObjectProperty> supported) throws UnsupportedOSDiFeatureException {
		rejectIfUsed(modelWrapper, generator, supported, false);
	}

	/**
	 * Throws an exception if the model uses the vocabulary of transitions of OSDi 1.4 that a generator does not read yet
	 * @param modelWrapper The model
	 * @param generator The name of the generator, in plural (e.g., "decision trees"), for the message
	 * @param supported The properties that the generator already reads
	 * @param timeReferencesSupported True if the generator already reads the new data item types of risks (DI_LifetimeProbability and DI_Rate)
	 * @throws UnsupportedOSDiFeatureException If the model uses the vocabulary of transitions of OSDi 1.4 that the generator does not read yet
	 */
	public static void rejectIfUsed(ModelWrapper modelWrapper, String generator, Set<OSDiObjectProperty> supported, boolean timeReferencesSupported) throws UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
		final Set<IRI> items = new TreeSet<>(modelWrapper.getModelItemIRIs());
		// Pathways are not always included in the model: they are reached from the elements whose risk they characterize
		for (IRI item : modelWrapper.getModelItemIRIs()) {
			if (wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT)) {
				items.addAll(wrap.getValues(item, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION));
			}
		}
		// The triples and individuals derived by the normalization of the model (or of another model of the ontology) were not declared by the user
		items.removeIf(item -> ProgressionNormalizer.isDerived(wrap, item));
		final List<String> uses = new ArrayList<>();
		for (IRI item : items) {
			for (OSDiObjectProperty property : PROPERTIES) {
				if (supported.contains(property)) {
					continue;
				}
				if (wrap.getValues(item, property).stream().anyMatch(value -> !ProgressionNormalizer.isDerived(wrap, item, property, value))) {
					uses.add(property.getShortName() + " (" + item.getShortForm() + ")");
				}
			}
			for (OSDiClass clazz : new OSDiClass[] { OSDiClass.DEATH_TRANSITION, OSDiClass.EXIT_TRANSITION }) {
				// A generator that reads hasDeathTransition reads death transitions; one that reads hasDuration, exit transitions
				if (OSDiClass.DEATH_TRANSITION.equals(clazz) && supported.contains(OSDiObjectProperty.HAS_DEATH_TRANSITION)) {
					continue;
				}
				if (OSDiClass.EXIT_TRANSITION.equals(clazz) && supported.contains(OSDiObjectProperty.HAS_DURATION)) {
					continue;
				}
				if (wrap.isInstanceOf(item, clazz)) {
					uses.add(clazz.getShortName() + " (" + item.getShortForm() + ")");
				}
			}
			if (wrap.isInstanceOf(item, OSDiClass.PATHWAY)) {
				for (OSDiObjectProperty property : PATHWAY_PROPERTIES) {
					if (supported.contains(property)) {
						continue;
					}
					if (wrap.getValues(item, property).stream().anyMatch(value -> !ProgressionNormalizer.isDerived(wrap, item, property, value))) {
						uses.add(property.getShortName() + " of a pathway (" + item.getShortForm() + ")");
					}
				}
			}
			// The proportion of a member of an alternative combination rule (until 1.4, its risk parameter)
			if (!supported.contains(OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP) && wrap.isInstanceOf(item, OSDiClass.CLINICAL_PROGRESSION_ELEMENT) && wrap.getValues(item, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP).stream()
				.anyMatch(value -> !ProgressionNormalizer.isDerived(wrap, item, OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP, value))) {
				uses.add(OSDiObjectProperty.HAS_PROPORTION_WITHIN_GROUP.getShortName() + " of a clinical progression element (" + item.getShortForm() + ")");
			}
			for (IRI type : wrap.getValues(item, OSDiObjectProperty.HAS_DATA_ITEM_TYPE)) {
				final OSDiDataItemType dataItemType = OSDiDataItemType.fromIndividualIRI(type);
				if (!timeReferencesSupported && (OSDiDataItemType.DI_LIFETIME_PROBABILITY.equals(dataItemType) || OSDiDataItemType.DI_RATE.equals(dataItemType))) {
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

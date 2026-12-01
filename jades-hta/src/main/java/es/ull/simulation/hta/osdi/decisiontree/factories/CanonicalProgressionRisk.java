package es.ull.simulation.hta.osdi.decisiontree.factories;

import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * How a clinical progression element appears in a decision tree, read from the canonical pathways towards it (phase 7 of
 * docs/plan_OSDi_1.4_transiciones.md): the model must be normalized first (see {@link es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer}).
 * The members of an alternative combination rule are not read here: they have no pathways, and they appear according to their proportion within
 * the rule (hasProportionWithinGroup).
 * <p>
 * The pathways that the tree reads are those without origin whose only conditions are the parents of the element (A8) and, for the element
 * itself, the lack of history of it (the first appearance) or its history (the next episodes of an acute manifestation):
 * </p>
 * <ul>
 * <li>A pathway with a duration of zero: the element is always present in its context (A7).</li>
 * <li>A pathway with a risk: the risk is the probability that the element appears in the life of the leaf (A1).</li>
 * <li>A pathway with a frequency: the episodes of an acute manifestation (A15, or the next episodes in A21).</li>
 * </ul>
 * @param element The clinical progression element
 * @param always True if the element is always present in its context
 * @param risk The parameter of the risk of the element, if any
 * @param frequency The parameter of the frequency of the episodes of the element, if any
 * @param recurrence True if the episodes with the frequency are the next ones, after a first episode (their pathway requires the history of
 * the element): the first episode happens according to the risk of the element, or when it is chosen in an alternative combination rule
 * @author Iván Castilla Rodríguez
 */
record CanonicalProgressionRisk(IRI element, boolean always, Optional<IRI> risk, Optional<IRI> frequency, boolean recurrence) {

	/**
	 * Reads the canonical pathways towards an element
	 * @param wrap The wrapper of the ontology, already normalized
	 * @param element The element
	 * @return How the element appears in the tree
	 * @throws UnsupportedOSDiFeatureException If a pathway towards the element is not supported in decision trees yet
	 */
	static CanonicalProgressionRisk of(OSDiWrapper wrap, IRI element) throws UnsupportedOSDiFeatureException {
		final IRI zero = wrap.toIRI(ProgressionNormalizer.DURATION_ZERO);
		final Set<IRI> parents = new TreeSet<>();
		for (IRI candidate : wrap.getSubjectsForObjectProperty(OSDiObjectProperty.HAS_SUB_PROGRESSION)) {
			if (wrap.getValues(candidate, OSDiObjectProperty.HAS_SUB_PROGRESSION).contains(element)) {
				parents.add(candidate);
			}
		}
		boolean always = false;
		IRI risk = null;
		IRI frequency = null;
		boolean recurrence = false;
		for (IRI pathway : wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION)) {
			if (!wrap.isInstanceOf(pathway, OSDiClass.PATHWAY)) {
				continue;
			}
			final Set<IRI> requires = wrap.getValues(pathway, OSDiObjectProperty.REQUIRES);
			final Set<IRI> noHistory = wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF);
			final Set<IRI> history = wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF);
			final boolean onlyOwnConditions = parents.containsAll(requires) && Set.of(element).containsAll(noHistory) && Set.of(element).containsAll(history)
				&& wrap.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN).isEmpty() && wrap.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty()
				&& wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF).isEmpty() && wrap.getValues(pathway, OSDiObjectProperty.ENDS_CLINICAL_PROGRESSION).isEmpty()
				&& wrap.getValues(pathway, OSDiObjectProperty.OVERRIDES_PATHWAY).isEmpty() && wrap.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER).isEmpty();
			final Set<IRI> durations = wrap.getValues(pathway, OSDiObjectProperty.HAS_DURATION);
			final Set<IRI> risks = wrap.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final Set<IRI> frequencies = wrap.getValues(pathway, OSDiObjectProperty.HAS_FREQUENCY);
			if (onlyOwnConditions && history.isEmpty() && durations.equals(Set.of(zero)) && risks.isEmpty() && frequencies.isEmpty() && !always) {
				always = true;
			}
			else if (onlyOwnConditions && history.isEmpty() && durations.isEmpty() && risks.size() == 1 && frequencies.isEmpty() && risk == null) {
				risk = risks.iterator().next();
			}
			else if (onlyOwnConditions && noHistory.isEmpty() && durations.isEmpty() && risks.isEmpty() && frequencies.size() == 1 && frequency == null) {
				frequency = frequencies.iterator().next();
				recurrence = history.contains(element);
			}
			else {
				throw new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " towards " + element.getShortForm()
					+ " is not supported in decision trees yet: they only read the risk, the frequency or the permanent presence of an element in its context.");
			}
		}
		if (always && (risk != null || frequency != null)) {
			throw new UnsupportedOSDiFeatureException("The element " + element.getShortForm() + " is always present in its context and has other pathways, which is not supported in decision trees yet.");
		}
		return new CanonicalProgressionRisk(element, always, Optional.ofNullable(risk), Optional.ofNullable(frequency), recurrence);
	}
}

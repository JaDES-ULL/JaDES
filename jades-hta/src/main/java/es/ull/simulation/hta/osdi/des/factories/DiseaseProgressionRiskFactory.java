/**
 * 
 */
package es.ull.simulation.hta.osdi.des.factories;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.semanticweb.owlapi.model.IRI;
import org.slf4j.Logger;

import es.ull.simulation.hta.osdi.des.CanonicalPathwayCondition;
import es.ull.simulation.hta.osdi.des.OSDiDESModel;
import es.ull.simulation.hta.osdi.des.OSDiDiseaseProgression;
import es.ull.simulation.hta.osdi.des.OSDiHazardCalculator;
import es.ull.simulation.hta.osdi.des.OSDiManifestationPathway;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

/**
 * Creates the pathways of a discrete event simulation model from the canonical pathways of OSDi (phase 8.1 of docs/plan_OSDi_1.4_transiciones.md):
 * the model has been normalized (see {@link es.ull.simulation.hta.osdi.canonical.ProgressionNormalizer}), so every way of reaching a progression is
 * a pathway towards it, with its conditions (see {@link CanonicalPathwayCondition}) and its risk (hasTransitionRisk, with its modifiers).
 * <p>
 * The pathways that the DES does not read yet are ignored with a warning, as the DES did before with the knowledge it did not read: those with
 * origin, a duration or a triggering event (phases 8.3 to 8.5). The hazard of each pathway is computed by {@link OSDiHazardCalculator} (phase 8.2). The elements they end (endsClinicalProgression) are still handled by
 * the exclusions of the disease (supersedesClinicalProgression) until phase 8.3.
 * </p>
 * @author Iván Castilla Rodríguez
 * @author David Prieto González
 */
public interface DiseaseProgressionRiskFactory extends DESModelComponentFactory {
	static final Logger log = org.slf4j.LoggerFactory.getLogger(DiseaseProgressionRiskFactory.class);

	/**
	 * Creates the pathways of the discrete event simulation model towards a progression, one per canonical pathway towards it
	 * @param model The model
	 * @param progression The progression
	 * @return The pathways towards the progression
	 * @throws MalformedOSDiModelException If a pathway is malformed
	 * @throws UnsupportedOSDiFeatureException If a pathway requires a development, which the DES does not simulate yet
	 */
	public static ArrayList<DiseaseProgressionPathway> getPathwayInstances(OSDiDESModel model, OSDiDiseaseProgression progression) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiWrapper wrap = model.getOwlWrapper();
		final Disease disease = progression.getDisease();
		final IRI element = progression.getProgressionWrapper().getIndividualIRI();
		final Map<IRI, OSDiManifestationPathway> created = new TreeMap<>();
		final Map<IRI, CanonicalPathwayCondition> conditions = new TreeMap<>();
		for (IRI pathway : new TreeSet<>(wrap.getValues(element, OSDiObjectProperty.HAS_RISK_CHARACTERIZATION))) {
			if (!wrap.isInstanceOf(pathway, OSDiClass.PATHWAY)) {
				continue;
			}
			final Set<IRI> risks = wrap.getValues(pathway, OSDiObjectProperty.HAS_TRANSITION_RISK);
			final Set<IRI> frequencies = wrap.getValues(pathway, OSDiObjectProperty.HAS_FREQUENCY);
			final String unread = !wrap.getValues(pathway, OSDiObjectProperty.HAS_ORIGIN).isEmpty() ? "an origin"
				: !wrap.getValues(pathway, OSDiObjectProperty.HAS_DURATION).isEmpty() ? "a duration"
				: !wrap.getValues(pathway, OSDiObjectProperty.IS_TRIGGERED_BY).isEmpty() ? "a triggering event"
				: (risks.size() + frequencies.size() != 1) ? "no single risk or frequency" : null;
			if (unread != null) {
				log.warn("The pathway " + pathway.getShortForm() + " towards " + progression.name() + " has " + unread + ", which the DES does not read yet: it is ignored.");
				continue;
			}
			final Set<DiseaseProgression> presences = new TreeSet<>();
			final Set<String> interventions = new TreeSet<>();
			for (IRI required : wrap.getValues(pathway, OSDiObjectProperty.REQUIRES)) {
				if (wrap.isInstanceOf(required, OSDiClass.INTERVENTION)) {
					interventions.add(required.getShortForm());
				}
				else if (!wrap.isInstanceOf(required, OSDiClass.DISEASE)) {
					presences.add(getProgression(wrap, disease, required, pathway));
				}
			}
			final Set<DiseaseProgression> histories = getProgressions(wrap, disease, wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_HISTORY_OF), pathway);
			final Set<DiseaseProgression> absences = getProgressions(wrap, disease, wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_ABSENCE_OF), pathway);
			final Set<DiseaseProgression> noHistories = getProgressions(wrap, disease, wrap.getValues(pathway, OSDiObjectProperty.REQUIRES_NO_HISTORY_OF), pathway);
			// The risk (or the frequency of the episodes), its reference period and its modifiers (phase 8.2)
			final boolean frequency = risks.isEmpty();
			final ParameterWrapper risk = getParameter(model, (frequency ? frequencies : risks).iterator().next(), pathway);
			final ArrayList<ParameterWrapper> riskWrappers = new ArrayList<>();
			riskWrappers.add(risk);
			final Set<IRI> periods = wrap.getValues(risk.getIndividualIRI(), OSDiObjectProperty.HAS_REFERENCE_PERIOD);
			final ParameterWrapper period = periods.isEmpty() ? null : getParameter(model, periods.iterator().next(), pathway);
			if (period != null) {
				riskWrappers.add(period);
			}
			final ArrayList<ParameterWrapper> modifiers = new ArrayList<>();
			for (IRI modifier : new TreeSet<>(wrap.getValues(pathway, OSDiObjectProperty.HAS_RISK_MODIFIER))) {
				modifiers.add(getParameter(model, modifier, pathway));
			}
			riskWrappers.addAll(modifiers);
			final TimeToEventCalculator tte = OSDiHazardCalculator.create(progression, risk, frequency, period, modifiers);
			final CanonicalPathwayCondition condition = new CanonicalPathwayCondition(model, presences, histories, absences, noHistories, interventions);
			created.put(pathway, new OSDiManifestationPathway(model, pathway.getShortForm(), "Pathway " + pathway.getShortForm() + " towards " + progression.name(),
				progression, tte, condition, riskWrappers));
			conditions.put(pathway, condition);
		}
		// The pathways overridden by an applicable pathway do not apply (decision C3)
		for (Map.Entry<IRI, OSDiManifestationPathway> entry : created.entrySet()) {
			for (IRI overridden : wrap.getValues(entry.getKey(), OSDiObjectProperty.OVERRIDES_PATHWAY)) {
				if (conditions.containsKey(overridden)) {
					conditions.get(overridden).addOverrider(entry.getValue());
				}
			}
		}
		return new ArrayList<>(created.values());
	}

	/**
	 * Returns the progression of the model that corresponds to an element of a condition of a pathway
	 * @throws UnsupportedOSDiFeatureException If the element is a development, which the DES does not simulate yet, or it is not a progression of the disease
	 */
	private static DiseaseProgression getProgression(OSDiWrapper wrap, Disease disease, IRI element, IRI pathway) throws UnsupportedOSDiFeatureException {
		final DiseaseProgression progression = disease.getDiseaseProgression(element.getShortForm());
		if (progression == null) {
			throw new UnsupportedOSDiFeatureException("The pathway " + pathway.getShortForm() + " depends on " + element.getShortForm()
				+ (wrap.isInstanceOf(element, OSDiClass.DEVELOPMENT) ? ", a development, which discrete event simulation models do not simulate yet." : ", which is not a progression of the disease."));
		}
		return progression;
	}

	private static Set<DiseaseProgression> getProgressions(OSDiWrapper wrap, Disease disease, Set<IRI> elements, IRI pathway) throws UnsupportedOSDiFeatureException {
		final Set<DiseaseProgression> result = new TreeSet<>();
		for (IRI element : elements) {
			result.add(getProgression(wrap, disease, element, pathway));
		}
		return result;
	}

	private static ParameterWrapper getParameter(OSDiDESModel model, IRI parameter, IRI pathway) throws MalformedOSDiModelException {
		try {
			final IModelItemWrapper item = model.getModelWrapper().getModelItem(parameter).orElse(null);
			if (!(item instanceof ParameterWrapper param)) {
				throw new MalformedOSDiModelException("The parameter " + parameter.getShortForm() + " of the pathway " + pathway.getShortForm() + " is not a parameter of the model.");
			}
			param.initialize();
			return param;
		} catch (UnsupportedOSDiFeatureException e) {
			throw new MalformedOSDiModelException("The parameter " + parameter.getShortForm() + " of the pathway " + pathway.getShortForm() + " cannot be read: " + e.getMessage());
		}
	}

	/**
	 * Creates a proper name for the second-order parameter that represents the probability associated to this pathway. To ensure unique name, and as a rule of thumb, 
	 * if the name of the pathway instance already includes the name of the destination manifestation, uses the name of the pathway instance. Otherwise, suffixes the 
	 * name of the destination manifestation to the name of the pathway instance. In any case, includes a prefix to indicate that the parameter is a probability. 
	 * @param manifestation The destination manifestation for this pathway
	 * @param pathwayName The name of the pathway instance in the ontology
	 * @return a proper name for the second-order parameter that represents the probability associated to this pathway
	 */
	public static String getProbString(DiseaseProgression manifestation, String pathwayName) {
		if (pathwayName.contains(manifestation.name())) {
			return pathwayName; 
		}
		else {
			return pathwayName + "_" + manifestation.name(); 			
		}
	}

	/**
	 * Creates a proper description for the second-order parameter that represents the probability associated to this pathway.  
	 * @param manifestation The destination manifestation for this pathway
	 * @param pathwayName The name of the pathway instance in the ontology
	 * @return a proper description for the second-order parameter that represents the probability associated to this pathway
	 */
	public static String getDescriptionString(DiseaseProgression manifestation, String pathwayName) {
		return "Probability of developing " + manifestation + " due to " + pathwayName; 
	}
}

package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWithEffectWrapper;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.params.Parameter;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.modifiers.OperationParameterModifier;
import es.ull.simulation.hta.progression.Disease;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * The general effects on parameters that depend on the state of the patient (P-20): those caused by the disease or by a progression that is
 * in the state of the patient (a chronic manifestation, a stage or a development). Each one is a conditional modifier of the parameters it
 * affects ({@link es.ull.simulation.hta.HTAModel#addConditionalParameterModifier}), which applies while the patient has the disease or
 * presents the progression, as the effects of the progressions on the mortality. An effect with several causes applies while any of them
 * holds, once: an intervention among its causes applies to the patients of its arm. The conditional modifiers are combined with those of
 * the intervention of the patient in the order of their operations (replace, multiply, subtract).
 * <p>
 * Divergence with decision trees: a tree applies the effects of the elements of a path to the whole path, including the payoffs before the
 * onset of the element, whereas the DES applies them from the onset.
 * <p>
 * Ignored, with a warning: the general effects of acute manifestations (not in the state of the patient) and the causes that are not the
 * disease, a progression or an intervention (e.g., pathways, populations, resource usage items or strategy outcomes).
 */
public final class DESStateEffects {
	private static final OSDiLogger log = OSDiLogger.getLogger(DESStateEffects.class);
	/** The general effects with a cause in the state of the patient */
	private final Set<EffectWrapper> effects;

	private DESStateEffects(Set<EffectWrapper> effects) {
		this.effects = effects;
	}

	/**
	 * Returns true if an effect is a general effect caused by the disease or by a progression that is in the state of the patient
	 * @param effect An effect
	 * @return true if an effect is a general effect caused by the disease or by a progression that is in the state of the patient
	 */
	public static boolean hasStateCause(EffectWrapper effect) {
		return EffectType.GENERAL_EFFECT.equals(effect.getEffectType()) && effect.getCauses().stream().anyMatch(DESStateEffects::isStateCause);
	}

	private static boolean isStateCause(IModelItemWrapper cause) {
		if (cause instanceof DiseaseWrapper) {
			return true;
		}
		return cause instanceof ClinicalProgressionWrapper
			&& !ClinicalProgressionType.ACUTE_MANIFESTATION.equals(((ClinicalProgressionWrapper) cause).getClinicalProgressionType());
	}

	/**
	 * Collects the general effects of the disease and of its progressions that depend on the state of the patient, and checks that at most
	 * one effect may replace the value of each parameter for a patient: among those effects and the general effects of any of the
	 * interventions. The check is conservative: two effects that replace the same parameter are rejected even if they never apply at the
	 * same time (e.g., the effects of two alternative manifestations).
	 * @param diseaseWrapper The disease of the model
	 * @param interventions The interventions of the model
	 * @return The general effects that depend on the state of the patient
	 * @throws MalformedOSDiModelException If more than one effect may replace the value of the same parameter for a patient
	 * @throws UnsupportedOSDiFeatureException If the effects cannot be read
	 */
	public static DESStateEffects collect(DiseaseWrapper diseaseWrapper, Collection<InterventionWrapper> interventions) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final List<IModelItemWithEffectWrapper> items = new ArrayList<>();
		items.add(diseaseWrapper);
		items.addAll(diseaseWrapper.getDevelopments());
		items.addAll(diseaseWrapper.getStages());
		items.addAll(diseaseWrapper.getManifestations());
		final Set<EffectWrapper> effects = new TreeSet<>();
		for (IModelItemWithEffectWrapper item : items) {
			for (EffectWrapper effect : item.getEffects()) {
				if (!EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
					continue;
				}
				if (hasStateCause(effect)) {
					effects.add(effect);
				}
				else if (item instanceof ClinicalProgressionWrapper) {
					log.warn("The acute manifestation " + ((ClinicalProgressionWrapper) item).getShortName() + " defines the effect " + effect.getShortName()
						+ ", which is ignored: an acute manifestation is not in the state of the patient.");
				}
			}
		}
		for (EffectWrapper effect : effects) {
			for (IModelItemWrapper cause : effect.getCauses()) {
				if (!isStateCause(cause) && !(cause instanceof InterventionWrapper)) {
					log.warn("The effect " + effect.getShortName() + " is also an effect of " + cause.getShortName() + ", which is ignored as a cause: only the disease, "
						+ "its chronic manifestations, stages and developments, and the interventions are causes of the effects on parameters in discrete event simulation models.");
				}
			}
		}
		checkReplacements(effects, interventions);
		return new DESStateEffects(effects);
	}

	private static void checkReplacements(Set<EffectWrapper> effects, Collection<InterventionWrapper> interventions) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final Set<IModelItemWrapper> modifiedItems = new TreeSet<>();
		for (EffectWrapper effect : effects) {
			modifiedItems.addAll(effect.getModifiedItems());
		}
		final List<Set<EffectWrapper>> combinations = new ArrayList<>();
		for (InterventionWrapper intervention : interventions) {
			final Set<EffectWrapper> combination = new TreeSet<>(effects);
			for (EffectWrapper effect : intervention.getEffects()) {
				if (EffectType.GENERAL_EFFECT.equals(effect.getEffectType())) {
					combination.add(effect);
				}
			}
			combinations.add(combination);
		}
		if (combinations.isEmpty()) {
			combinations.add(effects);
		}
		for (IModelItemWrapper item : modifiedItems) {
			for (Set<EffectWrapper> combination : combinations) {
				EffectWrapper.sortForParameter(item, combination);
			}
		}
	}

	/**
	 * Returns the general effects that depend on the state of the patient
	 * @return the general effects that depend on the state of the patient
	 */
	public Set<EffectWrapper> getEffects() {
		return effects;
	}

	/**
	 * Creates the parameters of the magnitudes of the effects and registers their conditional modifiers in the model. Must be invoked once the
	 * disease, its progressions and the interventions of the model exist.
	 * @param model The model
	 */
	public void register(OSDiDESModel model) {
		for (EffectWrapper effect : effects) {
			final Parameter param = ParameterFactory.getParameterInstance(model, effect.getEffectMagnitude(), ParameterGroup.MODIFIER);
			model.addParameter(param);
			final Predicate<Patient> condition = getCondition(model, effect);
			for (IModelItemWrapper modifiedItem : effect.getModifiedItems()) {
				final OperationParameterModifier modifier = new OperationParameterModifier(effect.getOperation(modifiedItem), model, param.name(), condition);
				model.addConditionalParameterModifier(modifiedItem.getShortName(), modifier,
					effect.modifiesProbability(modifiedItem) ? modifiedItem.getShortName() + " according to the state of the patient" : null);
			}
		}
	}

	/**
	 * Returns the condition of an effect: any of its causes holds for the patient
	 */
	/**
	 * Registers the effects of the outcomes and adverse events of the strategies on parameters, as conditional modifiers that apply while one of
	 * their causes is active (P-21, see {@link OSDiPatientProcess#isActive(Set)})
	 * @param model The model, whose parameters are being created
	 * @param courseEffects The effects of the outcomes and adverse events, with the outcomes and adverse events that cause each of them
	 */
	public static void registerCourseEffects(OSDiDESModel model, Map<EffectWrapper, Set<IRI>> courseEffects) {
		for (Map.Entry<EffectWrapper, Set<IRI>> entry : courseEffects.entrySet()) {
			final EffectWrapper effect = entry.getKey();
			final Set<IRI> outcomes = entry.getValue();
			final Parameter param = ParameterFactory.getParameterInstance(model, effect.getEffectMagnitude(), ParameterGroup.MODIFIER);
			model.addParameter(param);
			final Predicate<Patient> condition = pat -> OSDiPatientProcess.isActive(pat, outcomes);
			for (IModelItemWrapper modifiedItem : effect.getModifiedItems()) {
				final OperationParameterModifier modifier = new OperationParameterModifier(effect.getOperation(modifiedItem), model, param.name(), condition);
				model.addConditionalParameterModifier(modifiedItem.getShortName(), modifier,
					effect.modifiesProbability(modifiedItem) ? modifiedItem.getShortName() + " after " + outcomes.stream().map(IRI::getShortForm).toList() : null);
			}
		}
	}

	/**
	 * Registers the effects of the explicit outcomes of the detection strategies of newborn screening models on parameters (P-22), as conditional
	 * modifiers that apply for life to the patients whose chain of detection strategies goes through one of their outcomes, as in the branch of the
	 * outcome of a decision tree
	 * @param model The model, whose parameters are being created
	 * @param outcomeEffects The effects of the explicit outcomes of the detection strategies, with the outcomes that cause them
	 */
	public static void registerDetectionOutcomeEffects(OSDiDESModel model, Map<EffectWrapper, Set<IRI>> outcomeEffects) {
		for (Map.Entry<EffectWrapper, Set<IRI>> entry : outcomeEffects.entrySet()) {
			final EffectWrapper effect = entry.getKey();
			final Set<IRI> outcomes = entry.getValue();
			final Parameter param = ParameterFactory.getParameterInstance(model, effect.getEffectMagnitude(), ParameterGroup.MODIFIER);
			model.addParameter(param);
			final Predicate<Patient> condition = pat -> DESDetection.goesThrough(pat, outcomes);
			for (IModelItemWrapper modifiedItem : effect.getModifiedItems()) {
				final OperationParameterModifier modifier = new OperationParameterModifier(effect.getOperation(modifiedItem), model, param.name(), condition);
				model.addConditionalParameterModifier(modifiedItem.getShortName(), modifier,
					effect.modifiesProbability(modifiedItem) ? modifiedItem.getShortName() + " after " + outcomes.stream().map(IRI::getShortForm).toList() : null);
			}
		}
	}

	/**
	 * Registers the effects of the strategies themselves on parameters (P-40, OSDi-D16), as conditional modifiers that apply while the strategy
	 * applies to the patient: in its arm, while the patient presents its health condition and, if the condition is latent in a newborn screening
	 * model (the disease or a development), once the patient is diagnosed
	 * @param model The model, whose parameters are being created
	 * @param strategyEffects The effects of the strategies, with their causes
	 */
	public static void registerStrategyEffects(OSDiDESModel model, Map<EffectWrapper, Set<DESStrategyPayoffs.StrategyEffectCause>> strategyEffects) {
		for (Map.Entry<EffectWrapper, Set<DESStrategyPayoffs.StrategyEffectCause>> entry : strategyEffects.entrySet()) {
			final EffectWrapper effect = entry.getKey();
			Predicate<Patient> condition = pat -> false;
			for (DESStrategyPayoffs.StrategyEffectCause cause : entry.getValue()) {
				condition = condition.or(getCondition(model, cause));
			}
			final Parameter param = ParameterFactory.getParameterInstance(model, effect.getEffectMagnitude(), ParameterGroup.MODIFIER);
			model.addParameter(param);
			for (IModelItemWrapper modifiedItem : effect.getModifiedItems()) {
				final OperationParameterModifier modifier = new OperationParameterModifier(effect.getOperation(modifiedItem), model, param.name(), condition);
				model.addConditionalParameterModifier(modifiedItem.getShortName(), modifier,
					effect.modifiesProbability(modifiedItem) ? modifiedItem.getShortName() + " while its strategies apply" : null);
			}
		}
	}

	/**
	 * Returns the condition of a cause of an effect of a strategy: the patient is in the arm, presents the health condition and, if it is latent, is
	 * diagnosed
	 */
	private static Predicate<Patient> getCondition(OSDiDESModel model, DESStrategyPayoffs.StrategyEffectCause cause) {
		final Intervention arm = cause.arm();
		final String name = cause.healthCondition().getShortForm();
		final Disease disease = model.getDisease(name);
		if (disease != null) {
			return pat -> arm.equals(pat.getIntervention()) && disease.equals(pat.getDisease()) && (!model.getDetection().isActive() || pat.isDiagnosed());
		}
		final DiseaseProgression progression = model.getDiseaseProgression(name);
		if (progression == null) {
			return pat -> false;
		}
		final boolean latent = (progression instanceof OSDiDiseaseProgression osdiProgression) && osdiProgression.isLatent();
		return pat -> arm.equals(pat.getIntervention()) && pat.getState().contains(progression) && (!latent || pat.isDiagnosed());
	}

	private static Predicate<Patient> getCondition(OSDiDESModel model, EffectWrapper effect) {
		Predicate<Patient> condition = pat -> false;
		for (IModelItemWrapper cause : effect.getCauses()) {
			if (cause instanceof DiseaseWrapper) {
				final Disease disease = model.getDisease(cause.getShortName());
				if (disease != null) {
					condition = condition.or(pat -> disease.equals(pat.getDisease()));
				}
			}
			else if (isStateCause(cause)) {
				final DiseaseProgression progression = model.getDiseaseProgression(cause.getShortName());
				if (progression != null) {
					condition = condition.or(pat -> pat.getState().contains(progression));
				}
			}
			else if (cause instanceof InterventionWrapper) {
				final Intervention intervention = model.getIntervention(cause.getShortName());
				if (intervention != null) {
					// The effects of a screening intervention only apply to its true positives (P-22)
					condition = condition.or(pat -> intervention.equals(pat.getIntervention()) && ((OSDiIntervention) intervention).appliesEffectsTo(pat));
				}
			}
		}
		return condition;
	}
}

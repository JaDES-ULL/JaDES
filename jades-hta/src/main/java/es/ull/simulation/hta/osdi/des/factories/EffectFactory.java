package es.ull.simulation.hta.osdi.des.factories;

import java.util.Set;

import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.des.DESStateEffects;
import es.ull.simulation.hta.osdi.des.OSDiDESModel;
import es.ull.simulation.hta.osdi.des.OSDiIntervention;
import es.ull.simulation.hta.osdi.ontology.AttributeWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectWrapper;
import es.ull.simulation.hta.osdi.ontology.EffectType;
import es.ull.simulation.hta.osdi.ontology.IModelItemWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.params.Parameter;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.modifiers.CompositeParameterModifier;
import es.ull.simulation.hta.params.modifiers.OperationParameterModifier;
import es.ull.simulation.hta.params.modifiers.ParameterModifier;

public interface EffectFactory extends DESModelComponentFactory {
	/**
	 * Creates the parameter that represents the magnitude of an effect, and registers in the model a modifier for each item affected by
	 * the effect. The modifier applies the operation defined by {@link EffectWrapper#getOperation(IModelItemWrapper)} (see decision D3
	 * in docs/archive/osdi-1.3-design.md). When several effects of the same intervention modify the same item, their modifiers are combined into a
	 * {@link CompositeParameterModifier}, which applies them in the order: replace, multiply, subtract. If the item is a probability, the
	 * composite modifier warns about the first modified value out of [0, 1], which is not truncated.
	 * Only the interventions among the causes are processed here: a general effect caused by the disease or by a progression in the state of
	 * the patient is a conditional modifier, which already includes its interventions among its conditions (see {@link DESStateEffects}).
	 * @param model The model to which the parameter modifier will be added.
	 * @param effectWrapper The wrapper containing parameter modifier details.
	 * @param type The type of the parameter (e.g., COST, UTILITY, etc.).
	 * @return A Parameter instance corresponding to the provided wrapper.
	 */
    public static Parameter getParameterModifierInstance(OSDiDESModel model, EffectWrapper effectWrapper, ParameterGroup type) {
		final Parameter param = ParameterFactory.getParameterInstance(model, effectWrapper.getEffectMagnitude(), type);
        final Set<IModelItemWrapper> modifiedItems = effectWrapper.getModifiedItems();
        final Set<IModelItemWrapper> causes = effectWrapper.getCauses();
		if (DESStateEffects.hasStateCause(effectWrapper)) {
			return param;
		}
		final Set<IModelItemWrapper> interventionCauses = causes.stream().filter(c -> c instanceof InterventionWrapper).collect(java.util.stream.Collectors.toSet());
		for (IModelItemWrapper modifiedParam : modifiedItems) {
			// The effects on the mortality (instant death, reduction of the life expectancy, increased mortality rate) do not modify the value of
			// an attribute (Attribute_LifeExpectancy exists only if the population declares its life expectancy): they modify the background
			// mortality of the patients of the intervention (see OSDiIntervention)
			if (modifiedParam instanceof AttributeWrapper && !EffectType.GENERAL_EFFECT.equals(effectWrapper.getEffectType())) {
				continue;
			}
			for (IModelItemWrapper interventionCause : interventionCauses) {
				final Intervention intervention = model.getIntervention(interventionCause.getShortName());
				// The effects of a screening intervention only apply to its true positives (P-22)
				final OperationParameterModifier mod = (intervention instanceof OSDiIntervention osdiIntervention)
					? new OperationParameterModifier(effectWrapper.getOperation(modifiedParam), model, param.name(), osdiIntervention::appliesEffectsTo)
					: new OperationParameterModifier(effectWrapper.getOperation(modifiedParam), model, param.name());
				final ParameterModifier previous = model.getParameterModifier(modifiedParam.getShortName(), intervention);
				if (previous instanceof CompositeParameterModifier) {
					((CompositeParameterModifier) previous).add(mod);
				}
				else {
					final CompositeParameterModifier composite = effectWrapper.modifiesProbability(modifiedParam)
						? new CompositeParameterModifier(modifiedParam.getShortName() + " of the intervention " + intervention.name())
						: new CompositeParameterModifier();
					composite.add(mod);
					model.addParameterModifier(modifiedParam.getShortName(), intervention, composite);
				}
			}
		}
		return param;
    }


}

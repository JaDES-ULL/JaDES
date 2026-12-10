/**
 * 
 */
package es.ull.simulation.hta.outcomes;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.HTAModelComponent;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.params.DefinesSensitivityAndSpecificity;

/**
 * @author masbe
 *
 */
public class ScreeningStrategy extends Strategy implements DefinesSensitivityAndSpecificity {

	/**
	 * @param model
	 * @param name
	 * @param description
	 */
	public ScreeningStrategy(HTAModel model, String name, String description) {
		super(model, name, description);
	}

	/**
	 * @param model
	 * @param name
	 * @param description
	 * @param cond
	 */
	public ScreeningStrategy(HTAModel model, String name, String description,
			AbstractCondition<Patient> cond) {
		super(model, name, description, cond);
	}

	@Override
	public double getSensitivity(HTAModelComponent instance, Patient pat) {
		double sens = DefinesSensitivityAndSpecificity.super.getSensitivity(instance, pat);
		if (!Double.isNaN(sens))
			return sens;
		// If just one level
		if (getParts().size() == 1) {
			// If just one child
			if (getParts().get(0).size() == 1) {
				return ((DefinesSensitivityAndSpecificity) getParts().get(0).get(0)).getSensitivity(this, pat);
			}
			else {
				// TODO(P-46): several parts or levels
			}
		}
		else {
			// TODO(P-46): several parts or levels
		}
		return 0.0;
	}

	@Override
	public double getSpecificity(HTAModelComponent instance, Patient pat) {
		double sens = DefinesSensitivityAndSpecificity.super.getSpecificity(instance, pat);
		if (!Double.isNaN(sens))
			return sens;
		// If just one level
		if (getParts().size() == 1) {
			// If just one child
			if (getParts().get(0).size() == 1) {
				return ((DefinesSensitivityAndSpecificity) getParts().get(0).get(0)).getSpecificity(this, pat);
			}
			else {
				// TODO(P-46): several parts or levels
			}
		}
		else {
			// TODO(P-46): several parts or levels
		}
		return 0.0;
	}
}

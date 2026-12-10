package es.ull.simulation.hta.osdi.des;

import java.util.function.ToDoubleFunction;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.params.Parameter;
import es.ull.simulation.hta.params.ParameterGroup;

/**
 * The value of an attribute of a patient whose value is derived from the patient (phase 8 of docs/archive/osdi-1.4-transitions-plan.md): its age
 * (Attribute_Age), its sex (Attribute_Sex) or its remaining life expectancy (Attribute_LifeExpectancy). It is registered with the name of the
 * attribute, as any other attribute, so expressions and effects refer to the attribute by its name.
 * @author Iván Castilla Rodríguez
 */
public class AttributeParameter extends Parameter {
	private final ToDoubleFunction<Patient> value;

	/**
	 * Creates the value of an attribute derived from the patient
	 * @param model The model
	 * @param attribute The name of the attribute
	 * @param description The description of the value
	 * @param value How the value is derived from the patient
	 */
	public AttributeParameter(HTAModel model, String attribute, String description, ToDoubleFunction<Patient> value) {
		super(model, attribute, description, "Derived from the patient", ParameterGroup.ATTRIBUTE);
		this.value = value;
	}

	@Override
	public double getValue(Patient pat) {
		return value.applyAsDouble(pat);
	}
}

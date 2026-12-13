package es.ull.simulation.hta.params.modifiers;

import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.Patient;

/**
 * A modifier that applies a {@link ModifierOperation} with a magnitude that may depend on the patient. A modifier may be conditional: it
 * only modifies the value for the patients that meet its condition (e.g., while a progression is in the state of the patient), and leaves
 * it unchanged for the rest.
 */
public class OperationParameterModifier implements ParameterModifier {
    /** The operation to apply */
    private final ModifierOperation operation;
    /** Returns the magnitude of the modification for a patient */
    private final ToDoubleFunction<Patient> magnitude;
    /** The condition that a patient must meet for the modification to apply */
    private final Predicate<Patient> condition;

    /**
     * Creates a modifier whose magnitude is computed by a function of the patient
     * @param operation The operation to apply
     * @param magnitude A function that returns the magnitude of the modification for a patient
     */
    public OperationParameterModifier(ModifierOperation operation, ToDoubleFunction<Patient> magnitude) {
        this(operation, magnitude, pat -> true);
    }

    /**
     * Creates a conditional modifier whose magnitude is computed by a function of the patient
     * @param operation The operation to apply
     * @param magnitude A function that returns the magnitude of the modification for a patient
     * @param condition The condition that a patient must meet for the modification to apply
     */
    public OperationParameterModifier(ModifierOperation operation, ToDoubleFunction<Patient> magnitude, Predicate<Patient> condition) {
        this.operation = operation;
        this.magnitude = magnitude;
        this.condition = condition;
    }

    /**
     * Creates a modifier whose magnitude is the value of a parameter of the model
     * @param operation The operation to apply
     * @param model The model that contains the parameter
     * @param magnitudeParamName The name of the parameter with the magnitude of the modification
     */
    public OperationParameterModifier(ModifierOperation operation, HTAModel model, String magnitudeParamName) {
        this(operation, pat -> model.getParameterValue(magnitudeParamName, pat));
    }

    /**
     * Creates a conditional modifier whose magnitude is the value of a parameter of the model
     * @param operation The operation to apply
     * @param model The model that contains the parameter
     * @param magnitudeParamName The name of the parameter with the magnitude of the modification
     * @param condition The condition that a patient must meet for the modification to apply
     */
    public OperationParameterModifier(ModifierOperation operation, HTAModel model, String magnitudeParamName, Predicate<Patient> condition) {
        this(operation, pat -> model.getParameterValue(magnitudeParamName, pat), condition);
    }

    /**
     * Returns the operation applied by this modifier
     * @return the operation applied by this modifier
     */
    public ModifierOperation getOperation() {
        return operation;
    }

    /**
     * Returns true if the modification applies to a patient, i.e., if the patient meets the condition of this modifier
     * @param pat A patient
     * @return true if the modification applies to the patient
     */
    public boolean appliesTo(Patient pat) {
        return condition.test(pat);
    }

    @Override
    public double getModifiedValue(Patient pat, double originalValue) {
        if (!appliesTo(pat)) {
            return originalValue;
        }
        return operation.apply(originalValue, magnitude.applyAsDouble(pat));
    }

    @Override
    public String toString() {
        return operation.name();
    }
}

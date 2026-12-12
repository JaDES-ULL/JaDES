package es.ull.simulation.hta.params.modifiers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import es.ull.simulation.hta.Patient;

/**
 * A modifier that combines several {@link OperationParameterModifier operation modifiers} of the same parameter. The modifiers are applied
 * in ascending {@link ModifierOperation#getOrder() order} of their operations (replace, multiply, subtract), regardless of the order in
 * which they were added. Modifiers with operations of the same order are applied in the order in which they were added.
 * <p>
 * If the modified parameter is a probability, the modifier counts the modified values out of [0, 1], and warns about the first one. The
 * values are not truncated (decision OSDi-D3): the warning points to an error of the data, such as a risk difference larger than the risk.
 */
public class CompositeParameterModifier implements ParameterModifier {
    private static final Logger log = LoggerFactory.getLogger(CompositeParameterModifier.class);
    /** The modifiers, sorted by the order of their operations */
    private final List<OperationParameterModifier> modifiers = new ArrayList<>();
    /** A description of the modified probability for the warning, or null if the modified parameter is not a probability */
    private final String probabilityDescription;
    /** The number of modified values out of [0, 1] (always 0 if the modified parameter is not a probability) */
    private final AtomicLong outOfRange = new AtomicLong();

    /**
     * Creates an empty composite modifier of a parameter that is not a probability
     */
    public CompositeParameterModifier() {
        this(null);
    }

    /**
     * Creates an empty composite modifier of a probability, which warns about the first modified value out of [0, 1]
     * @param probabilityDescription A description of the modified probability, for the warning (e.g., the name of the parameter and of the
     * intervention); null if the modified parameter is not a probability
     */
    public CompositeParameterModifier(String probabilityDescription) {
        this.probabilityDescription = probabilityDescription;
    }

    /**
     * Adds a modifier
     * @param modifier The modifier to add
     */
    public void add(OperationParameterModifier modifier) {
        modifiers.add(modifier);
        // The sort is stable: modifiers with operations of the same order keep the order in which they were added
        modifiers.sort(Comparator.comparingInt(mod -> mod.getOperation().getOrder()));
    }

    /**
     * Returns the modifiers, in the order in which they are applied
     * @return the modifiers, in the order in which they are applied
     */
    public List<OperationParameterModifier> getModifiers() {
        return List.copyOf(modifiers);
    }

    /**
     * Returns the number of modified values out of [0, 1] so far, if the modified parameter is a probability
     * @return the number of modified values out of [0, 1] so far; always 0 if the modified parameter is not a probability
     */
    public long getOutOfRangeCount() {
        return outOfRange.get();
    }

    @Override
    public double getModifiedValue(Patient pat, double originalValue) {
        double value = originalValue;
        for (OperationParameterModifier modifier : modifiers) {
            value = modifier.getModifiedValue(pat, value);
        }
        if (probabilityDescription != null && (value < 0.0 || value > 1.0) && outOfRange.getAndIncrement() == 0) {
            log.warn("The effects {} turn the probability {} into {} for the patient {}, which is out of [0, 1]. The value is not truncated, "
                + "and further values out of range are not reported.", modifiers, probabilityDescription, value, pat);
        }
        return value;
    }

    @Override
    public String toString() {
        return modifiers.toString();
    }
}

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

    /**
     * Returns the value modified by the modifiers of this composite and by another modifier, which are applied together in the order of
     * their operations (replace, multiply, subtract). If the other modifier is also a composite, its modifiers are interleaved with those of
     * this one (with operations of the same order, those of this composite first); otherwise, it is applied before the modifiers of this
     * composite. Used to combine the modifiers that depend on the state of the patient with those of the intervention of the patient.
     * @param pat A patient
     * @param originalValue The value to modify
     * @param other Another modifier, or null
     * @return the modified value
     */
    public double getModifiedValue(Patient pat, double originalValue, ParameterModifier other) {
        if (other == null) {
            return getModifiedValue(pat, originalValue);
        }
        if (!(other instanceof CompositeParameterModifier)) {
            return getModifiedValue(pat, other.getModifiedValue(pat, originalValue));
        }
        final List<OperationParameterModifier> others = ((CompositeParameterModifier) other).modifiers;
        double value = originalValue;
        int i = 0;
        int j = 0;
        while (i < modifiers.size() || j < others.size()) {
            final boolean takeOwn = j == others.size()
                || (i < modifiers.size() && modifiers.get(i).getOperation().getOrder() <= others.get(j).getOperation().getOrder());
            value = takeOwn ? modifiers.get(i++).getModifiedValue(pat, value) : others.get(j++).getModifiedValue(pat, value);
        }
        final String description = (probabilityDescription != null) ? probabilityDescription : ((CompositeParameterModifier) other).probabilityDescription;
        if (description != null && (value < 0.0 || value > 1.0) && outOfRange.getAndIncrement() == 0) {
            log.warn("The effects {} and {} turn the probability {} into {} for the patient {}, which is out of [0, 1]. The value is not truncated, "
                + "and further values out of range are not reported.", modifiers, others, description, value, pat);
        }
        return value;
    }

    @Override
    public String toString() {
        return modifiers.toString();
    }
}

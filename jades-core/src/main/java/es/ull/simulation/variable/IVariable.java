package es.ull.simulation.variable;

/**
 * Class created to define simulation's variables. This variables those 
 * variables are associated to a SimulationObjects.
 *  
 * @author ycallero
 *
 */
public interface IVariable {
	
	/**
	 * Obtain de current Variable's value.
	 * @return Variable's value.
	 */
	public Number getValue(Object... params);
	
	/**
	 * Returns true if this variable has the same value as another one. The values are compared as numbers, whatever their
	 * type: two integral values are compared exactly, and any other pair as doubles (e.g., an {@link IntVariable} with value 1
	 * has the same value as a {@link LongVariable} or a {@link DoubleVariable} with value 1).
	 * @param other Another variable
	 * @return True if both variables have the same value; false if the other variable is null
	 */
	default boolean hasSameValue(IVariable other) {
		return (other != null) && sameNumber(getValue(), other.getValue());
	}

	/**
	 * Returns true if two numbers have the same value, whatever their type.
	 * @param a A number
	 * @param b Another number
	 * @return True if both numbers have the same value
	 */
	private static boolean sameNumber(Number a, Number b) {
		if (a == null || b == null)
			return a == b;
		if (isIntegral(a) && isIntegral(b))
			return a.longValue() == b.longValue();
		return Double.compare(a.doubleValue(), b.doubleValue()) == 0;
	}

	private static boolean isIntegral(Number n) {
		return (n instanceof Byte) || (n instanceof Short) || (n instanceof Integer) || (n instanceof Long);
	}

	/**
	 * Convert Variable's value to a string.
	 * @return String which represents Variable's value.
	 */
	public String toString();
}

package es.ull.simulation.variable;


/**
 * Simulation's variable which house a character type.
 * @author ycallero
 *
 */
public class CharacterVariable implements IUserVariable {

	/** Character value */
	Character value;

	/**
	 * Create a new CharacterVariable.
	 * @param value Init value.
	 */
	public CharacterVariable(Character value) {
		this.value = value;
	}
	
	/**
	 * Obtain de current Variable's value.
	 * @return Variable's value.
	 */
	public Number getValue(Object... params) {
		return (Integer.valueOf(Character.charCount(value.charValue())));
	}

	/**
	 * Compare two Variables.
	 * @param arg0 The Variable which you want compare.
	 * @return True if both have the same value.
	 * @deprecated This method does not override {@link Object#equals(Object)}: use {@link IVariable#hasSameValue(IVariable)}.
	 */
	@Deprecated
	public boolean equals(IVariable arg0) {
		return hasSameValue(arg0);
	}

	/**
	 * Returns true if the other variable is also a character variable with the same character. {@link #getValue(Object...)}
	 * does not return the code of the character (see P-70), so it cannot be compared as a number.
	 * @param other Another variable
	 * @return True if the other variable is a character variable with the same character
	 */
	@Override
	public boolean hasSameValue(IVariable other) {
		return (other instanceof CharacterVariable c) && value.equals(c.value);
	}
	
	/**
	 * Convert Variable's value to a string.
	 * @return String which represents Variable's value.
	 */
	public String toString() {
		return value.toString();
	}

	/**
	 * Set a new Variable's value from an Object.
	 * @param value New value.
	 */
	public void setValue(Object value) {
		this.value = (Character) value;
	}
	
	/**
	 * Set a new Variable's value from an integer.
	 * @param value New value.
	 */
	public void setValue(int value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a boolean.
	 * @param value New value.
	 */
	public void setValue(boolean value) {
		if (value)
			this.value = Character.valueOf('0');
		else
			this.value = Character.valueOf('1');
	}

	/**
	 * Set a new Variable's value from a char.
	 * @param value New value.
	 */
	public void setValue(char value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a byte.
	 * @param value New value.
	 */
	public void setValue(byte value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a double.
	 * @param value New value.
	 */
	public void setValue(double value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a float.
	 * @param value New value.
	 */
	public void setValue(float value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a long.
	 * @param value New value.
	 */
	public void setValue(long value) {
		this.value = Character.valueOf((char) value);
	}

	/**
	 * Set a new Variable's value from a short.
	 * @param value New value.
	 */
	public void setValue(short value) {
		this.value = Character.valueOf((char) value);
	}
}

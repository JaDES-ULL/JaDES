/**
 * 
 */
package es.ull.simulation.model;

import simkit.random.RandomVariateFactory;
import es.ull.simulation.functions.RandomFunction;
import es.ull.simulation.functions.AbstractTimeFunction;
import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.functions.TimeFunctionParams;

/**
 * A wrapper class for {@link es.ull.simulation.functions.TimeFunctionParams TimeFunctionParams}.
 * Thus {@link TimeStamp} can be used to define the time function parameters.
 * @author Iván Castilla Rodríguez
 */
public class SimulationTimeFunction extends AbstractTimeFunction {
	/** The time unit of the simulation, used to convert the parameters */
	private final TimeUnit unit;
	/** Inner {@link es.ull.simulation.functions.TimeFunctionParams TimeFunctionParams} */
	private final AbstractTimeFunction function;

	/**
	 * Creates a time function to be used in a simulation.
	 * @param unit ParallelSimulationEngine time unit
	 * @param className Name of the time function (must be a class accepted by 
	 * {@link es.ull.simulation.functions.TimeFunctionFactory TimeFunctionFactory}
	 * @param parameters Parameters of the time function to be created
	 */
	public SimulationTimeFunction(TimeUnit unit, String className, Object... parameters) {
		this.unit = unit;
		function = TimeFunctionFactory.getInstance(className, convert(unit, parameters));
		initRandomNumber();
	}

	/**
	 * Converts the parameters to the time unit of the simulation: timestamps and numbers are expressed in that unit, and the inner function of
	 * another simulation time function replaces it (a kind of recursive behaviour)
	 * @param unit The time unit of the simulation
	 * @param parameters The parameters, converted in place
	 * @return The converted parameters
	 */
	private static Object[] convert(TimeUnit unit, Object[] parameters) {
		for (int i = 0; i < parameters.length; i++) {
			if (parameters[i] instanceof TimeStamp)
				parameters[i] = unit.convert((TimeStamp)parameters[i]);
			else if (parameters[i] instanceof Number)
				parameters[i] = unit.convert(new TimeStamp(unit, Math.round(((Number)parameters[i]).doubleValue())));
			else if (parameters[i] instanceof SimulationTimeFunction)
				parameters[i] = ((SimulationTimeFunction)parameters[i]).function;
		}
		return parameters;
	}

	/**
	 * Makes a random inner function use the default random number generator, whose seed is the seed of the experiment
	 */
	private void initRandomNumber() {
		if (function instanceof RandomFunction) {
			((RandomFunction)function).getRandom().setRandomNumber(RandomVariateFactory.getDefaultRandomNumber());
		}
	}

	@Override
	public double getValue(TimeFunctionParams params) {
		return function.getValue(params);
	}

	/**
	 * Sets the parameters of the inner function, converted to the time unit of the simulation as in the constructor. The parameters are those
	 * that the {@link AbstractTimeFunction#setParameters(Object...)} of the inner function expects, not those of the constructor.
	 */
	@Override
	public void setParameters(Object... params) {
		function.setParameters(convert(unit, params));
		initRandomNumber();
	}
}

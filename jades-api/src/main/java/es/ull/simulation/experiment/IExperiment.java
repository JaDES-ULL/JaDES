/**
 * 
 */
package es.ull.simulation.experiment;

import es.ull.simulation.model.ILoggable;
import simkit.random.RandomVariateFactory;
import es.ull.simulation.model.IDescribable;

/**
 * Controls a set of simulation experiments. 
 * @author Iván Castilla Rodríguez
 */
public interface IExperiment extends IDescribable, ILoggable {
	final static int DEFAULT_RUNS = 1;
	final static int DEFAULT_N_THREADS = Runtime.getRuntime().availableProcessors();
	final static int DEFAULT_TIME_HORIZON = 100;

	/**
	 * Returns the seed of the default random number generator, which every random draw of a simulation uses: random variates, random time
	 * functions, percentage conditions, probability selection flows and generators.
	 * @return The seed of the default random number generator
	 */
	public static long getSeed() {
		return RandomVariateFactory.getDefaultRandomNumber().getSeed();
	}

	/**
	 * Sets the seed of the default random number generator (see {@link #getSeed()}), so that the same seed gives the same results.
	 * The generator is shared, so the results are reproducible only when the simulations run sequentially.
	 * @param seed The new seed
	 */
	public static void setSeed(long seed) {
		RandomVariateFactory.getDefaultRandomNumber().setSeed(seed);
	}

	/** 
	 * Executes the experiment with the given index.
	 * @param index Number of the experiment to be executed
	 */
	public void runExperiment(int index);

	/**
	 * Performs actions before the experiments start.
	 * Implementations of this interface should call this method before starting any experiments.
	 */
	public default void beforeStart() {
	}

	/**
	 * Implementations of this method must call {@link #runExperiment(int)} to carry out all the 
	 * simulations planned in this experiment.
	 */
	public void run();
	
	/**
	 * Performs actions after the experiments have finished. The user should place here actions such as closing files, DB access...
	 * Implementations of this interface should call this method after finishing all the experiments.
	 */
	public default void afterFinalize() {
	}

}

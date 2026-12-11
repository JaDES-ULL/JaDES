package es.ull.simulation.experiment;

import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;

import simkit.random.RandomStreams;
import simkit.random.RandomVariateFactory;

/**
 * A class to execute several simulation experiments sequentially. It uses a single thread to execute the simuation experiments.
 */
public abstract class BaseExperiment implements IExperiment {
	/**
	 * The logger for this class
	 */
	private final static Logger log = org.slf4j.LoggerFactory.getLogger(BaseExperiment.class); 
	
	/** A short text describing this experiment */
	private final String description;
	/** The arguments for the experiment */
	private final IExperimentConfigurationProvider configProvider;
	/** A structure to print the progress of simulations */
	private final PrintProgress progress;
	/** The number of experiments to be carried out */
	private final int nExperiments;
	/** The seed of the experiment, from which the streams of random numbers of each replication are derived (ADR-022) */
	private final long seed;

	/**
	 * Creates a new experiment.
	 * @param description A short text describing this experiment
	 */
    public BaseExperiment(String description, IExperimentConfigurationProvider config) {
        super();
        this.description = description;
		this.configProvider = config;
		this.nExperiments = (config.getNRuns().isPresent()) ? config.getNRuns().getAsInt() : IExperiment.DEFAULT_RUNS;
		this.progress = new PrintProgress(nExperiments + 1);
		this.seed = config.getSeed().isPresent() ? config.getSeed().getAsLong() : IExperiment.getSeed();
		// The model and whatever runs before the replications draw from the seed of the experiment itself
		IExperiment.setSeed(seed);
    }

	/**
	 * Returns the seed of the experiment
	 * @return The seed of the experiment
	 */
	public long getExperimentSeed() {
		return seed;
	}

	/**
	 * Gives the current thread the streams of random numbers of a replication, derived from the seed of the experiment and the index of
	 * the replication (ADR-022), so that a replication draws the same numbers whether it runs alone, after others or in parallel. It is
	 * called before each replication, in the thread that runs it. Subclasses that use other generators override it to seed them too.
	 * @param index The index of the replication
	 */
	protected void assignStreams(int index) {
		RandomVariateFactory.getDefaultRandomNumber().setSeed(RandomStreams.seedOf(seed, index, RandomStreams.DEFAULT_STREAM));
	}

	@Override
	public String getDescription() {
		return description;
	}

	/**
	 * Returns the number of experiments to be carried out.
	 * @return The number of experiments to be carried out
	 */
	public int getNExperiments() {
		return nExperiments;
	}

	/**
	 * Returns the arguments for the experiment.
	 * @return The arguments for the experiment
	 */
	public IExperimentConfigurationProvider getConfigProvider() {
		return configProvider;
	}

	@Override
    public void run() {
		final long time = System.currentTimeMillis();
        beforeStart();
		progress.print();
		if (nExperiments > 0) {
			if (configProvider.isParallel().orElse(false)) {
				// No more threads than replications
				final int nThreads = Math.min(nExperiments, configProvider.getNThreads().isPresent() ? configProvider.getNThreads().getAsInt()
						: IExperiment.DEFAULT_N_THREADS);
				try {
					final Thread[] workers = new Thread[nThreads];
					// The replications are split as evenly as possible, so that every one runs
					for (int nTh = 0; nTh < nThreads; nTh++) {
						workers[nTh] = new Thread(new ParallelExperimentsLauncher((int) ((long) nExperiments * nTh / nThreads),
								(int) ((long) nExperiments * (nTh + 1) / nThreads) - 1));
						workers[nTh].start();
					}
					for (int nTh = 0; nTh < nThreads; nTh++) {
						workers[nTh].join();
					}
				} catch (InterruptedException e) {
					log.error("Interrupted while waiting for the parallel experiments", e);
					Thread.currentThread().interrupt();
				}
				}
			else {
				for (int i = 0; i < nExperiments; i++) {
					assignStreams(i);
					runExperiment(i);
				}
			}
		}
        afterFinalize();
		log.info("Execution time: {} sec", (System.currentTimeMillis() - time) / 1000);
    }
	
	protected class ParallelExperimentsLauncher implements Runnable {
        /** The index of the first experiment executed in this launcher */
		private final int firstIndex;
        /** The index of the last experiment executed in this launcher */
		private final int lastIndex;

		
		public ParallelExperimentsLauncher(int firstIndex, int lastIndex) {
			this.firstIndex = firstIndex;
			this.lastIndex = lastIndex;
		}

		@Override
		public void run() {
			for (int sim = firstIndex; sim <= lastIndex; sim++) {
				assignStreams(sim);
				runExperiment(sim);
				progress.print();
			}
		}
		
	}

	/**
	 * A class to print the progression of the simulations
	 * 
	 * @author Iván Castilla Rodríguez
	 *
	 */
	protected class PrintProgress {
		/** How many replications have to be run to show a new progression percentage message */
		private static final int N_PROGRESS = 20;
		final private int totalSim;
		final private int gap;
		private final AtomicInteger counter;

		public PrintProgress(int totalSim) {
			this.totalSim = totalSim;
			this.gap = (nExperiments > N_PROGRESS) ? nExperiments / N_PROGRESS : 1;
			this.counter = new AtomicInteger();
		}

		public void print() {
			if (counter.incrementAndGet() % gap == 0)
				log.info("{}% finished", (counter.get() * 100 / totalSim));
		}

	}
	
    
}

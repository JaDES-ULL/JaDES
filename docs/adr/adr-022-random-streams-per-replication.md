# ADR-022: Random number streams per replication

- **Date:** 2026-12-11
- **Status:** Proposed
- **Deciders:** JaDES maintainers

## Context

The seed of an experiment (`-s`) must give the same results every time it is used. P-64 and the first step of P-66 made every random draw depend on it, through two generators:

- **Default generator** (`RandomVariateFactory.getDefaultRandomNumber()`, a `MersenneTwister`). `IExperiment.setSeed` seeds it with the seed of the experiment. Every random variate created by `RandomVariateFactory` keeps a reference to it, and so do the random time functions of `jades-core`, `PercentageCondition`, `ProbabilitySelectionFlow` and `Generator`. In `jades-hta` it draws the second order uncertainty (the parameters of each probabilistic sensitivity analysis run) and part of the populations (e.g., the baseline age of `StdPopulation`).
- **Generator of the first order uncertainty** (`PatientCommonRandomNumbers.getRNG()`). `HTAExperiment` seeds it with the seed of the experiment combined with a fixed mask, so that it does not repeat the sequence of the default generator. The common random numbers of each patient, the populations and the Spanish death submodels draw from it.

Both generators are static and are shared by every replication of an experiment. This has two consequences:

1. **The results of a replication depend on the replications before it.** Replication *i* starts wherever replication *i − 1* left the generators. Changing the number of patients or of runs changes the results of every later run, and a single run cannot be reproduced alone.
2. **Parallel experiments are neither reproducible nor safe.** With `-p`, `BaseExperiment` runs the replications in several threads, which draw from the same generators. The order of the draws depends on the scheduling of the threads. `MersenneTwister` is not thread-safe, so concurrent draws can also corrupt its state.

## Decision

Proposed: each replication draws from its own streams, derived from the seed of the experiment and the index of the replication.

- **Derived seeds.** The seed of a stream is a function of the seed of the experiment, the index of the replication (0 for the base case) and the kind of stream (default, first order). A mixing function such as SplitMix64 gives seeds that are far apart for consecutive indices. The seed must fit in 32 bits and must not be 0, because `MersenneTwister` truncates it and rejects 0.
- **A stream per thread.** The default generator and the generator of the first order uncertainty become delegating generators: they draw from the stream that the current thread has assigned. Variates, time functions and populations keep their reference to the delegating generator, so the code that creates them does not change.
- **Assignment by the experiment.** Before running replication *i*, `BaseExperiment` gives the current thread new streams derived for *i*, in the sequential loop and in each parallel launcher alike. `HTAExperiment` adds the stream of the first order uncertainty through a hook of `BaseExperiment`, instead of seeding it in its constructor.
- **Scope.** This decision covers only random numbers. Other state shared by parallel replications (listeners, collectors, the model) is outside it; the collectors of `jades-hta` are already synchronized.

## Consequences

- A replication gives the same results whether it runs alone, after other replications, sequentially or in parallel, and with any number of threads.
- The sequences of random numbers change, so the results of a given seed change once more. The tests that compare results with fixed values (`EmergencyDeptTest`, the README of the emergency department example) are updated in the same change.
- Every draw goes through a lookup of the stream of the current thread. The cost must be measured; if it matters, the stream can be cached in the simulation.
- Code that creates its own generators with `RandomNumberFactory.getInstance(seed)` is not affected, and is not reproducible across seeds of the experiment. It is reviewed when the decision is implemented.

## Alternatives considered

- **Synchronize the shared generators.** Parallel draws would be safe, but their order would still depend on the threads, so results would not be reproducible.
- **One generator per thread, seeded once.** Reproducible only with the same number of threads and the same assignment of replications to threads, and a replication still depends on the previous ones of its thread.
- **Pass the generators explicitly through the simulation.** The cleanest design, but it changes the constructors of variates, time functions, flows and populations in every module, and the API of `jades-core`.
- **Reseed the shared generators at the start of each replication.** It removes the dependence between sequential replications, but it does not make parallel runs reproducible or safe.

## References

- P-64 (the seed reaches every draw of `jades-core`), P-66 (this decision).
- `IExperiment.setSeed`, `RandomVariateFactory`, `PatientCommonRandomNumbers`, `BaseExperiment.ParallelExperimentsLauncher`.

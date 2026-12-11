# ADR-022: Random number streams per replication

- **Date:** 2026-12-11
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

The seed of an experiment (`-s`) must give the same results every time it is used. P-64 and the first step of P-66 made every random draw depend on it, through two generators:

- **Default generator** (`RandomVariateFactory.getDefaultRandomNumber()`, a `MersenneTwister`). `IExperiment.setSeed` seeds it with the seed of the experiment. Every random variate created by `RandomVariateFactory` keeps a reference to it, and so do the random time functions of `jades-core`, `PercentageCondition`, `ProbabilitySelectionFlow` and `Generator`. In `jades-hta` it draws the second order uncertainty (the parameters of each probabilistic sensitivity analysis run) and part of the populations (e.g., the baseline age of `StdPopulation`).
- **Generator of the first order uncertainty** (`PatientCommonRandomNumbers.getRNG()`). `HTAExperiment` seeds it with the seed of the experiment combined with a fixed mask, so that it does not repeat the sequence of the default generator. The common random numbers of each patient, the populations and the Spanish death submodels draw from it.

Both generators are static and are shared by every replication of an experiment. This has two consequences:

1. **The results of a replication depend on the replications before it.** Replication *i* starts wherever replication *i − 1* left the generators. Changing the number of patients or of runs changes the results of every later run, and a single run cannot be reproduced alone.
2. **Parallel experiments are neither reproducible nor safe.** With `-p`, `BaseExperiment` runs the replications in several threads, which draw from the same generators. The order of the draws depends on the scheduling of the threads. `MersenneTwister` is not thread-safe, so concurrent draws can also corrupt its state.

## Decision

Each replication draws from its own streams, derived from the seed of the experiment and the index of the replication.

- **Derived seeds.** `RandomStreams.seedOf(seed, index, kind)` (`jades-random`) mixes the seed of the experiment, the index of the replication and the kind of stream (`RandomStreams.DEFAULT_STREAM`, `PatientCommonRandomNumbers.FIRST_ORDER_STREAM`) with SplitMix64, so that consecutive indices get seeds far apart. The seed fits in 32 bits and is never 0, because `MersenneTwister` truncates it and rejects 0.
- **A stream per thread.** The default generator of `RandomVariateFactory` and the generator of the first order uncertainty are `PerThreadRandomNumber`s: they draw from the stream of the current thread, and each thread starts with a new default generator. Variates, time functions and populations keep their reference to them, so the code that creates them does not change. `RandomVariateBase` also starts with the default generator, so that the variates created inside other variates (e.g., the normal of `InverseGaussian2Variate`, the beta of `BetaLimitedVariate`) no longer have a private generator with a fixed seed.
- **Assignment by the experiment.** Before running replication *i*, `BaseExperiment.assignStreams(i)` seeds the streams of the current thread for *i*, in the sequential loop and in each parallel launcher alike. `HTAExperiment` overrides it to seed the stream of the first order uncertainty too.
- **Before the replications.** The model and what runs before the replications (the base case of an HTA experiment) draw from the main thread: the default stream with the seed of the experiment itself, as `IExperiment.setSeed` did before, and the first order stream with the seed derived for index −1.
- **Scope.** This decision covers only random numbers. Other state shared by parallel replications (listeners, collectors, the model) is outside it; the collectors of `jades-hta` are already synchronized.

## Consequences

- A replication gives the same results whether it runs alone, after other replications, sequentially or in parallel, and with any number of threads.
- The sequences of random numbers of the replications change, so the results of a given seed change once more: the figures of the README of the emergency department example were updated. `EmergencyDeptTest` runs the model outside an experiment, so it keeps its values.
- Every draw goes through a lookup of the stream of the current thread. The cost must be measured; if it matters, the stream can be cached in the simulation.
- Code that creates its own generators with `RandomNumberFactory.getInstance(seed)` does not depend on the seed of the experiment. No code of JaDES does it outside the tests.
- Implementing it revealed that a parallel experiment lost replications when they did not divide among the threads; that was fixed first, in its own commit.

## Alternatives considered

- **Synchronize the shared generators.** Parallel draws would be safe, but their order would still depend on the threads, so results would not be reproducible.
- **One generator per thread, seeded once.** Reproducible only with the same number of threads and the same assignment of replications to threads, and a replication still depends on the previous ones of its thread.
- **Pass the generators explicitly through the simulation.** The cleanest design, but it changes the constructors of variates, time functions, flows and populations in every module, and the API of `jades-core`.
- **Reseed the shared generators at the start of each replication.** It removes the dependence between sequential replications, but it does not make parallel runs reproducible or safe.

## References

- P-64 (the seed reaches every draw of `jades-core`), P-66 (this decision).
- `IExperiment.setSeed`, `RandomVariateFactory`, `PatientCommonRandomNumbers`, `BaseExperiment.ParallelExperimentsLauncher`.

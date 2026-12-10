# ADR-009: `jades-random` module for probability distributions

- **Date:** 2026-01-09
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

Probability distributions (exponential, normal, uniform, etc.) were spread inconsistently between `jades-utils/simkit/random` (code copied from the *simkit* dependency) and the external dependency itself. Problems:

- Duplicated code, with the risk of unmanaged CVEs
- No canonical place to add new distributions
- Projects that only needed distributions had to load the whole `jades-utils`

## Decision

Create **`jades-random`** as a standalone Maven module:

```
jades-random/
└── src/main/java/es/ull/simulation/random/
    ├── ExponentialFunction.java
    ├── NormalFunction.java
    ├── UniformFunction.java
    ├── PoissonFunction.java
    └── ...
```

- It implements `TimeFunction` from `jades-utils` (without depending on `jades-core`)
- It can be used in any Java project without bringing in the simulation engine
- `jades-core` declares `jades-random` as an optional dependency

## Consequences

**Positive:**
- Single source of truth for distributions
- No duplicated simkit code
- Lightweight dependency for external projects (~50 KB)
- Easier isolated unit tests

**Negative:**
- One more Maven artifact to publish and version
- A migration from `simkit/` in `jades-utils` is needed

**Neutral:**
- `jades-utils/simkit/` will be marked as deprecated and removed in 2.0

## Alternatives considered

1. **Keep the current situation:** rejected, since it keeps accumulating technical and security debt.
2. **Remove the `simkit/` package from `jades-utils`:** it only solves the duplication, without offering an independent module.

## References

- [ADR-008: modularization of jades-utils](adr-008-modularize-jades-utils.md)
- [jades-random/pom.xml](../../jades-random/pom.xml)

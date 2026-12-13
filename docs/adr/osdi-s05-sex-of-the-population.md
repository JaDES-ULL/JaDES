# OSDi-S5: Sex of the population

- **Date:** 2026-11-16
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

The DES read the sex of the population (`hasSex`) as a distribution sampled for each patient, and failed with a deterministic value (`ClassCastException`). OSDi did not say whether a value of `hasSex` is the sex of each patient or the proportion of women.

## Decision

- **`hasSex` is the heterogeneity of the sex in the population** (first-order uncertainty; 0 = man, 1 = woman).
- **A deterministic, second-order or calculated parameter is the proportion of women** p; each patient's sex is a Bernoulli(p). A second-order parameter is the uncertainty on the true proportion: it is sampled once per simulation.
- **A first-order parameter must be a discrete distribution** (e.g., Bernoulli), sampled for each patient.
- A deterministic value outside [0, 1], or a first-order distribution that is not discrete, is incoherent.

## Consequences

**Positive:**
- The proportion of women, as studies report it, can be declared directly.

**Negative:**
- None recorded.

**Neutral:**
- The age (`hasAge`) distinguishes the two levels since [OSDi-S8](osdi-s08-age-of-the-population.md); until then, a second-order age was sampled for each patient.
- OSDi 1.5 may unify the meaning of the initial value of every attribute (a proportion, short form of a Bernoulli), correcting the comments of `hasAge` and `hasSex` (P1, P2 and P4 of phase 8).

## Alternatives considered

None recorded.

## References

- Phase 8 of `docs/archive/osdi-1.3-design.md`
- Commit `db6d1dd`
- Tests: `TestDESRisksAndEffects.assignsSexFromProportionOfWomen`

# OSDi-S8: Age of the population

- **Date:** 2026-12-13
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

OSDi says that the value of `hasAge` is the average age of the individuals in the population. The DES sampled any age with a distribution for each patient, so it did not tell the heterogeneity of the age (first-order uncertainty) from the uncertainty on the age of the population (second-order uncertainty): a second-order age was sampled for each patient, also in the base case, instead of once per simulation like the rest of the second-order parameters. A calculated age became 0 (limited to the minimum age), with a warning. The sex had the same problem, solved by [OSDi-S5](osdi-s05-sex-of-the-population.md).

## Decision

In a discrete event simulation, the nature of the age parameter decides what it represents:

- **Deterministic:** the age of every patient.
- **First-order:** the heterogeneity of the age in the population, sampled for each patient. This is the natural choice in a DES.
- **Second-order:** the uncertainty on the age of the population, used like any other second-order parameter: one value per simulation (its expected value in the base case), which is the age of every patient of the simulation. A warning recommends a first-order age to represent the heterogeneity.
- **Calculated:** the value of its expression, the same for every patient of a simulation; the parameters it depends on are registered too.

In every case, the age is limited to the minimum and maximum ages of the population. A population that does not declare its minimum age has no lower limit other than 0 (since 2026-12-21; before, 18 years, which turned newborns into adults).

## Consequences

**Positive:**
- A second-order age behaves like the rest of the second-order parameters in the base case and in the probabilistic analysis.
- A calculated age works.

**Negative:**
- A model that declares a second-order age meaning heterogeneity gets a homogeneous population in each simulation; the warning points to the first-order parameter.

**Neutral:**
- Decision trees cannot simulate first-order uncertainty: they use the expected value of the age, and the probabilistic value of a second-order age in each run of the Excel model. The DES and the tree coincide for deterministic and second-order ages.
- Every published model and test model declared a deterministic age, so no result changes.
- OSDi 1.5 may unify the meaning of the initial value of every attribute (P-39).

## Alternatives considered

- Reject a second-order or calculated age until OSDi 1.5 (P-39): the DES would diverge from the tree, which accepts them.

## References

- P-16 in [pending.md](../pending.md) (removed when done)
- `OSDiPopulation.initializeAgeVariate`
- Tests: `TestDESPopulationAge` (cases D21, D22 and D23 of `OSDi_test_des.ttl`) and `TestDESHazards` (H38, without minimum age)

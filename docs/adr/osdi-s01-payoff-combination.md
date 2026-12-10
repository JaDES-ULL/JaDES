# OSDi-S1: Combination of payoffs and effects

- **Date:** 2026-10-02 (one-time disutilities: 2026-11-01)
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

An individual may have several active elements at the same time (the disease, several manifestations, strategies), each with its costs, disutilities and effects on mortality. The evidence does not say how they combine, and the right choice depends on the model: adding disutilities may count the same loss twice; taking the maximum may lose independent losses.

## Decision

The combination methods are declared in the `Experiment` and apply to the set of elements that are active at the same time for an individual:

| Property | Values | Default |
|---|---|---|
| `hasCostCombinationMethod` | ADD, ADD_DISTINCT | ADD |
| `hasDisutilityCombinationMethod` | ADD, ADD_DISTINCT, MAX | ADD |
| `hasLifeExpectancyReductionCombinationMethod` | ADD, ADD_DISTINCT, MAX | MAX |
| `hasMortalityRateCombinationMethod` | MAX, MULT | MAX |

- **One-time payoffs are always added;** MAX only applies to annual payoffs.
- **A mortality rate ratio multiplies the mortality rate** of the individual, and it applies before the reductions of the life expectancy.

## Consequences

**Positive:**
- The modeller chooses how the evidence combines, per experiment.

**Negative:**
- One method per type: absolute utilities and disutilities share it (OSDi-S2).
- In the tree, MAX applies to the discounted lifetime totals, not period by period: it is not the maximum in each period if the elements have different windows (the DES applies it period by period).

**Neutral:**
- Before 2026-11-01, the tree combined one-time disutilities with the method too, and with MAX they usually vanished (`793d92f`).

## Alternatives considered

None recorded.

## References

- Commits `34ca72e` (combination methods) and `793d92f` (one-time disutilities always added)
- `docs/generators/common.md` and `docs/generators/decision-tree.md` ("Ages, horizon and payoffs")
- Tests: every test experiment declares the combination methods; no test is specific to them

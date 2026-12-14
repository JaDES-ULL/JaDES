# OSDi-D6: Efficacy, times to event and resolution

- **Date:** 2026-11-15 (revised on 2026-11-17)
- **Status:** Accepted; amended by [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md) (in a DES, resolving removes the health condition from the state)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

The efficacy of a strategy, or the risk of an outcome, may come from the evidence as a probability per episode or as a time to event (e.g., a median time to relapse). OSDi did not say how to tell them apart, nor what "resolving" a health condition means.

## Decision

- **The data item type expresses what the risk measures:** a probability per episode (`DI_Probability` and similar) or a time to event (`DI_TimeToEvent`). The modeller declares what the evidence reports; the generator converts it ([ADR-012](adr-012-osdi-conceptual-model.md)).
- **"Resolves"** (`resolvesHealthCondition`, `resolvesOnSuccess`) stops the annual payoffs of the health condition from the moment of the outcome.

## Changes in OSDi 1.3

Only comments: `hasDuration`, `hasOutcomeRisk`, `StrategyOutcome`, `SuccessOutcome` and `failsIf`.

## Consequences

**Positive:**
- Times to event from the evidence are used as they are.

**Negative:**
- A decision tree needs a period to turn a time to event into a probability (see below), so the result depends on that period.

**Neutral (generator conventions, see `docs/generators/decision-tree.md`):**
- In a decision tree, a time to event T becomes the probability that the event happens within a period, 1 − e^(−period/T), with T modified by the effects of the path (exponential time assumed). For a progression, the period is the time horizon (one year, with a warning, without horizon); for an outcome, its evaluation time or, without it, the horizon (rejected without both, N24). The risk of an adverse event cannot be a time to event (N32).
- The effects of a resolved condition on the life expectancy are kept in a tree, with a warning.
- Since OSDi 1.4, the temporal reference of every risk (probability with a period, lifetime probability, rate, time to event, probability per event) is decided by OSDi-C8.

## Alternatives considered

1. **Reject times to event in decision trees** (first version): replaced on 2026-11-17 by the conversion within the horizon or the evaluation time.

## References

- Phases 7a, 8 and 11 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D6
- Tests: P26, P53, P54, N24, N32

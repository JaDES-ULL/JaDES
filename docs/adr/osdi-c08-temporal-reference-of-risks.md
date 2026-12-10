# OSDi-C8: Every risk declares what it measures

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

The phase 0 inventory found about 150 risks with `DI_Incidence`, `DI_Probability` or `DI_Proportion` and no period in the test files. The tree read them as the probability within the life of the leaf, and the DES as an annual probability: **the same data already meant different things in each generator.** Besides, strategy outcomes and adverse events already used probabilities per event, which had no type of their own.

## Decision

- **C8a. Each risk declares what it measures:**
  - a probability over a period: `DI_Probability` with `hasReferencePeriod` (a parameter, in years);
  - a lifetime probability within its context and its window of ages: `DI_LifetimeProbability` (new; e.g., the penetrance of a mutation);
  - a rate per year: `DI_Rate` (new);
  - a time to event: `DI_TimeToEvent`, with its distribution;
  - a probability per triggering event: a `DI_Probability` without period whose context is an event (a pathway triggered by an acute manifestation, an `AdverseEvent`, a `StrategyOutcome`).
- **C8b.** `DI_Incidence` with `hasReferencePeriod` is a cumulative incidence (probability over that period); an incidence rate is declared with `DI_Rate`. `DI_Proportion` as a risk is a lifetime probability. `DI_Prevalence` is not a risk but an initial proportion.
- **C8c.** A risk without a temporal reference is "without declared reference": the conceptual validator warns (W3), and each generator declares its assumption as an approximation (the tree, probability within the life of the leaf; the DES, annual probability).
- **C8e.** `hasReferencePeriod` is an object property towards a `Parameter`, in years. It does not reuse `hasPeriod` (guidelines, in hours).
- **No OWL-Time in OSDi 1.4.**

## Changes in OSDi 1.4

- New property `hasReferencePeriod`; new individuals `DI_LifetimeProbability` and `DI_Rate` (without STATO reference yet).
- Comments of `DI_Probability`, `DI_Incidence`, `DI_Proportion`, `DI_Prevalence`, `hasRiskCharacterization`, `hasOutcomeRisk` and `AdverseEvent`.

## Consequences

**Positive:**
- The divergence between the tree and the DES becomes visible (W3) instead of silent.
- Risks are used as the evidence reports them; the generators convert them ([ADR-012](adr-012-osdi-conceptual-model.md)).

**Negative:**
- Existing files must be migrated (C8d): the tree cases to `DI_LifetimeProbability`, T1DM and the DES cases to `DI_Probability` with a period of one year, PBD and BD to `DI_LifetimeProbability`. About 150 `DI_Incidence` without a period remain in eight test files of the tree (only W3 warnings; see `docs/pending.md`).
- Units are still implicit (`hasPeriod` in hours, the rest in years, `hasTimeHorizon` as a number).

**Neutral:**
- The conversions of each generator are in `docs/generators/` (approximation D of [ADR-018](adr-018-decision-tree-approximations.md) in the tree; the DES converts everything to a rate).

## Alternatives considered

1. **Reuse `hasPeriod`:** rejected; it belongs to guidelines and is measured in hours.
2. **OWL-Time `time:Duration` and `time:Interval` (option C):** rejected; their values are literals, whereas the temporal quantities of OSDi are parameters with uncertainty.
3. **OWL-Time units now (option B):** deferred to OSDi 1.5, which will import OWL-Time to declare the unit of temporal parameters (`time:TemporalUnit`), with the current unit of each property as default.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phases 3 and 10 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: R13–R15 (tree), H8–H13 (DES), W3 in `TestConceptualValidator`

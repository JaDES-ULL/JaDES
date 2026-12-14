# OSDi-D8: Adverse events

- **Date:** 2026-11-16
- **Status:** Accepted; amended by [OSDi-D13](osdi-d13-adverse-events-in-the-des.md) (the DES simulates the adverse events, and `isOccurrenceOf` sets how long their effects last)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

Strategies cause problems that are not part of the natural history of the disease (diarrhoea from an antibiotic, anaphylaxis, hypoglycaemia from insulin). OSDi could only express a change in the risk of a progression element (an `Effect`), which does not fit a problem that the disease would never produce. An earlier idea was a pathway that requires a strategy.

## Decision

- **Rule for the modeller:** if the problem belongs to the natural history of the disease and the strategy only changes its risk, use an `Effect` of the strategy on that risk; if the strategy causes it, declare an `AdverseEvent`.
- **An `AdverseEvent`** is the event (e.g., "hypoglycaemia due to insulin"), caused by a strategy (`hasAdverseEvent`), with exactly one risk (`hasRiskCharacterization`, a probability per application of the strategy), its one-time payoffs (OSDi-D7) and its own strategies.
- **`isOccurrenceOf`** points to the health problem, which may be a manifestation of the disease or a problem unrelated to it. In this first version, it only identifies the problem: it does not activate the structure of the disease.
- **Each application of the strategy** causes each adverse event with its risk, independently of the outcome of the strategy, unless the strategy fails because of it (`failsIf` the adverse event, OSDi-D5).
- An adverse event may cause death (an `InstantDeathEffect`).
- Complex cases (doses, combinations) are expressed with `hasConditionExpression`.

## Changes in OSDi 1.3

- New class `AdverseEvent` ⊑ `HealthCondition`, disjoint with `Disease` and `ClinicalProgressionElement`, with exactly one `hasRiskCharacterization` on `Parameter` and at most one `isOccurrenceOf`.
- New properties `hasAdverseEvent` / `isAdverseEventOf` (from `Strategy`) and `isOccurrenceOf`.
- `hasRiskCharacterization` and `isRiskCharacterizationOf` admit `AdverseEvent`.

## Consequences

**Positive:**
- Adverse events from trials are represented as reported, with their risk per application.
- It covers the use foreseen for "a pathway that requires a strategy".

**Negative:**
- An adverse event that is also a manifestation does not activate its progression, payoffs or effects.

**Neutral:**
- The DES does not simulate adverse events yet: strategies with adverse events are rejected.
- The tree does not read `hasConditionExpression` in strategies, nor adverse events of the detection strategies of newborn screening (`Unsupported`).

## Alternatives considered

1. **A pathway that requires a strategy:** replaced by `AdverseEvent`, which separates what the strategy causes from the natural history.

## References

- Phases 9 and 16 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D8
- Tests: P47–P49, P65, N31, N32

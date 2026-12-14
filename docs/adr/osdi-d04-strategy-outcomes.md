# OSDi-D4: Outcomes of a strategy

- **Date:** 2026-11-15
- **Status:** Accepted; amended by OSDi 1.4 (OSDi-S7: the next strategy may be a rule of alternatives, not a group) and by [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md) (the DES simulates the outcomes)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

OSDi 1.2 could only say that a line of therapy fails with a probability (`failsIf` a parameter). Real strategies have several mutually exclusive outcomes (success, failure; positive, negative or inconclusive test results), each with its consequences: payoffs, effects, a following strategy, whether it resolves the condition.

## Decision

- **A strategy has mutually exclusive outcomes** (`StrategyOutcome`): treatment outcomes (`SuccessOutcome`, `FailureOutcome`) or detection outcomes (positive, negative or inconclusive).
- **Each outcome declares** its risk (`hasOutcomeRisk`; in detection, one per status of the patient: `hasRiskIfDiseased`, `hasRiskIfNotDiseased`), whether it resolves the health condition, its next strategy, its effects, its payoffs (one-time, OSDi-D7) and its evaluation time (`hasEvaluationTime`, from the start of the strategy).
- **The outcome without a risk** takes the remaining probability; at most one per strategy (per status, in detection).
- **Short forms:** `failsIf` (with `followedOnFailureBy`, `followedOnSuccessBy` and `resolvesOnSuccess`) is a failure and a default success; sensitivity and specificity are a positive and a negative detection outcome. A short form combined with explicit outcomes is incoherent.
- **An inconclusive result** needs a next strategy.
- **`followedByStrategy`** is the scheduled sequence of strategies; the outcomes add the conditional ones.

## Changes in OSDi 1.3

- New classes: `StrategyOutcome`, `TreatmentOutcome` (`SuccessOutcome`, `FailureOutcome`) and `DetectionOutcome` (`PositiveDetectionOutcome`, `NegativeDetectionOutcome`, `InconclusiveDetectionOutcome`).
- New properties: `hasStrategyOutcome` / `isStrategyOutcomeOf`, `hasOutcomeRisk` (with `hasRiskIfDiseased` and `hasRiskIfNotDiseased`), `hasEvaluationTime`, `followedOnSuccessBy`, `followedOnFailureBy`, `resolvesHealthCondition` and `resolvesOnSuccess`.
- `failsIf` applies to any `Strategy`; `followedByStrategy`, `hasCost`, `hasUtility` and `hasEffect` admit outcomes; restrictions `hasStrategyOutcome only …` in detection, follow-up and treatment strategies.

## Consequences

**Positive:**
- Treatment pathways (rescue, relapse, second line) and detection chains (second-tier tests, confirmation) can be expressed.
- Distinctions without effect on the calculation are SKOS categories, not classes.

**Negative:**
- Returning to a strategy already applied is valid knowledge (OSDi-C11), but the tree rejects it: a repetition must be modelled as another strategy.

**Neutral:**
- The DES does not simulate outcomes yet: strategies with outcomes are rejected (`Unsupported`, D14).
- How the tree expands the outcomes is in `docs/generators/decision-tree.md`.

## Alternatives considered

1. **Properties on the strategy instead of a hierarchy of outcome classes:** rejected; each outcome has its own risk, payoffs, effects and next strategy.

## Open questions

- Imperfect confirmation (diagnosis strategies with explicit outcomes, N30).
- Outcomes chosen by applicability conditions.

## References

- Phases 7a and 7b of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D4
- Tests: P42–P46, P58, P70, N23–N26, N33, N34 (tree); B04–B06, N27–N30 (newborn screening); D14 (DES)

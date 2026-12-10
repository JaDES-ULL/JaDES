# OSDi-C6: Risk and duration of the steps of a sequential rule

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

`SequentialCombinationRule` (`hasFirst`, `hasNext`) existed in OSDi, but no generator read it and no file used it. Its meaning was undefined: what the risk of a step measures, and what `hasDuration` means within a sequence.

## Decision

- **The risk of step i+1 is that of moving to it from step i,** while the patient is in step i. When the patient leaves step i, step i ends.
- **`hasDuration` of step i** is its maximum time:
  - Step i+1 has no risk: when the duration of step i runs out, the patient moves to step i+1 (a deterministic change). Example: "early post-infarction" (1 year) → "late post-infarction".
  - Step i+1 has a risk and step i a duration: they compete. If the duration runs out first, the patient leaves the sequence without reaching step i+1. Example: "major depressive episode" (0.5 years) → "treatment-resistant depression" (0.2 per year).
  - Step i has no duration: only the risk counts, and the patient stays in step i until it fires.
- **The first step** is entered from its context, like any other element; **the duration of the last step** makes the patient leave the sequence.

## Changes in OSDi 1.4

- Comments of `SequentialCombinationRule` and `hasDuration`.
- Canonical form (phase 5): each step i → i+1 is a pathway with origin i; a duration is the risk of the pathway (OSDi-A12) or an `ExitTransition` (OSDi-A13); `hasDuration` admits `Pathway`.

## Consequences

**Positive:**
- Staged diseases and time-limited states can be expressed.

**Negative:**
- Dependence on the time spent in a state (F8) cannot be represented by a decision tree: it rejects durations other than 0.

**Neutral:**
- How a patient enters a sequence again, and that a patient is in at most one step at a time, was decided later (OSDi-A11).
- Backward pathways between steps are declared outside the rule (OSDi-C11).

## Alternatives considered

None recorded beyond the cases above, which were confirmed one by one.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, "Decisiones tomadas"; phases 5 and 8.3 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: H15, H16 (DES), R10, R22 (tree)

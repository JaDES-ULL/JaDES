# OSDi-A11: Sequences: one step at a time, and entering again

- **Date:** 2026-12-01
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

OSDi-C6 defined the risk and duration of the steps of a sequential rule. The canonical form ([ADR-015](adr-015-canonical-form.md)) expresses each step i → i+1 as a pathway with origin i. The first expansion of the first step (a pathway from the context, without origin) let a patient enter the first step while already in a later one, and did not say whether a patient may enter the sequence again after leaving it.

## Decision

- **A patient is in at most one step of a sequence at a time.**
- **The pathways towards the first step from outside the sequence require the absence of the other steps** (`requiresAbsenceOf`).
- **A patient may enter the sequence again** after leaving it (e.g., when the duration of the last step runs out).

## Changes in OSDi 1.4

None of its own.

## Consequences

**Positive:**
- Remitting and relapsing sequences are expressible.

**Negative:**
- Detecting backward transitions (F4) must exclude sequences that only move forward (`49145fc`).

**Neutral:**
- Backward pathways between steps are declared outside the rule (OSDi-C11).

## Alternatives considered

1. **The first step requires not having had it (`requiresNoHistoryOf`):** rejected; it assumes that the patient cannot enter the sequence again after leaving it.
2. **The steps supersede each other (`supersedes`):** rejected; it would have to be transitive, it does not cover leaving the sequence, and it would block the declared backward pathways (V8).

## References

- Sections 5.1 (A11) and 6.1 ("Secuencias") of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `5fb824d` and `49145fc`
- Tests: H16 (DES), R10 (tree)

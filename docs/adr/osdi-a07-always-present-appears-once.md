# OSDi-A7: "Always present" means "appears once"

- **Date:** 2026-11-30
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

An element without risk and without pathways is always present in its context (OSDi-C4). The canonical form ([ADR-015](adr-015-canonical-form.md)) must express it as a pathway. The first expansion was a pathway with duration 0, but alone it would happen again every time the element ended (e.g., the first step of a sequence without risk), and a pathway triggered by entering the context failed with an onset age.

## Decision

- **"Always present in its context" means "appears once":** when entering the context or when reaching its onset age.
- **Canonical form:** a pathway with duration 0 (`Constant_Duration0`) that requires not having had the element before (`requiresNoHistoryOf`, new, the opposite of `requiresHistoryOf`). For an acute manifestation, it is a single episode.

## Changes in OSDi 1.4

- New property `requiresNoHistoryOf` and new individual `Constant_Duration0`.
- A pathway that requires both having had and not having had the same element is incoherent (V8, `61d152e`).

## Consequences

**Positive:**
- The expansion works with sequences, onset ages and acute manifestations.

**Negative:**
- None recorded.

**Neutral:**
- In the tree, an element with a pathway of duration 0 is in every branch where its pathway applies; in the DES, the pathway has an infinite hazard and happens as soon as it applies, once (H18).

## Alternatives considered

1. **A pathway with duration 0 alone:** rejected; it would happen again each time the element ended.
2. **A pathway triggered by entering the context:** rejected; it failed with an onset age.

## References

- Sections 5.1 (A7) and 5.5 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `f92a792`, `f8382b3` (vocabulary) and `61d152e` (V8)
- Tests: `TestProgressionNormalizer`; H18 (DES)

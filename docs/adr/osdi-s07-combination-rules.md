# OSDi-S7: Unified combination rules; a group only classifies

- **Date:** 2026-12-04
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4
- **Amends:** OSDi-D2, OSDi-D4

## Context

OSDi had three separate ways to combine items: `ProgressionCombinationRule` for progression elements; `Group` for strategies (as a replacement, all together; as the next strategy, alternatives with proportions); and `hasSubGuidelineCombination` with its modes for composite guidelines. The same modes (alternatives, coexistence, sequence) were duplicated, and a `Group` meant different things depending on where it was used.

## Decision

- **A `CombinationRule` (alternative, coexistent or sequential) combines clinical progression elements, strategies or guidelines** (`hasCombinedItem`; for progressions, also `affectsProgressionElement`).
- Progression and strategy rules are inferred from their members. Composite guidelines are rules; `hasSubGuidelineCombination` and its modes are deprecated.
- **Alternatives choose by proportion or by applicability conditions,** with a null option (`hasNullOption`; `hasNullProgression` is its equivalent name of OSDi 1.3).
- **A `Group` only classifies.** Where a strategy is expected:
  - `hasStrategy` and replacements: a strategy, or a coexistent rule whose members apply together (each one replaces the strategies of its type, OSDi-D2);
  - next strategy: a strategy, or a rule of alternatives, with the proportions of its members and an optional null option, which takes the rest (OSDi-D4).
  
  A group in those places is rejected with a message that explains how to declare the rule.

## Changes in OSDi 1.4

- `CombinationRule` with `hasCombinedItem`; `hasNullOption`; deprecation of `hasSubGuidelineCombination` and its modes.
- Comments of `Group` and of the rules.

## Consequences

**Positive:**
- One vocabulary for the three kinds of combinations, each with a single meaning.

**Negative:**
- The groups of strategies of the test ontologies had to be migrated (P41, P58, N34); a group is now an error where a strategy is expected (N33, N38).
- Not supported yet by JaDES: alternatives by applicability conditions, other kinds of rules as the next strategy, nested rules.

**Neutral:**
- The structural reasoner does not infer progression rules from their members, so JaDES detects them (`OSDiWrapper.isProgressionCombinationRule`).

## Alternatives considered

1. **A single notion of group with an explicit mode** (`Group` only to classify; subclasses for alternatives by proportion or by condition, concurrency and sequence), replacing `ProgressionCombinationRule` and `GuidelineCombinationMode` and taking the rules out of `DiseaseProgressionElement`: deferred to OSDi 1.5, since it breaks existing models.

## References

- Section 5.1b and "Versión" of `docs/archive/osdi-1.4-transitions-plan.md`; phase 9 (case M)
- Commits `ac02b9a` (OSDi) and `f073c25` (JaDES)
- Tests: P41, P58, P70–P77, N33, N34, N38–N41 (tree)

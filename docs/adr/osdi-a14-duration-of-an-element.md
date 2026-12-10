# OSDi-A14: The duration of an element outside a sequence is an exit transition

- **Date:** 2026-11-30
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

`hasDuration` of a step of a sequence was defined by OSDi-C6. Outside a sequence, `hasDuration` of an element had no meaning: the tree ignored it, and the DES never read it.

## Decision

- **`hasDuration` of an element outside a sequence means that the element ends when its duration runs out.**
- **Canonical form:** an `ExitTransition` (new) from the element, with the duration: a pathway that ends its origin without leading to another element.
- **An `ExitTransition` requires an origin** (`hasOrigin some ClinicalProgressionElement`).

## Changes in OSDi 1.4

- New class `ExitTransition` ⊑ `Pathway`.
- `hasDuration`, `hasOnsetAge` and `hasEndAge` admit `Pathway`. In a pathway, `hasDuration` is the time in the origin after which the transition happens.
- `ModelItemWithTemporalConstraints` is no longer disjoint with `Pathway` (`cbe7cfa`): with the extended domains, a pathway with a duration or ages was incoherent (detected by HermiT).

## Consequences

**Positive:**
- Time-limited conditions (an acute episode with a duration, a temporary state) are expressible.

**Negative:**
- A duration is a dependence on the time spent in a state (F8): the tree rejects it, except the duration of an acute episode whose end changes nothing (Evans et al., 1997).

**Neutral:**
- The DES supports it since phase 8.3 (`DurationTimeToEventCalculator`, `DiseaseProgressionExit`; H15).

## Alternatives considered

None recorded: it was marked "to confirm" in table 5.1 and confirmed on 2026-11-30.

## References

- Sections 5.1 (A13, A14), 5.2 and 5.5 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `9c67fc3`, `cbe7cfa`
- Tests: H15 (DES), R22 (tree)

# OSDi-S4: Onset and end ages are a window of ages

- **Date:** 2026-11-01 (conceptual comment: 2026-11-29)
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

The tree used `hasOnsetAge` and `hasEndAge` as times since the start of the model, which is only right when the population starts at age 0 (TT_P20: a population of 20 years and a one-time cost at 30), and it accounted payoffs after death (TT_P21). The comment of `hasOnsetAge` did not state its conceptual meaning.

## Decision

- **`hasOnsetAge` and `hasEndAge` are ages of the individual,** not times since the start of the model. They bound the window in which the element may appear and has an effect.
- **An element without risk appears at its onset age;** when reaching the end age, the element ends.
- **Only what happens between the initial age of the population and death counts.** An onset age lower than the initial age means that the element appeared before the model, so its one-time payoffs are not part of it.

## Changes in OSDi

Comments of `hasOnsetAge` and `hasEndAge` (OSDi 1.3.1, `c178b56`). Since OSDi 1.4 they also apply to pathways: the age of an element is copied to the pathways towards it (OSDi-A16 in table 5.1); a pathway that declares the same age is an error (V15).

## Consequences

**Positive:**
- The same model gives the same result whatever the initial age of the population.

**Negative:**
- Age-dependent risks are only approximated by windows in the tree (F7).

**Neutral:**
- The formulas of the tree (start, end and duration of the window of a leaf) are in `docs/generators/decision-tree.md`.

## Alternatives considered

1. **Times since the start of the model** (previous behaviour of the tree): rejected as a defect (`53a8ddd`).

## References

- Commits `53a8ddd` (tree) and `c178b56` (comments)
- Phase 1, point 3, of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: P17–P23, P59 (tree)

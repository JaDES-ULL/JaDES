# OSDi-C11: Backward transitions and cycles are valid knowledge

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

Many diseases go back and forth: NYHA classes of heart failure go up and down, hepatitis C may remit, a cancer may remit and relapse. OSDi had no explicit position, and the comment of `StrategyOutcome` said that a chain of strategies "cannot go back to a strategy already applied", which is a limitation of the decision tree, not of the knowledge.

## Decision

- **Backward transitions and cycles of transitions are valid knowledge.** They are expressed with pathways with `hasOrigin` in both directions, and with symmetric `supersedes` if the block is needed (OSDi-C7).
- **A generator that cannot represent them rejects them explicitly** (the tree, feature F4).
- **Cycles of `hasSubProgression` are still an error** (V3): they are structural.
- **Sequences:** a sequential rule only describes the progress. A backward pathway between two steps is declared outside the rule, with `hasOrigin`. V4 only checks one-way `supersedes` against `hasNext`; a symmetric pair between steps is valid.
- **Chains of strategies:** going back to a strategy already applied is also valid knowledge. The tree rejects it (N23) as a limitation of its profile, not as an incoherence.

## Changes in OSDi 1.4

Comments of `SequentialCombinationRule` and `StrategyOutcome` (rewritten in phase 2, OSDi 1.3.1).

## Consequences

**Positive:**
- Remitting and relapsing diseases are expressible; whether a type of model suits them is the job of the analyzer ([ADR-016](adr-016-capability-profiles.md)).

**Negative:**
- Detecting backward transitions in the canonical form is subtle (F4 needs to exclude sequences that only move forward, `49145fc`).

**Neutral:**
- The DES supports cycles; the tree does not (F4), and a Markov model would.

## Alternatives considered

None recorded: the previous rule ("cannot go back") was a limitation of the tree written as knowledge.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phases 2, 4 and 6 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: N23 (tree), V3 and V4 in `TestConceptualValidator`, F4 in `TestFeatureExtractor`

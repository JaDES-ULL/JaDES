# OSDi-D9: Relapses and recurrences, without new vocabulary

- **Date:** 2026-11-17
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

Evaluations of acute conditions often include relapses after a response to treatment (e.g., the recurrence of a migraine attack within 24 hours) and long-term recurrences (new episodes). The first proposal was a recurrence property between manifestations.

## Decision

- **A relapse after the response** needs no specific vocabulary: the success of a treatment is followed (`followedOnSuccessBy`) by a `FollowUpStrategy` whose failure is the relapse, with the probability of relapse among the patients who responded, and which may be followed by the treatment of the relapse.
- **A long-term recurrence** is a new episode of the same acute manifestation.
- **The sequence of progression elements** (`hasNext`) is kept for the progression, not for recurrences.

## Changes in OSDi 1.3

Only comments: `FollowUpStrategy` (its old comment was English labelled as `@es`), `followedOnSuccessBy` and `hasFrequency`.

## Consequences

**Positive:**
- Relapses use the existing strategy outcomes (OSDi-D4); no new vocabulary.

**Negative:**
- A relapse that needs to be a clinical element with its own evolution cannot be expressed; it would need a pathway that requires a strategy outcome.

**Neutral (generator conventions):**
- The repeated episodes of an acute manifestation are not a structure of the decision tree: its frequency multiplies the one-time payoffs by the expected number of episodes (since OSDi 1.4, approximation E2 of [ADR-018](adr-018-decision-tree-approximations.md)). The DES simulates them one by one.
- Repeating episodes as a tree structure with a maximum fixed by the generator was rejected: if a maximum of repetitions were needed, it would have to be knowledge in the ontology.

## Alternatives considered

1. **A recurrence property between manifestations:** discarded on 2026-11-17; the outcomes of strategies already express relapses, and recurrences are new episodes.

## References

- Phases 10 and 11 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D9
- Tests: P50, P30, P55, P56

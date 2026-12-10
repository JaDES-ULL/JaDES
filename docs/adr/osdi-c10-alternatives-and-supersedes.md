# OSDi-C10: Alternatives are fixed heterogeneity; `supersedes` is a change over time

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

`OSDi_test.ttl` declared two developments as members of a rule of alternatives and, at the same time, one superseding the other (`TEST_SevereDevelopment supersedes TEST_NormalDevelopment`). Both mechanisms describe different things, and mixing them has no clear meaning: subtypes of a disease, or progression from mild to severe?

## Decision

- **A rule of alternatives describes heterogeneity** (subtypes or courses): each patient receives one of its members when entering the context (the disease or, for the own manifestations of a development, that development), and the assignment stays fixed. It is not a transition.
- **`supersedes` describes a change over time** (OSDi-C7).
- **Both on the same pair are incoherent** (V2 of the conceptual validator).
- "They start distributed and then some progress" is expressed with the rule of alternatives plus a pathway with `hasOrigin` and its risk.

## Changes in OSDi 1.4

Comments of `AlternativeCombinationRule` and `supersedesClinicalProgression`.

## Consequences

**Positive:**
- Each mechanism has one meaning, and the validator detects their mix.

**Negative:**
- `OSDi_test.ttl` had to be migrated: the `supersedes` was removed and the alternatives kept (no result changed, since the tree ignored `supersedes`).

**Neutral:**
- How the member is chosen, and the proportions, were decided later (OSDi-A17).

## Alternatives considered

None recorded: the decision separates two mechanisms that were already distinct.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phase 10, point 2, of `docs/archive/osdi-1.4-transitions-plan.md`
- Commit `9429235` (migration of `OSDi_test.ttl`); V2 in `TestConceptualValidator`

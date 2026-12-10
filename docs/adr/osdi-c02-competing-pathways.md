# OSDi-C2: Several pathways towards the same element are competing risks

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

An element may be reached through several pathways that apply to the same patient at the same time. Example: in type 1 diabetes, end-stage renal disease from microalbuminuria and from macroalbuminuria. OSDi did not say how they combine.

## Decision

- **Several applicable pathways towards the same element are independent competing risks:** their hazards add up, and the first event wins.
- It is a conceptual statement, valid for every type of model. Each generator represents or approximates it according to its profile (feature F2, [ADR-016](adr-016-capability-profiles.md)).
- Adding hazards requires expressing each risk as a rate: the conversions depend on what each risk measures (OSDi-C8).

## Changes in OSDi 1.4

Comment of `Pathway`.

## Consequences

**Positive:**
- The risks from different studies or subgroups combine without inventing a joint risk.

**Negative:**
- With OSDi-C1, an OR expressed with several pathways accumulates their risks for a patient who meets the conditions of more than one.

**Neutral:**
- The DES already treated pathways as competing processes, but shared the random number between the pathways of an element, so it took the largest risk instead of the sum; fixed by the cumulative hazard scheduler ([ADR-017](adr-017-cumulative-hazard-scheduler.md)).
- The tree approximates it with 1 − Π(1 − pᵢ) (approximation A, [ADR-018](adr-018-decision-tree-approximations.md)).

## Alternatives considered

None recorded: competing risks is the standard interpretation of several independent hazards.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, "Decisiones tomadas"
- Tests: H1 (DES), R03 (tree)

# OSDi-S3: Time horizon

- **Date:** 2026-11-17
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

The tree ignored `hasTimeHorizon` (each leaf counted its whole life), and the DES rounded it to whole years. Evaluations of acute conditions use short horizons (24 hours in Evans et al., 1997).

## Decision

- **`hasTimeHorizon`** is measured in years from the start of the model; only what happens within it is evaluated.
- **Without a horizon,** the whole life.
- **A non-positive horizon is incoherent** (`MalformedOSDiModelException`).

## Changes in OSDi

Comment of `hasTimeHorizon` (English and Spanish), in OSDi 1.3.

## Consequences

**Positive:**
- Short horizons are expressible, and the tree and the DES evaluate the same period.

**Negative:**
- The DES still rounds the horizon to whole years, with a warning: 24 hours become 0 (pending).

**Neutral:**
- In the tree, the horizon limits the life years of each leaf, and through them the annual payoffs, the QALYs and the later one-time payoffs. It is also the period that converts times to event and rates into probabilities (OSDi-D6, OSDi-C8).

## Alternatives considered

None recorded.

## References

- Phase 11 of `docs/archive/osdi-1.3-design.md`
- Commit `407ba99`
- Tests: P51, P52 (tree)

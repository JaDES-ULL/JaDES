# OSDi-D7: One-time utilities are QALY losses

- **Date:** 2026-11-15
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

Acute events (an attack, an adverse event, the outcome of a treatment) cause a loss of quality of life that the evidence usually reports as a QALY loss per episode, not as an annual utility. OSDi had one-time costs (`appliesOneTime`), but the meaning of a one-time utility was not stated.

## Decision

- **A one-time utility is a QALY loss** that happens once: when a strategy or an outcome is applied, or when an acute manifestation appears.
- **Several one-time payoffs of the same item are added.**
- **A negative QALY loss is a gain,** and it is accepted as it is (decided in phase 12, Evans et al., 1997).
- **An acute manifestation has payoffs per episode;** annual payoffs make no sense for it, and they are ignored with a warning.

## Changes in OSDi 1.3

Only comments: `appliesOneTime`, `isDisutility` and `AcuteManifestation`.

## Consequences

**Positive:**
- QALY losses per episode from the evidence are used as they are.

**Negative:**
- Annual payoffs of an acute manifestation are ignored (with a warning) instead of rejected.

**Neutral:**
- The DES uses only the first one-time payoff of an acute manifestation, with a warning; the tree adds all of them (divergence pending in the DES).

## Alternatives considered

None recorded: the decision made explicit what the evidence reports.

## References

- Phases 3, 7a and 12 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D7
- Tests: P28, P29, P43, P69

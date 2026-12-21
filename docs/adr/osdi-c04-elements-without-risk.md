# OSDi-C4: Elements without risk and elements only reachable through pathways

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

OSDi 1.3 already gave a meaning to a progression element without risk: always present in its context, or the default member of a group of alternatives. With pathways, a new case appears: an element with pathways but without a risk parameter, when no pathway applies. Example: angina without coronary heart disease in type 1 diabetes; mastoiditis without otitis media.

## Decision

- **Without parameter and without pathways,** the semantics of OSDi 1.3 is kept: the element is always present in its context, or it is the default member of a group of alternatives.
- **With pathways and without parameter,** the element is unreachable outside the conditions of its pathways. That is what a conditional pathway means, and it does not deserve a warning.
- **The validator warns (W4) only if the element is unreachable in every context** (e.g., all its pathways require elements that never appear).

## Changes in OSDi 1.4

Comments of `Pathway` and `hasRiskCharacterization`.

## Consequences

**Positive:**
- Conditional elements are expressed without a warning, so the real problems (W4) stand out.

**Negative:**
- W4 needs a fixed-point computation of reachability (phase 4).

**Neutral:**
- "Always present" was later made precise as "appears once" (OSDi-A7).
- If all the pathways and risks of an element belong only to other models of the ontology, it is not an element without risk but an error (V17, [ADR-024](adr-024-knowledge-of-a-model.md)).

## Alternatives considered

1. **Warn whenever an element is unreachable in some context** (the first recommendation): rejected; it would fill with warnings T1DM, Coco and the DES cases, where conditional elements are intended.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phase 4 of `docs/archive/osdi-1.4-transitions-plan.md` (W4)
- Related: OSDi-A7, OSDi-A17

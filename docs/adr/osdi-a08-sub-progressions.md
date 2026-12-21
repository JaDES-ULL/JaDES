# OSDi-A8: Sub-progressions in the canonical form

- **Date:** 2026-11-30 (several parents: changed on 2026-12-01 and 2026-12-21)
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

`hasSubProgression` relates an element to the elements that only happen within it (e.g., the manifestations of a development). The canonical form ([ADR-015](adr-015-canonical-form.md)) must say what it means in terms of pathways, also when a sub-progression has several parents.

## Decision

- **`hasSubProgression` is kept:** it is the relation of context, not a short form.
- **Its expansion:** each pathway towards the child requires the parent; every pathway that ends the parent also ends the child (`endsClinicalProgression`).
- **A sub-progression with several parents appears in the context of any of them, once.** Each pathway towards it requires one parent, and it is repeated for each of the other parents, with precedence over the previous ones (`overridesPathway`), so that its risk applies only once even if several parents are present.
- **A pathway that already requires any of the parents is canonical:** it is neither repeated nor changed, so it only applies with the parents it requires (e.g., the risk of a hearing loss in each form of a disease). If the individual presents several parents and each one has its own pathway, they are different risks that compete, as any others ([OSDi-C2](osdi-c02-competing-pathways.md)), unless one overrides the other.
- An `InstantDeathEffect` whose element does not belong to an identifiable disease of the model is not normalized.

## Changes in OSDi 1.4

None of its own: it uses `endsClinicalProgression` and `overridesPathway` (OSDi-A9, OSDi-C3).

## Consequences

**Positive:**
- The tree and the DES read sub-progressions in the same way.

**Negative:**
- Several parents multiply the derived pathways.

**Neutral:**
- In the DES, a pathway may require a development since it simulates them ([OSDi-A22](osdi-a22-development-is-a-form-of-the-disease.md)).

## Alternatives considered

1. **The child requires all its parents (AND):** written first in table 5.1; replaced in phase 7, since it changed the expected results of S18, where the sub-progression should appear with any of its parents.

## References

- Sections 5.1 (A8) and 5.5 of `docs/archive/osdi-1.4-transitions-plan.md`; section 7.1 ("Subprogresión con varios padres")
- Tests: S18, R28, R29 (tree), D30, D74 (DES), `TestProgressionNormalizer`

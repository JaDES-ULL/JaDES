# OSDi-C7: Origin of a pathway, and the meaning of `supersedes`

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

Chained transitions (fibrosis F2 → F3) were expressed in T1DM as `requires ALB1` plus `ALB2 supersedes ALB1`. `supersedesClinicalProgression` had no precise meaning: the DES removed the superseded element and blocked it forever, also in symmetric pairs, so in T1DM only the first cardiovascular event could happen.

## Decision

- **`hasOrigin F`** (new): the pathway requires the patient to be in F and ends F when it fires. It does not prevent F from appearing again by another way.
- **`E supersedes F`** means that:
  1. any arrival at E ends F, by any way; and
  2. while the patient has E, F cannot appear.
  
  It is needed besides `hasOrigin` when E is reached by a pathway that does not leave F (the cardiovascular events of T1DM, which require coronary heart disease), and to prevent F from appearing again by its own risk.
- **Symmetric pairs:** the block (2) does not apply if F also supersedes E. A symmetric pair means "the last one replaces the previous one" (angina → infarction → heart failure in T1DM); a one-way pair, an irreversible exclusion (end-stage renal disease supersedes microalbuminuria).

## Changes in OSDi 1.4

- New property `hasOrigin` (domain `Pathway`, range `ClinicalProgressionElement`; functional: several origins are several pathways).
- Comment of `supersedesClinicalProgression`.
- Canonical form (phase 5, OSDi-A9 and A10): every pathway towards E ends F (`endsClinicalProgression`); in a one-way pair, every pathway towards F requires the absence of E (`requiresAbsenceOf`).

## Consequences

**Positive:**
- Chained transitions have a direct expression, and `supersedes` a precise one.
- Repeated events that replace each other (symmetric pairs) are possible.

**Negative:**
- The results of T1DM in the DES changed when phase 8.3 applied it.

**Neutral:**
- The DES follows it since phase 8.3 (H17); the tree reads it through the canonical form (R04, R09), with the approximations B and C1 of [ADR-018](adr-018-decision-tree-approximations.md).
- A pair that is both alternative and superseding is incoherent (OSDi-C10).

## Alternatives considered

1. **Block also in symmetric pairs** (previous behaviour of the DES): rejected, since it prevents events that replace each other. The inventory records the chosen semantics as "option b".

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, "Decisiones tomadas" (C7 and `supersedes`); phases 3, 5 and 8.3 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: H14, H17 (DES), R04, R09 (tree)

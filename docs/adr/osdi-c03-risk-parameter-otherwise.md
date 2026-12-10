# OSDi-C3: The risk parameter of an element applies when no pathway does

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

An element may have both its own risk parameter (`hasRiskCharacterization`) and pathways with conditions. Example: in type 1 diabetes, end-stage renal disease has a general incidence and pathways from microalbuminuria and macroalbuminuria. The DES made them compete: the general parameter applied to everyone, also to patients with nephropathy, who then got two risks.

## Decision

- **The risk parameter of an element is its risk when the patient does not meet the conditions of any of its pathways.**
- If the patient meets the conditions of one pathway, the risk of that pathway applies **instead of** the parameter, not in addition to it. If the patient meets those of several pathways, they compete (OSDi-C2).
- This lets the knowledge state the risk of each subgroup as the evidence reports it. Expressing a conditional risk as a relative risk on the general risk would be preferable, but the evidence often reports only the risk of each subgroup.

## Changes in OSDi 1.4

- Comment of `Pathway`.
- Canonical form (phase 5, OSDi-A4 in table 5.1): the parameter becomes a derived pathway, overridden by the others with the new property `overridesPathway`.

## Consequences

**Positive:**
- Subgroup risks are used as reported, without double counting.

**Negative:**
- A pathway without conditions always applies and cancels the parameter: the conceptual validator warns (W5).
- A pathway that only requires an intervention replaces the parameter in the patients who receive it; if the intervention also has an `Effect` on the parameter, the validator warns (W1).
- The results of T1DM in the DES changed (ESRD, ALB2, LEA) when phase 8.1b applied this decision.

**Neutral:**
- In the tree, a pathway overridden by an applicable one does not count (`docs/generators/decision-tree.md`).

## Alternatives considered

1. **The parameter and the pathways compete** (previous behaviour of the DES): rejected; it counts twice the risk of the patients with the condition of a pathway.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, "Decisiones tomadas"; phases 5 and 8.1 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: H5 (DES), R07 (tree)

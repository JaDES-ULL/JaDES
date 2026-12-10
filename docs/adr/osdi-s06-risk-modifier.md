# OSDi-S6: Risk modifiers are part of the risk, not effects

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

In T1DM, the risk of several complications depends on HbA1c: risk = p × (HbA1c / 10)^β. The DES accepted a probability and a relative risk together as a joint risk (`PROBABILITY_RR`), and a pathway with two `hasParameter` (a probability and a relative risk) broke the rule "exactly one base risk" of the conceptual validator (V7).

## Decision

**Option b:** a new property `hasRiskModifier` (domain `ClinicalProgressionElement ⊔ Pathway`, range `Parameter`).

- A risk modifier is a relative parameter (relative risk, hazard ratio, odds ratio, factor), usually dependent on attributes of the patient, that modifies the base risk according to its type, with the operations of OSDi-D3.
- **It is not an `Effect`:** it is part of the risk equation. The effect of an intervention acts on the attribute (e.g., HbA1c), not on the modifier.
- The base risk goes in `hasRiskCharacterization` (element) or `hasTransitionRisk` (pathway). V7 requires exactly one base risk, and relative modifiers.
- The modifiers of an element are copied to its pathways (OSDi-A3 in table 5.1).

## Changes in OSDi 1.4

New property `hasRiskModifier` (subproperty of `hasParameter`).

## Consequences

**Positive:**
- Parameters are represented as they come from the evidence (base risk and relative risk), and V7 needs no exceptions.

**Negative:**
- T1DM had to be migrated (CHD, NEU, ALB1, ALB2 and the pathway ALB1 → ALB2, phase 8.6).

**Neutral:**
- A modifier that depends on an attribute is feature F9: the tree rejects it, the DES supports it.

## Alternatives considered

1. **Option a, V7 admits "probability + relative risk" as a short form,** with the relative risk applied to the probability: rejected; the validator would need exceptions, and the relative risk is a different piece of evidence.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 7, point 3, and "Decisiones tomadas"
- Tests: R16, R17, R23 (tree), H12 (DES)

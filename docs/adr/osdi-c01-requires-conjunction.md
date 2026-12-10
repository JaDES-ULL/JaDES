# OSDi-C1: Several conditions of a pathway are combined with AND

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

A `Pathway` may declare several `requires`. OSDi did not say whether they are combined with AND or OR, and the DES combined the required progressions with AND but the required interventions with OR. Example: end-stage renal disease from microalbuminuria **and** hypertension.

## Decision

- **All the conditions of a pathway are combined with AND,** also when they are interventions. Since OSDi 1.4, this includes `requires`, `requiresHistoryOf` (OSDi-C5) and the other conditions of the canonical form (`requiresAbsenceOf`, `requiresNoHistoryOf`, the origin).
- **An OR is modelled with several pathways.** Their risks then compete (OSDi-C2): a patient who meets the conditions of more than one gets the sum of their risks. An OR "with a single risk" cannot be expressed with pathways; it would need new vocabulary, which is not foreseen.

## Changes in OSDi 1.4

Comments of `Pathway` and `requires`.

## Consequences

**Positive:**
- One reading of a pathway, for every type of model.

**Negative:**
- No test ontology had a pathway with several interventions, so nothing changed; but an OR between interventions now needs several pathways.

**Neutral:**
- The DES combined interventions with OR; it follows C1 since phase 8.1b (case H7).

## Alternatives considered

1. **OR between the conditions:** rejected; AND is the usual meaning of "the pathway applies to patients with A and B", and OR is still expressible with several pathways.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, sections 6 and "Decisiones tomadas"; phase 8.1 of `docs/archive/osdi-1.4-transitions-plan.md`
- Related: OSDi-C2, OSDi-C3, OSDi-C5

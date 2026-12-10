# OSDi-C5: `requires` means "present now"; history is `requiresHistoryOf`

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

`requires` did not say whether the required element must be present when the pathway applies or must have been present at some time. It matters for chronic elements that end or are superseded (in T1DM, if `requires ALB1` meant "had it once", a patient in ALB2 would keep the risk of ALB1 → ESRD as well as that of ALB2 → ESRD), and for acute manifestations, which never stay in the state of the patient (in the DES, a pathway that required an acute manifestation never fired, without a warning: mastoiditis after otitis media in Coco, 2007).

## Decision

- **`requires` always means "present now",** whatever the type of element:
  - Chronic manifestation, stage or development: the patient has it at that moment. One that was superseded or cured no longer counts.
  - Acute manifestation: during the episode. The pathway describes a complication of the episode and is evaluated at each one, with a risk per episode (OSDi-C8). Examples: mastoiditis during an otitis media, sepsis during a pneumonia.
- **History is expressed with `requiresHistoryOf`** (new): the patient has had the element at some time, present or not. It applies to acute and chronic elements, also to those superseded or cured. Example: a previous myocardial infarction increases the risk of heart failure years later.
- With OSDi-C1, all the `requires` and `requiresHistoryOf` of a pathway are combined with AND.

## Changes in OSDi 1.4

- New property `requiresHistoryOf` (domain `Pathway`, range `ClinicalProgressionElement`).
- Comment of `requires`.
- Canonical form (phase 5): a pathway that requires an acute manifestation is triggered by it (`isTriggeredBy`, OSDi-A5); its opposite, `requiresNoHistoryOf`, was added for OSDi-A7.

## Consequences

**Positive:**
- Complications of an episode and dependence on history are both expressible, and distinct.
- Dependence on history is a feature of the analyzer (F6): the tree supports it (the path is the history); a Markov model would need tunnel states.

**Negative:**
- None recorded.

**Neutral:**
- The DES already followed this semantics for chronic elements; for acute ones it was fixed in phase 8.5 (case H22).

## Alternatives considered

1. **"Has had at least one episode before" for acute manifestations** (the first recommendation): replaced by "during the episode", which is what a complication means; history became a property of its own.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phases 3, 5 and 8.5 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: H22, H23 (DES), R01, R05, R06 (tree)

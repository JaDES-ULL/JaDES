# OSDi-D5: A strategy may fail when a health condition appears

- **Date:** 2026-11-19 (the range of `failsIf` changed on 2026-11-15)
- **Status:** Accepted; amended by [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md) (the DES simulates `failsIf`)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

`failsIf` only admitted a parameter (the probability of failure). Some strategies fail because something happens: a complication, the progression of the disease, an adverse event that makes the patient abandon the treatment.

## Decision

- **The failure condition of `failsIf` is a parameter or a health condition** (including an adverse event, OSDi-D8).
- **With a health condition, the failure happens when the condition appears,** at T = MAX(start of the strategy, onset of the condition). The strategy is paid until T, the payoffs of the failure apply at T, and the next strategy starts at T. If the condition does not appear before death, the failure does not happen.
- Without an onset (or with an adverse event, which happens when the strategy is applied), the failure happens at the start of the strategy.

## Changes in OSDi 1.3

- `failsIf`: range `Parameter` → `HealthCondition or Parameter`.
- `causesFailOf`, its inverse: domain `HealthCondition or Parameter`, range `Strategy`. Fixed in phase 17: its old domain and range restricted the effective range of `failsIf` to `Parameter`, which made the ontology incoherent with P45, P48 and P61 (found by HermiT).
- Comments of `failsIf` and `causesFailOf`.

## Consequences

**Positive:**
- Failures caused by the evolution of the disease or by an adverse event are expressed directly, without inventing a probability.

**Negative:**
- In a decision tree, the moment of the failure is approximated by the onset age of the condition (the tree has no time for the appearance of an element without an onset age).

**Neutral:**
- The DES does not simulate outcomes yet, so it rejects `failsIf`.

## Alternatives considered

1. **The failure always happens at the start of the strategy** (first implementation, phase 7a): replaced in phase 13, since the onset age of the condition was ignored.

## References

- Phases 7a, 13 and 17 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D5
- Commit `11ff4f7` (`causesFailOf`)
- Tests: P45, P48, P61

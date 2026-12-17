# OSDi-D11: Detection properties belong to detection strategies

- **Date:** 2026-11-15 (recorded as D11 on 2026-11-16)
- **Status:** Accepted; amended by OSDi-D15 (the DES tests the patients and diagnoses them)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

In OSDi 1.2, both a detection intervention and a detection strategy could declare `detects`, `hasSensitivity`, `hasSpecificity` and `hasTemporaryThreshold`. After OSDi-D1, the disease detected by an intervention is its target, so `detects` in an intervention was redundant and could contradict it. After OSDi-D2, the arms of a screening model differ by their detection strategies.

## Decision

- **One way to model detection:** the detection properties (`detects`, sensitivity, specificity and temporary threshold) belong to the detection strategies; the disease detected by an intervention is its target (OSDi-D1). A detection intervention that declares them is incoherent.
- **Diagnosis strategies are perfect confirmations;** the other detection strategies (screening, second-tier tests) are tests that branch over their results (OSDi-D4).

## Changes in OSDi 1.3

- `detects`, `hasSensitivity` and `hasSpecificity`: domain `DetectionStrategy`; `hasTemporaryThreshold`: domain `ScreeningStrategy`; `isDetectedBy`: range `DetectionStrategy`.
- The restrictions on these properties are removed from `DetectionIntervention` and `ScreeningIntervention`.
- Comments of `detects`, `hasSensitivity`, `hasSpecificity`, `isDetectedBy`, `DiagnosisIntervention` and `ScreeningIntervention`.

## Consequences

**Positive:**
- The target of the intervention and the detected disease cannot contradict each other.
- The arms of a screening model differ only by their strategies (OSDi-D2).

**Negative:**
- Models of OSDi 1.2 must be migrated: the published `PBD.ttl` of OSDi 1.1 declared these properties in interventions (replaced when OSDi 1.3 was published).
- An imperfect confirmation (a diagnosis strategy with its own sensitivity and specificity) cannot be expressed yet: such outcomes are rejected (N30).

**Neutral:**
- HermiT detects these cases as incoherences (N20, N22), because `DetectionStrategy` and `Intervention` are disjoint.
- In the DES, detection is only partly implemented: the sensitivity and specificity are read from the strategy of the arm, but tests are not scheduled yet.

## Alternatives considered

None recorded beyond keeping both options, which allowed the contradiction.

## Open questions

- What happens to the false negatives of the screening (late clinical diagnosis, death without diagnosis, false sense of security). Trees diagnose them as without screening since phase 9 of the OSDi 1.4 plan; it blocks detection in the DES.

## References

- Phases 6, 7b and 8 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D11
- Tests: B01–B06, N20–N22, N27–N30 (newborn screening); D12, D13 (DES)

# OSDi-D1: Target of an intervention

- **Date:** 2026-11-15 (refined on 2026-11-23 and 2026-11-24)
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

In OSDi 1.2, an intervention belonged to a disease (`hasIntervention` from `Disease`), and JaDES did not read it: interventions were applied from the start to the whole population. Many evaluations, however, start with patients who already present something: a migraine attack, a stage of a disease. The moment when the intervention is applied, and to whom, was not stated anywhere.

## Decision

- **Each intervention declares exactly one target:** the disease or an element of its progression (`isInterventionOf`, or its inverse `hasIntervention`).
- **Time 0 is the moment when the intervention is applied.** Every patient presents the target, and the intervention is active during the whole model. With an acute target, every patient starts with an episode.
- **The compared interventions have the same target.**
- **The target of a detection intervention** is the disease that it detects, and it applies to the population at risk, not only to those who present it.
- **Within a model:** only the targets included in the model count, since an ontology may contain several models. An intervention without a target in the model is assumed to target the disease, with a warning. More than one target in the model, a target that is neither the disease nor one of its progression elements, and compared interventions with different targets are incoherent (`MalformedOSDiModelException`).

## Changes in OSDi 1.3

- `hasIntervention`: domain `Disease` → `HealthCondition`; `isInterventionOf`: range `Disease` → `HealthCondition`.
- `Intervention`: exactly one `isInterventionOf` on `HealthCondition` (qualified cardinality).
- Comments of `hasIntervention` (English and Spanish), `isInterventionOf` and `Intervention`.

## Consequences

**Positive:**
- Models that start with an acute episode or a given stage can be expressed (e.g., Evans et al., 1997, starts in the migraine attack).
- The population describes the patients at time 0, so there is no need to activate the intervention in the middle of the model.

**Negative:**
- An intervention cannot be shared between models of different diseases: a complete reasoner would infer that the diseases are the same individual (found in phase 17; the test ontologies have their own interventions per case since then).
- Screening panels (one test for several diseases) do not fit: each intervention has one target.

**Neutral:**
- Generators read the target in both directions (`InterventionTargets.resolve`), since the structural reasoner does not infer inverse properties.
- Generator conventions (see `docs/generators/`): the tree evaluates the episode at time 0 of an acute target, whereas the DES also simulates the following ones (accepted divergence, P64); stages, manifestations of a development and targets with an onset or end age are rejected by both generators; developments, also by the DES.

## Alternatives considered

1. **Activate the intervention when its target appears, in the middle of the simulation:** rejected (phase 14). It belongs to a budget impact analysis, not to a cost-effectiveness analysis, where time 0 is the moment when the intervention is applied.
2. **"The intervention is applied at each appearance of its target":** the first wording of D1, replaced on 2026-11-24 by the semantics of time 0.

## Open questions

- Target in a manifestation of one or several developments: which developments the patient presents.
- Screening panels.

## References

- Phases 4, 14 and 15 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D1
- Commits `feffb5b` (comment of `hasIntervention`), `db77c84` (acute target in the tree), `2027dd4` (target with an age restriction)
- Tests: I03, I04, N14–N16, N35, P62, P64 (tree); D04–D08 (DES)

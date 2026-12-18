# OSDi-D15: Detection in the DES

- **Date:** 2026-12-17
- **Status:** Accepted; amends OSDi-D11 (the DES tests the patients and diagnoses them). Decision 9, partly done: the courses of the strategies of the disease and its developments are supported, and start at the diagnosis (P-22, D66); the explicit detection outcomes are supported in the chains of detection strategies of the screening arm, which follow the semantics of the tree, and the effects of an outcome on parameters apply for life to the patients whose chain goes through it (P-22, D72)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4 (vocabulary of OSDi-D2, OSDi-D11)

## Context

Up to OSDi 1.4, the DES read the sensitivity and specificity of a detection intervention from the detection strategy of its arm (OSDi-D11). It did not test the patients, nor apply the costs of the detection strategies. Every patient was diagnosed from the start. So the strategies of the disease applied from time 0 in both arms of a screening model, and the false positives paid the diagnosis cost of `HEALTHY`, which is 0 (P-22).

Newborn screening decision trees already have a complete semantics of detection (`docs/generators/decision-tree.md`, "Newborn screening"). P-25 listed the decisions the DES still needed. Phase 1 of P-22 makes the DES follow those semantics. The only exception is the clinical diagnosis, which the tree simplifies.

OSDi 1.4 has no property for the probability of diagnosis of a manifestation. `HAS_PROBABILITY_OF_DIAGNOSIS`, which an old comment of the DES read, does not exist.

## Decision

1. **Newborn screening models.** A model with a screening intervention is a newborn screening model, and only these detect the disease. In other models there is no detection, and everything applies from the start (D9 does not change). JaDES does not reuse `ScreeningIntervention` and `DiagnosisIntervention` of the core. `OSDiDetectionIntervention` already extends `OSDiIntervention`, and a process of the patient (`DESDetectionProcess`) performs the detection.
2. **Latent disease.** The disease and its developments are latent. Every patient starts undiagnosed, and the follow-up and treatment strategies of the disease and its developments only apply once the patient is diagnosed. Their one-time payoffs are paid at the diagnosis or, for a development that appears later, at its onset. The manifestations are visible: their strategies apply from their onset.
3. **Screening arm.** Every patient is tested at time 0 with the sensitivity and specificity of the screening strategy of the arm (`SCREEN`). The test pays the own costs of the screening intervention by their category (`ScreeningInterventionCosts`, P-25), plus the costs of the screening strategy:
   - A `ScreeningCat` or uncategorized cost is a screening cost.
   - Any other category is an ordinary cost of the intervention, also at time 0.
   - A `DiagnosisCat` cost is ignored, with a warning.
4. **Positives.** True and false positives pay the diagnosis (`DIAGNOSIS`): the own costs of the disease with `DiagnosisCat`, plus the costs of the diagnosis strategy of the arm. Only the true positives are diagnosed.
5. **Diagnosis at time 0.** The false negatives and the diseased patients of the arm without screening are diagnosed at time 0 if the disease has its own diagnosis strategy, and they pay it. In the screening arm, this is the strategy of the disease without the replacements of the arm; in the other arm, the one of the arm.
6. **Clinical diagnosis.** Otherwise, the patients are diagnosed clinically:
   - It happens at each onset of a manifestation whose strategies in the arm include a `DiagnosisStrategy` that detects the disease (or does not say which disease it detects).
   - Its probability is the sensitivity of that strategy, or 1 if the strategy does not define it.
   - Each onset has its own common random number, so the false negatives of the screening arm are diagnosed exactly when the same patients are diagnosed without screening.
   - The patient pays then the own diagnosis costs of the disease and the costs of that strategy.

   This uses the sensitivity because OSDi 1.4 lacks a probability of diagnosis. P-80 proposes one for OSDi 1.5. The tree ignores that sensitivity: it diagnoses at the first such manifestation (P-81).
7. **Effects of the screening intervention.** They apply only to its true positives: on parameters, on mortality and its instant deaths. The result of the test is a common random number of the patient, so it is known before the test is notified. The effects of the intervention of the arm without screening apply to the whole arm, as in the tree.
8. **Costs of the detection strategies.** These are their own costs and those of their health technologies (`StrategyCosts`). One-time costs apply at the detection, and annual costs from then on. A guideline without frequency applies N·c at the detection. The utilities of the detection strategies are not used, as in the tree.
9. **Not supported yet** (`Unsupported`, `TODO(P-22)`):
   - courses of the strategies of the disease or its developments: outcomes, adverse events, guidelines and rules of alternative strategies;
   - a target other than the disease;
   - explicit detection outcomes;
   - adverse events of the detection strategies;
   - guidelines of the detection strategies with frequency, start offset, application ages or sub-guidelines.

## Changes in OSDi

None. P-80 proposes a probability of diagnosis of a manifestation for OSDi 1.5.

## Consequences

**Positive:**
- The DES evaluates screening models with the semantics of the trees, including the clinical diagnosis and the false negatives.
- The costs of the detection strategies and the own costs of a screening intervention are classified in the same way in both generators.

**Negative:**
- Until the fix of the core defect, a false positive pays the costs of the diagnosis strategy, but not the own diagnosis costs of the disease, since the core charges those of `HEALTHY`.
- The probability of the clinical diagnosis is the sensitivity of a strategy, which is a property of a test, not of a manifestation (P-80).
- A false sense of security after the screening and a death without diagnosis are not represented (P-24), as in the tree.

**Neutral:**
- The detection process is combined with the courses of the strategies (`CompositePatientProcess`).
- The DES may diagnose at a later manifestation if an earlier one does not diagnose. The tree diagnoses at the first one, so the two generators may differ when the sensitivity is below 1 (P-81).

## Alternatives considered

1. **Reuse `ScreeningIntervention` and `DiagnosisIntervention` of the core:** rejected. They would have to extend `OSDiIntervention` too, and they cannot pay the costs of the strategies of the arm.
2. **Clinical diagnosis without probability (always at the first manifestation), as in the tree:** rejected, since the sensitivity of the diagnosis strategy is available, and the DES simulates each onset.
3. **Keep every patient diagnosed from the start:** rejected, since it ignores the main benefit of screening, the earlier start of the strategies.

## References

- P-22, P-24, P-25, P-80, P-81
- [OSDi-D2](osdi-d02-strategy-replacement.md), [OSDi-D11](osdi-d11-detection-properties.md)
- `docs/generators/decision-tree.md` ("Newborn screening") and `docs/generators/des.md`
- Tests: D58–D62 (`TestDESDetection`)

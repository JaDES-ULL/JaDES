# OSDi-D3: Semantics of the magnitude of an effect

- **Date:** 2026-11-13
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

A generic `Effect` modifies a parameter with a magnitude (`hasEffectMagnitude`), but OSDi did not say how. Each generator applied one fixed operation per effect, and in the DES several effects on the same parameter overwrote each other. Evidence reports effects in different ways (relative risks, hazard ratios, odds ratios, differences), and each one acts differently.

## Decision

The operation depends on the `DataItemType` of the magnitude **and** on that of the affected parameter:

| Magnitude | Operation |
|---|---|
| `DI_Factor`, `DI_Ratio` | Multiplies: x·m |
| `DI_RelativeRisk`, `DI_HazardRatio` on a probability | Acts on the equivalent rate: 1 − (1 − p)^m |
| `DI_HazardRatio` on a time to event | Multiplies its hazard; with an exponential time, divides the mean: T/m |
| `DI_OddsRatio` on a probability | Multiplies the odds: p·m / (1 − p + p·m) |
| `DI_MeanDifference` | Subtracts: x − m |
| `DI_Continuous_Variable` and any absolute type | Replaces: m |

- **A relative type always operates,** even if it has the same type as the parameter (a relative risk on a relative risk multiplies).
- **To multiply a probability linearly,** the magnitude is a `DI_Factor`.
- **Several effects on a parameter** apply in the order replace → multiply (factors, rates, odds) → subtract. Two replacements of the same parameter are incoherent.
- **The subclasses of `Effect` keep their own operation:** instant death replaces, life expectancy reduction subtracts, increased mortality rate multiplies.

## Changes in OSDi 1.3

- New individuals `DI_HazardRatio` (STATO_0000677) and `DI_OddsRatio` (STATO_0000182).
- Comments of `Effect` and `hasEffectMagnitude`.

## Consequences

**Positive:**
- The parameters and effects are represented as they come from the evidence ([ADR-012](adr-012-osdi-conceptual-model.md)).
- The tree and the DES share the operations (`ModifierOperation`) and the order (`EffectWrapper.sortForParameter`).
- The same operations apply to the risk modifiers of OSDi 1.4 (`hasRiskModifier`).

**Negative:**
- The rate conversion assumes a constant rate within the period of the probability.
- Linear operations on a probability may produce values out of [0, 1]; they are not truncated. A warning is logged when the expected values give a result out of [0, 1], and the DES warns about the first sampled value out of range (P-69, 2026-12-12).

**Neutral:**
- Generator conventions (warnings, rejections of a relative risk on a time to event, etc.) are in `docs/generators/common.md`.

## Alternatives considered

1. **One fixed operation per effect** (previous behaviour): rejected; it cannot represent the different measures of the evidence.
2. **Choose the formula by comparing the sources of the parameter and of the magnitude** (e.g., multiply linearly if both come from the same study and period): rejected; the modeller declares a `DI_Factor` instead.
3. **Truncate linear results to [0, 1]:** rejected; it would hide errors of the data.

## References

- Phase 2 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D3
- Tests: P24, P25, P27, N08–N12, P26 (tree); `TestModifierOperation`, `TestEffectOperationResolution`; D01 (DES)

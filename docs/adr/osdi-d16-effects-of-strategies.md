# OSDi-D16: Effects of the strategies in the DES

- **Date:** 2026-12-18
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

A strategy may have effects of its own (`hasEffect`), apart from those of its outcomes and adverse events. OSDi-D8 tells the modeller to use them when a strategy only changes a risk of the natural history of the disease. An example is `BD_BiotinEffect` of the biotinidase deficiency example, which cancels the risks of the symptoms and of death from the start of the treatment with biotin. Until now, the DES rejected these effects and decision trees ignored them.

OSDi 1.4 does not say when the effect of a strategy is active. A decision tree has no timeline. A DES must decide when the effect starts and when it stops.

## Decision

1. **Active period.** The effect of a strategy applies while the strategy applies to the patient:
   - in the arms where the strategy is applied; an arm that replaces it (OSDi-D2) does not apply its effects;
   - from the start of the strategy, which is the onset of its health condition or, if the condition is latent in a newborn screening model (the disease or a development, OSDi-D15), the diagnosis;
   - while the patient presents its health condition.
2. **Recomputation.** The risks and the death of the patient are recomputed when the strategy starts. The onset of a health condition already triggers this. The diagnosis does too when a strategy of the model has effects.
3. **Scope.** The effects on parameters (`GENERAL` effects) of the strategies of a disease, stage, development or chronic manifestation. The strategy must be fixed and have no outcomes, with or without guidelines.
4. **Not supported yet (`Unsupported`):**
   - strategies with outcomes, chosen by a rule of alternative strategies, or applied after an outcome or an adverse event;
   - strategies of acute manifestations;
   - detection strategies;
   - effects on mortality and instant death.
5. **Decision trees** reject the effects of strategies (`Unsupported`) until they apply them (P-40).

## Changes in OSDi

None in OSDi 1.4. A later version could state the window of the effect of a strategy explicitly. For now, the window is the time the strategy is applied.

## Consequences

**Positive:**
- The DES applies the effects of the strategies of the health conditions. Biotin, for example, prevents the symptoms that have not appeared yet when it starts.
- The effect of a latent strategy starts at the diagnosis, the same as its payoffs.

**Negative:**
- The DES and the tree differ: the tree rejects these models.
- Effects of strategies in courses with outcomes stay unsupported. Their window would depend on the outcome.

**Neutral:**
- The effects are conditional parameter modifiers, like those of the health conditions. They apply to the parameters of the patient at the next recomputation.

## Alternatives considered

1. **The effect lasts for life from the start of the strategy:** rejected. A strategy that stops (e.g., the condition ends) would keep changing the parameters.
2. **The effect also applies in the arms that replace the strategy:** rejected. The replacement replaces the whole strategy, effects included.
3. **Ignore the effects in trees:** rejected. The results would be silently wrong.

## References

- P-40
- [OSDi-D2](osdi-d02-strategy-replacement.md), [OSDi-D8](osdi-d08-adverse-events.md), [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md), [OSDi-D15](osdi-d15-detection-in-the-des.md)
- Tests: D65, D67, D70 (`TestDESStrategies`); D68, D69, D71 (`TestDESDetection`); N42 (`TestDecisionTreeMalformedModels`)

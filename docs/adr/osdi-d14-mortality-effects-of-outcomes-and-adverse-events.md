# OSDi-D14: Effects of the outcomes and adverse events on mortality in the DES

- **Date:** 2026-12-14
- **Status:** Accepted; amends OSDi-D12 and OSDi-D13 (the DES applies the effects of the outcomes and adverse events on mortality). Provisional until P-23.
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3 (vocabulary of OSDi-D4 and OSDi-D8)

## Context

OSDi-D12 and OSDi-D13 left the effects of the outcomes and adverse events on mortality unsupported in the DES: increased mortality rates (`IncreasedMortalityRateEffect`), life expectancy reductions (`LifeExpectancyReductionEffect`) and, for the outcomes, the instant death (`InstantDeathEffect`).

The DES computes the time to death with the mortality modifiers of the disease and of the progressions in the state (`MortalityModifiers`). It recomputes that time when the state changes, but only to bring the death forward: the death is never delayed (P-23, which needs the death in the cumulative hazard scheduler and waits for OSDi 1.5). So an effect on mortality that lasts a while acts, in practice, for the rest of the life, and a beneficial effect (an increased mortality rate below 1, or a negative reduction) does nothing.

## Decision

1. **Increased mortality rates and life expectancy reductions** of an outcome or adverse event apply while their cause is active, with the same durations as their effects on parameters: those of an outcome, while its episode lasts (OSDi-D12); those of an adverse event, as its `isOccurrenceOf` says (OSDi-D13). They are combined with those of the disease and the progressions with the combination methods of the experiment.
2. **When the effect starts**, the time to death is recomputed and the death is brought forward if it is earlier, as when a progression appears. **When it stops**, the death is not delayed, nor is it delayed by a beneficial effect. A warning reports it for each effect.
3. **An instant death of an outcome** kills the patient when the outcome happens, with the probability of its magnitude, as that of an adverse event (OSDi-D13). Nothing else of the outcome happens: neither the resolution nor the next strategy.
4. **This is provisional, for coherence with the rest of the DES.** When P-23 is solved, the death must also be delayed when an effect of an outcome or adverse event stops, and when the effect is beneficial, as for the progressions.

## Changes in OSDi

None.

## Consequences

**Positive:**
- Models whose outcomes or adverse events change the mortality run in the DES.
- The effects on mortality follow the same rules as those of the progressions.

**Negative:**
- Until P-23, an effect on mortality with a limited duration acts for the rest of the life, and a beneficial one is ignored.

**Neutral:**
- The process of the patient adds its mortality modifiers to those of the state (`PatientProcess.addMortalityModifiers`), and asks the patient to recompute the death (`Patient.readjustDeath`).

## Alternatives considered

1. **Support only the effects that last for life (and the instant death) until P-23:** rejected, since the limitation is the same as that of the progressions, and coherence is preferred.
2. **Keep them unsupported until P-23:** rejected, since P-23 waits for OSDi 1.5.

## References

- P-21, P-23
- [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md), [OSDi-D13](osdi-d13-adverse-events-in-the-des.md)
- Tests: D49 (`TestDESAdverseEvents`), D56 and D57 (`TestDESStrategyOutcomes`)

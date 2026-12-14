# OSDi-D13: Adverse events in the DES, and the duration of their effects

- **Date:** 2026-12-14
- **Status:** Accepted; amends OSDi-D8 (the DES simulates the adverse events, and `isOccurrenceOf` sets how long their effects last); amended by [OSDi-D14](osdi-d14-mortality-effects-of-outcomes-and-adverse-events.md) (effects of the adverse events on mortality)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3 (vocabulary of OSDi-D8)

## Context

OSDi-D8 defines the adverse events of the strategies: each application of a strategy causes each of its adverse events with its risk, which is a probability per application. An adverse event has one-time payoffs, effects (an `InstantDeathEffect` among them) and its own strategies, and a strategy may fail because of it (`failsIf`). Until now, the DES rejected the strategies with adverse events.

A decision tree applies the effects of an adverse event to its whole branch, so in practice they last for life. A DES has a timeline, and it must decide when the effects of an adverse event stop. OSDi 1.4 does not say it: `hasDuration` does not admit an `AdverseEvent`. However, an adverse event is an altered state of health, so its effects should last what is declared for that state. An adverse event may point to that state with `isOccurrenceOf`, which OSDi-D8 only used to identify the problem.

## Decision

1. **Draws.** Each application of a strategy in the course of a health condition (OSDi-D12) draws each of its adverse events independently, with its probability, at the start of the strategy and before its outcome. That includes the strategies without outcomes of the health condition, the strategies that follow an outcome and the strategies of other adverse events. The draws use common random numbers, so they are the same in every arm.
2. **Payoffs.** The one-time payoffs of an adverse event apply when it happens. They belong to the episode of the strategy, so they are valued when its course settles, with the effects of its outcomes (point 4 of OSDi-D12). Its annual payoffs are ignored, with a warning.
3. **Duration of the effects on parameters.** They start when the adverse event happens. How long they last depends on the element that the adverse event is an occurrence of (`isOccurrenceOf`):
   - **A chronic manifestation, stage or development with `hasDuration`:** that duration.
   - **A chronic manifestation, stage or development without `hasDuration`:** for life.
   - **An acute manifestation, or no `isOccurrenceOf`:** while the episode of the strategy lasts, like the effects of the outcomes.

   This amends OSDi-D8, for which `isOccurrenceOf` only identified the problem. The adverse event still does not activate the progression, payoffs or effects of that element: only its duration is used.
4. **Instant death.** An `InstantDeathEffect` kills the patient when the adverse event happens, with the probability of its magnitude. Nothing else of that application of the strategy happens: no outcome and no other adverse event.
5. **Failure.** A strategy that fails if one of its adverse events appears (`failsIf`, OSDi-D5) fails when the adverse event happens, and the strategy that follows the failure starts then.
6. **Strategies of the adverse event.** They start when the adverse event happens, in the same episode, with their own adverse events and outcomes.
7. **Not supported:** the effects of the adverse events on mortality (apart from the instant death), and a time to event as their risk (P-33).

## Changes in OSDi

None in OSDi 1.4. OSDi 1.5 should let `hasDuration` describe an `AdverseEvent` (P-79), so that the duration of its effects can be declared without `isOccurrenceOf`.

## Consequences

**Positive:**
- The DES simulates the adverse events of the strategies, with the same draws in both arms.
- The effects of an adverse event last what the state of health that it represents lasts.

**Negative:**
- The DES and the tree differ in the duration of the effects of an adverse event: the tree applies them to the whole branch.
- An adverse event that is an occurrence of a chronic element only to set the duration of its effects says nothing else about that element.

**Neutral:**
- An adverse event without `isOccurrenceOf` behaves as an acute one.

## Alternatives considered

1. **The effects last for life, as in the tree:** rejected, since a temporary adverse event would change the parameters forever.
2. **The effects last while the episode of the strategy lasts, always:** rejected, since an adverse event that leaves a chronic condition would lose its effects when the episode ends.
3. **Declare the duration with `hasDuration` on the adverse event:** not possible in OSDi 1.4; proposed for OSDi 1.5 (P-79).

## References

- P-21 (phase 2: adverse events in the DES)
- [OSDi-D5](osdi-d05-fails-if-health-condition.md), [OSDi-D8](osdi-d08-adverse-events.md), [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md), [OSDi-A14](osdi-a14-duration-of-an-element.md)
- Tests: D43–D50 (`TestDESAdverseEvents`)

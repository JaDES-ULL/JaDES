# OSDi-D12: Resolution of a health condition, and the courses of strategies in the DES

- **Date:** 2026-12-14
- **Status:** Accepted; amends OSDi-D4, OSDi-D5 and OSDi-D6 (the DES simulates the outcomes) and OSDi-A22 (a development can be resolved); amended by [OSDi-D14](osdi-d14-mortality-effects-of-outcomes-and-adverse-events.md) (effects of the outcomes on mortality)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3 (vocabulary of OSDi-D4 and OSDi-D6)

## Context

OSDi-D6 says that an outcome that resolves a health condition (`resolvesHealthCondition`, `resolvesOnSuccess`) stops the annual payoffs of the health condition from the moment of the outcome. That is what a decision tree can do: the node of the health condition stays in the path, and only its payoffs stop. A discrete event simulation has a state, and a resolved health condition that stays in it would keep its risks, effects and pathways, which makes no sense.

Simulating the outcomes of the strategies in the DES (P-21) also raised a question about the one-time payoffs. The effects of an outcome may change a one-time payoff that applied before the outcome happened. In the example of Evans et al. (1997), the relief at 2 hours cancels the QALY loss of the migraine attack, which applies at the onset of the attack. A tree applies the effects of the outcome to the whole leaf, so it values that loss with them. A DES that values each payoff when it applies would not.

OSDi-A22 said that nothing ends a development.

## Decision

1. **In a DES, resolving a health condition removes it from the state of the patient** from the moment of the outcome:
   - **A chronic manifestation or stage** leaves the state but keeps its history. It may appear again through its own pathways, as after an exit transition (OSDi-A14).
   - **A development** leaves the state, so it can be cured, even though it has no temporal component. It does not appear again, since it is drawn once, when the individual enters its context. This amends point 1 of OSDi-A22 ("Nothing ends it"): only the resolution by a strategy ends a development.
   - **An acute manifestation** is not in the state, so its resolution only affects whatever has it as its context.
   - **The disease** is cured: every progression leaves the state, and the patient becomes healthy. The disease no longer applies its payoffs, effects, risks or death transitions. The death already scheduled is not delayed (the life expectancy of a cured patient is still open, P-23).
2. **Context rule.** Whatever has the resolved health condition as its context (its sub-progressions, `hasSubProgression`) also leaves the state, in cascade, unless another of its contexts is still present.
3. **The course of the resolved health condition goes on.** The strategy that follows the outcome starts, e.g., the follow-up of a recurrence after the relief. The episode of a health condition that ends otherwise (naturally, or because its context was resolved) stops its course.
4. **One-time payoffs of a health condition with a course of strategies.** The one-time payoffs of the health condition, of its strategies and of their outcomes are valued when the course settles: when no outcome is pending, the episode ends, the patient dies or the simulation ends. They are valued with the effects of the outcomes of the episode, but each one is accounted and discounted at the moment when it applies. The annual payoffs change from the moment of the outcome.
5. **Decision trees do not change.** The resolution stops the annual payoffs of the node of the health condition at the moment of the outcome (OSDi-D6). Whatever has it as its context, and its effects on the life expectancy, are kept, with a warning. The difference with the DES is documented in `docs/generators/decision-tree.md` and `docs/generators/des.md`.

The rest of the courses of strategies in the DES (the draw of the outcomes, the times to event, `failsIf` with a health condition, the rules of alternative strategies and the payoffs of each strategy) follows OSDi-D4, OSDi-D5 and OSDi-D6. It is described in `docs/generators/des.md`.

## Changes in OSDi

None. The comment of `resolvesHealthCondition` already says that the outcome resolves the health condition. The proposed comment of `Development` (OSDi-A22, P-72) should add that a strategy may resolve it.

## Consequences

**Positive:**
- A resolved health condition stops its risks, effects and pathways in the DES, not only its payoffs.
- The DES reproduces the decision tree of Evans et al. (1997), whose outcomes change the loss of the attack.

**Negative:**
- The DES and the tree differ when a resolved health condition is the context of other progressions, or has effects on the life expectancy.
- The one-time payoffs of a health condition with a course of strategies are notified when the course settles, not at the onset. A listener that reports the payoffs by moment sees them then, although they are discounted at the onset.

**Neutral:**
- A patient cured of the disease is healthy, as the patients of a population without the disease.

## Alternatives considered

1. **Keep the resolved health condition in the state and only stop its payoffs, as the tree does:** rejected, since the health condition would go on producing risks and effects in the DES.
2. **Value each one-time payoff when it applies, without the effects of the outcomes that happen later:** rejected, since the effects of an outcome on the payoffs of its own episode (e.g., the relief of an attack) would be lost.
3. **A development cannot be resolved, since it has no temporal component:** rejected. Not having a temporal component does not prevent a cure: if a disease can be resolved, so can a development.

## References

- P-21 (phase 1: outcomes, next strategies, resolution, alternatives and relapses in the DES)
- [OSDi-D4](osdi-d04-strategy-outcomes.md), [OSDi-D5](osdi-d05-fails-if-health-condition.md), [OSDi-D6](osdi-d06-efficacy-time-to-event.md), [OSDi-A14](osdi-a14-duration-of-an-element.md), [OSDi-A22](osdi-a22-development-is-a-form-of-the-disease.md)
- Tests: D35–D42 (`TestDESStrategyOutcomes`); validation of Evans et al. (1997) in the DES (`TestDESValidationExamples`)

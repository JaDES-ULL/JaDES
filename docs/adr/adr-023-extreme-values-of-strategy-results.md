# ADR-023: Extreme values of the results of the strategies

- **Date:** 2026-12-21
- **Status:** Accepted; amends ADR-021 (two scenarios more)
- **Deciders:** JaDES maintainers

## Context

The extreme value verification of the decision trees ([ADR-021](adr-021-extreme-value-verification.md)) changes the risks of the progression of the disease, but not the random results of the strategies: the risks of their outcomes and adverse events, the proportions of the rules of alternative strategies and the risks of the explicit outcomes of the detection strategies. Since P-50 the report lists them as unclassified (P-85).

A scenario needs a property that holds for any model. The obvious ones do not: without adverse events the life years may be lower, if the strategy fails because of the adverse event (`failsIf`) and a better one follows; a certain success may be worse than a failure followed by a better treatment.

## Decision

Two scenarios more, on the choices among the results of the strategies: the outcomes of a strategy, each adverse event (it happens or not), the members of a rule of alternatives with its null option, and the explicit outcomes of a detection strategy. The option without risk of a choice takes the rest.

| Scenario | Values set | Property checked |
|---|---|---|
| Certain strategy results | Each option of each choice to 1, one at a time, with the rest of its choice to 0; the option without risk is certain when the others are 0 | No error cell, and the probabilities of the leaves of each arm in [0, 1] and adding up to 1 |
| Impossible strategy results | The same, and the costs and utilities that belong only to the impossible options are changed | No result of any arm changes: what has probability 0 does not count |

1. **Costs and utilities of an impossible option.** Those that the model only needs through it, directly or through what follows it (e.g., the rescue strategy that follows a failure, and the adverse events of that strategy). They are found in the graph of uses among the items of the model, so a cost shared with anything else is not changed.
2. **Detection.** The outcomes of a detection strategy are made certain for the individuals with the disease, for those without it, and for both. Only in the last case is an outcome impossible. The sensitivity and specificity of the short form keep their value, as in ADR-021.
3. **One choice at a time.** A calculated risk of another choice keeps its value, although it depends on a risk that changes (e.g., the efficacy of a treatment as a difference with another one). A risk that takes part in several choices changes in all of them.
4. **What is not checked,** with its reason in the report: a risk that is not a probability (a time to event), or that several options share; a risk of 0 or 1 from which an effect subtracts a difference that takes it out of [0, 1], since those values are not truncated ([OSDi-D3](osdi-d03-effect-magnitude.md), P-69); and, in the second scenario, an option that an effect makes possible again.

## Consequences

**Positive:**
- Costs counted without their probability, and branches whose probabilities are wrong at the extremes, are found in the strategies too.
- The risks and proportions of the strategies are no longer unclassified.

**Negative:**
- One or two more evaluations of the workbook for each option of each choice.
- The graph of uses must know the inverse properties of OSDi: a new one that is not excluded only hides costs from the second scenario.

**Neutral:**
- No defect was found in the catalog of decision trees nor in the validation examples.

## Alternatives considered

1. **Properties on the results** (no adverse events, no fewer life years): rejected, since they do not hold for any model (see Context).
2. **Only the first scenario:** rejected, since it does not notice a cost that is counted in a branch where it does not apply.

## References

- [ADR-021](adr-021-extreme-value-verification.md): extreme value verification of the decision trees
- [OSDi-D4](osdi-d04-strategy-outcomes.md), [OSDi-D8](osdi-d08-adverse-events.md) and [OSDi-D11](osdi-d11-detection-properties.md): outcomes, adverse events and detection

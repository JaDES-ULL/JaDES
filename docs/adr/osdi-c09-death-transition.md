# OSDi-C9: Death as a transition

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

OSDi expressed death only as effects: `InstantDeathEffect` (death at the onset of an element), `IncreasedMortalityRateEffect` and `LifeExpectancyReductionEffect` (modifications of background mortality). A disease-specific mortality with its own risk, competing with background mortality (death from stroke, from cancer), had no expression. Background mortality itself was only `hasLifeExpectancy`, and the DES did not even read it: it used Spanish mortality tables fixed in the code.

## Decision

- **Death is the destination of a `DeathTransition`** ⊑ `Pathway`, attached to the disease with `hasDeathTransition` (option b). Its origin (`hasOrigin`) and conditions (`requires`, `requiresHistoryOf`) are optional; without them, it is a disease-specific mortality for everyone who has the disease. Its risk may be of any type of OSDi-C8.
- **Disease-specific mortality is absolute and competes** (OSDi-C2) with the background mortality of the population. Today the only expression of the latter is `hasLifeExpectancy`, so each generator declares its assumption as an approximation (a constant rate 1 / LE, the same one that `IncreasedMortalityRateEffect` already implies: the life expectancy with a specific death of rate μ is 1 / (IMR / LE + μ)).
- **The effects are kept:** `InstantDeathEffect` is the short form of a `DeathTransition` from the element, triggered by its onset, with a probability per event (OSDi-A6); `IncreasedMortalityRateEffect` modifies background mortality; `LifeExpectancyReductionEffect` is an aggregated summary.
- **Possible double counting:** an element with `LifeExpectancyReductionEffect` or `IncreasedMortalityRateEffect` and also a `DeathTransition` from it may count the same mortality twice; the validator warns (W6).

## Changes in OSDi 1.4

- New class `DeathTransition` ⊑ `Pathway` and new property `hasDeathTransition` (domain `Disease`).
- Comments of `InstantDeathEffect`, `IncreasedMortalityRateEffect` and `LifeExpectancyReductionEffect`.

## Consequences

**Positive:**
- Specific mortality from the evidence (rates, lifetime probabilities) can be represented and compared between models.

**Negative:**
- The constant rate 1 / LE for background mortality is an approximation until OSDi 1.5 adds mortality tables by age to `Population`.

**Neutral:**
- Death as a transition is feature F10 of the analyzer: the tree approximates it (approximation F of [ADR-018](adr-018-decision-tree-approximations.md)); the DES supports it (phase 8.5).
- The DES reads `hasLifeExpectancy` since phase 8.6; without it, it still uses the Spanish tables (a divergence declared until OSDi 1.5).

## Alternatives considered

The inventory records the decision as "option b", but not the content of the other options.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, section 6 and "Decisiones tomadas"; phases 3, 5, 7.5 and 8.5 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: R18, R26 (tree), H24–H26 (DES)

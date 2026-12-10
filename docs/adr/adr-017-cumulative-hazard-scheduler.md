# ADR-017: Scheduling of the progression by cumulative hazard in the DES

- **Date:** 2026-12-02
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

To read the canonical form ([ADR-015](adr-015-canonical-form.md)), the DES needs risks that start and stop applying when conditions change, and pathways towards the same element that compete. The engine scheduled, for each element, T = −ln(u)/λ with a fixed u per patient and element, and only changed a scheduled event if the new one was earlier ("risk only gets worse"). Consequences:

1. Risk decreases were ignored (e.g., a strategy that reduces a risk).
2. Risk increases were under-applied, because the risk already accumulated was ignored.
3. A condition that stopped holding did not cancel its event.
4. Pathways towards the same element shared u, so the larger risk was used instead of their sum (against OSDi-C2).

(The episodes of an acute manifestation were already a Poisson process: the key of the random number includes the number of previous episodes. The initial analysis wrongly assumed they were periodic.)

## Decision

- **Each attempt of each pathway has a threshold** E = −ln(u), with u taken from the common random numbers by (patient, pathway, attempt): independent between pathways and episodes, and common between arms.
- **While a pathway applies, its hazard accumulates,** H += λ·Δt, and its event is scheduled at t + (E − H)/λ. It is exact with piecewise constant risks, which may go up or down. A pathway that stops applying does not accumulate and its event is cancelled. When the event happens, a new attempt starts.
- **Everything is recomputed** after each progression event and after any event that changes risks: `Patient.recomputeProgression()` is the hook for interventions and strategies.
- **Pathways towards the same element compete:** their hazards add up (OSDi-C2).
- **A lifetime probability** p becomes a constant hazard within its window W, λ = −ln(1 − p)/W, which keeps P(event within the window) = p and admits modifiers. It replaces the uniform time within the window of `ProportionBasedTimeToEventCalculator`.
- **Opt-in.** The scheduler is enabled per disease (`Disease.usesCumulativeHazard`), and `OSDiDisease` enables it. The models written in Java keep the previous behaviour.

## Consequences

**Positive:**
- The DES applies C1–C3, C5 and C7 as decided, and supports F1–F10 ([ADR-016](adr-016-capability-profiles.md)).
- Risk improvements (e.g., strategies) can be modelled once OSDi can express them.
- Common random numbers keep the variance of the comparison between arms low.

**Negative:**
- Recomputing after every event costs more than keeping the scheduled events.
- Two behaviours coexist in the core (Java models and OSDi models).
- Death is not in the scheduler yet: the death of a patient is only brought forward (`Patient.readjustDeath`), so a progression that ends does not delay it. Pending for OSDi 1.5.

**Neutral:**
- In T1DM, the results changed with the migration of phase 8.6, mostly because of the canonical form, not of the scheduler.

## Alternatives considered

1. **Keep the previous engine:** rejected because of the four defects above.

## References

- Section 8.0 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `f219079` (plan) and `399a7e5` (scheduler, phase 8.1a)
- Tests: `TestCumulativeHazard` (analytical solutions: constant risk, risk that goes up or down, two competing pathways, Poisson episodes) and H1–H7 of `OSDi_test_des_hazards.ttl`

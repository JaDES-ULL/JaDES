# OSDi-S2: Absolute utilities are converted into disutilities

- **Date:** 2026-11-01
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

A `Utility` parameter may be a disutility (`isDisutility = true`, a decrement) or an absolute utility (`isDisutility = false`, the utility of a patient with the condition). The decision tree and the DES treated absolute utilities differently.

## Decision

- **An absolute utility u is equivalent to a disutility of (base utility − u),** where the base utility is that of the population. If it is the only active one, the patient gets exactly u.
- **The converted value is combined** with the rest of disutilities with the method of the experiment (OSDi-S1), for annual and one-time utilities.

## Consequences

**Positive:**
- The tree and the DES apply the same rule (`PayoffWrapper.getQALEFormula`, `UsesParameters.forceUtilityParameterValue`).

**Negative:**
- **Base utility of the source:** if the source measured the utility against another base utility, the decrement is wrong.
- **One combination method:** with ADD, an absolute utility measured in patients who already have another condition counts it twice; with MAX, independent disutilities are lost.

**Neutral:**
- Possible improvements (pending): treat each type differently (absolute utilities replace the current utility, taking the worst one, and disutilities are added); a multiplicative method; declare in OSDi the reference base utility of each source.

## Alternatives considered

None recorded.

## References

- Commit `48ebd95` (utilities in decision trees as in the DES)
- `docs/known-limitations.md`, "Utilities and disutilities"

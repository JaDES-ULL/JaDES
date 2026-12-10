# OSDi-D10: Population without age, sex, life expectancy or base utility

- **Date:** 2026-11-19
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3 (no change in the ontology)

## Context

Some published evaluations do not report the age or the sex of their population, because nothing depends on them (e.g., Evans et al., 1997, with a horizon of 24 hours). JaDES assumed an age of 0 with a warning in the tree, and the DES rejected the model. Without a life expectancy or a base utility, the generated Excel file could not even be evaluated.

## Decision

This is an assumption of JaDES, common to its generators, not a change of the knowledge: the restrictions of `Population` in OSDi are kept.

- **Without age or sex,** JaDES warns when it builds the model and assumes 18 years and 50% women. If no parameter depends on them, the warning is enough.
- **Newborn screening** assumes 0 years.
- **Without life expectancy,** the tree assumes 100 years (`DefaultLifeExpectancy`, P60); without base utility, 1 (`DefaultBaseUtility`, P63), both with a warning.

## Consequences

**Positive:**
- Models of studies that do not report these values can be generated, with an explicit warning.

**Negative:**
- A default value may hide a missing value that does matter; the warning is the only protection.

**Neutral:**
- In the DES, without life expectancy, background mortality uses the Spanish tables fixed in the code (OSDi-C9).
- The defaults are documented in `docs/generators/common.md`.

## Alternatives considered

1. **Age 0 with a warning** (previous default of the tree): replaced; 18 years is a more neutral adult default.
2. **Reject the model** (previous behaviour of the DES): rejected; nothing may depend on the missing value.

## References

- Phase 13 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D10
- Tests: P59, P60, P63 (tree); D02 (DES)

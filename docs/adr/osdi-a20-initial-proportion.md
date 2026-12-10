# OSDi-A20: Initial proportion of an element

- **Date:** 2026-11-30
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

The proportion of individuals that present an element at time 0 was declared in three ways: `hasInitialProportion` in the element, in the population, or in the population with `isParameterOf` the element. It relates three things (an element, a population and a value), and its meaning (point prevalence, lifetime prevalence?) and its relation with the proportions of a rule of alternatives were not stated.

## Decision

1. **Canonical form (option c):** the parameter is `hasInitialProportion` of both the population and the element. The normalization completes the missing side: the element, if the parameter `isParameterOf` a single element; the population, if the model has a single one.
2. **It is a point prevalence at time 0** (`DI_Prevalence`; W10 warns of another type, and `DI_Proportion` is accepted for compatibility), **conditional on the context:** among the individuals of the population that are in the context of the element at time 0 (the disease, according to its prevalence in the population, or the parent of a sub-progression). A period or lifetime prevalence is not an initial proportion.
3. **Several initial proportions are marginal,** independent within the context unless a rule says otherwise.
4. **In the members of a rule of alternatives,** the initial proportions are the distribution of the prevalent cases, which may differ from that of the incident cases (the proportions within the rule), e.g., because of a different survival. They must form a distribution (V13); without them, the prevalent cases are distributed according to the proportions within the rule.
5. **Whoever presents an element at time 0 is assumed to present it from time 0:** an assumption of each generator (`docs/generators/common.md`), since OSDi cannot express the time since onset.
6. **The prevalence of the disease in the population** (`hasEpidemiologicalParameter`, not linked to the disease) is not changed in OSDi 1.4.
7. **The target of the interventions** (OSDi-D1) is a decision of the model, not knowledge: it stays out of the normalization.

## Changes in OSDi 1.4

- Definition of `ClinicalProgressionWithInitialProportion` and comment of `hasInitialProportion`.
- New rules of the validator: V13 (replaces W2), V14 (an initial proportion that does not relate a single element with a single population), W9 and W10.

## Consequences

**Positive:**
- Prevalent and incident cases are distinguished.

**Negative:**
- The tree only supports it as one more competing risk (approximation of [ADR-018](adr-018-decision-tree-approximations.md)), and rejects the initial proportion of a sub-progression, of a member of a rule of alternatives or of an element with ages.

**Neutral:**
- Linking the prevalence of the disease to the disease, and the time since onset of what is present at time 0, are candidates for OSDi 1.5.

## Alternatives considered

The plan records the chosen form as "option c" (both sides); the other options were the one-sided declarations already in use, which leave the relation incomplete.

## References

- Sections 5.1 (A20) and 5.1b of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `fecd3d3`, `d2cd0d8` (V13)
- Tests: H20 (DES), N07, R11, R12 (tree)

# OSDi-A17: Alternatives between progression elements

- **Date:** 2026-11-30
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

Phase 5 found three overlapping ways to choose between the elements of a context: a rule of alternatives with the "risk" of each member as its proportion; a `Group` with `hasProportionWithinGroup`; and pathways with a `DI_Proportion` as risk (T1DM), which OSDi-C8 would read as a lifetime probability. A `Group` had no semantics of its own, and the context of a rule was not declared.

## Decision

- **A rule of alternatives only describes heterogeneity fixed when entering the context** (OSDi-C10). Competing and mutually exclusive risks are expressed with pathways and `requiresAbsenceOf`, without the rule.
- **The choice between progression elements is expressed only with `AlternativeCombinationRule`:**
  - the proportion of each member, with `hasProportionWithinGroup` in the member; at most one member without it, which takes the rest (as in strategies);
  - the null option, with `hasNullProgression` in the rule (`hasNullOption` since the unification of OSDi-S7);
  - the context: the common parent through `hasSubProgression`, or the disease.
- **The assigned member appears when entering the context** or, if it has `hasOnsetAge`, when reaching that age. Changing member later is a pathway with origin.
- **The proportion is a property of the member:** an element with a proportion in more than one rule of alternatives is an error.
- **`CoexistentCombinationRule` is kept,** documented as an explicit declaration of the default behaviour (OSDi-C2).

## Changes in OSDi 1.4

- The domain of `hasProportionWithinGroup` becomes `GroupableModelItem ⊔ ClinicalProgressionElement` (`GroupableModelItem` is defined as a member of some `Group`, so the members of a rule were not enough).
- New rules of the validator: V11 (members that do not share a context) and V12 (proportions that are not a distribution); W8 (a `DI_Proportion` as risk outside a rule of alternatives).

## Consequences

**Positive:**
- One way to express a distribution between subtypes or courses.
- The DES chooses the member with a common random number per patient and rule, so the choice is the same in both arms (H19).

**Negative:**
- T1DM had to be migrated in phase 8.6 (coronary events as a rule of alternatives under `T1DM_Stage_CHD`), which changed its results.

**Neutral:**
- N01 and N02 of the tree became errors of the validator (V12).

## Alternatives considered

1. **Keep the three forms:** rejected; they overlapped, and one of them (pathways with a `DI_Proportion`) changes meaning with OSDi-C8.
2. **The proportion as a property of the membership instead of the member:** not adopted; it would need reified memberships. An element in several rules of alternatives is rejected instead.

## References

- Sections 5.1 (A17), 5.1b and 5.2 of `docs/archive/osdi-1.4-transitions-plan.md`
- Tests: H19, H21 (DES); V11, V12 in `TestConceptualValidator`

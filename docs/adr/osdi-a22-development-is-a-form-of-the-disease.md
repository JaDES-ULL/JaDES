# OSDi-A22: A development is a form of presentation of the disease

- **Date:** 2026-12-13
- **Status:** Accepted; amended by [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md) (a strategy may resolve a development)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

OSDi defines a `Development` as a "certain progression of a Disease that comprises a specific set of manifestations or a set of pathways to such manifestations". It did not say whether a development happens at some moment, like a manifestation, or whether it is a way in which the disease presents. The test models of the canonical form, of the validator and of some decision trees used developments as generic elements with time: onset and end ages, durations, pathways with origin, rates and times to event, or ended by other elements. The DES did not simulate developments (P-17), and to do it the moment at which a development appears had to be decided.

A development is a simplification of how a disease progresses, used to group different ways of progressing (e.g., the profound and partial forms of biotinidase deficiency). It has no temporal component: it is a form of presentation of the disease.

## Decision

1. **A development has no temporal component.** An individual presents it, or not, from the moment they enter its context (the disease, or the parent development of a sub-development) and for the rest of the simulation. Nothing ends it. In a model whose patients have the disease at time 0, the context is entered at time 0; if the disease could start later (an incidence), at the onset of the disease.
2. **Its risk is the probability of that form:** the proportion of the individuals of its context that present it. The accepted types are `DI_Proportion` (preferred), and `DI_Probability` without reference period and `DI_LifetimeProbability`, read as the same proportion. A DES draws it once, when the individual enters the context; a decision tree uses it as the probability of the branch. As for any element:
   - a development without risk is always present in its context (OSDi-A7);
   - the members of a rule of alternatives are chosen when entering the context, according to their proportions within the rule (OSDi-A17);
   - its sub-progressions only happen while it is present, i.e., in its context (OSDi-A8);
   - its initial proportion is the distribution of the prevalent cases among the forms (OSDi-A20).
   - developments that are not alternatives (not affected by any rule, or members of a coexistent combination rule) are independent: they are different dimensions of the presentation of the disease (e.g., the genotype and the severity), and an individual presents several of them with the product of their proportions. A dependence between them is declared with pathways: a pathway towards B that requires A (or its absence) gives the proportion of B among the individuals with (or without) A. In the tree, each one is a chance node of its own (S04, S05); in the DES, each one is drawn with a random number of its own (D25).
3. **Incoherent in a development (`Malformed`, rule V16 of the validator, for every generator):**
   - a temporal risk: a rate, a frequency, a time to event, or a probability with a reference period;
   - an onset or end age, or a duration (`hasDuration`);
   - a pathway towards it with origin (`hasOrigin`), triggered (`isTriggeredBy`), or that requires (`requires`, `requiresHistoryOf`) or excludes (`requiresAbsenceOf`, `requiresNoHistoryOf`) an element that is not a development;
   - being ended by another element (`endsClinicalProgression`) or superseded (`supersedesClinicalProgression`), or superseding another element;
   - being a step of a sequential combination rule.

   A pathway towards a development may depend on other developments (e.g., a form of a sub-development that only exists with a given form of its parent), since that is not temporal either.
4. **Rules of the validator that do not apply to developments:** W3 (risk without time reference: a development has none by definition) and W8 (proportion used as a risk outside an alternative combination rule: the proportion is the preferred type).
5. **Payoffs and effects:** the annual payoffs, strategies and effects on the mortality of a development apply while the individual presents it, i.e., from the entry into its context. An `InstantDeathEffect` of a development happens at that entry.
6. **Sub-developments.** A development may be a sub-progression (`hasSubProgression`) of another development, at any depth. The parent is its context: the sub-development only appears in the individuals that present the parent, its risk is a proportion within the parent, and the rules of alternatives among sub-developments apply within the parent. A sub-development with several parents appears once, drawn when the individual enters the first parent (the copies of its pathways override each other, OSDi-A8). Its initial proportion is also a proportion within its parents: the prevalent cases of the parent that start with it. A cycle of sub-progressions is `Malformed` (rule V3 of the validator). A sub-development as the target of the interventions is `Unsupported` in every generator: the interventions start in the patients that present the target, which would also have to fix its parents.

## Changes in OSDi 1.4

- Proposed comment of `Development` (to be changed in `OSDi.ttl` by its maintainers, P-72): "A form in which a Disease presents (e.g., a subtype or a course of the disease), which groups the manifestations, and the pathways towards them, that only happen in that form. A development has no temporal component: an individual presents it, or not, from the moment they enter its context (the disease, or its parent development) and for the rest of their life. Its risk is the proportion of the individuals of its context that present it."
- New rule of the validator: V16.

## Consequences

**Positive:**
- The meaning of a development is unambiguous, and the tree and the DES agree on it: the tree already used the risk of a development as the probability of its branch from the start of its node.
- The DES can simulate developments as a state of the patient from the entry into their context (P-17).

**Negative:**
- The test models that used developments as generic elements with time must use chronic manifestations or stages instead.

**Neutral:**
- The published examples are not affected: the biotinidase example declares two forms in a rule of alternatives, with proportions and nothing temporal.
- A manifestation as the target of the interventions that belongs to a development is still an open decision (P-27).

## Alternatives considered

1. **A development as a chronic element with a risk in time** (it appears at some moment, like a manifestation): uniform with the rest of the DES, but a development is not something that happens, and the tree does not read it that way.
2. **The meaning depends on the data type of the risk** (a proportion is drawn at the entry, a lifetime probability or a rate is a risk in time): more expressive, but ambiguous, and the same element would mean different things depending on how its risk is written.

## References

- P-17 and P-73 (sub-developments), done: their commits cite the ids
- [OSDi-A7](osdi-a07-always-present-appears-once.md), [OSDi-A8](osdi-a08-sub-progressions.md), [OSDi-A17](osdi-a17-alternatives.md), [OSDi-A20](osdi-a20-initial-proportion.md), [OSDi-C10](osdi-c10-alternatives-and-supersedes.md)

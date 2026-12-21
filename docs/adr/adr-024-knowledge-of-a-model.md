# ADR-024: A model only reads its own knowledge

- **Date:** 2026-12-21
- **Status:** Accepted; amends ADR-015 (point 4) and ADR-014 (rule V17)
- **Deciders:** JaDES maintainers

## Context

An ontology may contain several models of the same disease, e.g., one for each published study, that share individuals: the disease, its manifestations, the population. The individuals of a model are the ones that it includes (`includesModelItem`, or its inverse `includedByModel`; `OSDiWrapper` makes both consistent when it loads the ontology).

The wrappers of a model respected it (`ModelWrapper.getWrappersForProperty`), but the validator, the normalizer, the adequacy analysis and part of both generators read the relations directly from the ontology. If two models shared a manifestation with a pathway for each one, each model read both pathways, and the generation failed ("No wrapper registered") or the validator rejected the model (two base risks, V7). The normalization had the same problem with what it derives: the pathway derived from the risk of a shared element has the same IRI in every model, so it received the conditions of all of them, and the result depended on which model was normalized first.

## Decision

1. **Every reader of the relations among the items of a model uses `ModelKnowledge`,** the ontology as the model sees it (`ModelWrapper.getKnowledge()`), or the wrappers of the model:

   | A value of a relation... | The model |
   |---|---|
   | is included in the model | reads it |
   | is only included in other models | ignores it |
   | is not included in any model | reads it |

   The last row covers common knowledge that no model includes (e.g., `Constant_Duration0`, the attributes), and an item that nobody includes by mistake is still detected.
2. **The derived triples belong to the models they were derived for.** `OSDiWrapper.assertDerivedObjectProperty` records the models of each one, and a model ignores those derived only for others.
3. **An element whose declared pathways and risks belong only to other models is an error (V17).** The model would read it as an element without risk, always present in its context ([OSDi-C4](osdi-c04-elements-without-risk.md)), so forgetting to include a pathway would change the results without notice. An element that is really always present in one of the models declares a pathway with a duration of zero for it.

## Consequences

**Positive:**
- The models of several studies can share the individuals that describe the same thing, each one with its own pathways, risks, death transitions, costs and effects.
- The results of a model do not depend on the other models of its ontology, nor on the order in which they are normalized.

**Negative:**
- Other items that a model forgets to include, and another model includes, are ignored without a diagnostic (e.g., a risk modifier of a shared pathway), as the costs and utilities already were.
- A relation between two shared individuals applies to every model that includes both (e.g., `hasSubProgression` between two shared elements). A model where it does not hold must express it in its pathways (e.g., with `requires`, [OSDi-A8](osdi-a08-sub-progressions.md)) or use its own individual.

## Alternatives considered

1. **A set of individuals for each model:** it works without changes, but it repeats the knowledge that the models share, which is what `includedByModel` avoids.
2. **Filter only the pathways towards an element:** rejected; the contexts, conditions, modifiers, ages, effects and death transitions have the same problem.
3. **A current model in `OSDiWrapper`:** rejected; the result of a query would depend on a hidden state.

## References

- P-86; `ModelKnowledge`, `ConceptualRule.V17`
- Tests: R27, R30, R31 (tree), D75, D76 (DES, `TestDESSharedElements`), TV_V17, TV_OK10 (`TestConceptualValidator`), `TestProgressionNormalizer.modelsThatShareElementsDoNotInterfere`

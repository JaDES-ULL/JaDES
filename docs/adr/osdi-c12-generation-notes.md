# OSDi-C12: Generation notes live in the documentation of each tool, not in OSDi

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3.1 (applied in phase 2)

## Context

The phase 0 inventory found 20 comments of `OSDi.ttl` that mixed the meaning of a term with how JaDES generates it ("in a decision tree…", "the simulation…"). The question was where the generation notes should go, and whether OSDi should have an annotation for them.

## Decision

- **Generation notes go only in `docs/generators/<type>.md` and in the Javadoc** of JaDES.
- **No `osdi:modelGenerationNote` is created:** the conventions belong to JaDES, not to OSDi (another tool could generate differently); in the ontology they would be duplicated, and every change of JaDES would force a new version of OSDi.
- **The ontology states once,** in the comment of its header, that generating concrete models (assumptions, approximations, limitations) is the responsibility of each tool.
- The 20 mixed comments are reduced to their conceptual part, and the rest moves to the generator documents.

## Changes in OSDi 1.3.1

- Sentence in the header comment.
- The 20 mixed comments rewritten (among them `AcuteManifestation`, which contradicted the behaviour of the tree, and `StrategyOutcome`, OSDi-C11). The comments of `DecisionTreeModel`, `DiscreteEventSimulationModel` and `MarkovModel` explain that they express the type of model requested by the user.

## Consequences

**Positive:**
- OSDi only contains knowledge ([ADR-012](adr-012-osdi-conceptual-model.md)); JaDES can change its conventions without publishing a new version of OSDi.

**Negative:**
- A user of OSDi must look into the documentation of each tool to know how it generates.

**Neutral:**
- The generator documents (`docs/generators/`) are the single source of the conventions of JaDES.

## Alternatives considered

1. **An annotation `osdi:modelGenerationNote` in the ontology:** rejected for the reasons above.

## References

- `docs/archive/osdi-1.4-phase0-inventory.md`, sections 3.1, 6 and "Decisiones tomadas"; phase 2 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `45084ad` (comments of `OSDi.ttl`) and `1f446fb` (`docs/generadores/`, now `docs/generators/`)

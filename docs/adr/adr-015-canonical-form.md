# ADR-015: Canonical form in the ontology and normalization in memory

- **Date:** 2026-11-30
- **Status:** Accepted (amended by ADR-024)
- **Deciders:** JaDES maintainers

## Context

Most short forms of OSDi exist so that a user can write the common case comfortably: an element with a risk parameter and no pathways, `supersedesClinicalProgression`, sequential rules, `hasSubProgression`, an `InstantDeathEffect`… A program does not need them. Besides, part of the semantics had no triple of its own: it depended on how the terms combine, and the tree and the DES had rebuilt it each in its own way (the divergences listed in `docs/generators/des.md`).

## Decision

1. **The canonical form is the `Pathway` of OSDi.** OSDi 1.4 adds the vocabulary to express in triples everything that was implicit: `isTriggeredBy`, `requiresAbsenceOf`, `endsClinicalProgression`, `overridesPathway`, `ExitTransition`, `requiresNoHistoryOf` and `Constant_Duration0`, and extends the domains of `hasDuration`, `hasOnsetAge`, `hasEndAge` and `hasProportionWithinGroup`. Each short form has its expansion, listed in table 5.1 of the plan (A1–A21) and recorded in the OSDi-A ADRs.
2. **`ProgressionNormalizer`** (package `es.ull.simulation.hta.osdi.canonical`, so that `osdi.ontology` and `osdi.validation` do not depend on each other) receives an `OSDiWrapper` and a model and adds the canonical triples **in memory**. It never writes to disk.
   - It only adds: the short forms are kept.
   - It records where each addition comes from (`Normalization`), so that messages cite what the user wrote. Derived pathways have deterministic IRIs (e.g., `<element>_Pathway`).
   - It is idempotent, and a model already in canonical form does not change.
3. **Validate before normalizing, not after.** The normalizer calls the conceptual validator ([ADR-014](adr-014-two-kinds-of-diagnostics.md)) and throws if there are errors. A normalized model contains both the short forms and their canonical copies, which the validator would see as a double declaration (V6, V15), so the normalizer remembers the models already normalized in each ontology and does not validate them again.
4. **Ontologies with several models** may share elements, and the triples added for one are seen by the others: the first normalization in an ontology validates all its models before adding anything (`c43716d`). Since [ADR-024](adr-024-knowledge-of-a-model.md), a model does not see the triples added only for others.
5. **Generators read only the canonical form** (phase 7, decision trees; phase 8, DES).

## Consequences

**Positive:**
- The semantics of the progression is written once, in triples, and both generators read the same thing.
- The ontology already in canonical form is the model: there is no second model with its own concepts.
- The tree and the DES converge: most divergences of `des.md` disappeared in phase 8.

**Negative:**
- OSDi 1.4 has more vocabulary, and the canonical form is verbose to write by hand.
- The normalizer is a sensitive piece: an error in an expansion affects every generator.

**Neutral:**
- Users can keep writing short forms; both forms can be mixed in a model, except for the same element (V6).

## Alternatives considered

1. **An intermediate model in JaDES** (`ProgressionGraph`, the first version of phase 5), with its own vocabulary (states, triggers, applicability): rejected on 2026-11-30. The ontology is already the conceptual model, and a second model with its own concepts would duplicate its semantics.
2. **Let each generator interpret the short forms:** rejected; it caused the divergences between the tree and the DES.
3. **Write the normalized model to disk:** rejected; the user's file must keep what the user wrote.

## References

- Phase 5 of `docs/archive/osdi-1.4-transitions-plan.md` (sections 5.1 to 5.5)
- Commits `9c67fc3`, `cbe7cfa`, `fecd3d3`, `f92a792` and `f8382b3` (vocabulary), `9f8da05` (normalizer), `c43716d` (several models)
- Tests: `TestProgressionNormalizer`, with `OSDi_test_progression_canonical.ttl` (each short form and its canonical equivalent written by hand)

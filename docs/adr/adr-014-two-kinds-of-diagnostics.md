# ADR-014: Two kinds of diagnostics: conceptual validator and adequacy analyzer

- **Date:** 2026-11-30
- **Status:** Accepted (amended by ADR-024)
- **Deciders:** JaDES maintainers

## Context

Before OSDi 1.4, each generator checked the model on its own, with ad hoc checks mixed with the generation code. A rejection could mean two different things: that the knowledge contradicts itself, or that this type of model cannot represent coherent knowledge. With knowledge independent of the type of model ([ADR-012](adr-012-osdi-conceptual-model.md)), both have to be told apart.

Neither reasoner covers it: the `StructuralReasoner` that JaDES uses does not check coherence, and HermiT (only in `TestOntologyConsistency`) finds logical inconsistencies but not rules such as "the same pair of elements is both alternative and superseding" (V2).

## Decision

Two separate components, with two kinds of results:

1. **Conceptual validator** (`ConceptualValidator`, package `es.ull.simulation.hta.osdi.validation`): finds **incoherences of the knowledge**, which are always rejected, whatever the type of model.
   - It receives the ontology and the IRI of a model, which only delimits the knowledge that goes with it (`includesModelItem`). It ignores the class of the model, so its report does not depend on the type of model. It does not know any generator.
   - It reads the asserted triples, not the wrappers of the generators.
   - It returns a `ValidationReport` (diagnostics with rule, message and IRIs; `errors()`, `warnings()`, `throwIfErrors()`). It neither throws exceptions nor logs by itself.
   - Rules: errors V1–V4 and V6–V17 (V5 was dropped: since OSDi 1.3.1, `isSubProgressionOf` is the inverse of `hasSubProgression`, so the only possible contradiction is a cycle, V3); warnings W1–W10. Each rule has a case in `OSDi_test_progression_malformed.ttl` (`TV_<rule>_Model`) and a test.
   - It runs when a model is normalized, before generating it (`ProgressionNormalizer`, [ADR-015](adr-015-canonical-form.md)).
2. **Adequacy analyzer** (`AdequacyAnalyzer`, package `es.ull.simulation.hta.osdi.adequacy`): reports the **inadequacy of a type of model** for coherent knowledge. It gives a verdict per type of model and only throws for incoherent knowledge ([ADR-016](adr-016-capability-profiles.md)).

The exceptions of the generators follow the same split: `MalformedOSDiModelException` for an incoherence of the knowledge, `UnsupportedOSDiFeatureException` for what a generator cannot represent.

## Consequences

**Positive:**
- A rejection says whether the knowledge must be fixed or another type of model must be used.
- The rules of coherence are written once, for every generator.
- Some cases that the tree already rejected are now rejected by the validator for any type of model (N01 and N02, by V12).

**Negative:**
- Existing test ontologies had to be migrated before connecting the validator (`OSDi_test.ttl` for V2, `T1DM.ttl` for V7).

**Neutral:**
- HermiT is still used in `TestOntologyConsistency`, as a complementary check of the logical coherence of the ontologies.

## Alternatives considered

1. **Keep the checks in each generator:** rejected; the same incoherence was detected, or not, depending on the generator.
2. **Rely on a complete reasoner:** rejected as the only check; it does not express the rules of the semantics, and it is too slow to run at every generation.

## References

- Phase 4 of `docs/archive/osdi-1.4-transitions-plan.md` (rules V1–V7, W1–W7) and section 5.2 (V8–V15, W8–W10); V16 is in [OSDi-A22](osdi-a22-development-is-a-form-of-the-disease.md), and V17 in [ADR-024](adr-024-knowledge-of-a-model.md)
- Commits `8598608` (validator), `515cfb9`–`1d601a0`, `f18ec1b` and `61d152e` (rules of phase 5)
- Tests: `TestConceptualValidator`, which also checks that the validation examples have no diagnostics

# ADR-012: OSDi is a conceptual model, with three levels that do not mix

- **Date:** 2026-11-29
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

OSDi grew together with the decision tree and DES generators of `jades-hta`, and its documentation mixed what the knowledge means with how each generator translates it. The inventory of phase 0 of the OSDi 1.4 plan found 20 `rdfs:comment` in `OSDi.ttl` that mixed both, plus generator conventions in the semantics section of `Claude.MD`. Part of the semantics had no triple of its own: it depended on how the terms combine, and each generator had rebuilt it in its own way, which produced divergences between the tree and the DES.

The goal of the project also changed: in the medium term, a tool that tells which type of model (decision tree, Markov, DES) suits the available knowledge. That requires knowledge that does not depend on any type of model.

## Decision

OSDi represents the **knowledge** about a health intervention to be evaluated (the disease, its progression, the population and the interventions) as the evidence describes it. It is not the specification of a decision tree, a DES or a Markov model: those models are **generated** from the knowledge.

1. **Three levels that do not mix:**

   | Level | Where it lives | Content |
   |---|---|---|
   | Conceptual | `OSDi.ttl` (`rdfs:comment`) | What each class and property means. It never mentions trees, DES or Markov |
   | Canonical | `OSDi.ttl` (the `Pathway` and its vocabulary) and the normalization of JaDES | One single way to express the progression; the short forms are normalized to it in memory ([ADR-015](adr-015-canonical-form.md)) |
   | Generation | The generators, `docs/generators/<type>.md` and the Javadoc | How the knowledge is translated into each type of model, which assumptions are introduced and what cannot be represented |

2. **Every decision is taken in two steps:** first, what is conceptually correct or most precise; then, how each generator translates or approximates it. A concept is never simplified or distorted to fit a generator. If both conflict, the conflict is explained and decided explicitly.
3. **Not all knowledge has to be generable with every type of model.** A generator that cannot represent something rejects it explicitly and with a reason, or declares the approximation it applies. It never ignores it silently.
4. **Two kinds of diagnostics** ([ADR-014](adr-014-two-kinds-of-diagnostics.md)): incoherences of the knowledge are always rejected; the inadequacy of a type of model is reported, without treating it as an error of the knowledge.
5. **Parameters are represented as they come from the evidence:** a probability with its period, a rate, a time to event, a hazard ratio. Converting them is the task of the generator, which documents its assumptions.
6. **Tests and example files describe knowledge.** They are not adapted to a generator. If a case cannot be represented with a type of model, the test checks that it is rejected or that the approximation is reported.

## Consequences

**Positive:**
- The same knowledge can be generated as different types of model, and compared.
- Whoever uses OSDi without JaDES reads only conceptual definitions.
- Each generator states its assumptions in one place, which makes the divergences between generators explicit.
- The adequacy analyzer can compare the knowledge with the capabilities of each generator ([ADR-016](adr-016-capability-profiles.md)).

**Negative:**
- Generators need more work: they must translate knowledge that was not written for them, and reject or approximate what they cannot represent.
- Some models that a generator accepted before are now rejected or reported as approximations.

**Neutral:**
- The comments of `OSDi.ttl` were rewritten without changing any behaviour (phase 2, published as OSDi 1.3.1).

## Alternatives considered

1. **Keep the generation notes in the ontology,** in a dedicated annotation (`osdi:modelGenerationNote`): rejected; the notes of JaDES are not knowledge, and other tools would generate differently (OSDi-C12).
2. **Let each generator interpret the short forms on its own:** rejected; it is the origin of the divergences between the tree and the DES ([ADR-015](adr-015-canonical-form.md)).

## References

- Phases 0 and 2 of `docs/archive/osdi-1.4-transitions-plan.md`; inventory in `docs/archive/osdi-1.4-phase0-inventory.md`, sections 3.1 and 3.2
- Commits `45084ad` (conceptual comments in `OSDi.ttl`), `1f446fb` (`docs/generadores/`, now `docs/generators/`) and `1b79df3` (`Claude.MD`)
- Related: OSDi-C12 (generation notes only in `docs/` and the Javadoc)

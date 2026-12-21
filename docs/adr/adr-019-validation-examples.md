# ADR-019: Published studies as validation examples

- **Date:** 2026-11-24
- **Status:** Accepted (extended on 2026-12-06)
- **Deciders:** JaDES maintainers

## Context

The test ontologies of `jades-hta` check each feature with small invented cases and hand-computed values. They do not show that JaDES reproduces real, published health economic evaluations, nor do they give users of OSDi complete examples. Phase 9 of the OSDi 1.4 plan first planned a file of invented reference cases (`OSDi_test_progression_examples.ttl`, prefix `TP_<case>_`).

## Decision

**Each validation example is a published and widely cited study,** in `jades-hta/examples/<case>/`, with:

- its `.ttl`, which imports OSDi (individuals in the namespace of OSDi) and has its `catalog-v001.xml`;
- its `README.md`: citation, representation, explicit assumptions and known differences;
- `expected-results.json`: `published` values, with their tolerance (relative to the expected value, or absolute) and where they appear in the article; or `hand` values, computed by hand, with the tolerance of the tests. An example that JaDES cannot generate yet is marked `"status": "pending"`.

`examples/README.md` is the index. `TestValidationExamples` (tag `validation`, excluded from the normal build; run with the `validation` profile) generates the model of each example, compares each value and writes `target/validation/report.md`. `TestOntologyConsistency` checks that the examples are coherent, and `TestConceptualValidator`, that they have no conceptual diagnostics.

How each example is written:

- **Once, as knowledge.** The structure of the model of the article is not copied, nor adapted to a generator ([ADR-012](adr-012-osdi-conceptual-model.md)).
- **Modelling is simplifying.** A file may contain several models of the same knowledge (e.g., one with an assumption of the article and one without it).
- **Only the base case:** sensitivity analyses and scenarios are left out.
- **Each blocker of JaDES is analysed step by step:** first, whether OSDi or JaDES already cover it; if not, alternatives are presented and approved; each change goes in its own commit, with new test cases whose values a subagent that has not seen the implementation computes by hand.
- **Adding an example requires the approval of the maintainers.**
- The examples that JaDES generates are published unchanged in the OSDi repository (`examples/`) with each version ([ADR-013](adr-013-osdi-reference-copy.md)); a pending one is not published.

## Consequences

**Positive:**
- JaDES is validated against published results: Evans et al. (1997) reproduces the ICER of the article (29,363 vs 29,366 CAD/QALY), and Vallejo-Torres et al. (2015) the article (ICER +4.7%) and the report from which it derives (costs per arm within 2%), with the differences explained in its README.
- The blockers found while modelling real studies drove most of phase 9 (seven changes for the biotinidase example).
- Users of OSDi get complete, published examples.

**Negative:**
- Each example needs considerable work, and the differences with the article must be justified one by one.
- Reproducing an article may tempt to bend the knowledge towards its model: the rule "once, as knowledge" must be enforced.

**Neutral:**
- The individuals use the namespace of OSDi, because JaDES looks for the experiment by its short name in it. An own namespace per example is pending.

## Alternatives considered

1. **Invented reference cases** (`OSDi_test_progression_examples.ttl`): replaced on 2026-12-06 by published studies, which test the knowledge against real evidence.
2. **Copy the tree of the article:** rejected. Evans was first a test case with the structure of its tree (I05); it was represented again as knowledge (`f46dfbd`).

## References

- Phase 18 of `docs/archive/osdi-1.3-design.md` and phase 9 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `8c72da0` (examples and suite, Evans), `f46dfbd` (Evans as knowledge), `cc13e12` (relative tolerances), `2925e8e` (biotinidase), `bb23b9a` (phase 9 replanned)
- Examples: `evans1997-migraine`, `vallejotorres2015-biotinidase`, `coco2007-otitis` (pending)

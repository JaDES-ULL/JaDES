# ADR-016: Capability profiles of the generators, and the type of model

- **Date:** 2026-12-01
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

Knowledge independent of the type of model ([ADR-012](adr-012-osdi-conceptual-model.md)) may not suit every type of model. Before OSDi 1.4, what a generator could not represent was found by scattered checks in its code, and the type of model was fixed by the class of the `Model` individual (`DecisionTreeModel`, `DiscreteEventSimulationModel`, `MarkovModel`). The medium-term goal is a tool that recommends the type of model that suits the knowledge.

## Decision

1. **Features of the knowledge.** `FeatureExtractor` normalizes the model (after validating it) and detects, only in the canonical pathways, ten features, each with the pathways or elements that cause it as evidence:

   | Id | Feature |
   |---|---|
   | F1 | Initial heterogeneity (alternatives, proportions) |
   | F2 | Competing risks |
   | F3 | Chained transitions (with origin) |
   | F4 | Backward transitions or cycles |
   | F5 | Recurrent acute events |
   | F6 | Dependence on history |
   | F7 | Risks that depend on age or time |
   | F8 | Dependence on the time spent in a state |
   | F9 | Continuous individual attributes |
   | F10 | Death as a transition, with absolute mortality |

   The exact presence condition of each one is in section 6.1 of the plan.
2. **Profiles.** Each generator declares in code (`GeneratorProfile`) whether it **supports**, **approximates** (with the concrete assumption) or **does not support** each feature. The profile is also documented in `docs/generators/<type>.md`; if one changes, the other must change too.

   | | Decision tree | DES | Markov (no generator yet) |
   |---|---|---|---|
   | Supports | F1, F6 | F1–F10 | F1–F4, F7, F10 |
   | Approximates | F2, F3, F5, F7, F10 | — | F5, F6, F8, F9 |
   | Does not support | F4, F8, F9 | — | — |

   The Markov profile is informative: JaDES does not generate Markov models, but the analyzer gives its verdict as guidance.
3. **Analyzer.** `AdequacyAnalyzer` validates, normalizes, extracts the features and gives, per type of model, a verdict: adequate; adequate with approximations (which ones, with their assumption and evidence); or not adequate (because of which features). It only throws for incoherent knowledge.
4. **Generators.** `CentralModelFactory` runs the analyzer before generating a tree: a tree that is not adequate is rejected with an `UnsupportedOSDiFeatureException` that cites the report, and the approximations are logged as warnings. The temporary guard that rejected the 1.4 vocabulary while the generators did not read it (`TransitionVocabularyGuard`) was removed in phase 8.6.
5. **Type of model.** The class of the `Model` individual is kept, but only as the type that the user requests by default: the knowledge does not depend on it. The type may also be chosen after the analyzer, when generating (a parameter of the experiment or of the API), e.g., the simplest adequate type. This choice is not implemented yet.

## Consequences

**Positive:**
- A rejection cites a feature and its evidence, not an improvised check.
- The same report compares every type of model: the germ of the recommender.
- Approximations are declared, never silent.

**Negative:**
- The profile is declared twice (code and documentation), and both must be kept in sync.
- Detecting features in the canonical form is subtle (e.g., F4 needs a careful definition to exclude sequences that only move forward, `49145fc`).

**Neutral:**
- The DES does not run the analyzer: its profile supports every feature. What it rejects (e.g., strategy outcomes) are not features of the profile, and it rejects them in its own code.
- No current tree model of the test ontologies is "not adequate" for the tree: they are adequate or adequate with approximations (F5, F7, F10).

## Alternatives considered

1. **Keep the checks in each generator:** rejected; the reasons for a rejection were not comparable between generators.
2. **Remove the subclasses of `Model`, so that the type is always chosen when generating:** cleaner, but it would break the existing models; at most in OSDi 1.5.

## References

- Phase 6 of `docs/archive/osdi-1.4-transitions-plan.md` and its section 6.1; F9 changed to "does not support" in the tree in phase 7.6
- Commits `7bda193` (decisions), `88606e5` (features), `7949352` (profiles and analyzer), `49145fc` (F4)
- Tests: `TestFeatureExtractor`, `TestAdequacyAnalyzer`, with `OSDi_test_progression_features.ttl`

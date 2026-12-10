# Markov model generation in JaDES

JaDES does not generate Markov models yet. This document only records the expected capability profile, so that the adequacy analyzer ([ADR-016](../adr/adr-016-capability-profiles.md)) can compare it with those of the decision tree and the DES. The common assumptions are in [common.md](common.md).

## Capability profile

Confirmed in phase 6 of the OSDi 1.4 transitions plan (section 6.1, which defines when each feature is present). It is declared in code in `GeneratorProfile`, which the adequacy analyzer (`AdequacyAnalyzer`) uses for its verdict: if one changes, both must change. It is only informative: JaDES has no Markov generator, but the analyzer gives its verdict as guidance.

| Id | Feature | Markov |
|---|---|---|
| F1 | Initial heterogeneity (alternatives, proportions) | Supported |
| F2 | Competing risks | Supported (per cycle) |
| F3 | Chained transitions (with origin) | Supported |
| F4 | Backward transitions or cycles | Supported |
| F5 | Recurrent acute events (frequency) | Approximated (probability of an episode per cycle) |
| F6 | Dependence on history | Approximated (tunnel states, with an explosion of the number of states) |
| F7 | Risks that depend on age or time | Supported (tables per cycle) |
| F8 | Dependence on the time spent in a state | Approximated (tunnel states) |
| F9 | Continuous individual attributes | Approximated (mean values of the cohort) |
| F10 | Death as a transition, with absolute mortality | Supported |

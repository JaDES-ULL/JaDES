# ADR-018: Approximations of the decision tree when reading the canonical form

- **Date:** 2026-12-01
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

In phase 7, the decision tree generator started reading the canonical form ([ADR-015](adr-015-canonical-form.md)). A decision tree has no time: each path is a history, and each leaf is evaluated over the life of the patient (or the time horizon). Several features of the canonical form need time (competing risks, absence, rates, recurrent episodes, death as a transition), so the tree can only approximate them. Following [ADR-012](adr-012-osdi-conceptual-model.md), each approximation is declared, and what cannot be approximated reasonably is rejected.

## Decision

The approximations below were approved one by one (the letters are those used in the plan and the commits). W is the window of the pathway: from the onset age (or time 0) to the end age, the time horizon or, without horizon, the base life expectancy of the population.

| Id | Feature | Approximation |
|---|---|---|
| A | Competing risks (F2) | Probability that the element appears: 1 − Π(1 − pᵢ) over the applicable pathways (exact with constant risks in the same window) |
| B | Absence (`requiresAbsenceOf`, one-way `supersedes`) | Evaluated over the whole life of the branch: the temporal order is lost |
| C1 | Elements that end (F3) | The leaf is the final state: the payoffs and effects of the ended elements do not apply below the node that ends them; the time spent in them is ignored |
| D | Rates and probabilities with a period | 1 − e^(−λW), with λ the rate or −ln(1 − p)/T; constant rate assumed |
| E2 | Acute manifestation with risk and frequency (F5) | First episode according to the risk, assumed in the middle of the window; then the frequency: 1 + f·W/2 episodes (instead of f·W) |
| F | Death as a transition (F10) | Constant rate added to the mortality of the leaf: LE / (IMR + Σλ·LE); with a lifetime probability, a death branch at the start of its window |
| — | Initial proportion (F1) | It competes as one more risk: 1 − (1 − p₀)(1 − P) |
| — | Pathways triggered by an acute manifestation with frequency | Events with rate p·f |

Not supported (rejected with `UnsupportedOSDiFeatureException`), because a DES models them better: an acute manifestation triggered by another acute manifestation with frequency; individual attributes (F9: the mean value would be a weak analysis); durations (F8); cycles (F4); the initial proportion of a sub-progression, of a member of an alternative rule or of an element with ages; and ending an element with strategies with outcomes, adverse events or guidelines.

## Consequences

**Positive:**
- Every approximation of the tree is declared in its profile ([ADR-016](adr-016-capability-profiles.md)) and logged when used.
- The tree keeps generating the existing models, with the same results except where an approximation is new (E2 changed P30 and P55).

**Negative:**
- The tree loses the temporal order of the events; results can differ from the DES for the same knowledge.

**Neutral:**
- The detailed formulas and their cases are in `docs/generators/decision-tree.md`.

## Alternatives considered

The plan and the commits only record the chosen options. The labels C1 and E2 show that other options were discussed (e.g., a C2 and an E1), but their content was not recorded. E2 replaced the previous behaviour, f·W episodes from the start of the window, which ignored that the first episode depends on the risk.

## References

- Section 7.1 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `3ec09dc` and `5a15ef9` (7.1, E2), `cc9f564` and `dbd59cb` (7.2), `cd89b0c` (7.3, C1), `978b556` (7.4), `7bf1b19`, `3934fc9` and `1ce26e9` (7.5), `5149fa2` and `7257b02` (7.6)
- Tests: R01–R26 of `OSDi_test_tree_pathways.ttl`

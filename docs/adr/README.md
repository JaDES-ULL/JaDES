# Architecture Decision Records

Each file records one decision: its context, what was decided, the alternatives considered and its consequences. Accepted ADRs are not rewritten: a later decision supersedes them with a new ADR, and both link to each other.

## Naming

- **Architecture and process:** `adr-NNN-<slug>.md`, numbered sequentially (ADR-001, ADR-002…).
- **Semantics of OSDi:** `osdi-<id>-<slug>.md`, keeping the ids already used in the code, the tests and the archived plans: `D1`–`D12` (OSDi 1.3 vocabulary), `C1`–`C12` (OSDi 1.4), `A<n>` (canonical forms, phase 5 of the 1.4 plan) and `S<n>` (decided semantics that had no id). In the text, write them as `OSDi-D1`, `OSDi-C3`…, so that they are not confused with the test cases of the same letter (e.g., the DES cases D01–D16).

## Index

### Architecture and process

| ADR | Title | Status | Date |
|---|---|---|---|
| [ADR-001](adr-001-multi-module-maven-structure.md) | Multi-module Maven structure | Accepted | 2026-01-08 |
| [ADR-002](adr-002-java-17-lts.md) | Java 17 LTS as target | Superseded by ADR-011 | 2026-01-08 |
| [ADR-003](adr-003-deprecate-factory-package.md) | Deprecate the factory package | Accepted | 2026-01-08 |
| [ADR-004](adr-004-self-registration.md) | Self-registration pattern for simulation objects | Accepted | 2026-01-08 |
| [ADR-005](adr-005-jacoco-by-default.md) | JaCoCo coverage enabled by default | Accepted | 2026-01-08 |
| [ADR-006](adr-006-conventional-commits.md) | Conventional Commits | Superseded by ADR-020 | 2026-01-08 |
| [ADR-007](adr-007-google-java-style.md) | Google Java Style Guide with adaptations | Accepted | 2026-01-08 |
| [ADR-008](adr-008-modularize-jades-utils.md) | Planned modularization of jades-utils | Proposed | 2026-01-08 |
| [ADR-009](adr-009-jades-random-module.md) | `jades-random` module for probability distributions | Accepted | 2026-01-09 |
| [ADR-010](adr-010-jades-examples-not-published.md) | `jades-examples` module not published to Maven Central | Accepted | 2026-01-09 |
| [ADR-011](adr-011-java-25.md) | Java 25 as target | Accepted | 2026-04-17 |
| [ADR-012](adr-012-osdi-conceptual-model.md) | OSDi is a conceptual model, with three levels that do not mix | Accepted | 2026-11-29 |
| [ADR-013](adr-013-osdi-reference-copy.md) | The OSDi repository is the reference; JaDES uses an identical copy of a published version | Accepted | 2026-11-25 |
| [ADR-014](adr-014-two-kinds-of-diagnostics.md) | Two kinds of diagnostics: conceptual validator and adequacy analyzer | Accepted (amended by ADR-024) | 2026-11-30 |
| [ADR-015](adr-015-canonical-form.md) | Canonical form in the ontology and normalization in memory | Accepted (amended by ADR-024) | 2026-11-30 |
| [ADR-016](adr-016-capability-profiles.md) | Capability profiles of the generators, and the type of model | Accepted | 2026-12-01 |
| [ADR-017](adr-017-cumulative-hazard-scheduler.md) | Scheduling of the progression by cumulative hazard in the DES | Accepted | 2026-12-02 |
| [ADR-018](adr-018-decision-tree-approximations.md) | Approximations of the decision tree when reading the canonical form | Accepted | 2026-12-01 |
| [ADR-019](adr-019-validation-examples.md) | Published studies as validation examples | Accepted | 2026-11-24 |
| [ADR-020](adr-020-commit-conventions.md) | Conventional commit types, one commit per functionality | Accepted | 2026-12-11 |
| [ADR-021](adr-021-extreme-value-verification.md) | Extreme value verification of the decision trees | Accepted (amended by ADR-023) | 2026-12-11 |
| [ADR-022](adr-022-random-streams-per-replication.md) | Random number streams per replication | Accepted | 2026-12-11 |
| [ADR-023](adr-023-extreme-values-of-strategy-results.md) | Extreme values of the results of the strategies | Accepted | 2026-12-21 |
| [ADR-024](adr-024-knowledge-of-a-model.md) | A model only reads its own knowledge | Accepted | 2026-12-21 |

### Semantics of OSDi

#### OSDi 1.3

| ADR | Title | Status | Date |
|---|---|---|---|
| [OSDi-D1](osdi-d01-intervention-target.md) | Target of an intervention | Accepted | 2026-11-15 |
| [OSDi-D2](osdi-d02-strategy-replacement.md) | The strategies of an intervention are replacement effects | Accepted (amended by OSDi-S7) | 2026-11-15 |
| [OSDi-D3](osdi-d03-effect-magnitude.md) | Semantics of the magnitude of an effect | Accepted | 2026-11-13 |
| [OSDi-D4](osdi-d04-strategy-outcomes.md) | Outcomes of a strategy | Accepted (amended by OSDi-S7 and OSDi-D12) | 2026-11-15 |
| [OSDi-D5](osdi-d05-fails-if-health-condition.md) | A strategy may fail when a health condition appears | Accepted (amended by OSDi-D12) | 2026-11-19 |
| [OSDi-D6](osdi-d06-efficacy-time-to-event.md) | Efficacy, times to event and resolution | Accepted (amended by OSDi-D12) | 2026-11-15 |
| [OSDi-D7](osdi-d07-one-time-utilities.md) | One-time utilities are QALY losses | Accepted | 2026-11-15 |
| [OSDi-D8](osdi-d08-adverse-events.md) | Adverse events | Accepted (amended by OSDi-D13) | 2026-11-16 |
| [OSDi-D9](osdi-d09-relapses-and-recurrences.md) | Relapses and recurrences, without new vocabulary | Accepted | 2026-11-17 |
| [OSDi-D10](osdi-d10-population-defaults.md) | Population without age, sex, life expectancy or base utility | Accepted | 2026-11-19 |
| [OSDi-D11](osdi-d11-detection-properties.md) | Detection properties belong to detection strategies | Accepted (amended by OSDi-D15) | 2026-11-15 |
| [OSDi-D12](osdi-d12-resolution-of-a-health-condition.md) | Resolution of a health condition, and the courses of strategies in the DES | Accepted (amended by OSDi-D14) | 2026-12-14 |
| [OSDi-D13](osdi-d13-adverse-events-in-the-des.md) | Adverse events in the DES, and the duration of their effects | Accepted (amended by OSDi-D14) | 2026-12-14 |
| [OSDi-D14](osdi-d14-mortality-effects-of-outcomes-and-adverse-events.md) | Effects of the outcomes and adverse events on mortality in the DES | Accepted (provisional until P-23) | 2026-12-14 |
| [OSDi-D15](osdi-d15-detection-in-the-des.md) | Detection in the DES | Accepted | 2026-12-17 |
| [OSDi-D16](osdi-d16-effects-of-strategies.md) | Effects of the strategies in the DES | Accepted | 2026-12-18 |

#### OSDi 1.4

| ADR | Title | Status | Date |
|---|---|---|---|
| [OSDi-C1](osdi-c01-requires-conjunction.md) | Several conditions of a pathway are combined with AND | Accepted | 2026-11-29 |
| [OSDi-C2](osdi-c02-competing-pathways.md) | Several pathways towards the same element are competing risks | Accepted | 2026-11-29 |
| [OSDi-C3](osdi-c03-risk-parameter-otherwise.md) | The risk parameter of an element applies when no pathway does | Accepted | 2026-11-29 |
| [OSDi-C4](osdi-c04-elements-without-risk.md) | Elements without risk and elements only reachable through pathways | Accepted | 2026-11-29 |
| [OSDi-C5](osdi-c05-requires-present-now.md) | `requires` means "present now"; history is `requiresHistoryOf` | Accepted | 2026-11-29 |
| [OSDi-C6](osdi-c06-sequential-rules-and-duration.md) | Risk and duration of the steps of a sequential rule | Accepted | 2026-11-29 |
| [OSDi-C7](osdi-c07-origin-and-supersedes.md) | Origin of a pathway, and the meaning of `supersedes` | Accepted | 2026-11-29 |
| [OSDi-C8](osdi-c08-temporal-reference-of-risks.md) | Every risk declares what it measures | Accepted | 2026-11-29 |
| [OSDi-C9](osdi-c09-death-transition.md) | Death as a transition | Accepted | 2026-11-29 |
| [OSDi-C10](osdi-c10-alternatives-and-supersedes.md) | Alternatives are fixed heterogeneity; `supersedes` is a change over time | Accepted | 2026-11-29 |
| [OSDi-C11](osdi-c11-backward-transitions-and-cycles.md) | Backward transitions and cycles are valid knowledge | Accepted | 2026-11-29 |
| [OSDi-C12](osdi-c12-generation-notes.md) | Generation notes live in the documentation of each tool, not in OSDi | Accepted | 2026-11-29 |

#### Canonical forms (OSDi 1.4)

Only the short forms whose expansion involved a decision have an ADR; the rest are listed in table 5.1 of the OSDi 1.4 transitions plan.

| ADR | Title | Status | Date |
|---|---|---|---|
| [OSDi-A7](osdi-a07-always-present-appears-once.md) | "Always present" means "appears once" | Accepted | 2026-11-30 |
| [OSDi-A8](osdi-a08-sub-progressions.md) | Sub-progressions in the canonical form | Accepted | 2026-11-30 |
| [OSDi-A11](osdi-a11-sequences.md) | Sequences: one step at a time, and entering again | Accepted | 2026-12-01 |
| [OSDi-A14](osdi-a14-duration-of-an-element.md) | The duration of an element outside a sequence is an exit transition | Accepted | 2026-11-30 |
| [OSDi-A17](osdi-a17-alternatives.md) | Alternatives between progression elements | Accepted | 2026-11-30 |
| [OSDi-A20](osdi-a20-initial-proportion.md) | Initial proportion of an element | Accepted | 2026-11-30 |
| [OSDi-A21](osdi-a21-acute-risk-and-frequency.md) | Acute manifestation with a risk and a frequency | Accepted | 2026-11-30 |
| [OSDi-A22](osdi-a22-development-is-a-form-of-the-disease.md) | A development is a form of presentation of the disease | Accepted (amended by OSDi-D12) | 2026-12-13 |

#### Decided semantics without an id

| ADR | Title | Status | Date |
|---|---|---|---|
| [OSDi-S1](osdi-s01-payoff-combination.md) | Combination of payoffs and effects | Accepted | 2026-10-02 |
| [OSDi-S2](osdi-s02-absolute-utilities.md) | Absolute utilities are converted into disutilities | Accepted | 2026-11-01 |
| [OSDi-S3](osdi-s03-time-horizon.md) | Time horizon | Accepted | 2026-11-17 |
| [OSDi-S4](osdi-s04-onset-and-end-ages.md) | Onset and end ages are a window of ages | Accepted | 2026-11-01 |
| [OSDi-S5](osdi-s05-sex-of-the-population.md) | Sex of the population | Accepted | 2026-11-16 |
| [OSDi-S6](osdi-s06-risk-modifier.md) | Risk modifiers are part of the risk, not effects | Accepted | 2026-11-29 |
| [OSDi-S7](osdi-s07-combination-rules.md) | Unified combination rules; a group only classifies | Accepted | 2026-12-04 |
| [OSDi-S8](osdi-s08-age-of-the-population.md) | Age of the population | Accepted | 2026-12-13 |

## Template

```markdown
# ADR-NNN: <Short title>

- **Date:** YYYY-MM-DD
- **Status:** Proposed | Accepted | Deprecated | Superseded by ADR-NNN
- **Deciders:** <names or roles>

## Context
<Background and problem>

## Decision
<What was decided and why>

## Consequences
**Positive:**
- …

**Negative:**
- …

**Neutral:**
- …

## Alternatives considered
1. **<Alternative>:** <why it was rejected>

## References
- <links to code, tests, commits, discussions>
```

## Contributing a new ADR

1. Copy the template and use the next free number (or the OSDi id).
2. Fill in every section, especially "Alternatives considered".
3. Add it to the index.
4. To change an accepted decision, write a new ADR that supersedes it, and update the status of the old one (the only edit an accepted ADR admits).

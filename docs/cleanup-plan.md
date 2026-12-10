# Plan: documentation cleanup and strategy for pending work

Instructions for Claude Code. Read them completely before starting. This plan complements `Claude.MD`, whose rules still apply: one change per commit, full `jades-hta` suite after each change, no push unless asked, approval before touching the semantics of OSDi.

Prepared on 2026-12-09/10 after reviewing `Claude.MD`, everything in `docs/`, the module docs and the TODO/FIXME markers of the code.

## Decisions taken (2026-12-10)

1. Pending work lives in a single backlog, `docs/pending.md`, with stable ids (`P-xx`). TODO markers in the code cite them (`TODO(P-xx)`).
2. Finished plans are archived (`docs/archive/`), not deleted.
3. English everywhere: documentation and file names. `Claude.MD` keeps the instruction to answer the user in Spanish.
4. One ADR per decision.
5. Writing back to OSDi (`doPersist`, `doInitialize` of the wrappers) is a future goal: the empty methods stay, with a `TODO(P-xx)` that points to it.

## Diagnosis

- **Plans are both a journal and the source of truth.** `plan_OSDi_1.4_transiciones.md`, `osdi-1.3-diseno.md`, `osdi-1.3-traslado.md` and `osdi-1.4-fase0-inventario.md` (~1,700 lines, Spanish) mix the current decisions (D1–D11, C1–C12, phases 5–8), the phase log and the pending work. Some decisions were later amended (e.g., A8, A11), so the current one is only found by reading everything.
- **`known-limitations.md` is outdated** with respect to `docs/generadores/`: e.g., its conformance table says that the tree ignores `supersedes` and rejects `hasInitialProportion`, both read since phase 7; its "future work: developments in the DES" predates the canonical form.
- **`Claude.MD` duplicates the semantics** already in `OSDi.ttl` and `docs/generadores/`. It is loaded in every session, so trimming it saves tokens.
- **Two ADR formats.** `docs/development/architecture-decisions.md` (ADR-001 to ADR-010, January 2026) is stale: ADR-002 says Java 17, but the build uses `release 25`. README, CONTRIBUTING, `coding-standards.md`, `getting-started.md` and CHANGELOG also say Java 17.
- `jades-core/docs/ANALISIS_ARQUITECTURA.md` (SOLID analysis, January 2026) and the per-module `docs/` are probably stale; `jades-hta/docs/` is empty.
- **Id clash:** decisions D1–D11 and DES test cases D01–D16.
- **About 80 files** (code, tests and test TTL) cite `plan_OSDi_1.4_transiciones.md` or `osdi-1.3-diseno.md` by path; 6 cite `known-limitations.md`.
- **112 markers** (100 TODO, 12 FIXME; 91 in `jades-hta`): ~10 obsolete (e.g., `HTAModel`, fixed random number, solved by the cumulative hazard scheduler; `USES_SAME_MODEL_ITEMS_AS // TODO: Remove??`), ~25 documented limitations that cite `known-limitations.md`, ~25 empty methods (`doPersist`, `doInitialize`, core strategy stubs), ~20 untracked technical debt (e.g., `StandardSpainDeathSubmodel`, commented collectors in `JsonOutputGroupBuilder`, `EpidemiologicCollector`). In TTL: the `osdi:TODO` annotation property in the published `OSDi.ttl` (only removable in a 1.4.x) and three `hasSource "TODO: Buscar"` in `T1DM.ttl`.

## Target structure

```
Claude.MD                 trimmed, in English: guiding principle, commands, how to work, publication, test conventions
docs/adr/                 one decision per file + README.md (index)
docs/generators/          single source of the conventions of each generator (absorbs known-limitations.md)
  common.md, decision-tree.md, des.md, markov.md
docs/pending.md           single backlog with ids (P-xx)
docs/archive/             finished plans, as they are, with an English header: "Archived; see docs/adr"
```

Archive names: `osdi-1.3-design.md`, `osdi-1.3-transfer.md`, `osdi-1.4-phase0-inventory.md`, `osdi-1.4-transitions-plan.md`. Their content stays in Spanish (historical record; translating ~1,700 lines adds nothing). Confirm with the user before L5 if this exception is not acceptable.

### ADR naming

Existing ids are kept, so that the references in the code and the tests still make sense:

- Architecture and process: `docs/adr/adr-NNN-<slug>.md` (ADR-001 to ADR-010 migrated, new ones from ADR-011).
- OSDi semantics: `docs/adr/osdi-<id>-<slug>.md`, with ids `D1`–`D11` (1.3), `C1`–`C12` (1.4), `A<n>` (canonical forms of phase 5) and `S<n>` (decided semantics without an id until now). In the text, write them as `OSDi-D1`, `OSDi-C3`, to avoid the clash with the test cases D01–D16.

Each ADR: status, date, context, decision, alternatives considered (the plans record the discarded ones and why), consequences, evidence (tests, commits) and related ADRs. Only the final version of each decision; an amended decision says what it replaced.

Candidate list (to confirm in L2; one ADR per line):

| Id | Title |
|---|---|
| ADR-011 | Java 25 (supersedes ADR-002) |
| ADR-012 | OSDi is a conceptual model: three levels that do not mix |
| ADR-013 | Reference copy of OSDi and publication process (option A) |
| ADR-014 | Two kinds of diagnostics: conceptual validator and adequacy analyzer |
| ADR-015 | Canonical form in the ontology and in-memory normalization (no intermediate model; validate before normalizing) |
| ADR-016 | Capability profiles of the generators and choice of the model type |
| ADR-017 | Cumulative hazard scheduler in the DES |
| ADR-018 | Approximations of the decision tree (A–F, E2 of phase 7) |
| ADR-019 | Published studies as validation examples |
| OSDi-D1 … D11 | Decisions of OSDi 1.3 (target, strategy replacement, effect magnitudes, outcomes, `failsIf`, efficacy, one-time utilities, adverse events, relapses, population defaults, detection properties) |
| OSDi-C1 … C12 | Decisions of OSDi 1.4 (C1–C12 of the phase 0 inventory) |
| OSDi-A7 | "Always present" means "appears once" (`requiresNoHistoryOf`, `Constant_Duration0`) |
| OSDi-A11 | Sequences: at most one step at a time; entering again |
| OSDi-A14 | Duration of an element outside a sequence is an exit transition |
| OSDi-A17 | Alternatives: heterogeneity fixed when entering the context, `hasProportionWithinGroup` |
| OSDi-A20 | Initial proportion: point prevalence, relation between element and population |
| OSDi-A21 | Acute manifestation with risk and frequency |
| OSDi-A8 | Sub-progression with several parents: appears once in the context of any of them |
| OSDi-S1 | Combination of payoffs and effects |
| OSDi-S2 | Absolute utilities as disutilities |
| OSDi-S3 | Time horizon |
| OSDi-S4 | Onset and end ages as a time window |
| OSDi-S5 | Sex of the population |
| OSDi-S6 | `hasRiskModifier` (relative risk modifier, not an `Effect`) |
| OSDi-S7 | Unified combination rules (alternatives, coexistence, sequence) for progressions, strategies and guidelines; a group only classifies (`ac02b9a`, `f073c25`) |

## Steps

One commit per step (or per block of ADRs in L2). None of them changes behaviour: the full suite must pass without changes.

| Step | Content | Done when |
|---|---|---|
| L0 | Revert the catalogs rewritten by Protégé; save this plan | Done (2026-12-10) |
| L1 | Create `docs/adr/` with its index; migrate ADR-001 to ADR-010 (translated, mark ADR-002 as superseded); add ADR-011 (Java 25); remove `docs/development/architecture-decisions.md` and update its two references | Done (2026-12-10). Java 25 since `a0eff90` (2026-04-17); four files use type patterns in `switch` (Java 21+) |
| L2 | Write the ADRs of the list above from the plans. Show them to the user in blocks (architecture, D, C, A and S) and wait for approval of each block | Done (2026-12-10) |
| L3 | Translate `docs/generadores/` into `docs/generators/`. Move into it what is still valid of `known-limitations.md`, checking each statement against the code; the conformance table comes from the profiles. Remove `known-limitations.md` and `docs/generadores/` | Done (2026-12-10) |
| L4 | Write `docs/pending.md` with everything pending in the four plans, in `Claude.MD` and in the code, grouped by area, each with an id, its source and what blocks it | Done (2026-12-10) |
| L5 | Move the plans to `docs/archive/` with the English names and header. Update the ~80 references in code, tests and test TTL so that they cite the ADR or `docs/generators/` (comments only; do not touch `OSDi.ttl` or the examples, which are published copies) | Done (2026-12-10); the old names remain only in this plan |
| L6 | Review every TODO/FIXME: remove the obsolete ones (check them first), turn the rest into `TODO(P-xx)` and add to `pending.md` what is missing. The empty `doPersist`/`doInitialize` methods cite the backlog item "writing back to OSDi" | Done (2026-12-10) |
| L7 | Trim and translate `Claude.MD` (the semantics becomes an index of ADRs; versions, examples and tests updated). Fix Java 17 in README, CONTRIBUTING, `coding-standards.md`, `getting-started.md` and CHANGELOG. Review `jades-core/docs/ANALISIS_ARQUITECTURA.md` and the per-module docs: update, archive or remove (ask the user) | Done (2026-12-10). The analysis is archived; the module docs, the architecture overview, the guides, the examples and the `jades-examples` README are in English. Checking their snippets found that the healthcare examples serve no patients (P-58) |

## Strategy for pending work

Order by value and dependencies. The ids are those of [pending.md](pending.md).

1. **Small and cheap debt** (P-01 to P-11): phase 10.3 (~150 `DI_Incidence` without period in the tree test files, W3 warnings only); move `/OSDi.ttl`, `/skos.rdf` and `/time.owl` to a package path; Excel distributions (`ParamSheet` always reads two parameters; exponential formula; `POISSON.INV` does not exist); `PoissonVariate` in the DES; remove `TimeToEventCalculatorFactory` (with phase 20.1, `PROBABILITY_RR`), apparently dead since phase 8.1; coverage gaps.
2. **Coco (2007) in the tree** (P-12). Its main blocker (the tree did not read `Pathway`) was removed in phase 7. Missing: four arms in the validation suite, and the checks listed in phase 24 of the 1.3 design. It completes the validation of the tree with three published studies.
3. **DES parity** (P-15 to P-23, the large block), in this order:
   - a. minor defects of phase 20 (fractional horizon, second-order age, missing tests);
   - b. developments (the largest semantic gap; blocks `BD_ModelKnowledge`);
   - c. several payoffs of the same type (phase 22.3) and `InstantDeathEffect` of an intervention;
   - d. strategy outcomes, adverse events and guidelines (phase 21), with Evans also in the DES;
   - e. detection and screening (phase 23), after the decisions of item 4.
   - Milestone: the biotinidase example in the DES.
4. **Open decisions** (P-24 to P-29), **needed before 3e:** false negatives of the screening; the seven decisions of phase 23; screening panels (several diseases); target in a manifestation of a development; guidelines as continuous or discrete applications (~62 € per case for the hearing aids).
5. **Reference cases D, C, H and F** (P-14) (type 1 diabetes, staged cancer, hepatitis C, heart failure): models that need a DES (cycles, time in state, attributes); they test the DES profile and the adequacy analyzer.
6. **OSDi 1.5 design** (P-36 to P-42), as one plan once the DES is on par: OWL-Time units and mortality tables in `Population` (C8, C9); a single notion of group; disease prevalence linked to the disease; attributes (P1, P2, P4) and their dynamics; `Attribute_HbA1c` and `Attribute_DurationOfDiabetes` out of the core; effects with a time window; death in the cumulative hazard scheduler; remove `osdi:TODO`; own namespace for the examples.
7. **Long term** (P-30 to P-35, P-43 to P-45): choose the model type when generating (the recommender); writing back to OSDi; Markov generator; tree improvements (MAX by intervals, absolute utilities, N19, N41, N30, `hasConditionExpression`).

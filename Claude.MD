# JaDES: guide for Claude Code

JaDES is a Java simulation library for the economic evaluation of health technologies. The `jades-hta` module generates models from the **OSDi** ontology (OWL, Turtle, version 1.4, IRI `https://w3id.org/ontologies-ULL/OSDi`; local copy in `jades-hta/src/main/resources/es/ull/simulation/hta/osdi/ontology/OSDi.ttl`). Today it generates decision trees exported to Excel and discrete-event simulation (DES) models; in the future, also Markov models.

**Reply to the user in Spanish. Code, comments, documentation and file names are in English.**

## Guiding principle: OSDi is a conceptual model

OSDi represents the **knowledge** about a health intervention to be evaluated (the disease, its progression, the population and the interventions) as the evidence describes it. It is not the specification of a tree, a DES or a Markov model: those models are **generated** from the knowledge ([ADR-012](docs/adr/adr-012-osdi-conceptual-model.md)).

- **Three levels that do not mix:**
  1. **Conceptual semantics**, in `OSDi.ttl` (`rdfs:comment`) and the OSDi ADRs: what each class and property means. It never mentions trees, DES or Markov.
  2. **Canonical form**, in the ontology itself: OSDi's `Pathway` and its vocabulary. Short forms are normalized to it in memory (`ProgressionNormalizer`, [ADR-015](docs/adr/adr-015-canonical-form.md)).
  3. **Conventions of each generator**: how the knowledge is translated, which assumptions or approximations are introduced, and what cannot be represented. They go in [docs/generators/](docs/generators/common.md) and the Javadoc, never in `OSDi.ttl` ([OSDi-C12](docs/adr/osdi-c12-generation-notes.md)).
- **Each decision is taken in two steps:** first, what is conceptually right or most precise; then, how each generator translates or approximates it. Do not simplify or distort a concept so that it fits a generator. If both conflict, explain it and ask.
- **Not every piece of knowledge has to be generable with every type of model.** A generator that cannot represent something rejects it explicitly and with a reason, or declares the approximation it applies. It never ignores it silently.
- **Two kinds of diagnostics** ([ADR-014](docs/adr/adr-014-two-kinds-of-diagnostics.md)): inconsistencies of the knowledge are always rejected; the inadequacy of a type of model is reported, not treated as an error of the knowledge.
- **Medium-term goal:** a tool that identifies the type of model best suited to the available knowledge. Each generator declares a capability profile ([ADR-016](docs/adr/adr-016-capability-profiles.md)).
- **Parameters are represented as they come from the evidence** (probability with its period, rate, time to event, rate ratio). Converting them is the job of the generator, which documents its assumptions.
- **Tests and example files describe knowledge.** They are not adapted to a generator. If a case cannot be represented with a type of model, the test checks that it is rejected or that the approximation is reported.

## Commands

Which tests to run depends on the module changed. Modules depend in a chain (random → api → utils → core → {examples, hta}), and `-am` runs the tests of the upstream modules too, so filter them out when only a leaf module changes:

| Module changed | Tests to run |
|---|---|
| `jades-hta` only | hta suite (command below) |
| `jades-examples` only | `mvn -pl jades-examples -am test` |
| `jades-core`, `jades-utils`, `jades-api` or `jades-random` | everything: `mvn test` |

```bash
# Full suite of jades-hta, without the tests of upstream modules (all hta tests are in es.ull.simulation.hta)
mvn -pl jades-hta -am test -Dtest='es/ull/simulation/hta/**/*' -Dsurefire.failIfNoSpecifiedTests=false

# Only the decision tree tests and the Excel regression
mvn -pl jades-hta -am test -Dtest='TestDecisionTreeOutcomes,TestDecisionTreeStructure,TestDecisionTreeMalformedModels,TestHTAExcelGeneration' -Dsurefire.failIfNoSpecifiedTests=false

# Exclude known defects (when there are any again)
mvn -pl jades-hta -am test -DexcludedGroups=known-issue,validation

# Validation suite: examples of jades-hta/examples (excluded by default; report in jades-hta/target/validation/report.md)
mvn -pl jades-hta -am test -Pvalidation

# Write to disk the Excel files of the tree tests (by default they are evaluated in memory)
mvn -pl jades-hta -am test -Djades.tests.excel=true
```

Tree tests load each ontology once (`DecisionTreeTestSupport.loadModel`) and evaluate the Excel workbook in memory (`HTAExcelModelFactory.createWorkbook`). By default they use a reduced copy of the template, without the sheets that do not take part in the deterministic results (`DecisionTreeTestSupport.SHEETS_NOT_IN_RESULTS`). With `-Djades.tests.excel=true` they use the full template and write the files. `TestHTAExcelGeneration` always uses the full template and writes two cases (`TEST_Experiment1` and `PBD_ExperimentBase`; all of them with the property or with `-DkeepExcel=true`). After changing the template (`model_template.xlsm`), also run the tests with `-Djades.tests.excel=true`.

## How to work

1. **To fix a defect, first confirm that the test fails** and copy the actual message. Never change an expected value to make a test pass: if it looks wrong, stop and explain why.
2. **Compute expected values by hand, before implementing**, from the semantics (not from what the code returns). Show the computation. In delicate cases, use a subagent that has not seen the implementation.
3. **Show the change and wait for approval before applying it** when it affects the semantics of OSDi, the ontology, or more than one production file.
4. **One commit per functionality** ([ADR-020](docs/adr/adr-020-commit-conventions.md)): `<type>(<scope>): <subject> (P-xx)`, with the code, tests, documentation, `CHANGELOG.md` line and removal of the item from `docs/pending.md` together. Do not touch anything outside the requested scope; if you see another problem, record it in `docs/pending.md` and tell the user.
5. While working on a change, run the test classes it affects. Before each commit, run the tests that the module changed requires (see "Commands"): the full suite of `jades-hta` for changes in hta, everything for changes in core or below. If something fails, stop and explain why. Changes that only touch documentation or comments do not need it.
6. If you investigate without changing anything, say so explicitly and do not edit files.
7. Document each decision according to its level:
   - **conceptual**: in the comment of the property in `OSDi.ttl`, following "Reference copy" below (only in a `-dev` draft; a published copy is never edited), and as an ADR in [docs/adr/](docs/adr/README.md);
   - **generation**: in the Javadoc of the affected method and in `docs/generators/<type>.md`;
   - **architecture**: as an ADR.
8. Pending work goes in [docs/pending.md](docs/pending.md) with a `P-xx` id; code markers cite it as `TODO(P-xx)`. Remove the item when it is done.
9. Do not push unless asked.

## OSDi versions

- **1.3** (published 2026-11-26), **1.3.1** (2026-12-06, corrections without changes of meaning) and **1.4** (2026-12-06: the progression as transitions, with `Pathway` as the canonical form, and unified combination rules). Their decisions are ADRs (OSDi-D, OSDi-C, OSDi-A, OSDi-S); the plans are archived in [docs/archive/](docs/archive/).
- What remains of the 1.4 plan does not change the ontology. OSDi 1.5 candidates are in [docs/pending.md](docs/pending.md).

**Reference copy** ([ADR-013](docs/adr/adr-013-osdi-reference-copy.md)). The OSDi repository is the reference: `jades-hta/src/main/resources/es/ull/simulation/hta/osdi/ontology/OSDi.ttl` is an identical copy of a published version. `TestOSDiPublishedCopy` checks the header, compares the SHA-256 of the copy (with LF line endings) with the one registered for its version in `PUBLISHED_SHA256`, and requires every test ontology and example to import that version. Do not edit `OSDi.ttl` casually: a change is published in the OSDi repository as 1.4.x (additive) or 1.5 (changes the meaning of something published). If a phase needs the ontology before publishing it, the copy becomes a draft with its own version (e.g., `owl:versionInfo "1.5-dev"`, `owl:versionIRI <…/OSDi/1.5>`), changing the imports at the same time; the test is then skipped. When publishing, register the hash of the published file.

**Publishing a version.** In the OSDi repository (`ontologies-ULL/OSDi`), on a `release-X.Y` branch: `OSDi.ttl` copied unchanged from JaDES, `individuals/PBD.ttl` and `individuals/T1DM.ttl` (copies of the test ones), the examples of `examples/`, and the `## OSDi X.Y` section of `CHANGELOG.md`. When it reaches `main`, the `generate_doc.yml` workflow generates the documentation (`docs/X.Y`), the tag `vX.Y` and the release with `OSDi.ttl`. Publish each version with its own push and wait for the workflow before the next one: it only runs on the last commit. w3id (`perma-id/w3id.org`, `ids/ontologies-ULL/OSDi`) resolves versions X.Y and X.Y.Z.

## Validation examples

`jades-hta/examples/` ([ADR-019](docs/adr/adr-019-validation-examples.md)): one example per published study, each in its folder with its `.ttl` (imports OSDi; individuals in the OSDi namespace), its `README.md` (citation, representation, explicit assumptions, known differences) and `expected-results.json` (`published` values with their tolerance and where they appear, or `hand` values with the tolerance of the tests). The index is `examples/README.md`. `TestValidationExamples` (tag `validation`, excluded by default; run with the `validation` profile) generates each example and writes the report. `TestOntologyConsistency` also checks the consistency of the examples, and `TestConceptualValidator` that they have no conceptual diagnostics. Adding an example needs the user's approval. Generated examples (Evans and BD) are published unchanged in the OSDi repository (`examples/`); Coco is not, until JaDES generates it.

| Example | Content |
|---|---|
| `evans1997-migraine` | Evans et al. (1997), sumatriptan versus caffeine/ergotamine for migraine attacks |
| `vallejotorres2015-biotinidase` | Vallejo-Torres et al. (2015), newborn screening for biotinidase deficiency. `BD_ModelArticle` (tree, in USD, with the assumption of the article; reproduces its results with differences explained in its README), `BD_ModelReportBasqueCountry` and `BD_ModelReportGalicia` (trees, in EUR; the report of 2013 from which the article derives, with the cost of the screening test of each region) and `BD_ModelKnowledge` (DES, without the assumption; pending, P-17) |
| `coco2007-otitis` | Coco (2007), acute otitis media in children, four arms. Represented in OSDi; not generated yet (`"status": "pending"`, skipped by `TestValidationExamples`; P-12) |

## Tests

Decision tree tests, in `jades-hta/src/test/java/es/ull/simulation/hta/osdi/decisiontree/`:

- `DecisionTreeCatalog`: catalog of cases (`TreeCase`, `MalformedCase`) and the `KnownIssue` enum.
- `DecisionTreeTestSupport`: loading models, reading leaves and reading results from the Excel file.
- `TestDecisionTreeStructure`, `TestDecisionTreeOutcomes`, `TestDecisionTreeMalformedModels`, `TestDecisionTreeWarnings` (warnings of the generator, captured with `es.ull.simulation.hta.osdi.LogCapture`).

Test ontologies in `jades-hta/src/test/resources/` (all import `<https://w3id.org/ontologies-ULL/OSDi/1.4>`, the only version that JaDES resolves locally). The `hasDescription` of each experiment explains its case:

| File | Cases or tests |
|---|---|
| `OSDi_test_tree_developments.ttl` | S01–S10, S20, S21, S24 |
| `OSDi_test_tree_manifestations.ttl` | S11–S19, S22, S23, S25 |
| `OSDi_test_tree_payoffs.ttl` | P01–P77 (no P16): payoffs, acute manifestations, strategies, guidelines, outcomes, adverse events, horizon, population defaults, instant death, rules of strategies |
| `OSDi_test_tree_scenarios.ttl` | I01–I04 (I03–I04: target of the interventions in a progression) |
| `OSDi_test_tree_nbs.ttl` | B01–B09 (newborn screening; checked in `TestHTAExcelGeneration`) |
| `OSDi_test_tree_pathways.ttl` | R01–R26 (the canonical form in the tree: pathways, windows, death as a transition) |
| `OSDi_test_tree_malformed.ttl` | N01–N05, N07–N12, N14–N41 (cases that must throw an exception) |
| `OSDi_test.ttl` | `TestOSDiCompliance`, `TestOntology`, `TestHTAExcelGeneration`, `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `PBD.ttl` | `TestOntology`, `TestHTAExcelGeneration` (newborn screening tree), `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `T1DM.ttl` | `TestOntology`, `TestLoadOntology` (DES) |
| `OSDi_test_des.ttl` | D01–D16: `TestDESRisksAndEffects`, `TestDESPopulationDefaults`, `TestDESInterventionPayoffs`, `TestDESInterventionTarget`, `TestDESStrategies`, `TestDESDetection`; `DESTestSupport` simulates both arms with cost and QALY listeners |
| `OSDi_test_des_hazards.ttl` | H1–H33: `TestDESHazards` (cumulative hazard scheduler and canonical form in the DES) |
| `BD.ttl` | Only `TestOntologyConsistency` (no experiments; unfinished) |
| `OSDi_test_progression_malformed.ttl` | `TestConceptualValidator` and `TestOntologyConsistency`: one model `TV_<rule>_Model` per rule of the conceptual validator (V1–V4, V6–V15, W1, W3–W10) and `TV_OK…` models without diagnostics. `TestConceptualValidator` also records the errors of the other ontologies (only V12 in the malformed tree cases) |
| `OSDi_test_progression_canonical.ttl` | `TestProgressionNormalizer`: each short form (`…s`) and its canonical form (`…c`) |
| `OSDi_test_progression_features.ttl` | `TestFeatureExtractor`, `TestAdequacyAnalyzer`: features F1–F10 and the adequacy verdict |

`TestOntologyConsistency` loads with HermiT `OSDi.ttl` and every test ontology, as written: they must be consistent, and the reasoner must not deduce that two different diseases are the same individual (it would happen, e.g., with an intervention shared by models of different diseases, since it has exactly one target). `OSDi_test_tree_malformed.ttl` is checked case by case: N15, N20 and N22 are inconsistent on purpose. After changing `OSDi.ttl` or a test ontology, this test finds the errors that the `StructuralReasoner` does not see.

`TestOSDiCompliance` requires every "core" constant of `OSDiClass`, `OSDiObjectProperty` and `OSDiDataProperty` to exist in `OSDi.ttl`: renaming or removing a term of the ontology forces updating those enums.

Conventions of the tree cases:

- Individuals prefixed `TT_<case>_…`; one experiment per case, `TT_<case>_Experiment`.
- Common base: `TT_Population` (age 20, life expectancy 65), `TT_NewbornPopulation` (age 0, life expectancy 80), base utility 0.85, annual cost of the disease 1000 and `TT_TreatAnnualCost` (100 per year). Each case has its own interventions, `TT_<case>_InterventionTreat` (by default, it only adds `TT_TreatAnnualCost`) and `TT_<case>_InterventionNone`: an intervention has exactly one target, so it is not shared between models of different diseases.
- Usual values of the progressions (risk, annual cost, annual disutility, life expectancy reduction): DevA (0.3; 500; 0.10; 10), DevB (0.5; 300; 0.05; 4), DevC (0.2; 200; 0.02; —), DevD (0.7; 100; 0.01; —), DevE (0.4; 400; 0.08; 6), ManX (0.2; 150; 0.03; —), ManY (0.5; 250; 0.06; 2), ManZ (0.4; 350; 0.04; —).
- Semantic key of a leaf: names of the active progressions, sorted and joined with `+`; `""` if none; `DEATH` for death.
- Leaf probabilities are checked in the comparator arm. If the arms have different leaves, the case declares those of the assessed arm with `withAssessedLeaves`.
- Excel results: sheet `Process`, row 10, columns 6–11 (cost, life expectancy and QALYs of the assessed arm and of the comparator). Relative tolerance 1e-8.
- Default combination methods: costs ADD, disutilities ADD, life expectancy reduction MAX, mortality rate MAX.
- N cases check the type of the exception and a fragment of its message (`MalformedCase.expectedMessage`).
- Known defects are marked in the catalog with `knownIssue(...)` or `knownOutcomesIssue(...)` and a value of `KnownIssue`; their tests carry `@Tag("known-issue")`. When the defect is fixed, remove the mark and the enum value.
- Tests that load OSDi carry `@OSDiTest` (tag `osdi`).

## Decided semantics of OSDi

The decided semantics is valid for any type of model and is in the comments of `OSDi.ttl` and in the [ADRs](docs/adr/README.md). Read the ADR before touching a topic:

| Topic | ADRs |
|---|---|
| Combination of payoffs and effects; absolute utilities | OSDi-S1, OSDi-S2 |
| Effect magnitudes; risk modifiers | OSDi-D3, OSDi-S6 |
| Time horizon; onset and end ages; sex of the population | OSDi-S3, OSDi-S4, OSDi-S5 |
| Target of the interventions; population defaults | OSDi-D1, OSDi-D10 |
| Strategies, outcomes, adverse events, relapses, detection | OSDi-D2, D4, D5, D6, D7, D8, D9, D11 |
| Pathways and their conditions, competing risks, precedence | OSDi-C1, C2, C3, C5, C7 |
| Elements without risk, sequences, durations, sub-progressions | OSDi-C4, C6, A7, A8, A11, A14 |
| Temporal reference of risks; death as a transition | OSDi-C8, C9 |
| Alternatives, initial proportions, acute risk and frequency | OSDi-C10, A17, A20, A21 |
| Combination rules (progressions, strategies, guidelines); groups | OSDi-S7 |
| Backward transitions and cycles | OSDi-C11 |

## Model generation

The conventions of each generator (assumptions, approximations, rejections and capability profile) are in [docs/generators/](docs/generators/common.md): `common.md`, `decision-tree.md`, `des.md` and `markov.md`. Document every generation decision there and in the Javadoc.

The DES supports the ten features F1–F10; the tree approximates F2, F3, F5, F7 and F10 and does not support F4, F8 or F9, which need a DES ([ADR-018](docs/adr/adr-018-decision-tree-approximations.md)). Other differences between both generators (background mortality, developments, acute target, strategy outcomes in the DES) are listed in `des.md`, "Differences with the decided semantics", and in [docs/pending.md](docs/pending.md).

## Technical notes

- The project compiles with `release 25` ([ADR-011](docs/adr/adr-011-java-25.md)): if Maven uses another JDK, run it with `JAVA_HOME` pointing to a JDK 25.
- The IDE also compiles into `target/`: do not edit the sources while the tests run, and if `Unresolved compilation problem` errors or missing classes appear, run `mvn -pl jades-hta -am clean test`.
- OWL API 5.5.0 with `StructuralReasoner` (it does not check consistency); HermiT 1.4.5.519 only in `TestOntologyConsistency`, with `ignoreUnsupportedDatatypes` because of OWL-Time. owlexplanation 5.0.0 fails with an internal `NullPointerException` when explaining an inconsistency (P-55): to locate one, reduce the assertions to a minimal inconsistent set, checking with HermiT. Apache POI 5.4.1 for the Excel file.
- `OSDiMain genExcel --osdiPath <file> --osdiExperiment <experiment> --excelPath <xlsm>` generates the Excel file of a tree outside the tests (`TestOSDiMainGenExcel`). It accepts absolute or relative file paths without `file:///` (`OntologyLoader.getOntologyDocumentSourceFromString`).
- `OSDiWrapper` resolves the imports of SKOS and OWL-Time with local copies (`SimpleIRIMapper`) so as not to depend on w3.org (HTTP 429).
- `OSDiWrapper.Builder.build` maps the `owl:versionIRI` declared in the local copy of `OSDi.ttl` to the already loaded core. If that version changes, update the `owl:imports` of the test ontologies at the same time, or the old version will be downloaded.

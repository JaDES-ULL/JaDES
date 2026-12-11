# Pending work

Single backlog of JaDES and of its use of OSDi. Each item has a stable id (`P-xx`): code markers cite it as `TODO(P-xx)`, and an item that is done is removed from this list (its commit cites the id). Ids are never reused.

Items are grouped by area and listed in the recommended order within each area; the order between areas is in [the cleanup plan](cleanup-plan.md#strategy-for-pending-work). "Blocked by" names what must happen first.

Sources:

- **1.3 design**: `docs/archive/osdi-1.3-design.md` (phases 20 to 23, "Pendientes de decidir" and the log).
- **1.3 transfer**: `docs/archive/osdi-1.3-transfer.md`, section 3.
- **1.4 inventory**: `docs/archive/osdi-1.4-phase0-inventory.md`.
- **1.4 plan**: `docs/archive/osdi-1.4-transitions-plan.md`.
- **Claude.MD**, the generator documents in [generators/](generators/common.md), the [ADRs](adr/README.md) and the code markers.

## Small debt

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-01 | About 150 `DI_Incidence` without reference period remain in eight tree test files; they only produce W3 warnings. Declare each as `DI_LifetimeProbability` (no expected value changes). | 1.4 plan, phase 10.3 | — |
| P-02 | `/OSDi.ttl`, `/skos.rdf` and `/time.owl` are at the root of the jar: move them to a package path to avoid classpath collisions. | Claude.MD | — |
| P-03 | Excel: `ParamSheet` always reads two parameters of a distribution, so it fails with one-parameter distributions (exponential, Poisson, Bernoulli). | 1.3 transfer | — |
| P-04 | Excel: the exponential formula `-LN(RAND() / λ)` is not the inverse of the exponential (`-LN(RAND()) / λ`). | 1.3 transfer | — |
| P-05 | Excel: `POISSON.INV` does not exist in Excel. | 1.3 transfer | — |
| P-06 | DES: there is no Poisson generator (`PoissonVariate`). | 1.3 transfer | — |
| P-08 | Coverage gaps: strategies with utilities; guidelines with discount or within the time window of a node; `ADD_DISTINCT` with shared guideline costs; stages and sequential rules; assertions on pathways and acute manifestations in the DES; probabilistic or calculated parameters; in the DES, costs of the health technologies of a strategy and replacements on a development. Check which ones are still uncovered before writing tests. | Claude.MD; 1.3 design, phases 5 and 20.5 | — |
| P-09 | Tree tests compare the structure of the arms only when the leaves are declared for each arm; the rest assume that the leaves are the same in every arm. | 1.3 design, phase 9 | — |
| P-10 | The warning about the frequency of an acute target is emitted twice per model. Check whether it still happens. | 1.3 design, phase 15 | — |
| P-11 | Some progressions are shared between diseases in `OSDi_test.ttl` (e.g., `TEST_CoexistentDevelopment1`). Harmless today; separate them if OSDi ever restricts `hasProgressionElement`. | 1.3 design, phase 17 | An OSDi change |

## Validation examples

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-12 | Coco (2007) in the tree: the validation suite must read four arms; check the calculated parameters of utilities and costs, the effects of an intervention on the risk of an outcome, and the adverse events shared by several strategies. Review the representation decisions of the example (attendance as an outcome, mastoiditis as a `Pathway`, cost split, 5-day odds ratio). Publish it in the OSDi repository once JaDES generates it. | 1.3 design, phase 24; 1.4 plan, phases 9 and 10.5 | — |
| P-13 | Evans: check the published ICER table in the article and, optionally, add other published values (costs and QALYs per arm). | 1.3 design, phase 18; 1.3 transfer | — |
| P-14 | Reference cases that need a DES: D (type 1 diabetes; `T1DM.ttl` is migrated, a published example is missing), C (staged cancer), H (hepatitis C), F (heart failure). They test the DES profile and the adequacy analyzer. | 1.4 plan, phase 9 | P-15 to P-22 for a full DES |

## DES parity

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-15 | The horizon is rounded to whole years (24 hours become 0): support fractional horizons. | 1.3 design, phase 20.2; [des.md](generators/des.md) | — |
| P-16 | The age of the population does not distinguish heterogeneity from parameter uncertainty: a second-order age is sampled for each patient (as was done for the sex, [OSDi-S5](adr/osdi-s05-sex-of-the-population.md)). | 1.3 design, phase 20.4 | — |
| P-17 | Developments and their combination rules, including a development as target (rejected today). Possible correspondence with the tree: a rule of alternatives is a categorical draw when entering the context; a coexistent development with risk p is an independent draw; a development without risk is always present; its payoffs are annual while the patient has it; the risk of its manifestations only applies while it is present. Blocks the DES model of the biotinidase example (`BD_ModelKnowledge`). | 1.3 design, phase 22.1; former `known-limitations.md` | — |
| P-18 | Several costs or utilities of the same type in conditions and interventions: the first one is used (with a warning in `OSDiDiseaseProgression` and `OSDiIntervention`, without it in `OSDiDisease`); they must be added, as in the tree. | 1.3 design, phase 22.3 | — |
| P-19 | `InstantDeathEffect` caused by an intervention: ignored with a warning; the core has no mechanism for an immediate death when the intervention is applied. | [des.md](generators/des.md) | — |
| P-20 | The general effects of the progressions and of the disease on parameters are ignored (`EffectFactory` only processes interventions). | [des.md](generators/des.md); code | — |
| P-21 | Strategy outcomes, adverse events, guidelines and relapses (D4–D9), and rules of alternative strategies in `hasStrategy`: rejected today. Simulate them so that they match the tree in expected value when the tree can represent them; add Evans to the validation in the DES. | 1.3 design, phase 21 | — |
| P-22 | Detection and screening: schedule the tests (`SCREEN`, `DIAGNOSIS`), apply the costs of the detection strategies and of the detection interventions, explicit detection outcomes. Includes the core defect: the diagnosis cost of a false positive is that of `HEALTHY` (0), since `CostListener` charges `pat.getDisease().getStartingCost` in `DIAGNOSIS`. | 1.3 design, phase 23 | P-24, P-25 |
| P-23 | Death is only brought forward when the state of the patient changes (`Patient.readjustDeath`): a progression that ends does not delay it. Move death into the cumulative hazard scheduler. | [des.md](generators/des.md); 1.4 plan, phase 8.7 | P-36 (OSDi 1.5) |

Milestone of this area: the biotinidase example in the DES.

## Open decisions

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-24 | What happens to the false negatives of the screening: late clinical diagnosis, death without diagnosis, or a false sense of security. Trees diagnose them as without screening since phase 9 of the 1.4 plan; the other two are not represented. | 1.3 design, "Pendientes de decidir" | — |
| P-25 | The seven decisions of the detection in the DES (phase 23): reuse `ScreeningIntervention` and `DiagnosisIntervention` of the core; the arm without screening; payoffs of treatment and follow-up tied to the diagnosis (D09 would change); effects of a screening intervention only on true positives; the core defect of P-22; costs of a detection intervention outside `ScreeningCat`; the false negatives (P-24). | 1.3 design, phase 23 | — |
| P-26 | Screening panels (several diseases): they do not fit, since each intervention has a single target. | 1.3 design, "Pendientes de decidir" | — |
| P-27 | Target in a manifestation of one or several developments: which developments does the patient present? | 1.3 design, "Pendientes de decidir" | — |
| P-28 | Periodic guidelines, continuous or discrete: the tree spreads the cost of each application over its period (about 62 € per case for the hearing aids of the biotinidase example). Decide whether applications are counted as discrete, at the start of each period. | 1.4 plan, phase 9 | — |
| P-29 | A relapse with its own clinical evolution: consider whether a pathway may require a strategy outcome. | 1.3 design, phase 10 | — |
| P-69 | An effect whose magnitude is a risk difference (`SUBTRACT`) can give a probability below 0 or above 1, both in the decision tree (`x - m` in the Excel model) and in the DES (`ModifierOperation.SUBTRACT`): e.g., `TT_P02_Experiment` with a risk of 0 gives -0.3. Decide whether the result is bounded to [0, 1], or whether the validator warns about it (OSDi-D3). | Found on 2026-12-11 while closing P-67 | — |

## Decision tree improvements

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-30 | Combination of payoffs: `MAX` by intervals instead of on lifetime totals; absolute utilities and disutilities treated differently, a multiplicative method, and the reference base utility of each source in OSDi ([OSDi-S1](adr/osdi-s01-payoff-combination.md), [OSDi-S2](adr/osdi-s02-absolute-utilities.md)). | former `known-limitations.md`; code | — |
| P-31 | Guidelines: alternative composite guidelines (N41), composite guidelines with their own scheduling (N19), nested ones, `hasConditionExpression` in guidelines and strategies, a strategy or technology with several guidelines, and guidelines in strategies with outcomes. | [decision-tree.md](generators/decision-tree.md); code | — |
| P-32 | Newborn screening: imperfect confirmation (diagnosis strategies with explicit outcomes, N30); adverse events of detection strategies; rules of alternative strategies in the chains of detection strategies and in the disease or its developments when diagnosed clinically; several clinical diagnosis strategies in a path (B09); outcomes and adverse events of the strategies applied from the clinical diagnosis. | [decision-tree.md](generators/decision-tree.md); code | — |
| P-33 | Time-to-event risks of adverse events (N32). | [decision-tree.md](generators/decision-tree.md); code | — |
| P-34 | Cost update outside the Spanish CPI from 2002 to 2026, and in other currencies. | 1.3 design | — |
| P-35 | Budget impact analysis. | 1.3 design | — |
| P-68 | A probability of 1 over a reference period gives `#NUM!` in the Excel model of a decision tree: the rate is computed as `-LN(1 - p) / period` (`HTAExcelModelFactory.getParameterTextFormula`, window probabilities), so the whole arm has no result; the probability within the window should be 1. Found by the certain disease risk scenario of the extreme value verification in `TT_R14_Experiment`, listed in `TestExtremeValueVerification.KNOWN_FINDINGS`. | Found on 2026-12-11 while closing P-67 | — |

## OSDi 1.5

To be designed as a single plan once the DES is on par. Changes to `OSDi.ttl` need the approval of the user.

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-36 | OWL-Time units for the temporal parameters (C8) and age-dependent mortality tables in `Population` (C9); with them, the DES stops using the fixed Spanish tables and the exponential assumption is no longer needed. | 1.4 inventory; 1.4 plan | — |
| P-37 | A single notion of group with an explicit mode, replacing `ProgressionCombinationRule` and `GuidelineCombinationMode` ([OSDi-S7](adr/osdi-s07-combination-rules.md), alternative 1). | 1.4 plan | — |
| P-38 | The prevalence of the disease linked to the disease; possibly, the time since onset of what is present at time 0 ([OSDi-A20](adr/osdi-a20-initial-proportion.md)). | 1.4 plan | — |
| P-39 | Attributes: a single meaning of the initial value of an attribute in the population (a proportion, short form of a Bernoulli), correcting the comments of `hasAge` and `hasSex` (points 1, 2 and 4 of phase 8); dynamics of attributes; `Attribute_HbA1c` and `Attribute_DurationOfDiabetes` out of the core. | 1.4 plan | — |
| P-40 | Effects with a time window (strategies that improve a risk). | 1.4 plan, phase 8 | — |
| P-41 | Remove `osdi:TODO`; add the missing comments and labels (51 individuals without comment, 20 without labels). | 1.3 transfer | — |
| P-42 | Own namespace for the examples; requires JaDES to resolve names in the namespace of the loaded ontology. | 1.3 design, phase 18; 1.3 transfer | — |

## Long term

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-43 | Choose the type of model when generating, using the adequacy report (the recommender; [ADR-016](adr/adr-016-capability-profiles.md)). | Claude.MD; 1.4 plan, phase 6 | — |
| P-44 | Writing back to OSDi: the empty `doPersist` and `doInitialize` methods of the wrappers. | User decision (2026-12-10) | — |
| P-45 | Markov generator ([markov.md](generators/markov.md)). | 1.4 plan, phase 6 | — |

## Code debt

Found when reviewing the TODO and FIXME markers of the code (step L6 of the cleanup plan). Every marker cites the id of its item.

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-46 | Strategies of the core of `jades-hta` (`Strategy`, `ScreeningStrategy`, `DiagnosisStrategy`, `HealthTechnology`): sensitivity and specificity only for a single level with a single part (0 otherwise); annualized costs not computed; costs of complex structures not implemented; `DiagnosisIntervention` does not process strategies that produce several events. Needed by the detection in the DES. | Code; 1.3 design, phase 23 | — |
| P-47 | Models written in Java (T1DM, PBD) still use the former scheduler: the same random number for each complication, and an event only changes if the new one is earlier (`HTAModel`, `Disease`). Migrate them to the cumulative hazard scheduler ([ADR-017](adr/adr-017-cumulative-hazard-scheduler.md)). Their annualized treatment and follow-up costs are not computed (`T1DMDisease`, `PBDDisease`). | Code | — |
| P-48 | Death submodels: check how the life expectancy reduction is applied (`EmpiricalSpainDeathSubmodel`, `StandardSpainDeathSubmodel`); `StandardSpainDeathSubmodel` is unused, and its random numbers are not common between simulations; review `GompertzVariate.generateGompertz` and its place. | Code | — |
| P-49 | Outputs: relative epidemiological measures should depend on the persons at risk, which should exclude exclusive manifestations (`EpidemiologicCollector`, `IncidenceCollector`); several collectors are not available in the JSON output (`JsonOutputGroupBuilder`). | Code | — |
| P-50 | Parameters read from OSDi: a second-order parameter without expected value defaults to 0 instead of the expected value of its distribution; distribution parameters given as mean and standard deviation are not computed (`ProbabilisticExpressionWrapper`, `ProbabilityDistributionExpressionType`); `ParameterGroup` is `UNKNOWN` for several types; the Excel file does not say when second-order uncertainty could not be handled (`ParamSheet`). | Code | — |
| P-51 | Epidemiology of the population in the DES: with several epidemiological parameters only the first one is used; true and apparent parameters are not distinguished (`OSDiPopulation`). Related to P-38. | Code | — |
| P-52 | Refactors in `jades-hta`: `HTAModel` as a singleton; intervention factories by type of intervention (tree and DES); selective update of effects in `NBSScreeningInterventionBuilder`; Bernoulli parameters and the rest of `OSDiDESModel` through the wrappers; registration after initialization in `ModelItemWrapperRegistry`; a boolean evaluator in `JavaluatorCondition`; attribute or attribute value in the expressions of `ParameterWrapper`; parameters registered by every `DiseaseProgression`, and how models written in Java process the duration; `AgeBasedTimeToEventCalculator` with a table parameter; arrays and a "time to disease" distribution in `FirstOrderOnlyPopulation` and `StdPopulation`. | Code | — |
| P-65 | `StructuredPartialJoinFlow` (WFP30) and possibly `StructuredDiscriminatorFlow` (WFP9) do not implement their pattern: the successor is linked to the structured flow, which requests it when every branch ends, so the activity after a partial join of 2 out of 3 branches starts when the third branch ends; the inner join activates at the second one, but has no successor. `WFP30Test` (disabled) checks it. Changing how structured flows pass the control affects several flows. | Found on 2026-12-11 while closing P-53 | — |
| P-66 | The seed of the experiment does not reach `jades-hta`: `PatientCommonRandomNumbers` (first order uncertainty) has its own generator with a fixed seed, so `-s` changes only what `jades-core` draws (since P-64, the default generator of `RandomVariateFactory`), and the `diab` populations mix both generators. Decide which generators of HTA the seed sets, and check the regression values. Besides, the default generator is shared by every thread, so the results of a parallel experiment (`-p`) are not reproducible: give each replication its own stream. | Found on 2026-12-11 while closing P-64 | — |
| P-55 | `Explainator` (`jades-utils`) cannot explain a global inconsistency: owlexplanation returns an empty set or fails with a `NullPointerException`. | Code; Claude.MD | — |
| P-56 | Build and CI: the style of [ADR-007](adr/adr-007-google-java-style.md) is not enforced (no Checkstyle or formatter; 521 of 911 Java files indent with tabs): enforce it or amend the ADR. Codecov only receives the `jacoco.exec` of `jades-core` and `jades-utils` ([ADR-005](adr/adr-005-jacoco-by-default.md)): upload the XML reports of every module with tests. | ADR-005, ADR-007 (verified 2026-12-10) | — |
| P-57 | `jades-core` design: the SOLID analysis of January 2026 found three god classes (`Resource`, `ElementInstance`, `Element`) with low coverage. Open recommendations: split the responsibilities of `Resource` (location, events) and of `ElementInstance` (hierarchy, flow, resources), interfaces for the engines so that they can be mocked, `SeizedResourcesCollection` as a top-level class, less mutable state. Since then `Resource` went from 907 to 826 lines and `ResourceAvailability` exists: check what is done first. | [Archived analysis](archive/jades-core-architecture-analysis-2026-01.md) | — |
| P-63 | Duplicated classes in `jades-api` and `jades-utils`, with the same fully qualified names: `TimeFunctionParams`, `ExcelFormula`, `Prioritizable` (identical) and `ThreadPool` (one line differs) are compiled in both modules, so the copy used depends on the order of the classpath; the 7 classes of `es.ull.simulation.utils.cycle` in `jades-api` are excluded from its compilation (dead copies that differ from those of `jades-utils`, and break `javadoc:javadoc` on `jades-api`). Keep a single copy of each one ([ADR-008](adr/adr-008-modularize-jades-utils.md)). | Found on 2026-12-11 while closing P-62 | — |
| P-70 | `CharacterVariable.getValue` returns `Character.charCount` of its value (1 or 2) instead of the code of the character, so a character variable is useless as a number; `hasSameValue` compares the characters themselves meanwhile. | Found on 2026-12-11 while fixing the `equals(IVariable)` of the variables (SonarCloud) | — |

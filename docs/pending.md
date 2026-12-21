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
| P-11 | Some progressions are shared between diseases in `OSDi_test.ttl` (e.g., `TEST_CoexistentDevelopment1`). Harmless today; separate them if OSDi ever restricts `hasProgressionElement`. | 1.3 design, phase 17 | An OSDi change |

## Validation examples

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-12 | Coco (2007) in the tree: the validation suite must read four arms; check the calculated parameters of utilities and costs, the effects of an intervention on the risk of an outcome, and the adverse events shared by several strategies. Review the representation decisions of the example (attendance as an outcome, mastoiditis as a `Pathway`, cost split, 5-day odds ratio). Publish it in the OSDi repository once JaDES generates it. Found on 2026-12-13: (1) the tree only builds two arms, and `SimpleModelFactory` rejects a model with four interventions (decide how: one pair per comparator, only in the suite, or an Excel with N arms); (2) with a manifestation as target, the tree includes nothing else (`generateTargetSubTree`), so it silently drops mastoiditis, whose pathway requires the episode, unlike the DES (D04); (3) `expected-results.json` has `"status": "pending"`. Generated pair by pair in memory, the costs differ from the hand values by −0.113 (watchful waiting, delayed prescription) and −0.059 (amoxicillin), about the expected cost of mastoiditis, and the QALYs by about 2e-7. | 1.3 design, phase 24; 1.4 plan, phases 9 and 10.5 | Decisions (1) and (2) |
| P-13 | Evans: check the published ICER table in the article and, optionally, add other published values (costs and QALYs per arm). | 1.3 design, phase 18; 1.3 transfer | — |
| P-14 | Reference cases that need a DES: D (type 1 diabetes; `T1DM.ttl` is migrated, a published example is missing), C (staged cancer), H (hepatitis C), F (heart failure). They test the DES profile and the adequacy analyzer. | 1.4 plan, phase 9 | P-22 for a full DES |
| P-84 | Biotinidase in the DES: `BD_ExperimentKnowledge` runs since P-22 and P-40, but it is not validated. Run it with enough patients or replications (about 8 cases per 200 000 newborns, so the arm without screening varies a lot), compare it with the tree and the original Excel model, add DES values to the validation suite, and explain the differences in the README of the example (which only the maintainers change). | P-22, P-40 | — |
| P-88 | Ties at time 0 in the DES: the onset of a manifestation is rounded to the time unit (1 day), so one within the first 12 hours happens at time 0, also in a true positive of the screening, although the diagnosis at time 0 starts a strategy that prevents it. With some seeds (e.g., 1234 and 12345), the case D68 fails for this reason (`TestDESDetection.appliesEffectOfLatentStrategyFromTheDiagnosis`); its assertion for the arm without screening accepts such ties. Decide whether the diagnosis at time 0 goes before the onsets of time 0, or the test must accept the tie. | Found on 2026-12-21 | — |

## DES parity

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-76 | Stages (`Stage`): define their semantics (e.g., whether they are ordered, exclusive and temporal, and how they relate to developments and manifestations, in an ADR) and implement them. Today decision trees do not build them, the DES simulates them as generic progressions, a stage is rejected as the target of the interventions in both generators (`Unsupported`), and as a sub-progression of a development by the wrapper (`Malformed`). | P-73 | — |
| P-22 | Detection and screening. Phase 1 is done ([OSDi-D15](adr/osdi-d15-detection-in-the-des.md)): newborn screening models test, diagnose and apply the strategies of the disease from the diagnosis. The chains of detection strategies and their explicit outcomes are done (D64, D72). Pending: what newborn screening models still reject (`TODO(P-22)`): a target other than the disease, effects of the detection outcomes on mortality and their instant deaths, adverse events of the detection strategies, and guidelines of the detection strategies with frequency, start offset, application ages or sub-guidelines; and detection outside newborn screening models, where detection interventions do not test and never apply their one-time payoffs. | 1.3 design, phase 23 | — |
| P-23 | Death is only brought forward when the state of the patient changes or an effect of an outcome or adverse event on mortality starts (`Patient.readjustDeath`): a progression or an effect that ends does not delay it, nor does a beneficial effect ([OSDi-D14](adr/osdi-d14-mortality-effects-of-outcomes-and-adverse-events.md)). Move death into the cumulative hazard scheduler. | [des.md](generators/des.md); 1.4 plan, phase 8.7 | P-36 (OSDi 1.5) |

Milestone of this area: the biotinidase example in the DES.

## Open decisions

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-24 | What happens to the false negatives of the screening: late clinical diagnosis, death without diagnosis, or a false sense of security. Trees (since phase 9 of the 1.4 plan) and the DES ([OSDi-D15](adr/osdi-d15-detection-in-the-des.md)) diagnose them as without screening; the other two are not represented. | 1.3 design, "Pendientes de decidir" | — |
| P-26 | Screening panels (several diseases): they do not fit, since each intervention has a single target. | 1.3 design, "Pendientes de decidir" | — |
| P-27 | Target in a manifestation of one or several developments: which developments does the patient present? | 1.3 design, "Pendientes de decidir" | — |
| P-28 | Periodic guidelines, continuous or discrete: the tree spreads the cost of each application over its period (about 62 € per case for the hearing aids of the biotinidase example). Decide whether applications are counted as discrete, at the start of each period. | 1.4 plan, phase 9 | — |
| P-29 | A relapse with its own clinical evolution: consider whether a pathway may require a strategy outcome. | 1.3 design, phase 10 | — |

## Decision tree improvements

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-30 | Combination of payoffs: `MAX` by intervals instead of on lifetime totals (in the report of the biotinidase example, the tree ignores the disutility of the acute features, in the first year, of the cases with a chronic one, which starts later: −1.9 % of the incremental QALYs); absolute utilities and disutilities treated differently, a multiplicative method, and the reference base utility of each source in OSDi ([OSDi-S1](adr/osdi-s01-payoff-combination.md), [OSDi-S2](adr/osdi-s02-absolute-utilities.md)). | former `known-limitations.md`; code | — |
| P-31 | Guidelines: alternative composite guidelines (N41), composite guidelines with their own scheduling (N19), nested ones, `hasConditionExpression` in guidelines and strategies, a strategy or technology with several guidelines, and guidelines in strategies with outcomes in the tree (the DES supports them, P-21). | [decision-tree.md](generators/decision-tree.md); code | — |
| P-32 | Newborn screening: imperfect confirmation (diagnosis strategies with explicit outcomes, N30); adverse events of detection strategies; rules of alternative strategies in the chains of detection strategies and in the disease or its developments when diagnosed clinically; several clinical diagnosis strategies in a path (B09); outcomes and adverse events of the strategies applied from the clinical diagnosis. | [decision-tree.md](generators/decision-tree.md); code | — |
| P-81 | Newborn screening: the clinical diagnosis happens at the first manifestation of the path that diagnoses the disease, and ignores the sensitivity of its diagnosis strategy, which the DES uses as the probability of the diagnosis at each onset ([OSDi-D15](adr/osdi-d15-detection-in-the-des.md)). Apply it, for instance with a branch per manifestation in order of onset. | OSDi-D15 | — |
| P-83 | Extreme value verification: the epidemiological parameters of the population that are not parameters of the disease (`isParameterOf`) are assumed to be of the disease (P-82), but `ParameterRoles` does not treat them as risks yet. As a risk, the birth prevalence of the biotinidase example breaks the scenario of certain disease risk: with a prevalence of 1, its calculated specificity `1-(BD_RecallRate-BD_BirthPrevalence)/(1-BD_BirthPrevalence)` divides by zero (26 cells with `#DIV/0!`). Decide whether the scenario must skip the parameters that make a calculated parameter undefined, or the example must change. | P-82 | — |
| P-86 | Models that share an element with different pathways: `CanonicalProgressionRisk` and `DiseaseProgressionRiskFactory` read every pathway towards an element (`hasRiskCharacterization`), also those that the model does not include, and `ProgressionNormalizer` includes their copies in the model. The generation fails ("No wrapper registered"). `createDeathInstances` (DES) does the same with the death transitions of the disease (corrected in the tree, R27). The biotinidase example avoids it with a set of manifestations for each publication. | Found on 2026-12-21 | — |
| P-87 | A pathway towards a sub-progression with several parents that requires one of them (`requires`) loses that condition: `normalizeSubProgressionConditions` (OSDi-A8) does not copy it to the pathways for the other parents, so the pathway applies in all of them. In the biotinidase example, the hearing loss of the partial form was also applied to the profound one (0.7473 instead of 0.6154); it now uses `overridesPathway`. Decide how to tell a declared condition from the one that A8 adds. | Found on 2026-12-21 | — |
| P-33 | Time-to-event risks of adverse events (N32). | [decision-tree.md](generators/decision-tree.md); code | — |
| P-34 | Cost update outside the Spanish CPI from 2002 to 2026, and in other currencies. | 1.3 design | — |
| P-35 | Budget impact analysis. | 1.3 design | — |

## OSDi 1.5

To be designed as a single plan once the DES is on par. Changes to `OSDi.ttl` need the approval of the user.

| Id | Item | Source | Blocked by |
|---|---|---|---|
| P-36 | OWL-Time units for the temporal parameters (C8) and age-dependent mortality tables in `Population` (C9); with them, the DES stops using the fixed Spanish tables and the exponential assumption is no longer needed. | 1.4 inventory; 1.4 plan | — |
| P-79 | Let `hasDuration` describe an `AdverseEvent`, so that the duration of its effects can be declared without `isOccurrenceOf` ([OSDi-D13](adr/osdi-d13-adverse-events-in-the-des.md)). | OSDi-D13 | — |
| P-80 | A probability of diagnosis of a manifestation (e.g., `hasProbabilityOfDiagnosis`), so that the clinical diagnosis does not use the sensitivity of a diagnosis strategy, which is a property of a test ([OSDi-D15](adr/osdi-d15-detection-in-the-des.md)). | OSDi-D15 | — |
| P-72 | Refine the comment of `Development` in `OSDi.ttl` with the semantics of [OSDi-A22](adr/osdi-a22-development-is-a-form-of-the-disease.md) (the proposed text is in the ADR). | OSDi-A22 | The maintainers of OSDi |
| P-37 | A single notion of group with an explicit mode, replacing `ProgressionCombinationRule` and `GuidelineCombinationMode` ([OSDi-S7](adr/osdi-s07-combination-rules.md), alternative 1). | 1.4 plan | — |
| P-38 | The prevalence of the disease linked to the disease; possibly, the time since onset of what is present at time 0 ([OSDi-A20](adr/osdi-a20-initial-proportion.md)). | 1.4 plan | — |
| P-39 | Attributes: a single meaning of the initial value of an attribute in the population (a proportion, short form of a Bernoulli), correcting the comments of `hasAge` and `hasSex` (points 1, 2 and 4 of phase 8); dynamics of attributes; `Attribute_HbA1c` and `Attribute_DurationOfDiabetes` out of the core. | 1.4 plan | — |
| P-40 | Effects with a time window (strategies that improve a risk), such as `BD_BiotinEffect` of the biotinidase example, which cancels the risks of the symptoms and the death from the start of the treatment. The DES applies those of the fixed strategies without outcomes of a health condition ([OSDi-D16](adr/osdi-d16-effects-of-strategies.md)); still `Unsupported`: those of strategies with outcomes, chosen by rules or applied after outcomes or adverse events (D69), of strategies of acute manifestations (D70) and of detection strategies, effects on mortality or instant death, and all of them in decision trees (N42). | 1.4 plan, phase 8 | — |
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
| P-71 | Excel: the offset and the scale of a distribution (`hasOffsetParameter`, `hasScaleParameter`) are ignored in the probabilistic value of a parameter (`ParamSheet`), whereas the DES applies them (`ScaledVariate` in `ParameterFactory`). | Found on 2026-12-12 while closing P-03 | — |
| P-51 | Epidemiology of the population in the DES: with several epidemiological parameters only the first one is used; true and apparent parameters are not distinguished (`OSDiPopulation`). Related to P-38. | Code | — |
| P-52 | Refactors in `jades-hta`: `HTAModel` as a singleton; intervention factories by type of intervention (tree and DES); selective update of effects in `NBSScreeningInterventionBuilder`; Bernoulli parameters and the rest of `OSDiDESModel` through the wrappers; registration after initialization in `ModelItemWrapperRegistry`; a boolean evaluator in `JavaluatorCondition`; attribute or attribute value in the expressions of `ParameterWrapper`; parameters registered by every `DiseaseProgression`, and how models written in Java process the duration; `AgeBasedTimeToEventCalculator` with a table parameter; arrays and a "time to disease" distribution in `FirstOrderOnlyPopulation` and `StdPopulation`. | Code | — |
| P-65 | `StructuredPartialJoinFlow` (WFP30) and possibly `StructuredDiscriminatorFlow` (WFP9) do not implement their pattern: the successor is linked to the structured flow, which requests it when every branch ends, so the activity after a partial join of 2 out of 3 branches starts when the third branch ends; the inner join activates at the second one, but has no successor. `WFP30Test` (disabled) checks it. Changing how structured flows pass the control affects several flows. | Found on 2026-12-11 while closing P-53 | — |
| P-55 | `Explainator` (`jades-utils`) cannot explain a global inconsistency: owlexplanation returns an empty set or fails with a `NullPointerException`. | Code; Claude.MD | — |
| P-56 | Build and CI: the style of [ADR-007](adr/adr-007-google-java-style.md) is not enforced (no Checkstyle or formatter; 521 of 911 Java files indent with tabs): enforce it or amend the ADR. Codecov only receives the `jacoco.exec` of `jades-core` and `jades-utils` ([ADR-005](adr/adr-005-jacoco-by-default.md)): upload the XML reports of every module with tests. | ADR-005, ADR-007 (verified 2026-12-10) | — |
| P-57 | `jades-core` design: the SOLID analysis of January 2026 found three god classes (`Resource`, `ElementInstance`, `Element`) with low coverage. Open recommendations: split the responsibilities of `Resource` (location, events) and of `ElementInstance` (hierarchy, flow, resources), interfaces for the engines so that they can be mocked, `SeizedResourcesCollection` as a top-level class, less mutable state. Since then `Resource` went from 907 to 826 lines and `ResourceAvailability` exists: check what is done first. | [Archived analysis](archive/jades-core-architecture-analysis-2026-01.md) | — |
| P-63 | Duplicated classes in `jades-api` and `jades-utils`, with the same fully qualified names: `TimeFunctionParams`, `ExcelFormula`, `Prioritizable` (identical) and `ThreadPool` (one line differs) are compiled in both modules, so the copy used depends on the order of the classpath; the 7 classes of `es.ull.simulation.utils.cycle` in `jades-api` are excluded from its compilation (dead copies that differ from those of `jades-utils`, and break `javadoc:javadoc` on `jades-api`). Keep a single copy of each one ([ADR-008](adr/adr-008-modularize-jades-utils.md)). | Found on 2026-12-11 while closing P-62 | — |

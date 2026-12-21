# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Multi-module Maven structure (jades-core + jades-utils)
- Unified GitHub workflows (build, SonarCloud)
- Issue and PR templates
- Contributing guidelines
- Security policy
- Code of Conduct
- JaCoCo coverage enabled by default
- `Location.setWaitingOrder` to sort the entities waiting to enter a location (P-54)
- Extreme value verification of the decision trees (ADR-021): `ExtremeValueVerifier` checks the generated Excel model with no discount, zero costs, perfect health, no or certain disease risk, neutral effects, and identical or swapped arms; `OSDiMain genExcel --verify` prints its report (P-67)
- `PerThreadRandomNumber` and `RandomStreams` (`jades-random`): a generator with a stream of its own in each thread, and the seeds of the streams of each replication (ADR-022, P-66)
- `PoissonVariate` (`jades-random`): Poisson values by inversion, one random number per value (or per part of at most 500 for larger means), so that a second-order parameter with a Poisson distribution can be simulated in the DES (P-06)
- Developments in the DES, as forms of presentation of the disease (OSDi-A22): a progression of type `DiseaseProgression.Type.DEVELOPMENT` that appears once when the patient enters its context, with its proportion drawn with a common random number (`DevelopmentCondition`), or always if it has no risk, with its payoffs, strategies and effects on the mortality; pathways may require developments, and a development may be the target of the interventions (P-17)
- Rule V16 of the conceptual validator: a development with a temporal component (a rate, incidence, time to event or risk with a reference period; onset or end age, duration or frequency; a pathway towards it with origin, triggered, with a temporal property or that depends on an element that is not a development; ended, superseding or superseded; a step of a sequence) is `Malformed` for every generator; W3 and W8 do not apply to developments (OSDi-A22, P-17)
- Sub-developments (OSDi-A22, P-73): a development may be a sub-progression of another development, at any depth. In both generators, the parent is its context (its risk, its initial proportion and the rules of alternatives among sub-developments apply within the parent), and a sub-development with several parents appears once. A sub-development as the target of the interventions is `Unsupported`
- General effects of the disease and of the progressions on parameters in the DES (P-20): they apply while the patient has the disease or presents the progression (`DESStateEffects`), combined with those of the intervention in the order replace, multiply, subtract. `HTAModel.addConditionalParameterModifier` and conditional `OperationParameterModifier`s support modifiers that depend on the patient
- Effects of the disease on mortality in the DES (P-77): its increased mortality rate and life expectancy reduction apply to every patient with the disease, combined with those of the progressions (`MortalityModifiers`), and its instant death kills its patients at time 0, as in the tree (`DiseaseDeathCondition`)
- Outcomes of the strategies in the DES (P-21, phase 1; OSDi-D12): the strategies with outcomes and the rules of alternative strategies of each health condition form a course that each episode follows (`OSDiPatientProcess`), with the outcomes drawn at their evaluation time, `failsIf` a parameter or a health condition, the next strategies (cycles included), the effects of the outcomes on parameters and the resolution: a resolved health condition leaves the state with whatever has it as its context, and resolving the disease cures the patient (`Patient.cure`). The one-time payoffs of a health condition with a course are valued when the course settles, with the effects of its outcomes. The example of Evans et al. (1997) is validated in the DES (`TestDESValidationExamples`). The core gains `PatientProcess`, a process that the model attaches to each patient, and `OneTimePayoff`, one-time payoffs that the listeners add as they are
- Adverse events of the strategies in the DES (P-21, phase 2; OSDi-D13): each application of a strategy draws its adverse events at its start, with common random numbers. Their one-time payoffs belong to the episode of the strategy, their effects on parameters last what the element they are an occurrence of specifies (its duration, for life, or the episode), an instant death kills the patient then, `failsIf` the adverse event makes the strategy fail, and their own strategies start then (`Patient.bringDeathForward`; D43–D50)
- Guidelines of the health technologies of the strategies in the DES (P-21, phase 3): as in the tree (`StrategyCosts`), the cost of a technology that follows a guideline is a cost per application, applied as an annual cost within the window of the guideline (start offset, application ages, duration, count and sequential or coexistent composite guidelines) or once at its start, and the window stops with the strategy. Unlike the tree, the guidelines of the strategies with outcomes are supported (D15, D51–D55)
- Effects of the outcomes and adverse events of the strategies on mortality in the DES (P-21; OSDi-D14): their increased mortality rates and life expectancy reductions apply while their cause is active, combined with those of the state, and bring the death forward when they start (`PatientProcess.addMortalityModifiers`, `Patient.readjustDeath`); until P-23, the death is not delayed when they stop, nor by a beneficial effect, with a warning. An instant death of an outcome kills the patient when it happens (D49, D56, D57)
- Detection in newborn screening models of the DES (P-22, phase 1; OSDi-D15): in a model with a screening intervention, every patient starts undiagnosed, and the follow-up and treatment strategies of the disease and its developments apply from the diagnosis (`DESDetection`, `DESDetectionProcess`). The screening arm tests everyone at time 0 with the screening strategy of the arm, and pays its costs and the own costs of the intervention by category; true and false positives pay the diagnosis strategy of the arm, and only the true positives are diagnosed. The rest of the diseased are diagnosed at time 0 with the own diagnosis strategy of the disease or, without it, clinically at the onset of a manifestation whose diagnosis strategy detects the disease, with its sensitivity as the probability (P-80). The effects of the screening intervention only apply to its true positives (`OSDiIntervention.appliesEffectsTo`). The core gains `Patient.getInitialDisease` (D58–D62)
- Courses of the latent strategies in newborn screening models of the DES (P-22): the outcomes, adverse events, guidelines and rules of alternative strategies of the disease and its developments start at the diagnosis, or at the onset of a development, if later, instead of being rejected (D62, D66)
- The DES applies the effects of the fixed strategies without outcomes of a health condition on parameters while they apply: in their arm, from the onset of the condition (or the diagnosis, if it is latent in a newborn screening model) and while it lasts, recomputing risks and death at the diagnosis (P-40, OSDi-D16, D65, D67, D68, D71)
- Chains of detection strategies in newborn screening models of the DES (P-22): the screening arm follows `followedByStrategy` and the explicit detection outcomes, with the semantics of the tree; each test draws its result with its own common random number, the outcomes pay their one-time payoffs, and their effects on parameters apply for life to the patients whose chain goes through them (D64, D72, D73)
- Biotinidase example: the report of 2013 from which the article derives, as two decision trees with the cost of the screening test in the Basque Country and in Galicia (`BD_ExperimentReportBasqueCountry`, `BD_ExperimentReportGalicia`). `TestValidationExamples` reads several experiments per example (`experiments` in `expected-results.json`)
- Extreme value verification of the results of the strategies of the decision trees (ADR-023, P-85): each outcome, adverse event, member of a rule of alternatives and explicit detection outcome is made certain, one at a time, with valid probabilities, and the costs and utilities of what is impossible must not change any result

### Changed
- The own costs of a screening intervention in newborn screening trees follow their category (P-25, `ScreeningInterventionCosts`, shared with the DES): `DiagnosisCat` is ignored with a warning, a cost without category is a cost of the screening with a warning, and any other category (not only `TreatmentCat` and `FollowUpCat`) is an ordinary cost of the intervention with a warning (B11)
- Upgraded to Java 25 (`maven.compiler.release` 25; ADR-011), superseding the downgrade to Java 17 LTS (ADR-002)
- Downgraded to Java 17 LTS (from Java 25)
- Consolidated repositories (JaDES-core + utils-library → JaDES)
- Centralized dependency management in parent POM
- Updated LICENSE metadata (Apache 2.0)
- `ResourceList.remove` throws `IllegalStateException` instead of `RuntimeException` for a resource that is not available (P-54)
- `SimulationTimeFunction.setParameters` sets the parameters of the inner function instead of doing nothing (P-54)
- `BaseModel` builds the two arms of a decision tree: a type of model implements `generateArm` and `getArmName` instead of `createTree`, and the arms can be arranged in another order or with the comparator twice (`ArmArrangement`, P-67)
- Each replication of an experiment draws from streams of its own, derived from the seed of the experiment and its index, so that it gives the same results alone, after others or in parallel; the results of a given seed change (ADR-022, P-66)
- Variates created without `RandomVariateFactory` (e.g., inside other variates) draw from the default generator instead of a private one with a fixed seed (ADR-022)
- `OSDi.ttl`, `skos.rdf`, `time.owl` and their `catalog-v001.xml` are in the package path `es/ull/simulation/hta/osdi/ontology/` of the `jades-hta` jar instead of its root, so that they cannot collide with resources of other jars (P-02)
- The warning about a linear effect that turns a probability into a value out of [0, 1] also uses the expected values of uncertain parameters, and the DES warns about the first modified value out of [0, 1] during the simulation; the values are still not truncated (OSDi-D3, P-69)
- The DES rejects the effects of a strategy itself (`hasEffect`) that it does not apply yet (`Unsupported`) instead of ignoring them (P-40, D69, D70)
- Decision trees reject the effects of a strategy itself (`hasEffect`; `Unsupported`) instead of ignoring them (P-40, N42)
- The Excel file shows `NONE` as the distribution of a second-order parameter whose uncertainty cannot be represented by a distribution, and warns that its probabilistic analysis uses the expected value, instead of leaving the distribution blank (P-50)
- The group of a parameter read from OSDi follows its data item type: rates, lifetime probabilities and times to event are risks; relative risks (before, risks), hazard and odds ratios, risk and mean differences, ratios and factors are modifiers; sensitivities, specificities, standard deviations, confidence limits, counts, continuous variables and `DI_Other` are other parameters; only those without data item type stay `UNKNOWN` (P-50). The extreme value verification lists as unclassified every parameter that no scenario changes, whatever its group, instead of only those with an `UNKNOWN` group
- Biotinidase example: the costs of the models of the article (`BD_ModelArticle`, `BD_ModelKnowledge`) are in USD of 2013, as in the article, instead of EUR
- The CI builds and tests once per push: the SonarCloud analysis is a step of `build.yml`, after the tests, instead of a workflow of its own (`sonarcloud.yml`) that repeated them. The upload of the coverage to Codecov, incomplete, is removed

### Deprecated
- ClassPathHacker.java (Java 9+ incompatible, will be removed in 2.0)
- `RequestResourcesFlow(model, description, priority)`, easy to confuse with `ReleaseResourcesFlow(model, description, resourcesId)`: use the four-argument constructor (P-54)
- `equals(IVariable)` of the variables of `jades-core` (and `LongVariable.equas`): it does not override `Object.equals`; use `IVariable.hasSameValue`

### Removed
- Duplicate .github/ workflows from modules
- Duplicate .gitignore files from modules

### Fixed
- Elements never finished: the extraction of `ElementInstanceHierarchy` (b57aaa9) dropped the end notification of the root instance (P-58)
- Resource requests were never granted: `PrioritizedTable.balancedIterator()` reported no work groups (P-58)
- An activity manager stopped reviewing its waiting queue too early when several element instances of an activity that could not be performed came first, so other activities could wait although their resources were available (P-53)
- The seed of the experiment (`-s`) had no effect: it was applied to a generator that nothing used, the random time functions of a simulation all used their own generator with the same fixed seed, and `PercentageCondition`, `ProbabilitySelectionFlow`, `Generator` and `StudentVariate` used `Math.random()`. Every random draw now uses the default generator of `RandomVariateFactory`, whose seed `IExperiment.setSeed` sets, so a sequential experiment is reproducible (P-64)
- In the DES, the duration of a pathway (`hasDuration`) was registered in the `UNKNOWN` parameter group instead of `RISK` (P-61)
- `TimeFunctionFactory` searched time functions by short name in `es.ull.iis.function`, the package before the rename, and could return a class that is not a concrete time function; a short name such as `ConstantFunction` or `Linear` now resolves in `es.ull.simulation.functions` (P-62)
- `DirichletVariate` and `DirichletBetaVariate` threw `ArrayIndexOutOfBoundsException` instead of `IllegalArgumentException` when their parameter was not an array; `FileResampleVariate` did not close its file on errors and only printed them, leaving a variate that could not generate (SonarCloud)
- `IndividualQuery.getAssertedTypes` (and `OWLOntologyWrapper.getTypes` with `ASSERTED_ALL`) returned only the direct types when it looked at the local ontology alone (`Imports.EXCLUDED`), without its superclasses (SonarCloud)
- `OSDiMain runDES` without `--outputs` failed with a `NullPointerException` in `OutputHub`; it now reports that the option is needed (SonarCloud)
- `Location.equals` threw `ClassCastException` with an object of another type, and `Location` did not override `hashCode` (SonarCloud)
- An interruption was printed and lost in `BaseExperiment`, `DelayListener`, `SingleThreadPool` and `StandardThreadPool`: the interrupt status is now restored, and an interrupted pool stops (SonarCloud)
- The collectors of incidence, prevalence, budget impact and costs updated their results without synchronization when the parallel experiments ended; `Explainator.getInferredAxioms` returned the axioms found so far when the reasoner failed (SonarCloud)
- `equals(IVariable)` of the variables compared the boxed values, so variables of different numeric types were never equal and a `CharacterVariable` never equalled anything: it now compares the values as numbers, through the new `IVariable.hasSameValue` (SonarCloud)
- In the Excel model of a decision tree, a probability of 1 over a reference period gave `#NUM!` in the window of a pathway (`-LN(1 - p)`), so the arm had no result: the probability of no event is now written as `(1 - p) ^ (W / T)` (P-68)
- `CharacterVariable.getValue` returned `Character.charCount` of its character (1 or 2) instead of its code (P-70)
- The seed of the experiment (`-s`) did not change the random numbers of the patients in `jades-hta` (first order uncertainty), which always used the same fixed seed (P-66)
- A parallel experiment (`-p`) lost replications: each thread ran `runs / threads` of them, so the remainder never ran, and none ran with fewer replications than threads (e.g., `-r 5` on eight processors)
- Excel: a second-order parameter with a distribution of one parameter (exponential, Poisson, Bernoulli) made the generation of the sheet of parameters fail, since it always read two parameters (P-03)
- Excel: the probabilistic value of an exponential distribution used `-LN(u / λ)`, which is not its inverse; it is `-LN(1 - u) / λ` (`ExcelFormulaLibrary.EXPONENTIAL_INV`, P-04)
- Excel: the probabilistic value of a Poisson distribution used `POISSON.INV`, which does not exist in Excel; it counts the values whose cumulative probability is lower than the uniform with `SUMPRODUCT` (`ExcelFormulaLibrary.POISSON_INV`, P-05)
- Excel: a parameter expressed in a currency that is not a cost (`osdi:Cost`) made the export fail with a `ClassCastException`, since only costs have a year; it is written without year and its value is not updated to the year of the study, with a warning
- Decision trees: the warnings of the generator about the model (e.g., the frequency of an acute target, a development without risk, an outcome without evaluation time) were logged once per arm, up to 8 times; each one is now logged once per model (`Model.warnOnce`, P-10)
- DES: the time horizon (`hasTimeHorizon`) was rounded to whole years, with a warning, so a horizon of 24 hours became 0; it is now used without rounding (`IHTAExperimentConfigProvider.getYearsHorizon`, `HTAExperiment.getYearsHorizon` returns a double; the command line still sets whole years, P-15)
- DES: a second-order age of the population was sampled for each patient, also in the base case; it is now the uncertainty on the age of the population, one value per simulation (its expected value in the base case), with a warning that recommends a first-order age for the heterogeneity. A calculated age was 0 (limited to the minimum age); it is now evaluated (OSDi-S8, P-16)
- The DES used only the first cost or utility of each type of the disease, a progression or an intervention; they are added, as in the decision trees (P-18)
- An `InstantDeathEffect` of an intervention killed the whole assessed arm in decision trees and was ignored in the DES; it now kills its patients with its probability when it is applied, at time 0 or with each episode of an acute target, with its one-time payoffs (P-19)
- DES: after a death transition, the patient kept no time of death (`Patient.getTimeToDeath()` returned `Long.MAX_VALUE`, since cancelling the scheduled death left it empty); it now returns the time when the patient died (P-74)
- Newborn screening: an `InstantDeathEffect` of an intervention killed every patient where its effects apply (the whole arm without screening, the true positives with screening); it now kills them with its probability at the start, with the payoffs of that moment (P-75)
- DES: a pathway that overrides another one (the copies of the pathways towards an element with several parents, OSDi-A8) was ignored when its condition was wrapped (a development or a triggered pathway), so the element could be drawn once per parent (P-73)
- In the DES, an exit transition (e.g., the duration of an element) removed the ended progressions from the state before notifying the listeners, so their annual costs and disutilities since the previous notification were lost, usually the whole episode (P-78)
- A false positive of a screening test paid the diagnosis cost and disutility of `HEALTHY` (0) instead of those of the screened disease, since the listeners charged those of the disease of the patient in `DIAGNOSIS`; they now use `Patient.getDiseaseOfDiagnosis` (P-22, D58)
- In the DES, an epidemiological parameter of the population that was not a parameter of the disease (`isParameterOf`) was ignored, so every patient had the disease (e.g., the biotinidase example); it is now assumed to be of the disease, with a warning, as in decision trees (P-82, D63)
- A second-order parameter without expected value took the value 0 instead of the mean of its distribution (offset + scale × mean); if its uncertainty is characterized by other parameters (a standard deviation or a confidence interval), the expected value is now required (`Malformed`) instead of drawing around 0 (P-50)
- A distribution defined by its mean and standard deviation (`hasAverageParameter`, `hasStandardDeviationParameter`) instead of its own parameters was rejected; its parameters are now computed by the method of moments (P-50)
- Build compatibility with Java 17
- Workflow Java version mismatches
- The tree failed if the disease had a death transition that the model did not include (e.g., an ontology with several models of the same disease); it is now ignored (R27)
- The tests of the DES did not fix the seed of their experiments, so their results depended on the order of the test classes, and `TestDESPopulationDefaults` failed in the continuous integration (Linux) but not in Windows
- A pathway towards a sub-progression with several parents that requires one of them was also applied with the others, so it competed with their own pathways (e.g., the hearing loss of a partial deficiency in the profound cases); it now only applies with the parent it requires, in the tree and in the DES (P-87, OSDi-A8)
- A model that shared elements with other models of its ontology also read their pathways, risks and death transitions, so it could not be generated, and its canonical form depended on the models normalized before; it now only reads the items it includes (`ModelKnowledge`). An element whose pathways and risks belong only to other models is rejected (new rule V17) (P-86, ADR-024)
- The DES raised the age of the population to 18 years if it did not declare a minimum age, even if it declared its own age, so newborns entered as adults and nothing that happens in childhood happened (e.g., the seizures of the biotinidase example); without `hasMinAge` there is now no lower limit other than 0 (H38, P-84)
- The DES ignored the onset and end ages declared in a pathway or in a death transition, so their risk was spread over the whole life; it now applies within their window (H39–H41, P-84)
- The DES ignored the costs of a death transition; those that apply once are now paid at the death by the patients who die from it, as in the tree, and the annual ones are ignored with a warning (H42, P-89)

### Security
- Added security policy and reporting guidelines

## [1.0-SNAPSHOT] - 2026-01-08

### Added
- Initial monorepo setup
- Parent POM with shared configuration
- jades-core module (simulation engine)
- jades-utils module (utility library)

---

## Release Guidelines

### Version Format
- **Major.Minor.Patch** (e.g., 1.2.3)
- **Major**: Breaking changes
- **Minor**: New features, backwards-compatible
- **Patch**: Bug fixes, backwards-compatible

### Categories
- **Added**: New features
- **Changed**: Changes in existing functionality
- **Deprecated**: Soon-to-be removed features
- **Removed**: Removed features
- **Fixed**: Bug fixes
- **Security**: Security vulnerabilities

[Unreleased]: https://github.com/JaDES-ULL/JaDES/compare/v1.0.0...HEAD

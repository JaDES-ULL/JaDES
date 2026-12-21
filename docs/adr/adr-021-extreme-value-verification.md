# ADR-021: Extreme value verification of the decision trees

- **Date:** 2026-12-11
- **Status:** Accepted; amended by ADR-023 (scenarios on the results of the strategies)
- **Deciders:** JaDES maintainers

## Context

The tests of the decision trees (`TestHTAExcelGeneration`, the validation examples of [ADR-019](adr-019-validation-examples.md)) compare the results of each Excel model with expected values for one set of parameters. They do not check how a model behaves with extreme inputs, which is where the formulas of the generated workbook usually fail: `-LN(1 - p)` with p = 1, an odds ratio with a probability of 1, a discount applied to a value that should not be discounted, a payoff counted in one arm only. Model verification checklists (AdViSHE, TECH-VER) include extreme value tests for this reason: zero transition probabilities, zero costs, a 0 % discount rate, identical treatment arms.

Each extreme value test needs an oracle. Comparing with fixed values would require computing them by hand for each model. A property of the results (e.g., "the costs are 0") holds for any model, so the same tests apply to every test case and to every model that a user generates from an ontology.

What the generator already offers:

- The workbook has a `Parameters` sheet with one row per parameter: its group, its nature and its deterministic value (column H), and a named cell with its live value. The discount rates and the switch between deterministic and probabilistic values are named ranges of the control sheet (`discountCosts`, `discountLE`, `discountQALE`, `isProbabilistic`).
- The `Process` sheet holds the deterministic results: cost, life years and QALYs of each arm.
- The tests evaluate the workbook in memory with POI, from a reduced template (`DecisionTreeTestSupport`).
- The effects of an intervention are not parameters of the arm: they are written into the formulas of the model sheet (`HTAExcelModelFactory.getParameterTextFormula`), with their magnitudes as parameters.
- The group of a parameter (`ParameterWrapper.getParameterGroup`) is incomplete: rates, hazard ratios and factors fall into `UNKNOWN` (P-50).

## Decision

**A verification functionality of `jades-hta`, applied to the generated workbook, that the test suite also uses.**

**Where.** A package `es.ull.simulation.hta.osdi.decisiontree.verification`, with:

- `ExtremeValueScenario`: the scenarios below, each with the values it sets and the property it checks.
- `ExtremeValueVerifier`: receives the model (`SingleDiseaseAndPopulationModel`) and the workbook generated from it, runs each scenario on a copy of the workbook and returns a report. The delivered workbook is never modified. It can also create the workbook itself (`verify()`), with a factory of workbooks that the tests use to evaluate them in memory.
- `ParameterRoles` (package-private): the role of each parameter, read from the model.
- `VerificationReport`: for each scenario, `PASSED`, `FAILED` or `NOT_APPLICABLE`, with the cells, parameters or results that explain it.

**How a scenario runs.** It sets the live value of the parameters of a role (the cell named after each parameter, which the formulas of the model use), which replaces its formula, clears the cached values, evaluates the workbook, checks its property on the results of each arm (the cells `C_`, `LE_` and `QALE_` followed by the name of the arm, in the summary of the `Model` sheet) and restores the cells it changed. `ModelSheet`, `ProcessSheet` and `ParamSheet` expose as API the positions that the verifier reads. Numbers are compared with a relative tolerance of 10⁻⁹.

**The role of each parameter comes from the model, not from the `GROUP` column,** since that group is incomplete (P-50). The verifier knows from the model which parameters are costs, utilities, disutilities, risks of the disease (the risk characterizations of the progressions, the transition risks of the pathways, the initial proportions and the epidemiology of the population; a time to event cannot be set to 0 or 1), magnitudes of effects (with their `ModifierOperation`) and life expectancy. A parameter whose role it cannot tell is listed in the report as unclassified, and the scenarios still run. A calculated parameter of the role of a scenario gets the extreme value too: its formula is replaced in the copy, since the scenario is about the role, not about the inputs of the formula.

**Scenarios.**

| Scenario | Values set | Property checked |
|---|---|---|
| No discount | The three discount rates to 0, and then to the rates of the model plus 0.03 | Each result is greater than or equal to the result with the discount of the model; with the higher rates no result is greater |
| Zero costs | Every cost to 0, and the magnitude of every effect that subtracts from or replaces a cost to 0 | The cost of both arms is 0; life years and QALYs do not change |
| Perfect health | Every utility to 1 and every disutility to 0; the magnitude of an effect on a utility to 1 (0 if it subtracts) and on a disutility to 0 (unless it multiplies) | QALYs equal life years in both arms. Not applicable if the discount rates of life years and QALYs differ |
| No disease risk | Every risk of the disease to 0 (not the background mortality) | Both arms have the same life years and QALYs. Not applicable if the disease has no risk that can be set to 0, if an effect replaces a parameter, if a set of alternatives has no null progression (one of them always happens) or if the interventions target a progression (it always happens). The life years are not compared if an intervention or a strategy changes the mortality, nor the QALYs if an intervention or a strategy has utilities |
| Certain disease risk | Each risk of the disease that is a probability to 1, one at a time, with the risks of its alternatives to 0 (several risks of 1 may be impossible together) | No error cell, and the probabilities of the leaves of each arm in [0, 1] |
| Neutral effects | The magnitude of every effect to its neutral value: 1 for `MULTIPLY`, `RATE_RATIO`, `TIME_HAZARD_RATIO`, `ODDS_RATIO` and an increased mortality rate, 0 for `SUBTRACT`, an instant death and a life expectancy reduction | The incremental life years and QALYs are 0 (the QALYs are not compared if an intervention or a strategy has utilities). Not applicable if an effect replaces a parameter or the strategies of a health condition (it has no neutral value), or if the arms differ in their structure (a detection intervention) |
| Identical arms | The tree is generated with the comparator in both arms | The incremental cost, life years and QALYs are exactly 0 |
| Swapped arms | The tree is generated with the arms in the opposite order | Each result of an arm is the same as before; the incremental results change sign |

Every scenario also checks that no cell evaluates to an error (`#NUM!`, `#DIV/0!`, `#VALUE!`…) among the formulas of the `Model` sheet, the live values of the `Parameters` sheet and the results of the arms in the `Process` sheet, and that the probabilities of the leaves of each arm are in [0, 1] and add up to 1. The report names the first cells with an error. The rest of the `Process` sheet is not checked, since an incremental ratio has no value when both arms have the same effects; nor are the probabilistic values of the parameters, which are not used in a deterministic evaluation and use functions that POI cannot evaluate.

The last two scenarios regenerate the tree, since they change its structure; the rest only change values of the workbook. `BaseModel` builds its two arms with `generateArm` and `getArmName`, implemented by each type of model, in the order of its `ArmArrangement` (as defined, swapped, or the comparator twice).

**Invocation.** `OSDiMain genExcel` gets a `--verify` (`-v`) option: after writing the Excel file, it reads it back, runs the verifier and prints the report. The Excel file is written whatever the result. The exit code is 2 if a scenario fails, so a script can stop on it.

**Tests.**

- Unit tests of the verifier: a workbook whose formulas are altered on purpose (e.g., a cost that ignores the discount, a payoff that adds a constant) must make the scenario fail. This checks that each property can actually fail.
- `TestExtremeValueVerification`, in the default suite, applies the verifier to every case of `TestHTAExcelGeneration` and to a selection of the cases of `DecisionTreeCatalog` that covers the rest of the situations (alternatives, effects on risks, costs and disutilities, a time to event, a target, an initial proportion, windows and reference periods). Each scenario must pass or not be applicable.
- `TestExtremeValueCatalog` applies it to the 137 cases of `DecisionTreeCatalog`, and `TestValidationExamples` to the validation examples, in the `validation` profile ([ADR-019](adr-019-validation-examples.md)): the whole catalog takes more than a minute.
- A failure found when introducing the verifier is a finding: it is recorded as a backlog item and fixed in its own commit. Meanwhile the scenario is listed for that case only in `TestExtremeValueVerification.KNOWN_FINDINGS`, citing the item; the test checks that it still fails, so the entry is removed when the defect is fixed. The property is never relaxed.

**Scope.** Only the decision trees. The DES would need tolerances, since its results are stochastic, except for identical arms: with common random numbers, the incremental results of two identical arms must be exactly 0. It will be a separate item once the trees are done.

## Consequences

**Positive:**
- Every generated model, in the tests or from a user's ontology, can be checked against the extreme value tests of the verification checklists without computing expected values.
- The checks run on the formulas that the user receives, not on a copy of their logic in Java.
- Defects in the formulas with extreme values (errors, probabilities out of range, misplaced discounts) are found by the tests instead of by the users.

**Negative:**
- The verifier must know the role of each parameter and the neutral value of each operation; a new role or operation must be added to it.
- The default suite takes longer: one evaluation of the workbook for each scenario and case, and two more generations of the tree (about 30 s for the 28 cases, most of it shared with the rest of the tests of the trees).
- Introducing it revealed a defect (a probability of 1 over a reference period, P-68) and a question about risk differences (P-69).

**Neutral:**
- The `Model`, `Process` and `Parameters` sheets expose the positions that the verifier reads as API, and `BaseModel` builds the arms of every type of model.
- It does not replace the validation against published results ([ADR-019](adr-019-validation-examples.md)): it checks behaviour, not values.

## Alternatives considered

1. **Only as tests:** rejected, since a user who generates a model from an ontology could not verify it, and the checks would be a second copy of the logic of the tests.
2. **Extreme values applied to the ontology, before generating the tree:** rejected for the scenarios that only change values, since each scenario would regenerate the tree (slower) and the checks would not exercise the cells that the user changes in Excel. It is kept for the two scenarios that change the structure (identical and swapped arms).
3. **Role of each parameter from the `GROUP` column of the workbook:** rejected until P-50 completes the groups, since rates, hazard ratios and factors are `UNKNOWN`.
4. **A report sheet in the generated workbook:** rejected, since the verifier would modify the deliverable; the report is printed instead.

## References

- [ADR-019](adr-019-validation-examples.md): published studies as validation examples
- [decision-tree.md](../generators/decision-tree.md): generator of decision trees
- Vemer P, Corro Ramos I, van Voorn GAK, Al MJ, Feenstra TL. AdViSHE: a validation-assessment tool of health-economic models for decision makers and model users. *PharmacoEconomics* 2016;34:349–361.
- Büyükkaramikli NC, Rutten-van Mölken MPMH, Severens JL, Al M. TECH-VER: a verification checklist to reduce errors in models and improve their credibility. *PharmacoEconomics* 2019;37:1391–1408.

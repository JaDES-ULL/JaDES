# Vallejo-Torres et al. (2015): newborn screening for biotinidase deficiency

This example represents two publications of the same study:

- **The article:** Vallejo-Torres L, Castilla I, Couce ML, et al. Cost-effectiveness analysis of a national newborn screening program for biotinidase deficiency. *Pediatrics*. 2015;136(2):e424-e432.
- **The report** from which the article derives: Vallejo Torres L, Castilla Rodríguez I, Cuéllar Pompa L, et al. *Análisis coste-efectividad del cribado neonatal de la deficiencia de biotinidasa*. Ministerio de Sanidad, Servicios Sociales e Igualdad; Servicio de Evaluación del Servicio Canario de la Salud (SESCS); 2013.

Both assess adding biotinidase deficiency (BD) to the Spanish newborn screening program, against detecting the cases clinically, with a decision tree: lifetime costs and QALYs with a discount of 3 %. They reach different conclusions: in the report, the screening saves costs and dominates; in the article, it costs 24 677 USD per QALY.

The example represents in OSDi the knowledge behind both models ([vallejotorres2015-biotinidase.ttl](vallejotorres2015-biotinidase.ttl)), without copying the structure of the trees, and checks that [JaDES](https://github.com/JaDES-ULL/JaDES) reproduces their results ([expected-results.json](expected-results.json)). It also records what OSDi cannot represent of them.

## The models

| Experiment | Model | Type | Content |
| --- | --- | --- | --- |
| `BD_ExperimentArticle` | `BD_ModelArticle` | Decision tree | The base case of the article, in USD of 2013 |
| `BD_ExperimentReport` | `BD_ModelReport` | Decision tree | The base case of the report, in EUR of 2013 |
| `BD_ExperimentKnowledge` | `BD_ModelKnowledge` | Discrete event simulation | The article without its assumption on the clinical detection, in USD of 2013 |

## The knowledge

### Common to the article and the report

- **The disease.** BD has a birth prevalence of 24 cases among 540 963 newborns screened in Galicia. A third of the cases are profound (less than 10 % of normal activity) and the rest, partial.
- **The symptoms without treatment:**
  - acute features, during the first year of life, which need a hospitalization: seizures, hypotonia and skin problems;
  - chronic and irreversible features, which become apparent in the second year of life: cognitive deficit, sensorineural hearing loss and optic atrophy. A cognitive deficit reduces the life expectancy (82.27 years) by 9.6 years. A hearing loss needs a cochlear implant or hearing aids, which are changed every 4 years up to 16 years of age and every 6 years thereafter.
- **The screening.** A first test of biotinidase activity recalls 0.441 % of the newborns for a second test. After two positive tests, the newborn undergoes the diagnostic tests, which confirm the cases and rule out the false positives (35 among 540 939 newborns without BD). No false negative was identified.
- **The clinical diagnosis.** Without screening, a case is diagnosed when a symptom appears, with the same diagnostic tests.
- **The management.** Once diagnosed, a case is treated with biotin for life (10 mg per day if profound, 5 mg per week if partial). It is followed up with organic acids and acylcarnitines at the diagnosis, and with ophthalmologic, auditory and specialist evaluations and analyses every year (profound) or every 2 years (partial).
- **The assumption on the detection.** The cases detected by the screening remain asymptomatic. The cases detected clinically follow the whole natural history.
- With several symptoms, the utility is the lowest one.

### What differs

| | Article | Report |
| --- | --- | --- |
| Costs | USD of 2013 | EUR of 2013 |
| Perspective | National Health Service | National Health Service and System for Autonomy and Care for Dependency |
| Cost of a screening test | 1.21 USD (0.89 EUR) | 1.85 EUR |
| Seizures (profound; partial) | 0.564; none | 0.5575; 0.5575 |
| Hypotonia (profound; partial) | 0.457; none | 0.5; none |
| Skin problems (profound; partial) | 0.41; none | 0.3429; 0.3429 |
| Hearing loss (profound; partial) | 0.515; none | 0.6154; 0.3429 |
| Optic atrophy (profound; partial) | 0.175; none | 0.1667; none |
| Cognitive deficit (profound; partial) | 0.557; none | 0.3478; 0.3478 |
| Death of the untreated profound cases | 6.4 % during the first year of life, in intensive care | Not modelled |
| Severity of the symptoms, for the utilities | Mild | Moderate |
| Disutility of seizures, cognitive deficit and hearing loss | 0.04, 0.07 and 0.01 | 0.16, 0.21 and 0.09 |
| Disutility of hypotonia, skin problems and optic atrophy | None | 0.07, 0.07 and 0.15 |
| Utility without symptoms | 0.8861 | 1 (the report only gives disutilities) |
| Cochlear implants among the hearing losses | 6 of 11 | 1 of 3 |
| Dependency | Not in the base case | 401.2 EUR per month for half of the cases with a chronic feature |

### The costs of the article in USD

The article presents its costs in USD, but its Excel model computes them in EUR and converts the results (1 EUR = 1.36 USD). The costs of the example are those of the Excel model multiplied by 1.36, without rounding: with them, the results are those of the article. The description of each cost has the value printed in table 2 of the article, which is rounded and differs by 1.3 % at most (1.21 and 1.23 USD per screening test).

The brainstem evoked potentials are the exception. The Excel model uses a tariff of 2010 (298.05 EUR), and table 2 the one updated to 2013 (439 USD, i.e., 322.49 EUR). The example uses the latter. It changes the cost of the arm without screening by less than 0.1 %.

## How it is represented in OSDi

- BD is a `RareDisease` with two `Development`s, profound and partial, in an `AlternativeCombinationRule` whose partial member takes the rest.
- Each symptom is a `ChronicManifestation`, sub-progression of the forms that may have it, with:
  - a `Pathway` with its probability;
  - an onset and an end age: from birth to 1 year for the acute ones, from 1 year for the chronic ones;
  - its costs and disutility.
- The article and the report have their own manifestations (e.g., `BD_Seizures` and `BD_ReportSeizures`), because they describe different degrees of severity.
- In the report, the probability of a hearing loss depends on the form: the pathway of the profound form requires it, and overrides the general one (`overridesPathway`).
- The death of the article is a `DeathTransition` with a probability within the first year of life and the cost of the intensive care unit. The model of the report does not include it.
- The cognitive deficit has a `LifeExpectancyReductionEffect`. The hearing loss is treated with an `AlternativeCombinationRule` of a cochlear implant (`hasProportionWithinGroup`) or hearing aids. The hearing aids follow a sequential `CompositeGuideline` (every 4 years up to 16, every 6 years thereafter; OSDi 1.4).
- **The dependency** of the report is an annual cost of each chronic feature: 50 % of 12 monthly benefits.
- **The screening.** The screening arm is a `ScreeningIntervention` that replaces the detection of BD with the screening test (`StrategyReplacementEffect`).
  - The first test has the sensitivity of 1 and a specificity calculated from the recall rate (`CalculatedParameter`).
  - Its positive result leads to the second test, whose specificity makes both tests together have the specificity of the whole screening.
  - A second positive result leads to the confirmation, a `DiagnosisStrategy` with perfect sensitivity and specificity.
- **The clinical diagnosis.** The comparator is a `DiagnosisIntervention`. Every symptom has as strategy the clinical diagnosis, a `DiagnosisStrategy` that `detects` BD. Its tests are the same as those of the confirmation.
- **The management** is a `CoexistentCombinationRule` of biotin (a `LineOfTherapy` with a daily or weekly `Guideline`) and the follow-up (a `FollowUpStrategy` with its costs at the diagnosis and an annual or biennial `Guideline`), in each form.
- **The assumption on the detection** is an `Effect` of the screening that cancels the risks of the symptoms and the death (`BD_EarlyDetectionEffect`). The models of the article and the report include it. The knowledge model has instead the treatment with biotin (`BD_BiotinEffect`), which prevents the symptoms and the death that have not happened yet when it starts, whatever the way of detection.
- **What the models share.** The disease, its forms, the population, the screening, the management and the interventions are the same individuals. Where they need different values, they refer to those of every model (e.g., two costs of a visit), and each model only uses those it includes. The individuals that only the report uses start with `BD_Report`.

## What OSDi cannot represent

- **The sensitivity analyses and the scenarios:** OSDi has no concept of scenario or perspective. The example only has the base cases. It leaves out:
  - in the article, the scenarios with symptomatic partial cases, disability and productivity;
  - in the report, the losses of productivity (table 11), the cost of the test in Galicia (table 10) and the other two methods to combine utilities.
- **The probabilistic analyses.** The example declares the distributions of the main parameters, but not all those of the original models.

## Results of the article and known differences

| Measure | Article | JaDES | Difference |
| --- | --- | --- | --- |
| Cost, screening | 2.1345 | 2.1458 | +0.5 % |
| Cost, no screening | 0.8966 | 0.8941 | −0.3 % |
| Incremental cost | 1.2379 | 1.2517 | +1.1 % |
| Incremental QALYs | 5.016e-5 | 4.846e-5 | −3.4 % |
| ICER (USD per QALY) | 24 677 | 25 828 | +4.7 % |

Costs in USD of 2013 per newborn: those of the article for 450 000 newborns, divided by them.

**An erratum of the article.** The total costs printed in its table 3 (798 795 and 329 592 USD) are not the sum of their components (960 532 and 403 487 USD). The incremental cost of the text (557 044 USD), the ICER and the original Excel model (*Modelo Biotinidasa - pediatrics revision base case nuevo2.xlsm*) match the sum, so it is the expected value.

The rest of the differences are explained, and `expected-results.json` declares tolerances that cover them: 1 % for the cost of each arm, 2 % for the incremental cost and 5 % for the incremental QALYs and the ICER.

- **The discount of the utilities.** The Excel model counts the utility of each year at its start (`uSalud+PV(Descuento,Años-1,-uSalud)`), and its costs at the end. JaDES counts every annual payoff at the end of the year. All the QALYs of JaDES are those of the Excel model divided by 1.03, which lowers the incremental QALYs by 2.9 %.
- **The follow-up of the partial cases.** The Excel model subtracts the biotin from the annual cost of the follow-up of the partial cases instead of adding it: `PV(Descuento,Años,(-((…)/2)+(cBiotin*ruBio_par)))`. JaDES adds it: +390 USD per partial case detected, the whole difference of the screening arm.
- **The clinical diagnosis of the late symptoms.** The Excel model charges the diagnosis and the lifelong management from birth to every symptomatic case. In OSDi, a case is diagnosed when its first symptom appears. A case whose only symptoms are chronic is diagnosed at 1 year of age: −940 USD per case.
- **The follow-up with a cognitive deficit** ends with the reduced life expectancy in JaDES. The Excel model charges it for 82.27 years: about −892 USD per case.
- **The infant deaths.** The Excel model charges only the intensive care unit to the cases that die. In JaDES, the death happens within the first year of life, and the acute symptoms that appear at birth and the diagnosis are charged too: +0.008 USD per newborn in the arm without screening.
- **The hearing aids.** The decision tree spreads the cost of each replacement over its period (continuous approximation). The Excel model changes them at 1, 5, 9, 13 and 17 years, and then every 6 years from 22.
- **The totals of the Excel model.** The sheet 'Resultados' has two totals: that of the article (cells P14 and Q14, ICER 18 145 EUR) and that of the trees (cells D8 and D9, ICER 17 958 EUR). The second one does not charge the diagnostic tests to the profound cases detected by the screening. JaDES follows the first one.

## Results of the report and known differences

| Measure | Report (table 9) | JaDES | Difference |
| --- | --- | --- | --- |
| Cost, screening | 2.53 | 2.539 | +0.4 % |
| Cost, no screening | 3.96 | 3.884 | −1.9 % |
| Incremental cost | −1.43 | −1.345 | +0.085 EUR |
| Incremental QALYs | 0.00015 | 0.000146 | Within the rounding |

Costs in EUR of 2013 per newborn. The screening dominates in both, so there is no ICER. The tolerances are 1 % and 3 % for the costs of the arms, 8 % for the incremental cost, and the rounding of the table for the QALYs. The original model of the report was not available, so its decisions are inferred from the text and the results:

- **The dependency is counted for each chronic feature.** The report says that 50 % of the cases with an optic atrophy, a hearing loss or a mental retardation receive the benefit, but not whether a case with several of them receives several. Computed by hand, the arm without screening costs 3.91 EUR if the benefit is counted for each feature, and 3.32 EUR if it is counted once per case. The first one matches the 3.96 EUR of the report.
- **The cost of the screening test** is the one of the Basque Country, with which the report presents its first results and the following analyses. With the one of Galicia (0.90 EUR), JaDES gives a cost of 1.585 EUR in the screening arm; the report, 1.58 EUR (table 10).
- **The combination of utilities** is the method of the minimum. With the additive one, JaDES gives 0.000174 incremental QALYs; the report, 0.00017.
- **The absolute QALYs are not compared.** The report gives 62.63 QALYs per newborn. With a discount of 3 %, 82.27 years in perfect health are 30.4 QALYs, so its absolute QALYs do not seem to be discounted, unlike its incremental ones.
- **The hearing aids, and the clinical diagnosis and follow-up of the chronic features,** differ as in the article: −0.02 EUR in the arm without screening. The rest of its difference (−0.05 EUR) is not explained.
- **The funduscopy** has no unit cost in the report. Its annual control has the cost of the visual acuity test.
- **The table with the losses of productivity** (table 11, not represented) is inconsistent: its costs (2.69 and 10.69 EUR) do not give its difference (−9.12 EUR).

## How JaDES generates it

- **Decision trees** (`BD_ExperimentArticle` and `BD_ExperimentReport`): reproduce the results within the declared tolerances. The cases that are not detected by the screening (none in the base cases, since the sensitivity is 1) would be diagnosed clinically, as without screening. The annual evaluations of the follow-up are counted from the diagnosis: as every annual payoff, the cost of each year is counted at its end, so the first evaluation is counted 1 year after the diagnosis, as in the Excel model of the article.
- **Discrete event simulation** (`BD_ExperimentKnowledge`): not validated yet.

## Notes

- The individuals use the namespace of OSDi (`BD_…`), because JaDES finds the experiment by its short name in that namespace. The ontology imports OSDi 1.4 (`https://w3id.org/ontologies-ULL/OSDi/1.4`).

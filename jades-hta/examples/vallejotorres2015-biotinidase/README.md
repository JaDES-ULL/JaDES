# Vallejo-Torres et al. (2015): newborn screening for biotinidase deficiency

Vallejo-Torres L, Castilla I, Couce ML, et al. Cost-effectiveness analysis of a national newborn screening program for biotinidase deficiency. *Pediatrics*. 2015;136(2):e424-e432.

The study assesses adding biotinidase deficiency (BD) to the Spanish newborn screening program, against detecting the cases clinically, with a decision tree: lifetime costs and QALYs of a cohort of 450 000 newborns, from the perspective of the Spanish National Health Service, with a discount of 3 %. This example represents in OSDi the knowledge behind its model ([vallejotorres2015-biotinidase.ttl](vallejotorres2015-biotinidase.ttl)), without copying the structure of the tree, and checks that [JaDES](https://github.com/JaDES-ULL/JaDES) reproduces its results ([expected-results.json](expected-results.json)). It also records what OSDi cannot represent of the article.

The expected values come from the original Excel model of the article (*Modelo Biotinidasa - pediatrics revision base case nuevo2.xlsm*), whose results are those of the article.

## The knowledge

- **The disease.** BD has a birth prevalence of 24 cases among 540 963 newborns screened in Galicia (table 1). A third of the cases are profound (less than 10 % of normal activity) and the rest, partial.
- **Profound BD without treatment.** The symptoms of table 1 appear with their probabilities in clinically diagnosed cases:
  - acute features, during the first year of life, which need a hospitalization: seizures (0.564), hypotonia (0.457) and skin problems (0.41);
  - chronic and irreversible features, which become apparent in the second year of life: cognitive deficit (0.557), sensorineural hearing loss (0.515) and optic atrophy (0.175).

  6.4 % of the cases die during the first year of life, after a hospitalization in a pediatric intensive care unit. A cognitive deficit reduces the life expectancy by 9.6 years. Severe hearing losses (6 of 11) need a cochlear implant, and the rest, hearing aids, which are changed every 4 years up to 16 years of age and every 6 years thereafter.
- **Partial BD** has no symptoms in the base case of the article (a conservative assumption).
- **The screening.** A first test of biotinidase activity recalls 0.441 % of the newborns for a second test. After two positive tests, the newborn undergoes the diagnostic tests, which confirm the cases and rule out the false positives (35 among 540 939 newborns without BD). No false negative was identified.
- **The clinical diagnosis.** Without screening, a case is diagnosed when a symptom appears, with the same diagnostic tests.
- **The management.** Once diagnosed, a case is treated with biotin for life (10 mg per day if profound, 5 mg per week if partial). It is followed up with organic acids and acylcarnitines at the diagnosis, and with ophthalmologic, auditory and specialist evaluations and analyses every year (profound) or every 2 years (partial).
- **The assumption of the article.** The cases detected by the screening remain asymptomatic and do not die of BD. The cases detected clinically follow the whole natural history.
- Costs in euros of 2013, a life expectancy of 82.27 years, and a utility of the population of 0.8861, with the disutilities of table 2. With several symptoms, the utility is the lowest one.

## How it is represented in OSDi

- BD is a `RareDisease` with two `Development`s, profound and partial, in an `AlternativeCombinationRule` whose partial member takes the rest.
- Each symptom is a `ChronicManifestation` that requires the profound form, with:
  - a `Pathway` with its probability;
  - an onset and an end age: from birth to 1 year for the acute ones, from 1 year for the chronic ones;
  - its costs and disutility.

  The death is a `DeathTransition` with a probability within the first year of life and the cost of the intensive care unit.
- The cognitive deficit has a `LifeExpectancyReductionEffect`. The hearing loss is treated with an `AlternativeCombinationRule` of a cochlear implant (`hasProportionWithinGroup` 6/11) or hearing aids. The hearing aids follow a sequential `CompositeGuideline` (every 4 years up to 16, every 6 years thereafter; OSDi 1.4).
- **The screening.** The screening arm is a `ScreeningIntervention` that replaces the detection of BD with the screening test (`StrategyReplacementEffect`).
  - The first test has the sensitivity of 1 and a specificity calculated from the recall rate (`CalculatedParameter`).
  - Its positive result leads to the second test, whose specificity makes both tests together have the specificity of the whole screening.
  - A second positive result leads to the confirmation, a `DiagnosisStrategy` with perfect sensitivity and specificity.
- **The clinical diagnosis.** The comparator is a `DiagnosisIntervention`. Every symptom has as strategy the clinical diagnosis, a `DiagnosisStrategy` that `detects` BD. Its tests are the same as those of the confirmation.
- **The management** is a `CoexistentCombinationRule` of biotin (a `LineOfTherapy` with a daily or weekly `Guideline`) and the follow-up (a `FollowUpStrategy` with its costs at the diagnosis and an annual or biennial `Guideline`), in each form.
- **The assumption of the article** is an `Effect` of the screening that cancels the risks of the symptoms and the death (`BD_EarlyDetectionEffect`). It is only included by the model of the article.
- There are two models of the same knowledge:
  - `BD_ModelArticle` (a decision tree, experiment `BD_ExperimentArticle`), with the assumption of the article;
  - `BD_ModelKnowledge` (a discrete event simulation, experiment `BD_ExperimentKnowledge`), without it: the treatment with biotin (`BD_BiotinEffect`) prevents the symptoms and the death that have not happened yet when it starts, whatever the way of detection.

## What OSDi cannot represent of the article

- **The severity of the symptoms.** OSDi has no sub-progressions. The two treatments of the hearing loss according to its severity are an alternative rule with the proportion of severe cases.
- **The sensitivity analyses and the scenarios** (the symptomatic partial cases, the costs of disability and productivity): OSDi has no concept of scenario or perspective.
- **The probabilistic analysis.** The example declares the distributions of the main parameters, but not all those of the Excel model.

## Results and known differences

| Measure | Excel model (article) | JaDES (decision tree) | Difference |
| --- | --- | --- | --- |
| Cost, screening | 1.5695 | 1.5778 | +0.5 % |
| Cost, no screening | 0.6593 | 0.6573 | −0.3 % |
| Incremental cost | 0.9102 | 0.9206 | +1.1 % |
| Incremental QALYs | 5.016e-5 | 4.846e-5 | −3.4 % |
| ICER (EUR per QALY) | 18 145 | 18 994 | +4.7 % |

Costs in EUR of 2013 per newborn. The article reports 24 677 USD per QALY (18 145 EUR with its conversion). The differences are explained, and `expected-results.json` declares tolerances that cover them: 1 % for the cost of each arm, 2 % for the incremental cost and 5 % for the incremental QALYs and the ICER.

- **The discount of the utilities.** The Excel model counts the utility of each year at its start (`uSalud+PV(Descuento,Años-1,-uSalud)`), and its costs at the end. JaDES counts every annual payoff at the end of the year. All the QALYs of JaDES are those of the Excel model divided by 1.03, which lowers the incremental QALYs by 2.9 %.
- **The follow-up of the partial cases.** The Excel model subtracts the biotin from the annual cost of the follow-up of the partial cases instead of adding it: `PV(Descuento,Años,(-((…)/2)+(cBiotin*ruBio_par)))`. JaDES adds it: +287 EUR per partial case detected, the whole difference of the screening arm.
- **The clinical diagnosis of the late symptoms.** The Excel model charges the diagnosis and the lifelong management from birth to every symptomatic case. In OSDi, a case is diagnosed when its first symptom appears. A case whose only symptoms are chronic is diagnosed at 1 year of age: −691 EUR per case.
- **The follow-up with a cognitive deficit** ends with the reduced life expectancy in JaDES. The Excel model charges it for 82.27 years: about −656 EUR per case.
- **The infant deaths.** The Excel model charges only the intensive care unit to the cases that die. In JaDES, the death happens within the first year of life, and the acute symptoms that appear at birth and the diagnosis are charged too: +0.006 EUR per newborn in the arm without screening.
- **The hearing aids.** The decision tree spreads the cost of each replacement over its period (continuous approximation). The Excel model changes them at 1, 5, 9, 13 and 17 years, and then every 6 years from 22.
- **The totals of the Excel model.** The sheet 'Resultados' has two totals: that of the article (cells P14 and Q14, ICER 18 145) and that of the trees (cells D8 and D9, ICER 17 958). The second one does not charge the diagnostic tests to the profound cases detected by the screening. JaDES follows the first one.

## How JaDES generates it

- **Decision tree** (`BD_ExperimentArticle`): reproduces the results of the article within the declared tolerances. The cases that are not detected by the screening (none in the base case, since the sensitivity is 1) would be diagnosed clinically, as without screening. The annual evaluations of the follow-up are counted from the diagnosis: as every annual payoff, the cost of each year is counted at its end, so the first evaluation is counted 1 year after the diagnosis, as in the Excel model.
- **Discrete event simulation** (`BD_ExperimentKnowledge`): not generated yet.

## Notes

- The individuals use the namespace of OSDi (`BD_…`), because JaDES finds the experiment by its short name in that namespace. The ontology imports OSDi 1.4 (`https://w3id.org/ontologies-ULL/OSDi/1.4`).

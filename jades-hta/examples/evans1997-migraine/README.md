# Evans et al. (1997): sumatriptan versus caffeine/ergotamine for migraine

Evans KW, Boan JA, Evans JL, Shuaib A. Economic evaluation of oral sumatriptan compared with oral caffeine/ergotamine for migraine. *PharmacoEconomics*. 1997;12(5):565-577.

The study compares two oral treatments of a moderate or severe migraine attack in Canada, with a decision tree, from the societal perspective and from that of the provincial health department. This example represents in OSDi the knowledge behind its decision tree ([evans1997-migraine.ttl](evans1997-migraine.ttl)), without copying the structure of the tree, and checks that [JaDES](https://github.com/JaDES-ULL/JaDES) reproduces its results ([expected-results.json](expected-results.json)). It also records what OSDi cannot represent of the article.

## The knowledge

- **The attack.** Every patient starts with a moderate or severe attack, which lasts 24 hours (assumption 4 of the article). A whole attack has a utility of −0.3 for the day, measured with the Quality of Well-Being Scale (table III): a loss of 1.3/365 QALYs.
- **The drugs.** The attack is treated with a dose of the drug of the arm: sumatriptan 100 mg (CAD 16.10) or caffeine/ergotamine (CAD 1.32). The relief within 2 hours (the primary efficacy measure: conversion to mild or no headache) has a probability of 0.558 with sumatriptan, pooled from all its trials. That of caffeine/ergotamine is 0.558 minus the absolute risk difference of the only trial that compares both drugs (0.179), i.e., 0.379 (assumption 2).
- **The relief** resolves the attack and cancels its loss: mild headache and no headache have a utility of 1.0 (assumption 12).
- **The recurrence.** After the relief, the headache may recur within 48 hours: 0.406 with sumatriptan, minus the risk difference of 0.109 with caffeine/ergotamine (0.297). A recurrence is milder: its relief is prompt and work is not missed (assumption 3), with a loss of 0.1/365 QALYs. It is treated with another dose of the drug, which always relieves it (assumption 7).
- **The rescue.** Without relief, 8 % of the patients go to the emergency department (CAD 63.16; assumption 13), and the rest endure the attack and take no other treatment (assumption 8), keeping the loss of the whole attack. The emergency department relieves the attack with a probability of 0.998, which leaves a utility of 0.1 for the day (table II); otherwise, the patient is hospitalized (CAD 1093; assumption 14), and the attack runs its course.
- Costs in Canadian dollars of 1995, no discount, base utility 1. The population is adults aged 18 to 65 with moderate or severe migraine.

## How it is represented in OSDi

- The migraine is a `Disease` and the attack, an `AcuteManifestation` without risk (always present) with a duration of 24 hours and a one-time loss of 1.3/365 QALYs. The attack is the target of both interventions (`isInterventionOf`).
- Each intervention replaces the treatment of the attack by its drug (`StrategyReplacementEffect`). Caffeine/ergotamine also has an effect on the probability of recurrence, whose magnitude is a risk difference (`DI_RiskDifference`, subtracted from the probability of sumatriptan).
- The drug is a `LineOfTherapy` with two outcomes evaluated at 2 hours (`hasEvaluationTime`):
  - the relief (`SuccessOutcome`) resolves the attack (`resolvesHealthCondition`) and has an `Effect` that cancels its loss (factor 0). It is followed by the follow-up of the recurrence;
  - the failure (`FailureOutcome`, the default outcome) is followed by the rescue.
- The probability of relief with caffeine/ergotamine is a `CalculatedParameter`: that of sumatriptan minus the risk difference.
- The recurrence follows the pattern of a relapse after the response (see `FollowUpStrategy`): a follow-up without cost, whose failure is the recurrence (with its loss of 0.1/365), followed by the second dose. There is one follow-up per drug, since each recurrence is treated with a dose of its drug; both share the probability of recurrence.
- The rescue is an `AlternativeCombinationRule` of strategies with a null option (OSDi 1.4): the emergency department, with a proportion of 0.08 (`hasProportionWithinGroup`), or no other treatment (`hasNullOption`), which takes the rest.
- The emergency department is a strategy with two outcomes: the relief (the default outcome) resolves the attack and has an effect that replaces its loss by that of an attack relieved in the emergency department (0.9/365, an absolute value); the failure (0.002) is followed by the hospitalization.
- The utilities of table II are not copied as utilities of branches: they are the result of the loss of the attack and of the effects of the strategies on it. Their sums give back table II in every branch: 1.0 (relief), 0.9 (recurrence), −0.3 (endured attack, or hospitalization), 0.1 (relief in the emergency department).
- The time horizon is that of the cost-effectiveness analysis of the article: 48 hours from the onset of the attack, which covers the recurrences.

## What OSDi cannot represent of the article

- **The societal perspective.** OSDi has no concept of perspective or of productivity costs: a patient without relief within 2 hours misses a day of work, valued at CAD 122.52 (the article's mean earnings per day). Half of the results of the article depend on it: CAD −25 per attack aborted, CAD −7507 per QALY and a net economic benefit of CAD 42 per year.
- **The cost-effectiveness analysis in natural units** (cost per attack aborted).
- **The frequency of the attacks** (21 per year, 45 % of them moderate or severe). OSDi can express it (`hasFrequency`), but it cancels out of the per-attack analysis of the article.
- **The sensitivity analyses and the subgroup by severity** (tables V, VIII, IX and X): OSDi has no concept of scenario. Of table VIII (health department), the changes of the utilities of the branches without relief (39 107 and 23 510) and of the risk difference (60 839 and 18 950) are reproduced exactly by hand; those of the prices of the drugs and of the costs of the emergency department and the hospitalization differ by 1–3 % from what the model gives, and the article does not explain them.
- **The uncertainty.** The standard deviations of the utilities (table II) could be expressed with normal distributions, but the logistic-normal distributions of the probabilities could not.
- **The derivation of the loss of the attack** from the weights of the Quality of Well-Being Scale and the prevalence of the symptoms (table III) could be a calculated parameter; the example keeps its result.

## Results and known differences

| Measure | Caffeine/ergotamine | Sumatriptan |
| --- | --- | --- |
| Cost (CAD) | 4.71497244 | 22.05805736 |
| QALYs | (2 − 0.798724044)/365 | (2 − 0.583139088)/365 |

The costs per arm match table VI of the article (4.71 and 22.06), and so do the incremental cost (17.34) and the incremental utility (0.22 per attack day). The incremental cost-effectiveness ratio is CAD 29 363 per QALY gained, against CAD 29 366 in table VII. The difference is not rounding: the article uses a cost of the emergency department of 63.13 in the arm of caffeine/ergotamine (figure 1, and outcome I of table VI: 64.45 = 1.32 + 63.13) and 63.16 in that of sumatriptan; with 63.13, the ratio is 29 365.55. The example keeps a single cost of the emergency department, since the same visit should not cost differently in each arm.

The article also reports a cost per attack aborted of CAD 98 (17.34 / 0.179), which is 96.9 with its own figures.

## How JaDES generates it

- **Decision tree:** reproduces the values computed by hand (`expected-results.json`). The outcomes of the follow-ups and of the emergency department do not declare an evaluation time, so they are evaluated at the start of their strategies, with warnings; this does not change the results, since all the payoffs are one-time. The population declares neither its mean age nor its sex, which do not affect the results: JaDES assumes 18 years and 50 % women, with warnings.
- **Discrete event simulation:** not generated. The DES does not simulate the outcomes of strategies yet, which this model needs.

## Notes

- The individuals use the namespace of OSDi (`EVANS_…`), because JaDES finds the experiment by its short name in that namespace. The ontology imports OSDi 1.4 (`https://w3id.org/ontologies-ULL/OSDi/1.4`).

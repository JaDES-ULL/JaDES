# Coco (2007): treatment options for acute otitis media

Coco AS. Cost-effectiveness analysis of treatment options for acute otitis media. *Ann Fam Med*. 2007;5(1):29-38. doi:[10.1370/afm.626](https://doi.org/10.1370/afm.626). PMID 17261862, PMCID PMC1783919.

The study compares four ways of managing an uncomplicated, sporadic episode of acute otitis media (AOM) in children aged 6 months to 12 years in primary care, with a decision tree over 30 days, from a societal perspective, in 2001 US dollars. This example represents it in OSDi ([coco2007-otitis.ttl](coco2007-otitis.ttl)). Whether JaDES reproduces its results ([expected-results.json](expected-results.json)) is still pending: the example has not been generated with JaDES yet (`"status": "pending"`).

## The model

Four strategies:

- **Watchful waiting**: 72 hours of observation before starting amoxicillin, as practiced in the Netherlands.
- **Delayed prescription**: a prescription of 7 to 10 days of amoxicillin, to collect if symptoms persist after 48 to 72 hours.
- **Routine amoxicillin for 7 to 10 days** (costed as 8.5 days, with the efficacy of 10 days).
- **Routine amoxicillin for 5 days** (efficacy of 7 to 10 days modified by an odds ratio of clinical failure of 1.52).

In every strategy:

- Some parents do not take the child to a consultation (20.3% with watchful waiting, 37% with a delayed prescription, 6% with routine amoxicillin). These children have a mild episode: 7.7% fail and are then seen and treated with 7 to 10 days of amoxicillin; the rest resolve.
- The children seen are managed with the strategy. A clinical failure (17.5% with watchful waiting, 24% with a delayed prescription, 6.1% with 7 to 10 days of amoxicillin) leads to amoxicillin (watchful waiting: second consultation; delayed prescription: the prescription is redeemed) or, after routine amoxicillin, to a second consultation and 10 days of amoxicillin-clavulanate. The episode then resolves.
- Each course of antibiotics has gastrointestinal adverse effects (9.9%) and rash (2%), two days each.
- Mastoiditis is a rare complication (0.0019% with watchful waiting or a delayed prescription, 0.0010% with routine amoxicillin), treated in hospital.

QALY losses are quality-adjusted life-days (QALDs) lost over the 30 days against perfect health, from the utilities of a day of each state (Table 1) and the days of each pathway (Table 2).

## How it is represented in OSDi

- **The episode.** The otitis media is a `Disease`, and the episode an `AcuteManifestation` (`COCO_AOM`), the target of the four interventions: every child starts with an episode.
- **Interventions.** Each intervention replaces the management of the episode by its policy (`StrategyReplacementEffect`). Watchful waiting and the delayed prescription are plain `Intervention`s; the routine treatments are `TherapeuticIntervention`s.
- **Attendance.** The policy of each intervention is a strategy with two `TreatmentOutcome`s: the child is not taken to a consultation (with the probability of the strategy), followed by the observation by the parents (`COCO_HomeObservation`, the same in the four arms); or the child is seen (the rest), followed by the management of the strategy.
- **Management.** Watchful waiting and the delayed prescription are `FollowUpStrategy`s, and the routine treatments `LineOfTherapy`s, each one with a `FailureOutcome` and a `SuccessOutcome` that resolves the episode. The failure is followed by the treatment of the article, a strategy without outcomes (the episode then resolves). Watchful waiting and the delayed prescription are assessed at 3 days (`hasEvaluationTime`).
- **Five days of amoxicillin.** It uses the same risk of clinical failure as 7 to 10 days, and its intervention modifies it with an `Effect` whose magnitude is the odds ratio (`DI_OddsRatio`, 1.52).
- **Adverse effects.** Each antibiotic strategy (any amoxicillin or amoxicillin-clavulanate) has the same two `AdverseEvent`s, with a risk per course and a one-time QALY loss, without costs. In the article they are expected decrements of each pathway; in OSDi they are events with a risk, which gives the same expected value.
- **Mastoiditis.** It is an `AcuteManifestation` whose risk is a `Pathway` that requires the episode: OSDi does not allow sub-progressions of a manifestation. The risk is that of watchful waiting and the delayed prescription; the routine treatments replace it with their own (an `Effect` whose magnitude is a probability). It has its treatment (`LineOfTherapy`), extra non-medical costs and a QALY loss.
- **QALY losses and some costs** are `CalculatedParameter`s (`Exp_Excel`) built from the inputs of the article, so that the inputs keep their meaning, e.g., for a sensitivity analysis:
  - the episode: 2.7 days of AOM and the rest of the 30 days of treatment success (1.6590 QALDs);
  - a clinical failure: 7 days of treatment failure instead of treatment success (1.68 QALDs);
  - an adverse effect: 2 days instead of treatment success (0.52 QALDs, gastrointestinal; 0.38, rash).
- **Base utility, horizon and costs.** The base utility is 1, the time horizon 30 days, there is no discount, and costs are in `Currency_Dollar` of 2001.
- **Model.** The model includes the four interventions. The assessed one is 7 to 10 days of amoxicillin, whose comparison with the delayed prescription is the main result of the article; the other three are comparators.

## Assumptions of the article made explicit

They are also written in the descriptions of the individuals.

- The children not taken to a consultation have a mild episode, with the same risk of clinical failure in every strategy.
- After a clinical failure, the next treatment always resolves the episode.
- A delayed prescription that is redeemed needs no new consultation.
- The risk of mastoiditis is half of the national rate (Netherlands for watchful waiting and the delayed prescription, United States for routine amoxicillin).
- A clinical failure doubles the work loss; mastoiditis triples the baseline work loss and non-health care costs.
- Mastoiditis: 3.7 days in hospital, home intravenous ceftriaxone, 7 days of oral second-line antibiotics and two follow-up consultations.

## Modeling decisions and assumptions of this example

The article does not report how some costs are allocated to the pathways. The allocation below was reconstructed so that it reproduces the components of Table 3; it uses only inputs of the article.

- **Work loss.** Every child costs 3.6 of the 5.6 hours of work loss of an episode; a consultation (and the trip to the pharmacy) adds the other 2 hours, as the article states. A clinical failure adds the work loss of an episode again (doubling).
- **Non-health care.** Every child has the non-transport part (20%) of the non-health care costs; a consultation adds the transportation (80%), and a clinical failure adds the transportation again.
- **Five-day course.** The cost of 5 days of amoxicillin is proportional to the 8.5-day course (the article does not report it).
- **Mastoiditis antibiotic.** The oral second-line antibiotic after mastoiditis is 7 days of amoxicillin-clavulanate (the article does not name the drug).
- **Mastoiditis QALY loss.** It is twice the loss of a clinical failure with amoxicillin followed by amoxicillin-clavulanate (the article gives no number), added to the loss of the pathway of the child. Its effect on the results is negligible.
- **Population.** It declares the age range (0.5 to 12 years), but not the mean age or the sex, which the article does not report; the utilities and doses refer to a child of 2 years and 12.25 kg.

## Results and known differences

Expected values of the represented model, computed by hand, against Table 3 of the article (costs in 2001 US dollars; effectiveness as in the article, 1 − QALDs lost/365):

| Strategy | Cost (model) | Cost (article) | Effectiveness (model) | Effectiveness (article) |
| --- | --- | --- | --- | --- |
| Delayed prescription | 132.47 | 132.40 | 0.994598 | 0.99460 |
| Watchful waiting | 146.04 | 146.00 | 0.994715 | 0.99472 |
| Amoxicillin, 7 to 10 days | 155.30 | 155.30 | 0.995007 | 0.99501 |
| Amoxicillin, 5 days | 156.46 | 156.90 | 0.994878 | 0.99487 |

The ratio of 7 to 10 days of amoxicillin versus the delayed prescription is $55 831 per QALY, against $55 853 in the article (0.04%).

- The cost components (consultation, antibiotic, work loss, non-health care, mastoiditis) agree with Table 3 within about 0.1% for the first three strategies.
- Five days of amoxicillin differs more (0.3% in cost): the odds ratio of 1.52 gives a probability of clinical failure of 0.0899, while Table 3 implies about 0.093. The article does not report the probability it used.
- In OSDi the QALYs are those of the 30 days (30/365 years minus the losses); the article reports 1 minus the losses. The increments and the ratio are the same.
- In the article, mastoiditis is a fifth pathway that excludes the others; here it is added to the pathway of the child. The difference is negligible.

## Pending

- Generating the model with JaDES (next phase). Decision trees do not support `Pathway`s yet, which this example uses for mastoiditis, nor four arms in the validation suite.
- The individuals use the namespace of OSDi (`COCO_…`), as in Evans, because JaDES finds the experiment by its short name in that namespace.

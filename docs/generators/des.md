# Discrete-event simulation (DES) generation in JaDES

How JaDES translates the knowledge of OSDi into a discrete-event simulation: which assumptions and approximations it introduces, and what it cannot represent. The conceptual semantics is in `OSDi.ttl` and the [ADRs](../adr/README.md); the assumptions common to every generator, in [common.md](common.md). The D and H tests are those of `jades-hta/src/test/resources/OSDi_test_des.ttl` and `OSDi_test_des_hazards.ttl`.

## Capability profile

Confirmed in phase 6 of the OSDi 1.4 transitions plan (section 6.1, which defines when each feature is present). It is declared in code in `GeneratorProfile`, which the adequacy analyzer (`AdequacyAnalyzer`) uses for its verdict: if one changes, both must change. The DES reached it in phase 8, when it started reading the canonical form; what still differs from the decided semantics is listed in "Differences with the decided semantics".

| Id | Feature | DES |
|---|---|---|
| F1–F10 | All | Supported |

Background mortality with fixed Spanish tables when the population does not declare its life expectancy ([OSDi-C9](../adr/osdi-c09-death-transition.md)) is not one of these features: it is a separate divergence until OSDi 1.5.

## State of the patient and combination

- **Active elements:** the combination methods of the `Experiment` ([OSDi-S1](../adr/osdi-s01-payoff-combination.md)) apply to the state of the patient between two consecutive events, so `MAX` is applied period by period.
- **Developments:** not simulated (no risk, no payoffs, no state); their costs, utilities and effects are ignored with a warning.
- **Combination rules:** read through the canonical form: alternatives, chosen when entering the context (phase 8.4, [OSDi-A17](../adr/osdi-a17-alternatives.md)); sequences, as pathways with origin and exits ([OSDi-A11](../adr/osdi-a11-sequences.md), A12, A13; phase 8.3).
- **`supersedesClinicalProgression`:** read through the canonical form (A9, phase 8.3): the pathways towards E end what E supersedes and, if the pair is not symmetric, the pathways towards the superseded element require the absence of E. A symmetric pair does not block ([OSDi-C7](../adr/osdi-c07-origin-and-supersedes.md)).
- **Element without risk:** always present in its context (a pathway with duration 0, [OSDi-A7](../adr/osdi-a07-always-present-appears-once.md), phase 8.4), unless it is a member of a rule of alternatives. If no pathway leads to it, it never happens (with a warning).
- **Acute manifestations:** they do not enter the state of the patient. Every episode is simulated; their annual payoffs are ignored with a warning, and with several one-time payoffs the first one is used (with a warning; the tree adds all of them).

## Risks and pathways

- **Risk of a pathway (phase 8.2, `OSDiHazardCalculator`):** first its modifiers are applied, in order, as the magnitude of an effect: a RR or HR m multiplies the rate (on a probability, 1 − (1 − p)^m); an OR, on a probability, p·m/(1 − p + p·m); a factor, x·m. Then the rate (per year):
  - a rate (`DI_Rate`) or a frequency, as is;
  - a probability p with period T (`DI_Probability` with `hasReferencePeriod`), −ln(1 − p)/T; without period, annual (warning W3);
  - a mean time to event T (`DI_TimeToEvent`, exponential), 1/T;
  - a lifetime probability p (`DI_LifetimeProbability`; also a `DI_Proportion` used as a risk, W8), a constant risk in its window, −ln(1 − p)/W, where W goes from the age (or the onset age) when the pathway first applies to the end age or the expected age of death, fixed for the patient at that moment (before, a uniform moment within the window).
  
  The rate only applies between the onset and end ages of the destination (A16); the scheduler plans from the onset age without needing an event. Other types: `Unsupported`. Tests H8–H13.
- **Canonical form (phase 8.1):** the DES normalizes the model ([ADR-015](../adr/adr-015-canonical-form.md)) and creates a pathway for each canonical pathway with a risk towards each element (`DiseaseProgressionRiskFactory`), with its risk (`hasTransitionRisk`) and its modifiers. Its condition (`CanonicalPathwayCondition`) requires at the same time:
  - the required progressions (`requires`, origin) in the state;
  - those of `requiresHistoryOf` in the history;
  - the absence of those of `requiresAbsenceOf`;
  - never having had those of `requiresNoHistoryOf`;
  - every required intervention (AND, [OSDi-C1](../adr/osdi-c01-requires-conjunction.md));
  - that no overriding pathway applies (`overridesPathway`; [OSDi-C3](../adr/osdi-c03-risk-parameter-otherwise.md): the risk parameter of an element only applies if none of its pathways does).
  
  Requiring a development: `Unsupported` (the DES does not simulate developments).
- **Triggered pathways and death as a transition (phase 8.5):** a triggered pathway (`isTriggeredBy`, or a `requires` of an acute manifestation, A5) is evaluated at the moment of each episode (or onset) of the triggering element: if its other conditions hold, it happens at that moment with its probability per event, decided with a common random number per pathway and episode (`TriggeredCondition`, [OSDi-C5](../adr/osdi-c05-requires-present-now.md); H22, H23). A death transition with a risk competes with death (H24); a triggered one (an `InstantDeathEffect`, A6) kills at the moment of the event with its probability (H25). Both are exits of the core without origin that cause death. A triggered pathway with modifiers, or triggered by the disease: `Unsupported`.
- **Duration 0, alternatives and initial proportion (phase 8.4):**
  - A pathway with duration 0 (an element without risk, A7) has an infinite hazard: it happens as soon as it applies, or when reaching the onset age, once (H18).
  - The member of a rule of alternatives appears as soon as the patient is in its context (the common parent, or the disease) if it is the one chosen for the patient according to the proportions (`hasProportionWithinGroup`; the member without proportion or the null option takes the rest), with a common random number per patient and rule, so the choice is the same in both arms. A member appears once per patient (`AlternativeMemberCondition`; H19, H21).
  - The initial proportion is also read from the element ([OSDi-A20](../adr/osdi-a20-initial-proportion.md), H20).
  - Before phase 8.4, stages had no pathways in the DES and never happened (e.g., `T1DM_Stage_CHD`, and with it no coronary event of T1DM).
- **Origin, ending and exits (phase 8.3):** a pathway with origin requires the origin and ends it; `endsClinicalProgression` ends other elements (including those of `supersedes`, A9, and the sub-progressions of a parent that ends, [OSDi-A8](../adr/osdi-a08-sub-progressions.md)). The scheduler remembers which pathway caused each event and, when it happens, removes from the state what that pathway ends. The exclusions of `supersedes` are no longer used for OSDi models: a symmetric pair does not block (C7, H17). A pathway with a duration (`hasDuration`) happens after that time in its origin (`DurationTimeToEventCalculator`, deterministic; counted again if the patient enters the origin again). An `ExitTransition` (the duration of an element, [OSDi-A14](../adr/osdi-a14-duration-of-an-element.md), or of a step of a sequence, A13) is an event of the core without destination (`DiseaseProgressionExit`) that ends its origin. Tests H14–H17.
- **Cumulative hazard scheduling (phase 8.1, `Disease.usesCumulativeHazard`; [ADR-017](../adr/adr-017-cumulative-hazard-scheduler.md)):** each attempt of each pathway has a threshold E = −ln(u), with u from the common random numbers per (patient, pathway, attempt); while the pathway applies, its hazard accumulates, and its event is scheduled at t + (E − H)/λ. After each event everything is recomputed: a hazard that decreases delays the event, one that increases brings it forward, and a pathway that stops applying cancels its event. The pathways towards the same element compete and their hazards add up ([OSDi-C2](../adr/osdi-c02-competing-pathways.md)). When an element happens, its pathways start a new attempt (the episodes of an acute manifestation are a Poisson process). `Patient.recomputeProgression()` recomputes after any change of risk (e.g., a strategy). Before, a scheduled event was only changed if the new one was earlier, and all the pathways of an element shared the random number (keeping the highest risk); models written in Java still work like that. Tests: `TestCumulativeHazard` and H1–H7.
- **Effects:** the general and mortality effects that apply are those of the interventions and the mortality effects of the progressions (see "Population, mortality and horizon"); the general effects of the progressions or of the disease on parameters are ignored. A general effect on an attribute (e.g., `affects osdi:Attribute_HbA1c`) changes its value in the patients of the intervention: attributes are individuals of the ontology that no model includes, so those changed by the effects of the model are registered (`ModelItemWrapperRegistry`; H27). The effects of an intervention on mortality do not change the attribute `Attribute_LifeExpectancy` (`EffectFactory`), but the background mortality of its patients (`OSDiIntervention`, with the modifications of the intervention used by every death submodel): `IncreasedMortalityRateEffect` multiplies the mortality rate and `LifeExpectancyReductionEffect` subtracts years of life expectancy, both with the declared life expectancy and with the tables (H29, H30). An `InstantDeathEffect` of an intervention is not supported yet: it is ignored with a warning.
- **`InstantDeathEffect` of a progression:** read since phase 8.5 as a death transition triggered by the onset of its element (A6).

## Population, mortality and horizon

- **Background mortality (`OSDiDeathSubmodel`, phase 8):** if the population declares its life expectancy (`hasLifeExpectancy`), each patient dies when their remaining life expectancy runs out, adjusted by the modifiers of their progressions and of the intervention: MAX(0, MIN(LE / IMR − LER, LE)), as in the tree (H26). Otherwise, the Spanish mortality tables fixed in the code are used (`EmpiricalSpainDeathSubmodel`): this is the default behaviour and the divergence C9 until OSDi 1.5 adds mortality tables to `Population`. With the tables, an increased mortality rate IMR brings death forward with proportional hazards: the patient dies at the first age x with S(x) < S(age)·u^(1/IMR) (`TestEmpiricalSpainDeathSubmodel`; until phase 8.7, it delayed it).
- **Effects of the progressions on mortality (phase 8.7):** the `IncreasedMortalityRateEffect` and `LifeExpectancyReductionEffect` of a progression are its increased mortality rate and its life expectancy reduction while it is in the state of the patient; the death submodel combines them with those of the other progressions according to the methods of the experiment (H31–H33). With more than one effect of the same type, the first one is used, with a warning; those of an acute manifestation are ignored with a warning, since it does not enter the state. Death is recomputed when a progression appears, but it can only be brought forward (`Patient.readjustDeath`): a progression that ends does not delay it. Moving death into the cumulative hazard scheduler is left for OSDi 1.5.
- **Attributes (phase 8):** each attribute is registered as a parameter with the name of the attribute (e.g., `Attribute_HbA1c`), and expressions and effects refer to it by that name:
  - The value of each attribute used by the population (`usesAttributeValue`) is linked to its attribute with `isValueOfAttribute` (mandatory; two values of the same attribute are an error). Its nature gives the level: deterministic, the same for everyone; first order, one per patient; second order, one common value per simulation. It does not change over time (attribute dynamics are left for OSDi 1.5). The parameter is also registered with its own name, but without the effects of the interventions nor, if it is first order, the same value for each patient: refer to the attribute.
  - `Attribute_Age` is the current age of the patient and `Attribute_Sex` their sex (0 man, 1 woman), drawn by the population with `hasAge` and `hasSex`, which are not values of each patient (H28).
  - `Attribute_LifeExpectancy`, only if the population declares its life expectancy: the initial one minus the elapsed time.
- **Age and sex:** without age, a constant age of 18 years; without sex, Bernoulli(0.5) (D02; see [common.md](common.md)). Sex follows [OSDi-S5](../adr/osdi-s05-sex-of-the-population.md) (`OSDiPopulation.initializeSexVariate`); a sampled value outside [0, 1] is not checked in advance. The age follows [OSDi-S8](../adr/osdi-s08-age-of-the-population.md) (`OSDiPopulation.initializeAgeVariate`): a first-order age is sampled for each patient; a second-order one, once per simulation (its expected value in the base case), with a warning; a calculated one is evaluated (D21–D23).
- **Time horizon ([OSDi-S3](../adr/osdi-s03-time-horizon.md)):** used without rounding (e.g., 24 hours are 1/365 years, one day of simulation; D20); 100 years if not declared (`ExperimentWrapper`). It can be overridden from the command line, in whole years.
- **Probabilistic analysis (`hasNumberOfPSARuns`):** the base case (simulation 0) uses the expected values; each probabilistic run draws one value of each second-order parameter, which every patient of both arms shares (D19, `TestDESProbabilisticAnalysis`). The number of runs can be overridden from the command line.

## Target of the interventions (D1, `DESInterventionTarget`)

- The population describes the patients at time 0, when the intervention is applied, and the intervention is active during the whole simulation. Target in the disease: nothing changes.
- Chronic T: every patient starts with T (initial proportion 1, assumed with a warning if the population does not declare it); its onset is not simulated and its risk is ignored; its one-time payoffs at time 0, and its annual payoffs from time 0; its progressions are planned from time 0, as if T had just appeared (D04).
- Acute T: every patient has an episode at time 0 (`TargetEpisodePathways`), and the next ones come from its frequency (exponential rate, D07) or, if it has none, from its risk (D06; with both, the risk is ignored with a warning). The effects on the risk act from the start. The one-time payoffs of the intervention apply with each episode, including the one at time 0 (`OSDiIntervention.appliesOneTimePayoffsOn`), and its annual payoffs are ignored with a warning.
- The other progressions at time 0 are only those declared with `hasInitialProportion`; JaDES does not deduce the progressions that precede T, and warns if every pathway to T requires a progression without a declared initial proportion.
- `Malformed`: an explicit initial proportion of T other than 1 (D05), a prevalence lower than 1, an incidence, or an initial progression that excludes T. `Unsupported`: a development (D08), a stage, a manifestation of a development, or T with an onset or end age.
- If the interventions target the disease or a chronic manifestation, the one-time payoffs of a therapeutic intervention apply once, at time 0 (D03).

## Strategies, detection and payoffs of the interventions

- **Strategies ([OSDi-D2](../adr/osdi-d02-strategy-replacement.md), `DESStrategyPayoffs`):** replacement by type, as in the tree ([common.md](common.md)). The payoffs of the treatment and follow-up strategies of the arm (all of them, with the costs of their health technologies, D17) are added to those of their health condition, with the schedule of the condition: disease, annual from time 0 and one-time at time 0 (D09); chronic, annual while present and one-time at its onset (D11); acute, one-time with each episode and annual ignored with a warning (D10). Replacements on a development are ignored with a warning (D18).
- **Outcomes are not simulated:** strategies with outcomes (D14), adverse events or guidelines (D15) are rejected (`Unsupported`). Rules of alternative strategies in `hasStrategy` are rejected too.
- **Detection:** the sensitivity and specificity of a detection intervention come from the detection strategy of its arm (1 if missing; D12); more than one of the same type in an arm is rejected (D13, `Unsupported`); their costs are not applied and tests are not scheduled yet. A detection strategy with explicit outcomes is rejected.
- **One-time payoffs of an intervention** (cost and utility, which is a QALY loss): an intervention that is not a detection one applies them once, at the start of the simulation (D03), except with an acute target, where it applies them with each episode. Detection interventions would apply them with each test, but tests are not scheduled yet, so they never apply them.

## Differences with the decided semantics

The differences found in phase 0 were fixed in phase 8; what remains are the declared approximations and what the DES does not support yet:

- C1 and C3: fixed in phase 8.1 (H5, H7).
- C5: fixed in phase 8.5 (H22).
- C7: fixed in phase 8.3 (H17).
- C8: a risk without temporal reference is taken as an annual probability; it must be declared as an approximation (W3).
- An `InstantDeathEffect` caused by an intervention is ignored with a warning (the tree applies it): the core has no mechanism yet for an immediate death when the intervention is applied.
- Death is only brought forward when the state of the patient changes (see "Effects of the progressions on mortality").
- The general effects of the progressions and of the disease on parameters are ignored; developments are not simulated.

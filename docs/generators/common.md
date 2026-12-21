# Model generation in JaDES: common assumptions

OSDi describes knowledge independently of the type of model. How each type of model is generated, with which assumptions and approximations, and what cannot be represented is the responsibility of JaDES ([OSDi-C12](../adr/osdi-c12-generation-notes.md)). Each generator has its own document:

- [decision-tree.md](decision-tree.md): decision trees exported to Excel.
- [des.md](des.md): discrete-event simulation.
- [markov.md](markov.md): Markov models (not implemented yet; only the expected profile).

Before generating a model, the tree checks whether it is adequate for the knowledge of the model ([ADR-016](../adr/adr-016-capability-profiles.md)); the DES does not call the analyzer.

This document collects the assumptions that are neither knowledge nor specific to a single generator. The decided semantics of OSDi is in the [ADRs](../adr/README.md).

## Several models in an ontology

The models of an ontology may share individuals (e.g., a disease and its manifestations, with a pathway for each published study). Each model only reads the items that it includes (`includesModelItem` or `includedByModel`) and those that no model includes; the ones that belong only to other models are ignored ([ADR-024](../adr/adr-024-knowledge-of-a-model.md), R30, R31, D75, D76). An element whose pathways and risks belong only to other models is rejected (V17).

## Developments

A development is a form of presentation of the disease, without temporal component ([OSDi-A22](../adr/osdi-a22-development-is-a-form-of-the-disease.md)): the individual presents it, or not, from the entry into its context (the disease, or its parent development) and for the rest of the simulation. Its risk is the proportion of the individuals of its context that present it (`DI_Proportion`, or `DI_Probability` without period and `DI_LifetimeProbability`, read as the same proportion). Temporal features in a development (temporal risks, onset and end ages, durations and frequencies, pathways with origin or triggered, or that depend on elements that are not developments, being ended, superseding or superseded, steps of a sequence) are `Malformed` (rule V16 of the validator, `ConceptualValidator.checkDevelopments`; cases `TV_V16a` to `TV_V16h`). The warnings W3 (risk without time reference) and W8 (proportion used as a risk) do not apply to developments (`TV_OK9`). A development may have sub-developments, at any depth (`DiseaseWrapper.getSubDevelopments`): the parent is their context, so a sub-development only appears with its parent, its risk and its initial proportion are proportions within the parent, and the rules of alternatives among sub-developments apply within the parent; with several parents, it appears once. A sub-development as the target of the interventions is `Unsupported` in both generators.

## Population defaults

When the population does not declare a value, JaDES warns and assumes one ([OSDi-D10](../adr/osdi-d10-population-defaults.md)). These are not knowledge: they are assumptions of JaDES.

| Missing value | Assumption | Where | Tests |
|---|---|---|---|
| Initial age | 18 years (0 in newborn screening) | `PopulationWrapper.DEFAULT_AGE`, `NBSModel.getDefaultInitialAge` | P59, D02 |
| Sex | 50 % women | `PopulationWrapper.DEFAULT_PROPORTION_OF_WOMEN` | P59, D02 |
| Life expectancy | 100 years (tree only; synthetic parameter `DefaultLifeExpectancy`) | `SimpleModel` | P60 |
| Base utility | 1 (tree only; synthetic parameter `DefaultBaseUtility`) | `SimpleModel` | P63 |

How each generator uses these values is in its own document (e.g., in the tree the age only interprets onset and end ages).

## Parameter groups

The group of a parameter (`ParameterWrapper.getParameterGroup`; the `GROUP` column of the Excel file and the parameters of the DES) comes from its type and data item type (P-50): attribute values (`isValueOfAttribute`), costs (`Cost` or a currency), utilities and disutilities (`Utility` or a quality of life type); `RISK` for prevalences, incidences, probabilities, proportions, lifetime probabilities, rates and times to event; `MODIFIER` for measures of effect (relative risks, hazard and odds ratios, risk and mean differences, ratios and factors); `OTHER` for sensitivities, specificities, standard deviations, limits of confidence intervals, counts, continuous variables and `DI_Other`; `UNKNOWN` without data item type. The extreme value verification does not use the group to decide the role of a parameter ([ADR-021](../adr/adr-021-extreme-value-verification.md)).

## Parameters with uncertainty

Both generators read the parameters in the same way (`ParameterWrapper`, `ProbabilisticExpressionWrapper`; P-50):

- **Distribution:** its own parameters (e.g., `hasAlfaParameter` and `hasThetaParameter` of a gamma) if it defines all of them. Otherwise, they are computed from its mean (`hasAverageParameter`, before `hasScaleParameter` and `hasOffsetParameter`) and, for the distributions with two parameters, its standard deviation (`hasStandardDeviationParameter`), by the method of moments: normal (mean, sd); uniform (mean ∓ √3·sd); gamma (k = (mean/sd)², θ = sd²/mean); beta (from the mean and variance); exponential (λ = 1/mean); Poisson and Bernoulli (the mean). Own parameters that are only partly defined are ignored, with a warning; if both forms are present and the means differ, the own parameters are used, with a warning. A missing standard deviation, or moments that are not valid for the distribution (e.g., a beta with a variance of at least mean·(1 − mean)), are `Malformed`.
- **Expected value of a second-order parameter:** `hasExpectedValue` or, without it, the mean of its distribution: offset + scale × mean. If its uncertainty is characterized by other parameters (a standard deviation or a confidence interval), the expected value is required (`Malformed`); before P-50 it defaulted to 0.
- **Excel file:** a second-order parameter whose uncertainty cannot be represented by a distribution shows `NONE` as its distribution and uses its expected value in the probabilistic analysis, with a warning.

## Effect magnitudes

The conceptual meaning is in `OSDi.ttl` (`hasEffectMagnitude`, `Effect`) and [OSDi-D3](../adr/osdi-d03-effect-magnitude.md). The magnitude m of a generic `Effect` is applied to each affected parameter or attribute x according to the data item types of both (`EffectWrapper.resolveOperation`), in both generators:

| Magnitude | Operation | Rejected or warned |
|---|---|---|
| `DI_Factor`, `DI_Ratio` | x · m | — |
| `DI_RelativeRisk` | On a probability (probability, proportion, incidence, prevalence, birth prevalence, sensitivity, specificity): 1 − (1 − x)^m (the equivalent rate is multiplied). On anything else: x · m | Warning if x is not a probability (`DI_Factor` should be used). `UnsupportedOSDiFeatureException` on a time to event (use a hazard ratio) |
| `DI_HazardRatio` | On a probability: 1 − (1 − x)^m. On a time to event: x / m (exponential time) | Warning on a time to event; `UnsupportedOSDiFeatureException` if the time has a first-order distribution; `MalformedOSDiModelException` on anything else |
| `DI_OddsRatio` | On a probability: x · m / (1 − x + x · m) | `MalformedOSDiModelException` on anything else |
| `DI_MeanDifference` | x − m | — |
| `DI_RiskDifference` | On a probability: x − m | `MalformedOSDiModelException` on anything else |
| `DI_Continuous_Variable` and any other absolute type | m (replaces) | Warning if the type does not match that of x, or if it is undefined (`DI_Undefined`, `DI_Other`) |
| `DI_StandardDeviation`, `DI_Lower95ConfidenceLimit`, `DI_Upper95ConfidenceLimit` | — | `MalformedOSDiModelException` |

- A relative magnitude always modifies the item, even if both have the same type (e.g., a relative risk that modifies an increased mortality rate).
- The subclasses of `Effect` keep their own operation: an instant death replaces, a life expectancy reduction subtracts and an increased mortality rate multiplies.
- When several effects modify the same parameter, they are applied in the order: replace; multiply (linear factors, then rate ratios, then odds ratios); subtract (`EffectWrapper.sortForParameter`). More than one replacement of the same parameter is a `MalformedOSDiModelException`; multiplications on different scales log a warning.
- **Assumption:** the rate conversion assumes a constant rate within the period of the probability. A relative risk is treated as a ratio of rates; to multiply a probability linearly (e.g., when the relative risk and the probability come from the same source and period), the magnitude must be a `DI_Factor`.
- **Assumption:** linear operations (factor, ratio, mean or risk difference) on a probability are not truncated to [0, 1]. When reading the ontology, a warning is logged if the result with the expected values of the probability and the magnitude is out of [0, 1] ("with the expected values" if either is uncertain). The DES also warns about the first modified value of a probability out of [0, 1] during the simulation, and counts them (`CompositeParameterModifier.getOutOfRangeCount`); the probabilistic values of the Excel tree are not checked.
- The risk modifiers of a pathway (`hasRiskModifier`, [OSDi-S6](../adr/osdi-s06-risk-modifier.md)) use the same operations; each generator lists the types it accepts.

## Effects on health conditions and strategy replacements

[OSDi-D2](../adr/osdi-d02-strategy-replacement.md), with the rules of [OSDi-S7](../adr/osdi-s07-combination-rules.md). Checked when reading the ontology (`EffectWrapper`, `StrategyReplacements`), so they apply to both generators:

- Only a `StrategyReplacementEffect` can affect a health condition; any other effect that does is a `MalformedOSDiModelException` (N18).
- A strategy replacement affects exactly one health condition and defines exactly one replacement (a strategy or a coexistent rule of strategies); otherwise, `MalformedOSDiModelException`. Its magnitude, if any, is ignored with a warning.
- An intervention that declares strategies (`hasStrategy`) and two replacements of the same health condition in the same arm (N17) are a `MalformedOSDiModelException`.
- Replacements apply by type of strategy (detection, follow-up, treatment): each replacement strategy replaces the strategies of its type that the health condition declares, or is assigned to it if it had none of that type; the strategies of other types are kept (P34, P35, P41).

## Target of the interventions

[OSDi-D1](../adr/osdi-d01-intervention-target.md). `InterventionTargets.resolve`, shared by both generators, reads the target of each intervention in both directions (`isInterventionOf`, `hasIntervention`), since the reasoner does not infer inverse properties. Only the targets included in the model are considered, since an ontology may contain several models:

- An intervention without target in the model is assumed to target the disease, with a warning.
- More than one target in the model (N15), a target that is neither the disease of the model nor one of its progressions, and compared interventions with different targets (N14) are a `MalformedOSDiModelException`.
- Sharing an intervention between models of different diseases makes a complete reasoner infer that the diseases are the same individual: the test ontologies do not do it.

What each generator does with the target is in its own document.

## Detection interventions

[OSDi-D11](../adr/osdi-d11-detection-properties.md). A detection intervention does not declare `hasSensitivity`, `hasSpecificity`, `detects` or `hasTemporaryThreshold` (`DetectionInterventionWrapper`, `MalformedOSDiModelException`; N20, N22): the disease it detects is its target, and the rest are properties of its detection strategies. For a detection intervention, the target applies to the population at risk, not only to those who present it.

## Absolute utilities

An absolute utility (`isDisutility = false`) is converted into the disutility (base utility − u), in both generators ([OSDi-S2](../adr/osdi-s02-absolute-utilities.md), where its limitations are listed). Documented assumption: the absolute utility and the base utility share their reference.

## Combination methods

The methods of the experiment are those of [OSDi-S1](../adr/osdi-s01-payoff-combination.md). The tree applies them to the elements of the path to each leaf, and the DES to the state of the patient between two consecutive events; see each generator for the differences.

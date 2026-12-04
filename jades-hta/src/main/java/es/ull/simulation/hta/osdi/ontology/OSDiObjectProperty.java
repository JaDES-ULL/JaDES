package es.ull.simulation.hta.osdi.ontology;

/**
 * Enumeration of the object properties defined in the OSDi ontology.
 * Each object property corresponds to a relationship between individuals in the ontology.
 * The short name of the object property is used to refer to it in the ontology.
 * @author Iván Castilla Rodríguez
 */
public enum OSDiObjectProperty implements IOSDiComponentWrapper {
	AFFECTS("affects"),
	AFFECTS_PROGRESSION_ELEMENT("affectsProgressionElement"),
	BROADER("broader", false),
	CAUSES_FAIL_OF("causesFailOf"),
	DEPENDS_ON("dependsOn"),
	DETECTS("detects"),
	ENDS_CLINICAL_PROGRESSION("endsClinicalProgression"),
	FAILS_IF("failsIf"),
	FOLLOWED_ON_FAILURE_BY("followedOnFailureBy"),
	FOLLOWED_ON_SUCCESS_BY("followedOnSuccessBy"),
	FOLLOWED_BY_STRATEGY("followedByStrategy"),
	FOLLOWS_STRATEGY("followsStrategy"),
	HAS_ADVERSE_EVENT("hasAdverseEvent"),
	HAS_AGE("hasAge"),
	HAS_EVALUATION_TIME("hasEvaluationTime"),
	HAS_OUTCOME_RISK("hasOutcomeRisk"),
	HAS_RISK_IF_DISEASED("hasRiskIfDiseased"),
	HAS_RISK_IF_NOT_DISEASED("hasRiskIfNotDiseased"),
	HAS_STRATEGY_OUTCOME("hasStrategyOutcome"),
	IS_STRATEGY_OUTCOME_OF("isStrategyOutcomeOf"),
    HAS_ASSESSED_INTERVENTION("hasAssessedIntervention"),
	HAS_ATTRIBUTE_VALUE("hasAttributeValue"),
	HAS_CATEGORY("hasCategory"),
	HAS_COMBINED_ITEM("hasCombinedItem"),
	HAS_COMPARATOR_INTERVENTION("hasComparatorIntervention"),
	HAS_CONDITION_EXPRESSION("hasConditionExpression"),
	HAS_COST("hasCost"),
    HAS_COUNT("hasCount"),
	HAS_DATA_ITEM_TYPE("hasDataItemType"),
	HAS_DEATH_TRANSITION("hasDeathTransition"),
	HAS_DEPENDANT_CALCULATED_PARAMETER("hasDependantCalculatedParameter"),
	HAS_DOSE("hasDose"),
	HAS_DURATION("hasDuration"),
	HAS_EFFECT("hasEffect"),
	HAS_EFFECT_MAGNITUDE("hasEffectMagnitude"),
	HAS_END_AGE("hasEndAge"),
	HAS_EPIDEMIOLOGICAL_PARAMETER("hasEpidemiologicalParameter"),
	HAS_EXPRESSION_LANGUAGE("hasExpressionLanguage"),
	HAS_FIRST("hasFirst"),
	HAS_FREQUENCY("hasFrequency"),
	HAS_GROUP_ITEM("hasGroupItem"),
	HAS_GUIDELINE("hasGuideline"),
	HAS_INITIAL_PROPORTION("hasInitialProportion"),
	HAS_INTERVENTION("hasIntervention"),
	HAS_LIFE_EXPECTANCY("hasLifeExpectancy"),
    HAS_MAX_APPLICATION_AGE("hasMaxApplicationAge"),
    HAS_MIN_APPLICATION_AGE("hasMinApplicationAge"),
	HAS_NEXT("hasNext"),
	HAS_ONSET_AGE("hasOnsetAge"),
	HAS_ORIGIN("hasOrigin"),
	HAS_PARAMETER("hasParameter"),
    HAS_PERIOD("hasPeriod"),
	HAS_PREVIOUS("hasPrevious"),
	HAS_PROGRESSION_ELEMENT("hasProgressionElement"),
	HAS_PROPORTION_WITHIN_GROUP("hasProportionWithinGroup"),
	HAS_REFERENCE_PERIOD("hasReferencePeriod"),
	HAS_REPLACEMENT_STRATEGY("hasReplacementStrategy"),
	HAS_RISK_CHARACTERIZATION("hasRiskCharacterization"),
	HAS_RISK_MODIFIER("hasRiskModifier"),
	HAS_TRANSITION_RISK("hasTransitionRisk"),
	HAS_SENSITIVITY("hasSensitivity"),
	HAS_SEX("hasSex"),
	HAS_SPECIFICITY("hasSpecificity"),
    HAS_START_OFFSET("hasStartOffset"),
	HAS_STRATEGY("hasStrategy"),
    HAS_SUB_GUIDELINE("hasSubGuideline"),
    HAS_SUB_GUIDELINE_COMBINATION("hasSubGuidelineCombination"),
	HAS_SUB_PROGRESSION("hasSubProgression"),
	HAS_SUBPOPULATION("hasSubpopulation"),
	HAS_TEMPORARY_THRESHOLD("hasTemporaryThreshold"),
	HAS_UNCERTAINTY_CHARACTERIZATION("hasUncertaintyCharacterization"),
	HAS_UTILITY("hasUtility"),
	IN_SCHEME("inScheme", false),
	INCLUDED_BY_MODEL("includedByModel"),
	INCLUDES_MODEL_ITEM("includesModelItem"),
	IS_AFFECTED_BY("isAffectedBy"),
    IS_ASSESSED_INTERVENTION_OF("isAssessedInterventionOf"),
    IS_COMPARATOR_INTERVENTION_OF("isComparatorInterventionOf"),
	IS_CONDITION_EXPRESSION_OF("isConditionExpressionOf"),
	IS_DATA_ITEM_TYPE_OF("isDataItemTypeOf"),
	IS_DETECTED_BY("isDetectedBy"),
	IS_EFFECT_OF("isEffectOf"),
	IS_EXPRESSION_LANGUAGE_OF("isExpressionLanguageOf"),
	IS_GROUP_ITEM_OF("isGroupItemOf"),
	IS_GUIDELINE_OF("isGuidelineOf"),
	IS_ADVERSE_EVENT_OF("isAdverseEventOf"),
	IS_INTERVENTION_OF("isInterventionOf"),
	IS_OCCURRENCE_OF("isOccurrenceOf"),
	IS_PARAMETER_OF("isParameterOf"),
	IS_PROGRESSION_ELEMENT_OF("isProgressionElementOf"),
	IS_REQUIRED_BY("isRequiredBy"),
	IS_RISK_CHARACTERIZATION_OF("isRiskCharacterizationOf"),
	IS_STRATEGY_OF("isStrategyOf"),
    IS_SUB_GUIDELINE_OF("isSubGuidelineOf"),
	IS_SUB_POPULATION_OF("isSubPopulationOf"),
    IS_SUB_PROGRESSION_OF("isSubProgressionOf"),
	IS_SUPERSEDED_BY_CLINICAL_PROGRESSION("isSupersededByClinicalProgression"),
	IS_TRIGGERED_BY("isTriggeredBy"),
	IS_UNCERTAINTY_CHARACTERIZATION_OF("isUncertaintyCharacterizationOf"),
	IS_USED_AS_ATTRIBUTE_VALUE_BY("isUsedAsAttributeValueBy"),
	IS_USED_BY_STRATEGY("isUsedByStrategy"),
	IS_VALUE_OF_ATTRIBUTE("isValueOfAttribute"),
	OVERRIDES_PATHWAY("overridesPathway"),
	REQUIRES("requires"),
	REQUIRES_ABSENCE_OF("requiresAbsenceOf"),
	REQUIRES_HISTORY_OF("requiresHistoryOf"),
	REQUIRES_NO_HISTORY_OF("requiresNoHistoryOf"),
	SUPERSEDES_CLINICAL_PROGRESSION("supersedesClinicalProgression"),
	TOP_CONCEPT_OF("topConceptOf", false),
	USES_ATTRIBUTE_VALUE("usesAttributeValue"),
	USES_HEALTH_TECHNOLOGY("usesHealthTechnology"),
	USES_MODEL("usesModel"),
	USES_SAME_MODEL_ITEMS_AS("usesSameModelItemsAs"); // TODO: Remove??

	/** The short name of the object property. */
	private final String shortName;
	/** Indicates whether this object property is part of the OSDi core ontology. */
	private final boolean isCore;
	private OSDiObjectProperty(String shortName) {
		this(shortName, true);
	}
	private OSDiObjectProperty(String shortName, boolean isCore) {
		this.shortName = shortName;
		this.isCore = isCore;
	}

	@Override
	public String getShortName() {
		return shortName;
	}

	@Override
	public boolean isCore() {
		return isCore;
	}
}
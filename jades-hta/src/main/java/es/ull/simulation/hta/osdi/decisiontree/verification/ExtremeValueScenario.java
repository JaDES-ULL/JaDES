package es.ull.simulation.hta.osdi.decisiontree.verification;

/**
 * Extreme value scenarios applied to a decision tree by the {@link ExtremeValueVerifier} (see ADR-021). Each scenario sets extreme values
 * to some parameters of the model (or changes the arms of the tree) and checks a property of the results that holds for any model.
 */
public enum ExtremeValueScenario {
    /** The three discount rates are set to 0, and then to a higher rate than the one of the model */
    NO_DISCOUNT("No discount", "Each result with no discount is greater than or equal to the result with the discount of the model, "
        + "and no result with a higher discount rate is greater"),
    /** Every cost is set to 0 */
    ZERO_COSTS("Zero costs", "The cost of both arms is 0; life years and QALYs do not change"),
    /** Every utility is set to 1 and every disutility to 0 */
    PERFECT_HEALTH("Perfect health", "QALYs equal life years in both arms"),
    /** Every risk of the progression of the disease is set to 0 */
    NO_DISEASE_RISK("No disease risk", "Both arms have the same life years and QALYs"),
    /** Every risk of the progression of the disease that is a probability is set to 1 */
    CERTAIN_DISEASE_RISK("Certain disease risk", "No error cell and every probability of the tree in [0, 1]"),
    /** Each outcome, adverse event or alternative of the strategies is made certain, one at a time, and the rest of options of its choice impossible */
    CERTAIN_STRATEGY_RESULTS("Certain strategy results", "No error cell, and every probability of the tree in [0, 1] and adding up to 1"),
    /** As before, and the costs and utilities that belong only to the impossible options are changed */
    IMPOSSIBLE_STRATEGY_RESULTS("Impossible strategy results", "The costs and utilities of an impossible outcome, adverse event or alternative do not change any result"),
    /** The magnitude of every effect is set to its neutral value */
    NEUTRAL_EFFECTS("Neutral effects", "The incremental life years and QALYs are 0"),
    /** The tree is generated with the comparator in both arms */
    IDENTICAL_ARMS("Identical arms", "The incremental cost, life years and QALYs are 0"),
    /** The tree is generated with the arms in the opposite order */
    SWAPPED_ARMS("Swapped arms", "Each arm has the same results as in the original order");

    /** A short name of the scenario, for the reports */
    private final String title;
    /** The property that the results must fulfil in this scenario */
    private final String property;

    private ExtremeValueScenario(String title, String property) {
        this.title = title;
        this.property = property;
    }

    /**
     * Returns a short name of the scenario, for the reports
     * @return A short name of the scenario
     */
    public String getTitle() {
        return title;
    }

    /**
     * Returns the property that the results must fulfil in this scenario
     * @return The property that the results must fulfil in this scenario
     */
    public String getProperty() {
        return property;
    }
}

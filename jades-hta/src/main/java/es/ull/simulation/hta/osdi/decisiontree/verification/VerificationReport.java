package es.ull.simulation.hta.osdi.decisiontree.verification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * The report of the extreme value verification of a decision tree (see {@link ExtremeValueVerifier}): the result of each scenario, with the
 * cells, parameters or results that explain it, and the parameters whose role the verifier could not tell.
 */
public final class VerificationReport {
    /** The status of a scenario */
    public enum Status {
        /** The results fulfil the property of the scenario */
        PASSED,
        /** The results do not fulfil the property of the scenario, or a cell evaluates to an error */
        FAILED,
        /** The scenario does not apply to the model (e.g., an effect without neutral value) */
        NOT_APPLICABLE
    }

    /**
     * The result of a scenario
     * @param scenario The scenario
     * @param status The status of the scenario
     * @param details The cells, parameters or results that explain the status
     */
    public record Result(ExtremeValueScenario scenario, Status status, List<String> details) {
        public Result {
            details = List.copyOf(details);
        }
    }

    /** The name of the model (experiment) that was verified */
    private final String modelName;
    /** The results of each scenario, in the order of the scenarios */
    private final Map<ExtremeValueScenario, Result> results = new EnumMap<>(ExtremeValueScenario.class);
    /** The parameters whose role the verifier could not tell */
    private final SortedSet<String> unclassified = new TreeSet<>();

    /**
     * Creates an empty report
     * @param modelName The name of the model (experiment) that is verified
     */
    VerificationReport(String modelName) {
        this.modelName = modelName;
    }

    /**
     * Adds the result of a scenario
     * @param scenario The scenario
     * @param status The status of the scenario
     * @param details The cells, parameters or results that explain the status
     */
    void add(ExtremeValueScenario scenario, Status status, List<String> details) {
        results.put(scenario, new Result(scenario, status, details));
    }

    /**
     * Adds the parameters whose role the verifier could not tell
     * @param names The short names of the parameters
     */
    void addUnclassified(Iterable<String> names) {
        names.forEach(unclassified::add);
    }

    /**
     * Returns the name of the model that was verified
     * @return The name of the model that was verified
     */
    public String getModelName() {
        return modelName;
    }

    /**
     * Returns the result of a scenario
     * @param scenario The scenario
     * @return The result of the scenario, if it was run
     */
    public Optional<Result> getResult(ExtremeValueScenario scenario) {
        return Optional.ofNullable(results.get(scenario));
    }

    /**
     * Returns the results of every scenario that was run, in the order of the scenarios
     * @return The results of every scenario that was run
     */
    public List<Result> getResults() {
        return new ArrayList<>(results.values());
    }

    /**
     * Returns the parameters whose role the verifier could not tell
     * @return The short names of the parameters whose role the verifier could not tell
     */
    public SortedSet<String> getUnclassified() {
        return Collections.unmodifiableSortedSet(unclassified);
    }

    /**
     * Returns true if a scenario failed
     * @return true if a scenario failed
     */
    public boolean hasFailures() {
        return results.values().stream().anyMatch(result -> Status.FAILED.equals(result.status()));
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append("Extreme value verification of ").append(modelName).append(System.lineSeparator());
        for (Result result : results.values()) {
            sb.append(String.format("  %-15s %-22s %s", result.status(), result.scenario().getTitle(), result.scenario().getProperty()))
                .append(System.lineSeparator());
            for (String detail : result.details()) {
                sb.append("      ").append(detail).append(System.lineSeparator());
            }
        }
        if (!unclassified.isEmpty()) {
            sb.append("  Parameters without a known role (not changed by any scenario): ").append(String.join(", ", unclassified))
                .append(System.lineSeparator());
        }
        return sb.toString();
    }
}

package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.semanticweb.owlapi.io.FileDocumentSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.config.BaseHTAOutputConfigProvider;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.OSDiExperimentConfigurationProvider;
import es.ull.simulation.hta.osdi.cliargs.RunDESOsdiArgs;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.model.TimeUnit;

/**
 * Validation of the discrete event simulation with the validation examples (see the validation suite of the decision trees,
 * es.ull.simulation.hta.osdi.decisiontree.TestValidationExamples): the DES of each example listed here must reproduce, within its sampling error, the
 * values that its expected-results.json computes by hand (source "hand") for the cost, life years and QALYs of each arm and for the incremental
 * cost and QALYs. The DES simulates many patients of each arm, with common random numbers, and each mean must be within 4 standard errors of the
 * expected value (the incremental values use the differences of each patient between both arms).
 * <p>
 * It is not part of the normal build (tag "validation", excluded by default): run it with {@code mvn -pl jades-hta -am test -Pvalidation}.
 * </p>
 */
@OSDiTest
@Tag("validation")
@DisplayName("Validation examples of OSDi and JaDES in the discrete event simulation")
public class TestDESValidationExamples {
    /** The folder with the validation examples (relative to the module), which can be changed with this system property */
    private static final String EXAMPLES_PROPERTY = "jades.examples.dir";
    /** The number of patients of each arm */
    private static final int N_PATIENTS = 50000;
    /** The number of standard errors of the tolerance */
    private static final double N_STANDARD_ERRORS = 4.0;

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = { "evans1997-migraine" })
    @DisplayName("The DES of the example reproduces the values computed by hand, within its sampling error")
    void reproducesExpectedResults(String name) throws Exception {
        final Path example = Paths.get(System.getProperty(EXAMPLES_PROPERTY, "examples"), name);
        final JsonNode expected = new ObjectMapper().readTree(example.resolve("expected-results.json").toFile());
        final OSDiWrapper wrapper = new OSDiWrapper.Builder().build(new FileDocumentSource(example.resolve(expected.get("ontology").asText()).toFile()));
        final RunDESOsdiArgs args = new RunDESOsdiArgs();
        args.htaArguments.commonArgs.seed = DESTestSupport.SEED;
        args.osdiExperiment = expected.get("experiment").asText();
        final OSDiExperimentConfigurationProvider provider = new OSDiExperimentConfigurationProvider(args, wrapper);
        provider.getExperimentWrapper().setNSimulatedIndividuals(N_PATIENTS);
        final OSDiExperiment experiment = new OSDiExperiment(provider, new BaseHTAOutputConfigProvider());
        experiment.initializeModel();
        final OSDiDESModel model = (OSDiDESModel) experiment.getModel();
        final Intervention assessed = model.getIntervention(expected.get("arms").get("assessed").asText());
        final Intervention comparator = model.getIntervention(expected.get("arms").get("comparator").asText());
        assertNotNull(assessed, "The assessed intervention must be registered");
        assertNotNull(comparator, "The comparator intervention must be registered");
        final Run run = DESTestSupport.simulate(experiment, comparator, assessed, 0, List.of());
        final long horizon = model.getSimulationTimeUnit().convert(experiment.getYearsHorizon(), TimeUnit.YEAR);
        final List<String> failures = new ArrayList<>();
        int checked = 0;
        for (JsonNode value : expected.get("values")) {
            if (!"hand".equals(value.get("source").asText())) {
                continue;
            }
            final String measure = value.get("measure").asText();
            final String arm = value.has("arm") ? value.get("arm").asText() : "";
            final double[] values = getValues(run, measure, "assessed".equals(arm) ? assessed : comparator, assessed, comparator, horizon);
            if (values == null) {
                continue;
            }
            final double mean = mean(values);
            final double tolerance = N_STANDARD_ERRORS * standardDeviation(values, mean) / Math.sqrt(values.length) + 1e-12;
            final double expectedValue = value.get("value").asDouble();
            checked++;
            if (Math.abs(mean - expectedValue) > tolerance) {
                failures.add(measure + (arm.isEmpty() ? "" : " (" + arm + ")") + ": expected " + expectedValue + " but the DES gives " + mean + " ± " + tolerance);
            }
        }
        assertTrue(checked > 0, name + ": no value computed by hand was checked");
        assertTrue(failures.isEmpty(), name + ": " + failures);
    }

    /**
     * Returns the value of a measure for each patient, or null if the measure is not checked (e.g., the ICER, which is not a mean)
     */
    private static double[] getValues(Run run, String measure, Intervention arm, Intervention assessed, Intervention comparator, long horizon) {
        final int n = run.comparatorPatients().length;
        final Patient[] patients = (arm == assessed) ? run.assessedPatients() : run.comparatorPatients();
        final double[] values = new double[n];
        for (int i = 0; i < n; i++) {
            switch (measure) {
                case "cost":
                    values[i] = run.costs()[arm.ordinal()][i];
                    break;
                case "qalys":
                    values[i] = run.qalys()[arm.ordinal()][i];
                    break;
                case "lifeYears":
                    values[i] = DESTestSupport.toYears(run.model(), patients[i], Math.min(patients[i].getTimeToDeath(), horizon));
                    break;
                case "incrementalCost":
                    values[i] = run.costs()[assessed.ordinal()][i] - run.costs()[comparator.ordinal()][i];
                    break;
                case "incrementalQalys":
                    values[i] = run.qalys()[assessed.ordinal()][i] - run.qalys()[comparator.ordinal()][i];
                    break;
                default:
                    return null;
            }
        }
        return values;
    }

    private static double mean(double[] values) {
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    private static double standardDeviation(double[] values, double mean) {
        double sum = 0.0;
        for (double value : values) {
            sum += (value - mean) * (value - mean);
        }
        return Math.sqrt(sum / (values.length - 1));
    }
}

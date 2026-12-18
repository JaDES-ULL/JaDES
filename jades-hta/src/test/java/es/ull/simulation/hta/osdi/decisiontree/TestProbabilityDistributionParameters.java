package es.ull.simulation.hta.osdi.decisiontree;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.OptionalDouble;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.vocab.OWL2Datatype;

import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiClass;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.OSDiDataProperty;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper.SecondOrderUncertaintyParameterData;
import es.ull.simulation.hta.osdi.ontology.ProbabilisticExpressionWrapper;
import es.ull.simulation.hta.osdi.ontology.ProbabilityDistributionExpressionType;
import es.ull.simulation.hta.osdi.ontology.UncertaintyCharacterization;
import es.ull.simulation.hta.params.ParameterGroup;
import simkit.random.ExponentialVariate;
import simkit.random.GammaVariate;
import simkit.random.PoissonVariate;
import simkit.random.RandomVariate;

/**
 * Checks how the parameters of the probability distributions of OSDi are read and used.
 * <ul>
 * <li>A gamma distribution is defined by its shape (hasAlfaParameter, k) and its scale (hasThetaParameter, theta): mean = k * theta. OSDi 1.2
 * called the scale hasLambdaParameter, although lambda usually denotes the rate (1 / theta); OSDi 1.3 renames it.</li>
 * <li>An exponential distribution is defined by its rate (hasLambdaParameter): mean = 1 / lambda.</li>
 * <li>A Poisson distribution is defined by its mean (hasLambdaParameter).</li>
 * <li>A distribution that does not define its own parameters is defined by its mean (hasAverageParameter) and, if it has two parameters, its
 * standard deviation (hasStandardDeviationParameter), by the method of moments (P-50).</li>
 * <li>A second order parameter without expected value takes the mean of its distribution, with its scale and offset (P-50); if its uncertainty is
 * characterized by other parameters (e.g., a standard deviation), the expected value is required.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Parameters of the probability distributions")
public class TestProbabilityDistributionParameters {
    private static final double EPS = 1e-12;

    private static ModelWrapper loadPBD() throws Exception {
        return DecisionTreeTestSupport.loadModel("/PBD.ttl", "PBD_ExperimentBase").getModelWrapper();
    }

    /** Second order parameters without expected value, and distributions defined by their mean and standard deviation, added to PBD */
    private static final String MOMENTS_TTL = """

        osdi:TEST_P50_Gamma rdf:type owl:NamedIndividual , osdi:GammaDistributionExpression ;
            osdi:hasAverageParameter "10.0"^^xsd:double ;
            osdi:hasStandardDeviationParameter "2.0"^^xsd:double ;
            osdi:includedByModel osdi:PBD_ModelTree .

        osdi:TEST_P50_GammaParameter rdf:type owl:NamedIndividual , osdi:Parameter , osdi:SecondOrderUncertaintyParameter ;
            osdi:hasDataItemType osdi:DI_Continuous_Variable ;
            osdi:hasUncertaintyCharacterization osdi:TEST_P50_Gamma ;
            osdi:includedByModel osdi:PBD_ModelTree .

        osdi:TEST_P50_ScaledBeta rdf:type owl:NamedIndividual , osdi:BetaDistributionExpression ;
            osdi:hasAlfaParameter "2.0"^^xsd:double ;
            osdi:hasBetaParameter "6.0"^^xsd:double ;
            osdi:hasScaleParameter "4.0"^^xsd:double ;
            osdi:hasOffsetParameter "1.0"^^xsd:double ;
            osdi:includedByModel osdi:PBD_ModelTree .

        osdi:TEST_P50_ScaledBetaParameter rdf:type owl:NamedIndividual , osdi:Parameter , osdi:SecondOrderUncertaintyParameter ;
            osdi:hasDataItemType osdi:DI_Continuous_Variable ;
            osdi:hasUncertaintyCharacterization osdi:TEST_P50_ScaledBeta ;
            osdi:includedByModel osdi:PBD_ModelTree .
        """;

    /** A second order parameter without expected value whose uncertainty is a standard deviation, added to PBD */
    private static final String STANDARD_DEVIATION_TTL = """

        osdi:TEST_P50_SD rdf:type owl:NamedIndividual , osdi:DeterministicParameter ;
            osdi:hasDataItemType osdi:DI_StandardDeviation ;
            osdi:hasExpectedValue "2.0"^^xsd:double ;
            osdi:includedByModel osdi:PBD_ModelTree .

        osdi:TEST_P50_SDParameter rdf:type owl:NamedIndividual , osdi:Parameter , osdi:SecondOrderUncertaintyParameter ;
            osdi:hasDataItemType osdi:DI_Continuous_Variable ;
            osdi:hasUncertaintyCharacterization osdi:TEST_P50_SD ;
            osdi:includedByModel osdi:PBD_ModelTree .
        """;

    /**
     * Loads a copy of PBD with some individuals added at the end
     */
    private static ModelWrapper loadPBDWith(Path dir, String ttl) throws Exception {
        final Path copy = dir.resolve("PBD_P50.ttl");
        Files.writeString(copy, Files.readString(Paths.get("src/test/resources/PBD.ttl")) + ttl);
        return DecisionTreeTestSupport.loadModelFromFile(copy, "PBD_ExperimentBase").getModelWrapper();
    }

    private static ParameterWrapper findParameter(ModelWrapper modelWrapper, String shortName) {
        return modelWrapper.getParameters().stream().filter(p -> p.getShortName().equals(shortName)).findFirst()
            .orElseThrow(() -> new AssertionError("Parameter not found: " + shortName));
    }

    @Test
    @DisplayName("A gamma distribution is read as shape (hasAlfaParameter) and scale (hasThetaParameter)")
    void gammaIsShapeAndScale() throws Exception {
        assertArrayEquals(new OSDiDataProperty[] {OSDiDataProperty.HAS_ALFA_PARAMETER, OSDiDataProperty.HAS_THETA_PARAMETER},
            ProbabilityDistributionExpressionType.GAMMA.getParameters());
        final ModelWrapper modelWrapper = loadPBD();
        // Life expectancy of the base population of PBD: expected value 82.27, gamma with k = 25 and theta = 3.29 (mean 82.25)
        final ParameterWrapper lifeExpectancy = findParameter(modelWrapper, "PBD_BasePopulationLifeExpectancy");
        final SecondOrderUncertaintyParameterData data = assertInstanceOf(SecondOrderUncertaintyParameterData.class, lifeExpectancy.getParameterNatureData());
        final ProbabilisticExpressionWrapper expression = data.uncertaintyCharacterization().getProbabilisticExpression().orElseThrow();
        assertEquals(ProbabilityDistributionExpressionType.GAMMA, expression.getProbabilityDistribution());
        assertArrayEquals(new double[] {25.0, 3.29}, expression.getParameterValues(), EPS);

        final RandomVariate variate = ParameterFactory.getRandomVariateInstance(lifeExpectancy);
        final GammaVariate gamma = assertInstanceOf(GammaVariate.class, variate);
        assertEquals(25.0, gamma.getAlpha(), EPS);
        assertEquals(3.29, gamma.getBeta(), EPS, "The scale of the GammaVariate must be theta");
        assertEquals(data.expectedValue(), gamma.getAlpha() * gamma.getBeta(), 0.05, "The mean k * theta must match the expected value");
    }

    @Test
    @DisplayName("P-50. The parameters of a distribution are computed from its mean and standard deviation by the method of moments")
    void parametersFromMoments() throws Exception {
        final IRI iri = IRI.create("urn:test");
        final OptionalDouble sd = OptionalDouble.of(2.0);
        assertAll("Parameters from the mean and standard deviation",
            () -> assertArrayEquals(new double[] {10.0, 2.0}, ProbabilityDistributionExpressionType.NORMAL.getParameterValuesFromMoments(iri, 10.0, sd), EPS),
            () -> assertArrayEquals(new double[] {10.0 - 2.0 * Math.sqrt(3.0), 10.0 + 2.0 * Math.sqrt(3.0)},
                ProbabilityDistributionExpressionType.UNIFORM.getParameterValuesFromMoments(iri, 10.0, sd), EPS),
            // k = (mean / sd)^2 and theta = sd^2 / mean
            () -> assertArrayEquals(new double[] {25.0, 0.4}, ProbabilityDistributionExpressionType.GAMMA.getParameterValuesFromMoments(iri, 10.0, sd), EPS),
            // Beta(2, 6): mean 0.25 and variance 2 * 6 / (8^2 * 9) = 1 / 48
            () -> assertArrayEquals(new double[] {2.0, 6.0}, ProbabilityDistributionExpressionType.BETA.getParameterValuesFromMoments(iri, 0.25, OptionalDouble.of(Math.sqrt(1.0 / 48.0))), 1e-9),
            () -> assertArrayEquals(new double[] {0.25}, ProbabilityDistributionExpressionType.EXPONENTIAL.getParameterValuesFromMoments(iri, 4.0, OptionalDouble.empty()), EPS),
            () -> assertArrayEquals(new double[] {4.0}, ProbabilityDistributionExpressionType.POISSON.getParameterValuesFromMoments(iri, 4.0, OptionalDouble.empty()), EPS),
            () -> assertArrayEquals(new double[] {0.3}, ProbabilityDistributionExpressionType.BERNOULLI.getParameterValuesFromMoments(iri, 0.3, OptionalDouble.empty()), EPS));
        for (ProbabilityDistributionExpressionType dist : ProbabilityDistributionExpressionType.values()) {
            final double[] params = dist.getParameterValuesFromMoments(iri, 0.25, OptionalDouble.of(0.1));
            assertEquals(0.25, dist.getMean(params), 1e-9, "The mean of " + dist + " with the computed parameters");
        }
    }

    @Test
    @DisplayName("P-50. A distribution needs its standard deviation, if it has two parameters, and moments that are valid for it")
    void rejectsInvalidMoments() {
        final IRI iri = IRI.create("urn:test");
        assertAll("Invalid moments",
            () -> assertTrue(assertThrows(MalformedOSDiModelException.class,
                () -> ProbabilityDistributionExpressionType.GAMMA.getParameterValuesFromMoments(iri, 10.0, OptionalDouble.empty())).getMessage().contains("hasStandardDeviationParameter")),
            // The variance of a beta must be lower than mean * (1 - mean)
            () -> assertThrows(MalformedOSDiModelException.class, () -> ProbabilityDistributionExpressionType.BETA.getParameterValuesFromMoments(iri, 0.5, OptionalDouble.of(0.6))),
            () -> assertThrows(MalformedOSDiModelException.class, () -> ProbabilityDistributionExpressionType.GAMMA.getParameterValuesFromMoments(iri, -1.0, OptionalDouble.of(1.0))),
            () -> assertThrows(MalformedOSDiModelException.class, () -> ProbabilityDistributionExpressionType.BERNOULLI.getParameterValuesFromMoments(iri, 1.5, OptionalDouble.empty())));
    }

    @Test
    @DisplayName("P-50. A second order parameter without expected value takes the mean of its distribution, also if the distribution is defined by its mean and standard deviation")
    void expectedValueFromTheDistribution(@TempDir Path dir) throws Exception {
        final ModelWrapper modelWrapper = loadPBDWith(dir, MOMENTS_TTL);
        final SecondOrderUncertaintyParameterData gamma = assertInstanceOf(SecondOrderUncertaintyParameterData.class,
            findParameter(modelWrapper, "TEST_P50_GammaParameter").getParameterNatureData());
        final ProbabilisticExpressionWrapper gammaExpression = gamma.uncertaintyCharacterization().getProbabilisticExpression().orElseThrow();
        assertArrayEquals(new double[] {25.0, 0.4}, gammaExpression.getParameterValues(), EPS, "Gamma from its mean (10) and standard deviation (2)");
        assertEquals(10.0, gamma.expectedValue(), EPS, "Expected value of the gamma parameter");
        final SecondOrderUncertaintyParameterData beta = assertInstanceOf(SecondOrderUncertaintyParameterData.class,
            findParameter(modelWrapper, "TEST_P50_ScaledBetaParameter").getParameterNatureData());
        // Offset + scale * mean = 1 + 4 * 2 / (2 + 6)
        assertEquals(2.0, beta.expectedValue(), EPS, "Expected value of the scaled beta parameter");
    }

    @Test
    @DisplayName("P-50. A second order parameter characterized by a standard deviation requires its expected value")
    void requiresExpectedValueWithoutDistribution(@TempDir Path dir) {
        final Exception ex = assertThrows(Exception.class, () -> loadPBDWith(dir, STANDARD_DEVIATION_TTL));
        Throwable cause = ex;
        boolean found = false;
        while (cause != null && !found) {
            found = cause.getMessage() != null && cause.getMessage().contains("expected value");
            cause = cause.getCause();
        }
        assertTrue(found, "The message must say that the expected value is missing: " + ex);
    }

    @Test
    @DisplayName("P-50. The group of a parameter follows its data item type")
    void groupFollowsDataItemType() throws Exception {
        final ModelWrapper modelWrapper = loadPBD();
        final java.util.Map<OSDiDataItemType, ParameterGroup> expected = new java.util.LinkedHashMap<>();
        expected.put(OSDiDataItemType.DI_PROBABILITY, ParameterGroup.RISK);
        expected.put(OSDiDataItemType.DI_RATE, ParameterGroup.RISK);
        expected.put(OSDiDataItemType.DI_TIME_TO_EVENT, ParameterGroup.RISK);
        expected.put(OSDiDataItemType.DI_LIFETIME_PROBABILITY, ParameterGroup.RISK);
        expected.put(OSDiDataItemType.DI_RELATIVE_RISK, ParameterGroup.MODIFIER);
        expected.put(OSDiDataItemType.DI_HAZARD_RATIO, ParameterGroup.MODIFIER);
        expected.put(OSDiDataItemType.DI_ODDS_RATIO, ParameterGroup.MODIFIER);
        expected.put(OSDiDataItemType.DI_FACTOR, ParameterGroup.MODIFIER);
        expected.put(OSDiDataItemType.DI_SENSITIVITY, ParameterGroup.OTHER);
        expected.put(OSDiDataItemType.DI_STANDARD_DEVIATION, ParameterGroup.OTHER);
        expected.put(OSDiDataItemType.DI_CONTINUOUS_VARIABLE, ParameterGroup.OTHER);
        expected.put(OSDiDataItemType.DI_UNDEFINED, ParameterGroup.UNKNOWN);
        for (java.util.Map.Entry<OSDiDataItemType, ParameterGroup> entry : expected.entrySet()) {
            final ParameterWrapper parameter = new ParameterWrapper.SyntheticBuilder(modelWrapper, "TEST_Group_" + entry.getKey().name(),
                new ParameterWrapper.DeterministicParameterData(1.0)).withDataItemType(entry.getKey()).build();
            assertEquals(entry.getValue(), parameter.getParameterGroup(), "Group of a parameter of type " + entry.getKey());
        }
    }

    @Test
    @DisplayName("A gamma distribution with the hasLambdaParameter of OSDi 1.2 is rejected with a message that explains the change")
    void gammaWithLambdaIsRejected() throws Exception {
        // A fresh copy of the ontology, since an individual is added
        final ModelWrapper modelWrapper = DecisionTreeTestSupport.loadModelFromFile(Paths.get("src/test/resources/PBD.ttl"), "PBD_ExperimentBase").getModelWrapper();
        final OSDiWrapper wrap = modelWrapper.getOSDiWrapper();
        final IRI iri = wrap.toIRI("TEST_GammaWithLambda");
        wrap.createIndividual(OSDiClass.GAMMA_DISTRIBUTION_EXPRESSION, iri);
        wrap.assertDataProperty(iri, OSDiDataProperty.HAS_ALFA_PARAMETER, "25.0", OWL2Datatype.XSD_DOUBLE);
        wrap.assertDataProperty(iri, OSDiDataProperty.HAS_LAMBDA_PARAMETER, "3.29", OWL2Datatype.XSD_DOUBLE);
        final ProbabilisticExpressionWrapper expression = new ProbabilisticExpressionWrapper(modelWrapper, iri);
        final MalformedOSDiModelException ex = assertThrows(MalformedOSDiModelException.class, expression::initialize);
        assertTrue(ex.getMessage().contains("hasThetaParameter") && ex.getMessage().contains("hasLambdaParameter"),
            "The message must explain that the scale of a gamma is hasThetaParameter: " + ex.getMessage());
    }

    @Test
    @DisplayName("The lambda of an exponential distribution is its rate: the mean of the variate is 1 / lambda")
    void exponentialLambdaIsRate() throws Exception {
        final ModelWrapper modelWrapper = loadPBD();
        final ProbabilisticExpressionWrapper expression = new ProbabilisticExpressionWrapper.SyntheticBuilder(modelWrapper,
            modelWrapper.getOSDiWrapper().toIRI("TEST_ExponentialRate4"), ProbabilityDistributionExpressionType.EXPONENTIAL)
            .withParameterValues(new double[] {4.0}).build();
        final ParameterWrapper parameter = new ParameterWrapper.SyntheticBuilder(modelWrapper, "TEST_ExponentialParameter",
            new SecondOrderUncertaintyParameterData(0.25, new UncertaintyCharacterization(null, expression))).build();
        final ExponentialVariate exponential = assertInstanceOf(ExponentialVariate.class, ParameterFactory.getRandomVariateInstance(parameter));
        assertEquals(0.25, exponential.getMean(), EPS, "The mean of an exponential with rate 4 is 0.25");
    }

    @Test
    @DisplayName("A Poisson distribution is generated by a PoissonVariate with its mean (hasLambdaParameter)")
    void poissonLambdaIsMean() throws Exception {
        final ModelWrapper modelWrapper = loadPBD();
        final ProbabilisticExpressionWrapper expression = new ProbabilisticExpressionWrapper.SyntheticBuilder(modelWrapper,
            modelWrapper.getOSDiWrapper().toIRI("TEST_Poisson20"), ProbabilityDistributionExpressionType.POISSON)
            .withParameterValues(new double[] {20.0}).build();
        final ParameterWrapper parameter = new ParameterWrapper.SyntheticBuilder(modelWrapper, "TEST_PoissonParameter",
            new SecondOrderUncertaintyParameterData(20.0, new UncertaintyCharacterization(null, expression))).build();
        final PoissonVariate poisson = assertInstanceOf(PoissonVariate.class, ParameterFactory.getRandomVariateInstance(parameter));
        assertEquals(20.0, poisson.getLambda(), EPS);
    }
}

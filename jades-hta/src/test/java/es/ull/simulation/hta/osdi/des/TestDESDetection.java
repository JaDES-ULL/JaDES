package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.interventions.DetectionTestResult;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.params.StandardParameter;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Checks the detection interventions in the discrete event simulation (ontology OSDi_test_des.ttl). The sensitivity and specificity of a detection
 * intervention come from the detection strategy of its arm (decision D2 of docs/archive/osdi-1.3-design.md), and are assumed to be perfect (1) if the
 * strategy does not define them. The expected values were computed by hand.
 * <ul>
 * <li>D12: the disease has a diagnosis strategy (sensitivity 0.7, without specificity). The screening arm replaces the detection strategies by a
 * group with a screening test (sensitivity 0.9, specificity 0.95) and the diagnosis.</li>
 * <li>D13: two screening strategies in the same arm.</li>
 * </ul>
 * In a newborn screening model (a model with a screening intervention, P-22), the disease is detected as in newborn screening decision trees (see
 * {@link DESDetection}). Every case has a population of 20 years old, no discount and a time horizon of 5 years; the life expectancy of 10 years of
 * D58-D61 makes everyone live the 5 years, unless an intervention kills.
 * <ul>
 * <li>D58: the screening test (sensitivity 0.8, specificity 0.9; 10 once) and the own costs of the screening intervention by category (1 + 2 + 3; the
 * diagnosis one, 1000, is ignored), paid by everyone in the screening arm; the confirmation (200) and the own diagnosis cost of the disease (500),
 * paid by true and false positives; its follow-up (100 per year), only for the true positives. The disease is never diagnosed otherwise, and
 * the arm without screening only pays its own cost (7).</li>
 * <li>D59: false negatives are diagnosed at time 0 with the own diagnosis strategy of the disease (50), as the patients without screening.</li>
 * <li>D60: clinical diagnosis at the onset of a manifestation, with the sensitivity of its diagnosis strategy (0.6; 40 once), and the strategies of a
 * latent development (15 once and 20 per year) from the diagnosis.</li>
 * <li>D61: the instant death caused by the screening intervention (0.5) only reaches its true positives.</li>
 * <li>D62: a strategy with outcomes of the disease in a newborn screening model, whose course starts at the diagnosis.</li>
 * <li>D64: as D58, but the screening test is followed by the diagnosis strategy of the arm (followedByStrategy): the same results.</li>
 * <li>D72: as D64, but the screening test is followed by a retest with explicit outcomes (positive with 0.75 if diseased and 0.2 if not; 40 once),
 * whose positive outcome (30 once, a QALY loss of 0.1 and an effect that halves the follow-up for life) is confirmed by another diagnosis strategy
 * (300).</li>
 * <li>D73: as D72, but the positive retest goes back to the screening test (a cycle).</li>
 * <li>D68: as D66, and the treatment of DevA cancels the risk of ManP (annual probability 0.4) from the diagnosis (P-40, OSDi-D16).</li>
 * <li>D69: a strategy with outcomes and an effect, which is not supported yet.</li>
 * <li>D71: as D58, and the follow-up of the disease cancels the risk of ManQ (annual probability 0.4) from the diagnosis.</li>
 * <li>D66: as D60, but the strategies of the disease and DevA follow guidelines with a frequency (courses), and ManC appears with an annual
 * probability of 0.3, so the clinical diagnosis happens after the start: every patient pays the own cost of DevA (3) at time 0, and a patient
 * diagnosed at t years pays 15 + 7 once and 160 per year from t.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Detection interventions in the discrete event simulation")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESDetection {
    private static final double TOLERANCE = 1e-6;

    /** The tolerance of the proportions of patients, about four standard errors */
    private static final double PROPORTION_TOLERANCE = 0.04;
    /** The tolerance of the costs that depend on the moment of a diagnosis, which is rounded to the time unit of the simulation */
    private static final double COURSE_TOLERANCE = 1e-3;

    private Run d12;
    private Run d58;
    private Run d59;
    private Run d60;
    private Run d61;
    private Run d62;
    private Run d66;
    private Run d68;
    private Run d71;
    private Run d64;
    private Run d72;

    @BeforeAll
    public void setUp() throws Exception {
        d12 = DESTestSupport.run("D12");
        d58 = DESTestSupport.run("D58");
        d59 = DESTestSupport.run("D59");
        d60 = DESTestSupport.run("D60");
        d61 = DESTestSupport.run("D61");
        d62 = DESTestSupport.run("D62");
        d66 = DESTestSupport.run("D66");
        d68 = DESTestSupport.run("D68");
        d71 = DESTestSupport.run("D71");
        d64 = DESTestSupport.run("D64");
        d72 = DESTestSupport.run("D72");
    }

    private static boolean isDiseased(Run run, Patient pat) {
        return !run.model().HEALTHY.equals(pat.getInitialDisease());
    }

    private static double cost(Run run, Patient pat) {
        return run.costs()[pat.getIntervention().ordinal()][pat.getIdentifier()];
    }

    @Test
    @DisplayName("D12. The sensitivity and specificity of a detection intervention come from the detection strategy of its arm after the replacement by type")
    public void readsDetectionStrategyOfArm() {
        // Screening arm: screening test (0.9; 0.95). Arm without screening: clinical diagnosis (0.7; without specificity, 1)
        final Patient comparatorPatient = d12.comparatorPatients()[0];
        final Patient assessedPatient = d12.assessedPatients()[0];
        assertAll("Sensitivity and specificity of each arm",
            () -> assertEquals(0.9, d12.assessed().getUsedParameterValue(StandardParameter.SENSITIVITY, assessedPatient), TOLERANCE, "Sensitivity of the screening arm"),
            () -> assertEquals(0.95, d12.assessed().getUsedParameterValue(StandardParameter.SPECIFICITY, assessedPatient), TOLERANCE, "Specificity of the screening arm"),
            () -> assertEquals(0.7, d12.comparator().getUsedParameterValue(StandardParameter.SENSITIVITY, comparatorPatient), TOLERANCE, "Sensitivity of the arm without screening"),
            () -> assertEquals(1.0, d12.comparator().getUsedParameterValue(StandardParameter.SPECIFICITY, comparatorPatient), TOLERANCE, "Specificity of the arm without screening"));
    }

    @Test
    @DisplayName("D58. The screening arm tests everyone at time 0: everyone pays the test, the positives pay the confirmation, and only the true positives are diagnosed")
    public void screeningTest() {
        assertScreeningTest(d58);
    }

    @Test
    @DisplayName("D64. A screening test followed by the diagnosis strategy of the arm gives the same results as without the chain")
    public void followsChainToTheDiagnosisOfTheArm() {
        assertScreeningTest(d64);
    }

    /**
     * Checks the costs and results of the screening of D58, or of a copy of D58
     */
    private static void assertScreeningTest(Run run) {
        int diseased = 0;
        int truePositives = 0;
        int healthy = 0;
        int falsePositives = 0;
        for (Patient pat : run.assessedPatients()) {
            final double cost = cost(run, pat);
            if (isDiseased(run, pat)) {
                diseased++;
                if (pat.isDiagnosed()) {
                    truePositives++;
                    // Test (10 + 1 + 2 + 3), confirmation (200), own diagnosis cost of the disease (500) and follow-up (100 x 5)
                    assertEquals(16.0 + 200.0 + 500.0 + 500.0, cost, TOLERANCE, "Cost of the true positive " + pat.getIdentifier());
                }
                else {
                    assertEquals(16.0, cost, TOLERANCE, "Cost of the false negative " + pat.getIdentifier());
                }
            }
            else {
                healthy++;
                assertFalse(pat.isDiagnosed(), "A healthy patient is never diagnosed");
                if (Math.abs(cost - 16.0) > TOLERANCE) {
                    falsePositives++;
                    // Test, confirmation and own diagnosis cost of the screened disease (not that of HEALTHY)
                    assertEquals(16.0 + 200.0 + 500.0, cost, TOLERANCE, "Cost of the false positive " + pat.getIdentifier());
                }
            }
        }
        for (Patient pat : run.comparatorPatients()) {
            assertFalse(pat.isDiagnosed(), "Without screening, the disease is never diagnosed");
            assertEquals(7.0, cost(run, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " without screening");
        }
        final double prevalence = (double) diseased / run.assessedPatients().length;
        final double sensitivity = (double) truePositives / diseased;
        final double falsePositiveRate = (double) falsePositives / healthy;
        assertAll("Results of the test",
            () -> assertEquals(0.4, prevalence, PROPORTION_TOLERANCE, "Prevalence"),
            () -> assertEquals(0.8, sensitivity, PROPORTION_TOLERANCE, "Sensitivity"),
            () -> assertEquals(0.1, falsePositiveRate, PROPORTION_TOLERANCE, "1 - specificity"));
    }

    @Test
    @DisplayName("D59. False negatives are diagnosed at time 0 with the own diagnosis strategy of the disease, as the patients without screening")
    public void diagnosisAtStart() {
        int truePositives = 0;
        for (Patient pat : d59.assessedPatients()) {
            assertTrue(pat.isDiagnosed(), "Every patient is diagnosed at time 0");
            final double cost = cost(d59, pat);
            // Test (10) and confirmation (200), or own diagnosis of the disease (50); follow-up (30 + 100 x 5)
            if (Math.abs(cost - (10.0 + 200.0 + 530.0)) < TOLERANCE) {
                truePositives++;
            }
            else {
                assertEquals(10.0 + 50.0 + 530.0, cost, TOLERANCE, "Cost of the false negative " + pat.getIdentifier());
            }
        }
        for (Patient pat : d59.comparatorPatients()) {
            assertTrue(pat.isDiagnosed(), "Without screening, every patient is diagnosed at time 0");
            assertEquals(50.0 + 530.0, cost(d59, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " without screening");
        }
        assertEquals(0.7, (double) truePositives / d59.assessedPatients().length, PROPORTION_TOLERANCE, "Sensitivity");
    }

    @Test
    @DisplayName("D60. The onset of a manifestation diagnoses the disease with the sensitivity of its diagnosis strategy, and the strategies of a development apply from the diagnosis")
    public void clinicalDiagnosis() {
        // Diagnosed: follow-up (100 x 5) and treatment of DevA (15 + 20 x 5)
        final double fromDiagnosis = 500.0 + 15.0 + 100.0;
        int diagnosed = 0;
        for (Patient pat : d60.comparatorPatients()) {
            if (pat.isDiagnosed()) {
                diagnosed++;
                assertEquals(40.0 + fromDiagnosis, cost(d60, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " diagnosed without screening");
            }
            else {
                assertEquals(0.0, cost(d60, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " not diagnosed without screening");
            }
        }
        int truePositives = 0;
        for (Patient pat : d60.assessedPatients()) {
            final double cost = cost(d60, pat);
            final boolean diagnosedWithoutScreening = d60.comparatorPatients()[pat.getIdentifier()].isDiagnosed();
            if (Math.abs(cost - (10.0 + fromDiagnosis)) < TOLERANCE) {
                truePositives++;
            }
            else if (diagnosedWithoutScreening) {
                // The same random number of the clinical diagnosis in both arms
                assertEquals(10.0 + 40.0 + fromDiagnosis, cost, TOLERANCE, "Cost of the false negative " + pat.getIdentifier() + " diagnosed clinically");
            }
            else {
                assertEquals(10.0, cost, TOLERANCE, "Cost of the false negative " + pat.getIdentifier() + " not diagnosed");
            }
        }
        final double probability = (double) diagnosed / d60.comparatorPatients().length;
        final double sensitivity = (double) truePositives / d60.assessedPatients().length;
        assertAll("Diagnoses",
            () -> assertEquals(0.6, probability, PROPORTION_TOLERANCE, "Probability of the clinical diagnosis"),
            () -> assertEquals(0.5, sensitivity, PROPORTION_TOLERANCE, "Sensitivity of the screening"));
    }

    @Test
    @DisplayName("D61. The instant death caused by the screening intervention only reaches its true positives")
    public void effectsOnlyOnTruePositives() {
        int diseased = 0;
        int dead = 0;
        for (Patient pat : d61.assessedPatients()) {
            final double years = DESTestSupport.yearsLived(d61.model(), pat);
            if (!isDiseased(d61, pat) || !pat.isDiagnosed()) {
                assertEquals(5.0, years, TOLERANCE, "Only the true positives may die: patient " + pat.getIdentifier());
            }
            if (isDiseased(d61, pat)) {
                diseased++;
                if (years < TOLERANCE) {
                    dead++;
                }
            }
        }
        for (Patient pat : d61.comparatorPatients()) {
            assertEquals(5.0, DESTestSupport.yearsLived(d61.model(), pat), TOLERANCE, "Nobody dies without screening");
        }
        // Sensitivity 0.6 x probability of death 0.5
        assertEquals(0.3, (double) dead / diseased, PROPORTION_TOLERANCE, "Proportion of diseased patients that die at time 0");
    }

    @Test
    @DisplayName("D62. The course of a strategy with outcomes of the latent disease is accepted, and starts at the diagnosis")
    public void acceptsCourseOfLatentStrategies() {
        for (Patient pat : d62.assessedPatients()) {
            assertTrue(pat.isDiagnosed(), "The screening test (sensitivity 1) diagnoses the patient " + pat.getIdentifier());
        }
        for (Patient pat : d62.comparatorPatients()) {
            assertFalse(pat.isDiagnosed(), "Without screening, the disease is never diagnosed");
        }
    }

    @Test
    @DisplayName("D66. The courses of the strategies of the latent disease and development start at the diagnosis, also when it happens after the start")
    public void startsCoursesAtTheDiagnosis() {
        final DiseaseProgression manC = d66.model().getDiseaseProgression("TD_D66_ManC");
        // Follow-up (100 + 2 x 10 per year, 7 once) and treatment of DevA (20 + 4 x 5 per year, 15 once), from the diagnosis
        final double annual = 100.0 + 20.0 + 20.0 + 20.0;
        final double once = 15.0 + 7.0;
        // The own cost of DevA, at its onset (time 0), even before the diagnosis
        final double devA = 3.0;
        int diagnosed = 0;
        int diagnosedLater = 0;
        for (Patient pat : d66.comparatorPatients()) {
            if (pat.isDiagnosed()) {
                diagnosed++;
                final double t = DESTestSupport.toYears(d66.model(), pat, pat.getTimeToDiseaseProgression(manC));
                if (t > 0.0) {
                    diagnosedLater++;
                }
                assertEquals(devA + 40.0 + once + annual * (5.0 - t), cost(d66, pat), COURSE_TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " diagnosed at " + t + " without screening");
            }
            else {
                assertEquals(devA, cost(d66, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " not diagnosed without screening");
            }
        }
        int truePositives = 0;
        for (Patient pat : d66.assessedPatients()) {
            final Patient withoutScreening = d66.comparatorPatients()[pat.getIdentifier()];
            if (DetectionTestResult.TP.equals(DESDetection.getTestResult(pat))) {
                truePositives++;
                assertEquals(devA + 10.0 + once + annual * 5.0, cost(d66, pat), COURSE_TOLERANCE, "Cost of the true positive " + pat.getIdentifier());
            }
            else if (withoutScreening.isDiagnosed()) {
                final double t = DESTestSupport.toYears(d66.model(), pat, pat.getTimeToDiseaseProgression(manC));
                assertEquals(devA + 10.0 + 40.0 + once + annual * (5.0 - t), cost(d66, pat), COURSE_TOLERANCE, "Cost of the false negative " + pat.getIdentifier() + " diagnosed at " + t);
            }
            else {
                assertEquals(devA + 10.0, cost(d66, pat), TOLERANCE, "Cost of the false negative " + pat.getIdentifier() + " not diagnosed");
            }
        }
        final int later = diagnosedLater;
        final double probability = (double) diagnosed / d66.comparatorPatients().length;
        final double sensitivity = (double) truePositives / d66.assessedPatients().length;
        assertAll("Diagnoses",
            () -> assertTrue(later > 0, "Some patients are diagnosed after the start"),
            // Probability of ManC within 5 years (1 - 0.7^5) x probability of the clinical diagnosis (0.6)
            () -> assertEquals((1.0 - Math.pow(0.7, 5.0)) * 0.6, probability, PROPORTION_TOLERANCE, "Probability of the clinical diagnosis"),
            () -> assertEquals(0.5, sensitivity, PROPORTION_TOLERANCE, "Sensitivity of the screening"));
    }

    @Test
    @DisplayName("D68. The effect of the strategy of a latent development applies from the diagnosis: it prevents what has not happened yet")
    public void appliesEffectOfLatentStrategyFromTheDiagnosis() {
        final DiseaseProgression manC = d68.model().getDiseaseProgression("TD_D68_ManC");
        final DiseaseProgression manP = d68.model().getDiseaseProgression("TD_D68_ManP");
        int undiagnosed = 0;
        int undiagnosedWithManP = 0;
        int cancelled = 0;
        for (Patient pat : d68.comparatorPatients()) {
            final long onsetP = pat.getTimeToDiseaseProgression(manP);
            if (pat.isDiagnosed()) {
                final long diagnosis = pat.getTimeToDiseaseProgression(manC);
                // ManP may appear at the same moment as the diagnosis, in the time unit of the simulation
                assertTrue(onsetP <= diagnosis || onsetP == Long.MAX_VALUE, "ManP appears after the diagnosis of the patient " + pat.getIdentifier() + ": " + onsetP + " > " + diagnosis);
                final Patient screened = d68.assessedPatients()[pat.getIdentifier()];
                if (onsetP == Long.MAX_VALUE && DetectionTestResult.FN.equals(DESDetection.getTestResult(screened)) && screened.getTimeToDiseaseProgression(manP) == Long.MAX_VALUE) {
                    cancelled++;
                }
            }
            else {
                undiagnosed++;
                if (onsetP != Long.MAX_VALUE) {
                    undiagnosedWithManP++;
                }
            }
        }
        for (Patient pat : d68.assessedPatients()) {
            if (DetectionTestResult.TP.equals(DESDetection.getTestResult(pat))) {
                assertEquals(Long.MAX_VALUE, pat.getTimeToDiseaseProgression(manP), "ManP of the true positive " + pat.getIdentifier() + ", diagnosed at time 0");
            }
            else {
                // The false negatives have the same history as without screening
                assertEquals(d68.comparatorPatients()[pat.getIdentifier()].getTimeToDiseaseProgression(manP), pat.getTimeToDiseaseProgression(manP),
                    "ManP of the false negative " + pat.getIdentifier());
            }
        }
        final double proportion = (double) undiagnosedWithManP / undiagnosed;
        final int diagnosedWithoutManP = cancelled;
        assertAll("ManP",
            // Probability of ManP within 5 years without the treatment: 1 - 0.6^5
            () -> assertEquals(1.0 - Math.pow(0.6, 5.0), proportion, PROPORTION_TOLERANCE, "Proportion of the undiagnosed patients with ManP"),
            () -> assertTrue(diagnosedWithoutManP > 0, "Some diagnosed patients never present ManP"));
    }

    @Test
    @DisplayName("D71. The diagnosis at time 0 recomputes the risks, so the effect of the strategy of the disease prevents ManQ in the true positives")
    public void recomputesRisksAtTheDiagnosis() {
        final DiseaseProgression manQ = d71.model().getDiseaseProgression("TD_D71_ManQ");
        int undiagnosed = 0;
        int undiagnosedWithManQ = 0;
        for (Patient pat : d71.assessedPatients()) {
            if (!isDiseased(d71, pat)) {
                continue;
            }
            if (pat.isDiagnosed()) {
                assertEquals(Long.MAX_VALUE, pat.getTimeToDiseaseProgression(manQ), "ManQ of the true positive " + pat.getIdentifier());
            }
            else {
                undiagnosed++;
                if (pat.getTimeToDiseaseProgression(manQ) != Long.MAX_VALUE) {
                    undiagnosedWithManQ++;
                }
            }
        }
        // Probability of ManQ within 5 years without the follow-up: 1 - 0.6^5
        assertEquals(1.0 - Math.pow(0.6, 5.0), (double) undiagnosedWithManQ / undiagnosed, 0.1, "Proportion of the false negatives with ManQ");
    }

    @Test
    @DisplayName("D69. The effects of strategies with outcomes are not supported yet")
    public void rejectsEffectsOfStrategiesWithOutcomes() throws Exception {
        DESTestSupport.assertRejected("D69", UnsupportedOSDiFeatureException.class, "has outcomes and the effects");
    }

    @Test
    @DisplayName("D72. A chain of detection strategies: the positives of the screening are retested, and the positive retests, with their payoffs and effects, are confirmed")
    public void followsChainOfDetectionStrategies() {
        int diseased = 0;
        int truePositives = 0;
        int healthy = 0;
        int retested = 0;
        int falsePositives = 0;
        for (Patient pat : d72.assessedPatients()) {
            final double cost = cost(d72, pat);
            final double qalys = d72.qalys()[pat.getIntervention().ordinal()][pat.getIdentifier()];
            final DetectionTestResult result = DESDetection.getTestResult(pat);
            if (isDiseased(d72, pat)) {
                diseased++;
                assertEquals(pat.isDiagnosed(), DetectionTestResult.TP.equals(result), "Only the true positives are diagnosed by the screening");
            }
            else {
                healthy++;
                assertFalse(pat.isDiagnosed(), "A healthy patient is never diagnosed");
            }
            if (DetectionTestResult.TP.equals(result)) {
                truePositives++;
                // Test (16), retest (40), positive retest (30), Confirm2 (300), own diagnosis cost (500) and follow-up halved by the outcome (50 x 5)
                assertEquals(16.0 + 40.0 + 30.0 + 300.0 + 500.0 + 250.0, cost, TOLERANCE, "Cost of the true positive " + pat.getIdentifier());
                assertEquals(0.85 * 5 - 0.1, qalys, TOLERANCE, "QALYs of the true positive " + pat.getIdentifier());
            }
            else if (DetectionTestResult.FP.equals(result)) {
                falsePositives++;
                assertEquals(16.0 + 40.0 + 30.0 + 300.0 + 500.0, cost, TOLERANCE, "Cost of the false positive " + pat.getIdentifier());
                assertEquals(0.85 * 5 - 0.1, qalys, TOLERANCE, "QALYs of the false positive " + pat.getIdentifier());
            }
            else if (Math.abs(cost - 16.0) > TOLERANCE) {
                // A negative retest ends the detection
                retested++;
                assertEquals(16.0 + 40.0, cost, TOLERANCE, "Cost of the negative retest " + pat.getIdentifier());
                assertEquals(0.85 * 5, qalys, TOLERANCE, "QALYs of the negative retest " + pat.getIdentifier());
            }
        }
        final double truePositiveRate = (double) truePositives / diseased;
        final double falsePositiveRate = (double) falsePositives / healthy;
        final double negativeRetests = (double) retested / d72.assessedPatients().length;
        assertAll("Results of the chain",
            () -> assertEquals(0.8 * 0.75, truePositiveRate, PROPORTION_TOLERANCE, "Positive test and retest if diseased"),
            () -> assertEquals(0.1 * 0.2, falsePositiveRate, PROPORTION_TOLERANCE, "Positive test and retest if not diseased"),
            () -> assertEquals(0.4 * 0.8 * 0.25 + 0.6 * 0.1 * 0.8, negativeRetests, PROPORTION_TOLERANCE, "Positive test and negative retest"));
        for (Patient pat : d72.comparatorPatients()) {
            assertEquals(7.0, cost(d72, pat), TOLERANCE, "Cost of the patient " + pat.getIdentifier() + " without screening");
        }
    }

    @Test
    @DisplayName("D73. Cycles in the chain of detection strategies are not supported")
    public void rejectsCyclesInTheChainOfDetectionStrategies() throws Exception {
        DESTestSupport.assertRejected("D73", UnsupportedOSDiFeatureException.class, "goes back to the strategy TD_D73_Screen");
    }

    @Test
    @DisplayName("D13. Two screening strategies in the same arm are not supported")
    public void rejectsTwoScreeningStrategiesInAnArm() throws Exception {
        DESTestSupport.assertRejected("D13", UnsupportedOSDiFeatureException.class, "has 2 screening strategies");
    }
}

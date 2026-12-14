package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Checks the courses of the strategies in the discrete event simulation (P-21; ontology OSDi_test_des.ttl): the outcomes of the strategies, the
 * strategies that follow them, the rules of alternative strategies, the strategies that fail if a health condition appears, the resolution of the
 * health conditions and the deferred one-time payoffs. Both arms of every case are equal, so each patient must have the same costs and QALYs in both
 * (common random numbers). The cost and QALYs of each patient are checked against the formula of what happened to it, and the proportion of each
 * outcome against its probability. Every case has a population of 20 years old (base utility 0.85), no discount and a time horizon of 5 years.
 * <ul>
 * <li>D35: TreatA (100 once, 200 and a disutility of 0.1 per year) succeeds with a probability of 0.6 at 1 year; the success costs 50, halves the
 * one-time cost of TreatA, which is valued when the course settles, and is followed by MaintB (30 per year); the failure keeps TreatA.</li>
 * <li>D36: a rule of alternative strategies with a null option: StratX (100 per year, 0.3), StratY (300 per year, 0.5) or none.</li>
 * <li>D37: TreatF (100 per year) fails with a probability of 0.3 at its start (failsIf), followed by Rescue (1000 once).</li>
 * <li>D38: TreatH (100 per year) fails when ManX (annual probability 0.2) appears, followed by Rescue (500 once, 50 per year).</li>
 * <li>D39: TreatD (10 per year) resolves the development DevA (1000 per year) at 1 year; its sub-development SubA (100 per year) leaves the state
 * with it, but SubShared (5 per year), also a sub-development of DevB, stays.</li>
 * <li>D40: TreatQ resolves the chronic manifestation ManQ (annual probability 0.4, 100 per year) at 0.2 years; ManQ may appear again.</li>
 * <li>D41: TreatC cures the disease (1000 per year) at 1 year: the patient becomes healthy, and ManX (annual probability 0.3, 100 per year)
 * leaves the state and does not appear again.</li>
 * <li>D42: every patient has an episode of the acute manifestation AcuteA (1000 and a loss of 0.1 once), treated with Drug (10 once), whose relief
 * (probability 0.4) cancels the cost of the episode, valued when the course settles.</li>
 * <li>D56: with a life expectancy of 4 years, the outcome Worse of TreatB (probability 0.5, at 1 year) doubles the mortality rate.</li>
 * <li>D57: with a life expectancy of 4 years, the single outcome of TreatC (10 per year) at 1 year (20 once) kills with a probability of 0.3.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Courses of the strategies in the discrete event simulation (P-21)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESStrategyOutcomes {
    private static final double TOLERANCE = 1e-6;
    /** The tolerance of a proportion of 5000 patients (more than 4 standard deviations for any proportion) */
    private static final double PROPORTION_TOLERANCE = 0.03;

    private Run d35;
    private Run d36;
    private Run d37;
    private Run d38;
    private Run d39;
    private Run d40;
    private Run d41;
    private Run d42;
    private Run d56;
    private Run d57;

    @BeforeAll
    public void setUp() throws Exception {
        d35 = DESTestSupport.run("D35");
        d36 = DESTestSupport.run("D36");
        d37 = DESTestSupport.run("D37");
        d38 = DESTestSupport.run("D38");
        d39 = DESTestSupport.run("D39");
        d40 = DESTestSupport.run("D40");
        d41 = DESTestSupport.run("D41");
        d42 = DESTestSupport.run("D42");
        d56 = DESTestSupport.run("D56");
        d57 = DESTestSupport.run("D57");
    }

    private static double cost(Run run, Patient pat) {
        return run.costs()[pat.getIntervention().ordinal()][pat.getIdentifier()];
    }

    private static double qalys(Run run, Patient pat) {
        return run.qalys()[pat.getIntervention().ordinal()][pat.getIdentifier()];
    }

    private static boolean equal(double expected, double actual) {
        return Math.abs(expected - actual) < TOLERANCE;
    }

    /** Returns the moment of the last onset of a progression, in years, or infinity if it never appeared */
    private static double onset(Run run, Patient pat, DiseaseProgression progression) {
        final long ts = pat.getTimeToDiseaseProgression(progression);
        return (ts == Long.MAX_VALUE) ? Double.POSITIVE_INFINITY : DESTestSupport.toYears(run.model(), pat, ts);
    }

    /** Checks that each patient has the same cost and QALYs in both arms (common random numbers) */
    private static void assertSameInBothArms(Run run) {
        for (Patient pat : run.comparatorPatients()) {
            assertEquals(run.costs()[run.comparator().ordinal()][pat.getIdentifier()], run.costs()[run.assessed().ordinal()][pat.getIdentifier()], TOLERANCE,
                "Cost of patient " + pat.getIdentifier() + " in both arms");
            assertEquals(run.qalys()[run.comparator().ordinal()][pat.getIdentifier()], run.qalys()[run.assessed().ordinal()][pat.getIdentifier()], TOLERANCE,
                "QALYs of patient " + pat.getIdentifier() + " in both arms");
        }
    }

    /** Returns the proportion of the patients of the comparator arm that meet a condition */
    private static double proportion(Run run, Predicate<Patient> condition) {
        int count = 0;
        for (Patient pat : run.comparatorPatients()) {
            if (condition.test(pat)) {
                count++;
            }
        }
        return count / (double) run.comparatorPatients().length;
    }

    @Test
    @DisplayName("D35. An outcome at its evaluation time stops the annual payoffs of the strategy, starts the next one and changes the deferred one-time payoffs")
    public void outcomesWithNextStrategyAndEffect() {
        assertSameInBothArms(d35);
        int successes = 0;
        int evaluated = 0;
        for (Patient pat : d35.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d35.model(), pat);
            final double cost = cost(d35, pat);
            final double qalys = qalys(d35, pat);
            // The success: TreatA once (halved by the success) and for 1 year, the success, and MaintB from 1 year
            final boolean success = years >= 1.0 && equal(100 * 0.5 + 200 + 50 + 30 * (years - 1.0), cost);
            if (success) {
                assertEquals(0.85 * years - 0.1, qalys, TOLERANCE, "QALYs of patient " + pat.getIdentifier() + " after the success");
            }
            else {
                // The failure, or the death before the evaluation: TreatA once and while the patient lives
                assertEquals(100 + 200 * years, cost, TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + years + " years) after the failure");
                assertEquals(0.85 * years - 0.1 * years, qalys, TOLERANCE, "QALYs of patient " + pat.getIdentifier() + " after the failure");
            }
            if (years >= 1.0) {
                evaluated++;
                successes += success ? 1 : 0;
            }
        }
        assertEquals(0.6, successes / (double) evaluated, PROPORTION_TOLERANCE, "Proportion of successes");
    }

    @Test
    @DisplayName("D36. Each patient receives one of the alternative strategies of a rule, or none with the null option")
    public void alternativeStrategiesWithNullOption() {
        assertSameInBothArms(d36);
        for (Patient pat : d36.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d36.model(), pat);
            final double cost = cost(d36, pat);
            assertTrue(equal(100 * years, cost) || equal(300 * years, cost) || equal(0.0, cost), "Cost of patient " + pat.getIdentifier() + ": " + cost);
        }
        assertEquals(0.3, proportion(d36, pat -> equal(100 * DESTestSupport.yearsLived(d36.model(), pat), cost(d36, pat))), PROPORTION_TOLERANCE, "Proportion of StratX");
        assertEquals(0.5, proportion(d36, pat -> equal(300 * DESTestSupport.yearsLived(d36.model(), pat), cost(d36, pat))), PROPORTION_TOLERANCE, "Proportion of StratY");
        assertEquals(0.2, proportion(d36, pat -> equal(0.0, cost(d36, pat))), PROPORTION_TOLERANCE, "Proportion of the null option");
    }

    @Test
    @DisplayName("D37. A strategy that fails with a probability and has no evaluation time fails at its start, and the next strategy starts then")
    public void failsIfWithProbability() {
        assertSameInBothArms(d37);
        assertTrue(d37.containsWarning("does not define an evaluation time"), "A warning must report the outcomes without evaluation time");
        for (Patient pat : d37.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d37.model(), pat);
            final double cost = cost(d37, pat);
            assertTrue(equal(1000.0, cost) || equal(100 * years, cost), "Cost of patient " + pat.getIdentifier() + ": " + cost);
        }
        assertEquals(0.3, proportion(d37, pat -> equal(1000.0, cost(d37, pat))), PROPORTION_TOLERANCE, "Proportion of failures");
    }

    @Test
    @DisplayName("D38. A strategy that fails if a health condition appears fails when it appears")
    public void failsIfHealthConditionAppears() {
        assertSameInBothArms(d38);
        final DiseaseProgression manX = d38.model().getDiseaseProgression("TD_D38_ManX");
        int failures = 0;
        for (Patient pat : d38.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d38.model(), pat);
            final double t = onset(d38, pat, manX);
            final double expected;
            if (t < years) {
                expected = 100 * t + 500 + 50 * (years - t);
                failures++;
            }
            else {
                expected = 100 * years;
            }
            assertEquals(expected, cost(d38, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (ManX at " + t + ", " + years + " years)");
        }
        assertTrue(failures > 0, "Some patients must present ManX");
    }

    @Test
    @DisplayName("D39. Resolving a development removes it and whatever has it as its only context, and the development does not appear again")
    public void resolutionOfDevelopmentWithContext() {
        assertSameInBothArms(d39);
        final DiseaseProgression devA = d39.model().getDiseaseProgression("TD_D39_DevA");
        final DiseaseProgression subA = d39.model().getDiseaseProgression("TD_D39_SubA");
        final DiseaseProgression subShared = d39.model().getDiseaseProgression("TD_D39_SubShared");
        for (Patient pat : d39.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d39.model(), pat);
            assertEquals((1000 + 100 + 10) * Math.min(years, 1.0) + 5 * years, cost(d39, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + years + " years)");
            assertEquals(1, pat.getNDiseaseProgressions(devA), "DevA appears once in patient " + pat.getIdentifier());
            if (!pat.isDead()) {
                assertTrue(!pat.getState().contains(devA) && !pat.getState().contains(subA) && pat.getState().contains(subShared),
                    "DevA and SubA leave the state of patient " + pat.getIdentifier() + ", but SubShared stays: " + pat.getState());
            }
        }
    }

    @Test
    @DisplayName("D40. A resolved chronic manifestation leaves the state and may appear again")
    public void resolutionOfChronicManifestationThatAppearsAgain() {
        assertSameInBothArms(d40);
        final DiseaseProgression manQ = d40.model().getDiseaseProgression("TD_D40_ManQ");
        int severalEpisodes = 0;
        for (Patient pat : d40.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d40.model(), pat);
            final int episodes = pat.getNDiseaseProgressions(manQ);
            // Each episode lasts 0.2 years, except the last one, which the death or the time horizon may cut
            final double expected = (episodes == 0) ? 0.0 : 100 * (0.2 * (episodes - 1) + Math.min(0.2, years - onset(d40, pat, manQ)));
            assertEquals(expected, cost(d40, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + episodes + " episodes)");
            if (episodes > 1) {
                severalEpisodes++;
            }
        }
        assertTrue(severalEpisodes > 0, "ManQ must appear again in some patients");
    }

    @Test
    @DisplayName("D41. Resolving the disease cures the patient, who becomes healthy")
    public void cureOfTheDisease() {
        assertSameInBothArms(d41);
        final DiseaseProgression manX = d41.model().getDiseaseProgression("TD_D41_ManX");
        for (Patient pat : d41.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d41.model(), pat);
            final double cured = Math.min(years, 1.0);
            final double t = onset(d41, pat, manX);
            // ManX may appear at the moment of the cure, before it
            assertTrue(Double.isInfinite(t) || t <= 1.0, "ManX must not appear after the cure in patient " + pat.getIdentifier() + " (" + t + ")");
            final double expected = 1000 * cured + ((t < cured) ? 100 * (cured - t) : 0.0);
            assertEquals(expected, cost(d41, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (ManX at " + t + ", " + years + " years)");
            if (!pat.isDead() && years > 1.0) {
                assertEquals(d41.model().HEALTHY, pat.getDisease(), "Patient " + pat.getIdentifier() + " must be healthy after the cure");
                assertTrue(pat.getState().isEmpty(), "Patient " + pat.getIdentifier() + " must have no progressions after the cure: " + pat.getState());
            }
        }
    }

    @Test
    @DisplayName("D42. The one-time payoffs of an acute manifestation are valued with the effects of the outcomes of its course")
    public void deferredPayoffsOfAcuteManifestation() {
        assertSameInBothArms(d42);
        final DiseaseProgression acuteA = d42.model().getDiseaseProgression("TD_D42_AcuteA");
        for (Patient pat : d42.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d42.model(), pat);
            assertEquals(1, pat.getNDiseaseProgressions(acuteA), "Episodes of AcuteA of patient " + pat.getIdentifier());
            final double cost = cost(d42, pat);
            assertTrue(equal(10.0, cost) || equal(1010.0, cost), "Cost of patient " + pat.getIdentifier() + ": " + cost);
            assertEquals(0.85 * years - 0.1, qalys(d42, pat), TOLERANCE, "QALYs of patient " + pat.getIdentifier());
        }
        assertEquals(0.4, proportion(d42, pat -> equal(10.0, cost(d42, pat))), PROPORTION_TOLERANCE, "Proportion of reliefs");
    }

    @Test
    @DisplayName("D56. An effect of an outcome on mortality brings the death forward when the outcome happens")
    public void mortalityEffectOfOutcome() {
        assertSameInBothArms(d56);
        assertTrue(d56.containsWarning("on mortality applies while"), "A warning must report that the death is not delayed (P-23)");
        for (Patient pat : d56.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d56.model(), pat);
            assertTrue(Math.abs(years - 2.5) < 0.01 || Math.abs(years - 4.0) < 0.01, "Death of patient " + pat.getIdentifier() + " at " + years + " years");
        }
        assertEquals(0.5, proportion(d56, pat -> DESTestSupport.yearsLived(d56.model(), pat) < 3.0), PROPORTION_TOLERANCE, "Proportion of patients who get worse");
    }

    @Test
    @DisplayName("D57. An outcome with an instant death effect may kill the patient when it happens")
    public void instantDeathOfOutcome() {
        assertSameInBothArms(d57);
        for (Patient pat : d57.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d57.model(), pat);
            assertTrue(Math.abs(years - 1.0) < 0.01 || Math.abs(years - 4.0) < 0.01, "Death of patient " + pat.getIdentifier() + " at " + years + " years");
            assertEquals(10 * years + 20, cost(d57, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " (" + years + " years)");
        }
        assertEquals(0.3, proportion(d57, pat -> DESTestSupport.yearsLived(d57.model(), pat) < 2.0), PROPORTION_TOLERANCE, "Proportion of deaths at the outcome");
    }
}

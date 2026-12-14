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
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the adverse events of the strategies in the discrete event simulation (P-21; ontology OSDi_test_des.ttl). Each application of a strategy
 * draws its adverse events independently when it starts. An adverse event applies its one-time payoffs once; its effects on parameters last what the
 * element it is an occurrence of specifies; it may kill at once, make its strategy fail and start its own treatments. Both arms of every case are
 * equal, so each patient must have the same costs and QALYs in both (common random numbers). Every case has a population of 20 years old (base
 * utility 0.85), no discount and a time horizon of 5 years.
 * <ul>
 * <li>D43: TreatA (50 per year), without outcomes, causes AE1 (probability 0.3, 200 and a loss of 0.05 once; its annual cost of 10 is ignored).</li>
 * <li>D44: ManE (always present, lasts 1 year) is treated with TreatE, whose adverse event (probability 0.5), without isOccurrenceOf, triples the
 * annual cost of the disease (100) until ManE ends.</li>
 * <li>D45: as D44, but the adverse event is an occurrence of a chronic manifestation without duration, so its effect lasts for life.</li>
 * <li>D46: as D44, but the adverse event is an occurrence of a chronic manifestation that lasts 2 years, so its effect lasts 2 years.</li>
 * <li>D47: TreatA (10 per year, a single outcome at 1 year that costs 30 and keeps it) causes AEd (probability 0.4, 100 once), which kills with a probability of
 * 0.5.</li>
 * <li>D48: TreatF (100 per year) fails if its adverse event AEf (probability 0.3, 50 once) happens; AEf is treated with Antidote (20 once), and
 * TreatF is followed on failure by Rescue (1000 once).</li>
 * <li>D49: with a life expectancy of 4 years, TreatA causes AEm (probability 0.3), an occurrence of a chronic manifestation without duration,
 * which reduces the life expectancy by 1 year.</li>
 * <li>D50: a time to event as the risk of an adverse event is not supported.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Adverse events of the strategies in the discrete event simulation (P-21)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESAdverseEvents {
    private static final double TOLERANCE = 1e-6;
    /** The tolerance of a proportion of 5000 patients (more than 4 standard deviations for any proportion) */
    private static final double PROPORTION_TOLERANCE = 0.03;

    private Run d43;
    private Run d44;
    private Run d45;
    private Run d46;
    private Run d47;
    private Run d48;
    private Run d49;

    @BeforeAll
    public void setUp() throws Exception {
        d43 = DESTestSupport.run("D43");
        d44 = DESTestSupport.run("D44");
        d45 = DESTestSupport.run("D45");
        d46 = DESTestSupport.run("D46");
        d47 = DESTestSupport.run("D47");
        d48 = DESTestSupport.run("D48");
        d49 = DESTestSupport.run("D49");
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
    @DisplayName("D43. An adverse event of a strategy without outcomes applies its one-time payoffs once, and its annual payoffs are ignored")
    public void oneTimePayoffsOfAdverseEvent() {
        assertSameInBothArms(d43);
        assertTrue(d43.containsWarning("defines annual costs or utilities"), "A warning must report the annual payoffs of the adverse event");
        for (Patient pat : d43.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d43.model(), pat);
            final boolean adverseEvent = equal(50 * years + 200, cost(d43, pat));
            if (!adverseEvent) {
                assertEquals(50 * years, cost(d43, pat), TOLERANCE, "Cost of patient " + pat.getIdentifier() + " without AE1");
            }
            assertEquals(0.85 * years - (adverseEvent ? 0.05 : 0.0), qalys(d43, pat), TOLERANCE, "QALYs of patient " + pat.getIdentifier());
        }
        assertEquals(0.3, proportion(d43, pat -> equal(50 * DESTestSupport.yearsLived(d43.model(), pat) + 200, cost(d43, pat))), PROPORTION_TOLERANCE,
            "Proportion of AE1");
    }

    /**
     * Checks a case in which the adverse event, at the start, triples the annual cost of the disease (100) for a time
     * @param run The results of the case
     * @param effectYears The years the effect lasts
     */
    private static void assertEffectDuration(Run run, double effectYears) {
        assertSameInBothArms(run);
        for (Patient pat : run.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(run.model(), pat);
            final double cost = cost(run, pat);
            assertTrue(equal(100 * years, cost) || equal(100 * years + 200 * Math.min(years, effectYears), cost),
                "Cost of patient " + pat.getIdentifier() + " (" + years + " years): " + cost);
        }
        assertEquals(0.5, proportion(run, pat -> !equal(100 * DESTestSupport.yearsLived(run.model(), pat), cost(run, pat))), PROPORTION_TOLERANCE,
            "Proportion of the adverse event");
    }

    @Test
    @DisplayName("D44. The effects of an adverse event without isOccurrenceOf last while the episode of its strategy lasts")
    public void effectsWhileTheEpisodeLasts() {
        assertEffectDuration(d44, 1.0);
    }

    @Test
    @DisplayName("D45. The effects of an adverse event that is an occurrence of a chronic manifestation without duration last for life")
    public void effectsForLife() {
        assertEffectDuration(d45, Double.POSITIVE_INFINITY);
    }

    @Test
    @DisplayName("D46. The effects of an adverse event that is an occurrence of a chronic manifestation with duration last that duration")
    public void effectsForTheDurationOfTheOccurrence() {
        assertEffectDuration(d46, 2.0);
    }

    @Test
    @DisplayName("D47. An adverse event with an instant death effect may kill the patient when it happens, before its outcome")
    public void instantDeath() {
        assertSameInBothArms(d47);
        int deaths = 0;
        for (Patient pat : d47.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d47.model(), pat);
            final double cost = cost(d47, pat);
            if (years == 0.0) {
                deaths++;
                assertEquals(100.0, cost, TOLERANCE, "Cost of patient " + pat.getIdentifier() + ", killed by AEd");
                assertEquals(0.0, qalys(d47, pat), TOLERANCE, "QALYs of patient " + pat.getIdentifier() + ", killed by AEd");
            }
            else {
                // The outcome at 1 year has no next strategy, so TreatA goes on
                final double treatment = 10 * years + ((years >= 1.0) ? 30 : 0);
                assertTrue(equal(treatment, cost) || equal(treatment + 100, cost), "Cost of patient " + pat.getIdentifier() + " (" + years + " years): " + cost);
                assertEquals(0.85 * years, qalys(d47, pat), TOLERANCE, "QALYs of patient " + pat.getIdentifier());
            }
        }
        assertEquals(0.2, deaths / (double) d47.comparatorPatients().length, PROPORTION_TOLERANCE, "Proportion of deaths due to AEd");
        assertEquals(0.2, proportion(d47, pat -> DESTestSupport.yearsLived(d47.model(), pat) > 0.0 && cost(d47, pat) >= 100.0), PROPORTION_TOLERANCE,
            "Proportion of patients that survive AEd");
    }

    @Test
    @DisplayName("D48. A strategy that fails if its adverse event happens fails then, and the treatment of the adverse event starts")
    public void failsIfAdverseEventAndItsTreatment() {
        assertSameInBothArms(d48);
        for (Patient pat : d48.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d48.model(), pat);
            final double cost = cost(d48, pat);
            // AEf, the antidote and the rescue, and TreatF stops at once; or TreatF while the patient lives
            assertTrue(equal(50 + 20 + 1000, cost) || equal(100 * years, cost), "Cost of patient " + pat.getIdentifier() + " (" + years + " years): " + cost);
        }
        assertEquals(0.3, proportion(d48, pat -> equal(1070.0, cost(d48, pat))), PROPORTION_TOLERANCE, "Proportion of failures due to AEf");
    }

    @Test
    @DisplayName("D49. An effect of an adverse event on mortality brings the death forward when the adverse event happens")
    public void mortalityEffect() {
        assertSameInBothArms(d49);
        assertTrue(d49.containsWarning("on mortality applies while"), "A warning must report that the death is not delayed (P-23)");
        int shortened = 0;
        for (Patient pat : d49.comparatorPatients()) {
            final double years = DESTestSupport.yearsLived(d49.model(), pat);
            assertTrue(Math.abs(years - 3.0) < 0.01 || Math.abs(years - 4.0) < 0.01, "Death of patient " + pat.getIdentifier() + " at " + years + " years");
            if (years < 3.5) {
                shortened++;
            }
        }
        assertEquals(0.3, shortened / (double) d49.comparatorPatients().length, PROPORTION_TOLERANCE, "Proportion of patients with AEm");
    }

    @Test
    @DisplayName("D50. A time to event as the risk of an adverse event is not supported")
    public void rejectsTimeToEvent() throws Exception {
        DESTestSupport.assertRejected("D50", UnsupportedOSDiFeatureException.class, "is a time to event");
    }
}

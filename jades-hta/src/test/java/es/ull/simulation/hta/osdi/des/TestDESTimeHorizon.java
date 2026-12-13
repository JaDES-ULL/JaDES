package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the time horizon of the discrete event simulation ([OSDi-S3](docs/adr/osdi-s03-time-horizon.md); ontology OSDi_test_des.ttl). The
 * horizon is used without rounding, so evaluations of acute conditions can use short horizons, such as the 24 hours of Evans et al. (1997).
 * D20 is D09 with a horizon of 24 hours (1/365 years): the disease has a follow-up strategy (50 per year) and a treatment strategy (300 per year,
 * 100 once), and the assessed intervention replaces the treatment by another one (800 per year, 400 once). Every patient (20 years old) is alive at
 * the end of the horizon.
 */
@OSDiTest
@DisplayName("Time horizon of the discrete event simulation (S3)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESTimeHorizon {
    private static final double TOLERANCE = 1e-9;
    private static final double HORIZON = 1.0 / 365.0;

    private Run d20;

    @BeforeAll
    public void setUp() throws Exception {
        d20 = DESTestSupport.run("D20");
    }

    @Test
    @DisplayName("D20. A horizon of 24 hours is not rounded to whole years: every patient is simulated for one day")
    public void fractionalHorizonIsNotRounded() throws Exception {
        assertEquals(HORIZON, DESTestSupport.createExperiment("D20").getYearsHorizon(), 1e-15);
        assertFalse(d20.containsWarning("time horizon"), "No warning about the horizon: " + d20.messages());
        // Every patient lives the whole horizon: base utility 0.85 in the comparator, and 0.85 - 0.1 (annual disutility of the new treatment) with the
        // intervention
        assertAll("QALYs of each patient",
            () -> {
                for (Patient pat : d20.comparatorPatients()) {
                    assertEquals(0.85 * HORIZON, d20.qalys()[d20.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Patient " + pat.getIdentifier() + " without intervention");
                }
            },
            () -> {
                for (Patient pat : d20.assessedPatients()) {
                    assertEquals(0.75 * HORIZON, d20.qalys()[d20.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Patient " + pat.getIdentifier() + " with the intervention");
                }
            });
    }

    @Test
    @DisplayName("D20. The annual payoffs are paid for the fraction of the year within the horizon, and the one-time payoffs once")
    public void annualPayoffsWithinTheHorizon() {
        // Comparator: 100 + (50 + 300) / 365; assessed: 400 + (50 + 800) / 365
        assertAll("Cost of each patient",
            () -> {
                for (Patient pat : d20.comparatorPatients()) {
                    assertEquals(100.0 + 350.0 * HORIZON, d20.costs()[d20.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Patient " + pat.getIdentifier() + " without intervention");
                }
            },
            () -> {
                for (Patient pat : d20.assessedPatients()) {
                    assertEquals(400.0 + 850.0 * HORIZON, d20.costs()[d20.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Patient " + pat.getIdentifier() + " with the intervention");
                }
            });
    }
}

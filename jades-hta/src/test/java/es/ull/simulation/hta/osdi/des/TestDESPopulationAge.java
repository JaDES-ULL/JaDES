package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the initial age of the patients from the age of the population (hasAge) in the discrete event simulation
 * ([OSDi-S8](docs/adr/osdi-s08-age-of-the-population.md); ontology OSDi_test_des.ttl). The cases are D03 without discount, with 50 patients and
 * the age of the population of each nature:
 * <ul>
 * <li>D21: a second-order age (uniform between 20 and 40, expected value 30), with 30 probabilistic runs: the uncertainty on the age of the
 * population, sampled once per simulation, with a warning that recommends a first-order age.</li>
 * <li>D22: a first-order age (the same uniform): the heterogeneity of the age, sampled for each patient.</li>
 * <li>D23: a calculated age (a deterministic base age of 25 plus 5): every patient is 30 years old.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Age of the population in the discrete event simulation (S8)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESPopulationAge {
    private static final double TOLERANCE = 1e-9;
    private static final String SECOND_ORDER_WARNING = "The age TD_D21_PopulationAge of the population TD_D21_Population is a second-order parameter";

    private List<Run> d21;
    private Run d21BaseCase;
    private Run d22;
    private Run d23;

    @BeforeAll
    public void setUp() throws Exception {
        d21 = DESTestSupport.runProbabilistic("D21", 1234L);
        d21BaseCase = DESTestSupport.run("D21");
        d22 = DESTestSupport.run("D22");
        d23 = DESTestSupport.run("D23");
    }

    private static double[] initialAges(Patient[] patients) {
        return Arrays.stream(patients).mapToDouble(Patient::getInitAge).toArray();
    }

    @Test
    @DisplayName("D21. A second-order age is the uncertainty on the age of the population: its expected value in the base case, for every patient")
    public void secondOrderAgeInTheBaseCase() {
        assertTrue(d21BaseCase.containsWarning(SECOND_ORDER_WARNING), "Warning not found: " + d21BaseCase.messages());
        for (double age : initialAges(d21.get(0).comparatorPatients())) {
            assertEquals(30.0, age, TOLERANCE, "Age in the base case");
        }
    }

    @Test
    @DisplayName("D21. A second-order age is sampled once per probabilistic run, and every patient of both arms of the run has that age")
    public void secondOrderAgeInEachRun() {
        final double[] runAges = new double[d21.size()];
        for (int id = 1; id < d21.size(); id++) {
            final Run run = d21.get(id);
            final double age = run.comparatorPatients()[0].getInitAge();
            runAges[id] = age;
            assertTrue(age >= 20.0 && age <= 40.0, "Run " + id + ": the age " + age + " must be between 20 and 40");
            for (double other : initialAges(run.comparatorPatients())) {
                assertEquals(age, other, TOLERANCE, "Run " + id + ": every patient without intervention has the same age");
            }
            for (double other : initialAges(run.assessedPatients())) {
                assertEquals(age, other, TOLERANCE, "Run " + id + ": every patient with the intervention has the same age");
            }
        }
        final long distinct = Arrays.stream(runAges, 1, runAges.length).distinct().count();
        assertEquals(d21.size() - 1, distinct, "Each run draws its own age");
    }

    @Test
    @DisplayName("D22. A first-order age is the heterogeneity of the age: it is sampled for each patient, without warning")
    public void firstOrderAgeIsSampledForEachPatient() {
        assertFalse(d22.containsWarning("is a second-order parameter"), "Unexpected warning: " + d22.messages());
        final double[] ages = initialAges(d22.comparatorPatients());
        assertAll(
            () -> assertTrue(Arrays.stream(ages).allMatch(age -> age >= 20.0 && age <= 40.0), "Every age must be between 20 and 40: " + Arrays.toString(ages)),
            () -> assertEquals(ages.length, Arrays.stream(ages).distinct().count(), "Each patient has their own age: " + Arrays.toString(ages)));
    }

    @Test
    @DisplayName("D23. A calculated age is the value of its expression for every patient (it was 0, limited to the minimum age)")
    public void calculatedAge() {
        assertAll(
            () -> {
                for (double age : initialAges(d23.comparatorPatients())) {
                    assertEquals(30.0, age, TOLERANCE, "Age without intervention");
                }
            },
            () -> {
                for (double age : initialAges(d23.assessedPatients())) {
                    assertEquals(30.0, age, TOLERANCE, "Age with the intervention");
                }
            });
    }
}

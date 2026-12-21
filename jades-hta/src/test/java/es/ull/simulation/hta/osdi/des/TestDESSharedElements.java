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
 * Checks that a discrete event simulation model only reads its own knowledge when it shares elements with other models of the ontology (P-86,
 * ADR-024; ontology OSDi_test_des.ttl). D75 and D76 share the disease, DevA (0.5) and DevC, a sub-development of DevA. Each model has 2000 patients
 * of 20 years old who have the disease at time 0, a remaining life expectancy of 65 years, and a time horizon of 5 years:
 * <ul>
 * <li>D75: a pathway of 0.5 towards DevC, so P(DevC) = 0.25; and a death transition of 0.5 per year: 1 - exp(-2.5) = 0.918 of the patients die.</li>
 * <li>D76: a pathway of 0.9 towards DevC, so P(DevC) = 0.45; without the death transition, nobody dies.</li>
 * </ul>
 * The tolerance of the proportions is about four standard errors.
 */
@OSDiTest
@DisplayName("Models that share elements in the discrete event simulation (P-86)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESSharedElements {
	private static final double PROPORTION_TOLERANCE = 0.045;

	private Run d75;
	private Run d76;

	@BeforeAll
	public void setUp() throws Exception {
		d75 = DESTestSupport.run("D75");
		d76 = DESTestSupport.run("D76");
	}

	private static double proportion(Run run, Predicate<Patient> condition) {
		int count = 0;
		for (Patient pat : run.comparatorPatients()) {
			if (condition.test(pat)) {
				count++;
			}
		}
		return (double) count / run.comparatorPatients().length;
	}

	private static double proportionOfDevC(Run run) {
		final DiseaseProgression devA = run.model().getDiseaseProgression("TD_D75_DevA");
		final DiseaseProgression devC = run.model().getDiseaseProgression("TD_D75_DevC");
		for (Patient pat : run.comparatorPatients()) {
			assertTrue(pat.getNDiseaseProgressions(devC) == 0 || pat.getNDiseaseProgressions(devA) > 0, "Patient " + pat.getIdentifier() + " presents DevC without DevA");
		}
		return proportion(run, pat -> pat.getNDiseaseProgressions(devC) > 0);
	}

	@Test
	@DisplayName("Each model only reads its own pathway towards a shared element")
	public void readsItsOwnPathways() {
		assertEquals(0.25, proportionOfDevC(d75), PROPORTION_TOLERANCE, "Proportion of DevC in D75: 0.5 * 0.5");
		assertEquals(0.45, proportionOfDevC(d76), PROPORTION_TOLERANCE, "Proportion of DevC in D76: 0.5 * 0.9");
	}

	@Test
	@DisplayName("A death transition of the shared disease only applies in the model that includes it")
	public void readsItsOwnDeathTransitions() {
		assertEquals(0.918, proportion(d75, Patient::isDead), 0.025, "Proportion of deaths in D75: 1 - exp(-2.5)");
		assertEquals(0.0, proportion(d76, Patient::isDead), "Proportion of deaths in D76");
	}
}

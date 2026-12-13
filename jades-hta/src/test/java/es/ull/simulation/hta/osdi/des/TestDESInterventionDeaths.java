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
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Checks the instant deaths caused by an intervention in the discrete event simulation (P-19; ontology OSDi_test_des.ttl): they happen when the
 * intervention is applied, at the same moment as its one-time payoffs, and only in its arm. Both cases have 1000 patients of 20 years old who have
 * the disease at time 0, no discount and a time horizon of 5 years:
 * <ul>
 * <li>D27: the interventions target the disease, which costs 100 per year. The assessed intervention costs 10 once and 30 per year, and kills its
 * patients with a probability of 0.2 at time 0.</li>
 * <li>D28: the interventions target ManC, an acute manifestation with 2 episodes per year (the first one at time 0). The assessed intervention
 * costs 10 with each episode, and kills its patients with a probability of 0.1 with each episode.</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Instant deaths caused by an intervention in the discrete event simulation (P-19)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESInterventionDeaths {
	private static final double TOLERANCE = 1e-6;

	private Run d27;
	private Run d28;

	@BeforeAll
	public void setUp() throws Exception {
		d27 = DESTestSupport.run("D27");
		d28 = DESTestSupport.run("D28");
	}

	/**
	 * Returns the years that a patient lived, from the time of its death, which is kept also when a death transition causes it (P-74)
	 */
	private static double yearsLived(Run run, Patient pat) {
		return DESTestSupport.yearsLived(run.model(), pat);
	}

	private static boolean diesAtStart(Run run, Patient pat) {
		return yearsLived(run, pat) < TOLERANCE;
	}

	@Test
	@DisplayName("D27. The patients of the arm of the intervention die at time 0 with the probability of the effect")
	public void killsAtTheStart() {
		for (Patient pat : d27.comparatorPatients()) {
			assertFalse(diesAtStart(d27, pat), "Patient " + pat.getIdentifier() + " without intervention dies at time 0");
		}
		final long deaths = java.util.Arrays.stream(d27.assessedPatients()).filter(pat -> diesAtStart(d27, pat)).count();
		// 1000 patients: the standard deviation of the proportion is about 0.013
		assertEquals(0.2, deaths / 1000.0, 0.05, "Proportion of the patients who die at time 0 with the intervention");
	}

	@Test
	@DisplayName("D27. The patients who die because of the intervention only get its one-time cost")
	public void chargesOnlyTheOneTimeCostToTheDead() {
		assertAll("Cost of each patient",
			() -> {
				for (Patient pat : d27.comparatorPatients()) {
					final double expected = 100.0 * DESTestSupport.yearsLived(d27.model(), pat);
					assertEquals(expected, d27.costs()[d27.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " without intervention");
				}
			},
			() -> {
				for (Patient pat : d27.assessedPatients()) {
					// 10 + (100 + 30) * years lived, which is 0 if the patient dies at time 0
					final double expected = 10.0 + 130.0 * yearsLived(d27, pat);
					assertEquals(expected, d27.costs()[d27.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " with the intervention");
				}
			});
	}

	@Test
	@DisplayName("D27 and D28. The time of a death caused by a death transition is kept by the patient (P-74)")
	public void keepsTheTimeOfDeath() {
		// The patients have a utility of 0.85 and no disutility, so their QALYs give the years they lived
		for (Run run : java.util.List.of(d27, d28)) {
			for (Patient pat : run.assessedPatients()) {
				assertEquals(run.qalys()[run.assessed().ordinal()][pat.getIdentifier()] / 0.85, yearsLived(run, pat), TOLERANCE,
					"Years lived by patient " + pat.getIdentifier() + " with the intervention " + run.assessed().name());
			}
		}
	}

	@Test
	@DisplayName("D27. The instant death of an intervention is not reported as ignored")
	public void doesNotWarnAboutTheInstantDeath() {
		assertFalse(d27.messages().stream().anyMatch(message -> message.contains("does not support instant death effects caused by an intervention")),
			"Unexpected warning: " + d27.messages());
	}

	@Test
	@DisplayName("D28. With an acute target, the patients of the arm of the intervention die with each episode, with the probability of the effect")
	public void killsWithEachEpisode() {
		final DiseaseProgression target = d28.model().getTargetProgression().get();
		for (Patient pat : d28.comparatorPatients()) {
			assertFalse(diesAtStart(d28, pat), "Patient " + pat.getIdentifier() + " without intervention dies at time 0");
		}
		long deathsAtStart = 0;
		long deathsLater = 0;
		for (int i = 0; i < d28.assessedPatients().length; i++) {
			final Patient pat = d28.assessedPatients()[i];
			final double years = yearsLived(d28, pat);
			if (Math.abs(years - yearsLived(d28, d28.comparatorPatients()[i])) > TOLERANCE) {
				// A death caused by the intervention happens with an episode of the target, the last one of the patient
				assertEquals(DESTestSupport.toYears(d28.model(), pat, pat.getTimeToDiseaseProgression(target)), years, TOLERANCE,
					"Patient " + pat.getIdentifier() + " dies without an episode of the target");
				if (diesAtStart(d28, pat)) {
					deathsAtStart++;
				}
				else {
					deathsLater++;
				}
			}
		}
		// 1000 patients: the standard deviation of the proportion is about 0.0095
		assertEquals(0.1, deathsAtStart / 1000.0, 0.04, "Proportion of the patients who die with the first episode");
		assertTrue(deathsLater > deathsAtStart, "The patients also die with the next episodes: " + deathsLater);
	}
}

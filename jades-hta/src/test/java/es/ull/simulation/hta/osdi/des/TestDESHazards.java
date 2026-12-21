package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import es.ull.simulation.hta.DiseaseProgressionSimulation;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.inforeceiver.CostCollector;
import es.ull.simulation.hta.inforeceiver.CostListener;
import es.ull.simulation.hta.interventions.Intervention;
import es.ull.simulation.hta.osdi.LogCapture;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Tests of the scheduling of the progression by cumulative hazard in discrete event simulation models (phase 8.1 of
 * docs/archive/osdi-1.4-transitions-plan.md), compared with analytical solutions. The models are in OSDi_test_des_hazards.ttl: 5000 patients of 20 years
 * old, with a time horizon of 5 years. The mortality between 20 and 25 years old (about 0.15%) is neglected. The expected values of H1 and H3
 * differ clearly from those of the former scheduling ("the risk only gets worse", with a single random number per patient and progression, shared
 * by its pathways): 0.673 and 0.760.
 */
@OSDiTest
public class TestDESHazards {
	private static final String PATH = "/OSDi_test_des_hazards.ttl";

	private static double proportionWith(Patient[] patients, DiseaseProgression progression) {
		int count = 0;
		for (Patient pat : patients) {
			if (pat.getNDiseaseProgressions(progression) > 0) {
				count++;
			}
		}
		return (double) count / patients.length;
	}

	@Test
	@DisplayName("H1. Competing pathways towards the same progression add their hazards: 1 - (0.9 * 0.8)^5")
	public void competingPathwaysAddTheirHazards() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H1");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H1_ManB");
		// Exact rates -ln(0.9) and -ln(0.8): 1 - (0.9 * 0.8)^5 = 0.806508. With the maximum hazard (former scheduling): 1 - 0.8^5 = 0.672320.
		// Tolerance: more than three standard errors for 5000 patients (0.0056)
		assertEquals(0.806508, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
	}

	@Test
	@DisplayName("H2. The episodes of an acute manifestation are a Poisson process with mean 5 ln(2)")
	public void acuteEpisodesArePoisson() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H2");
		final DiseaseProgression manM = run.model().getDiseaseProgression("TD_H2_ManM");
		final Patient[] patients = run.comparatorPatients();
		final int[] counts = new int[3];
		double sum = 0.0;
		for (Patient pat : patients) {
			final int n = pat.getNDiseaseProgressions(manM);
			sum += n;
			if (n < counts.length) {
				counts[n]++;
			}
		}
		// Rate ln(2) during 5 years: Poisson with mean m = 3.465736: P(1) = m e^(-m) = 0.108304; P(2) = m^2 e^(-m) / 2 = 0.187677.
		// The former scheduling also gave a Poisson process, since the key of the random number of an episode includes the number of previous
		// episodes: this case checks that the new scheduling keeps it. Standard error of each proportion: about 0.0055; of the mean: 0.026
		assertEquals(3.465736, sum / patients.length, 0.1, "Mean number of episodes");
		assertEquals(0.108304, (double) counts[1] / patients.length, 0.02, "Proportion of patients with one episode");
		assertEquals(0.187677, (double) counts[2] / patients.length, 0.02, "Proportion of patients with two episodes");
	}

	@Test
	@DisplayName("H3. A hazard that increases when another progression appears: the hazard accumulated before the change counts")
	public void increasingHazard() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H3");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H3_ManB");
		// ManA with rate lA = -ln(0.7); ManB with rate l0 = -ln(0.9), plus l1 = -ln(0.5) once ManA appears. With T = 5:
		// P(no ManB) = e^(-l0 T) * (e^(-lA T) + lA e^(-l1 T) (e^((l1 - lA) T) - 1) / (l1 - lA)), so P(ManB) = 0.815115.
		assertEquals(0.815115, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
	}
	@Test
	@DisplayName("H4. A hazard that decreases when another progression appears (requiresAbsenceOf), which the former scheduling ignored")
	public void decreasingHazard() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H4");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H4_ManB");
		// ManA with lA = -ln(0.7); ManB with l1 = ln(2) without ManA and l2 = -ln(0.9) with ManA. With T = 5:
		// P(no ManB) = e^(-(lA + l1) T) + lA e^(-l2 T) (1 - e^(-(lA + l1 - l2) T)) / (lA + l1 - l2), so P(ManB) = 0.773733
		assertEquals(0.773733, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
	}

	@Test
	@DisplayName("H5. The risk parameter only applies when no pathway applies (C3): the same values as H4")
	public void riskParameterAsOtherwise() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H5");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H5_ManB");
		// As H4: 0.773733. If both applied together once ManA appears (without C3), 0.976013
		assertEquals(0.773733, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
	}

	@Test
	@DisplayName("H6. A pathway that requires an intervention only applies to the patients that receive it")
	public void pathwayThatRequiresAnIntervention() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H6");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H6_ManB");
		assertEquals(0.0, proportionWith(run.comparatorPatients(), manB), 1e-9, "Proportion of patients with ManB without the intervention");
		assertEquals(0.67232, proportionWith(run.assessedPatients(), manB), 0.02, "Proportion of patients with ManB with the intervention: 1 - 0.8^5");
	}

	@Test
	@DisplayName("H7. The interventions that a pathway requires are combined with AND (C1)")
	public void requiredInterventionsAreCombinedWithAnd() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H7");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H7_ManB");
		// No patient receives both interventions. With OR (before phase 8.1), ManB appeared in both arms
		assertEquals(0.0, proportionWith(run.comparatorPatients(), manB), 1e-9, "Proportion of patients with ManB without the intervention");
		assertEquals(0.0, proportionWith(run.assessedPatients(), manB), 1e-9, "Proportion of patients with ManB with the intervention");
	}
	@Test
	@DisplayName("H8. A rate: 1 - e^(-0.2 * 5)")
	public void rate() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H8");
		assertEquals(0.632121, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H8_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}

	@Test
	@DisplayName("H9. A probability over a reference period of 5 years: 0.5 after 5 years")
	public void probabilityWithPeriod() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H9");
		assertEquals(0.5, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H9_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}

	@Test
	@DisplayName("H10. A lifetime probability is a constant hazard in its window, and nothing happens before its onset age")
	public void lifetimeProbabilityInItsWindow() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H10");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H10_ManA");
		// Window from 22 to 30 years old (W = 8): hazard -ln(0.4) / 8; by 25 years old (3 years of the window), 1 - 0.4^(3/8) = 0.290794
		assertEquals(0.290794, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA after 5 years");
		final double unitsPerYear = run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manA) > 0) {
				assertTrue(pat.getTimeToDiseaseProgression(manA) >= Math.round(2.0 * unitsPerYear) - 1, "ManA before 22 years old in patient " + pat.getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("H11. The frequency of an acute manifestation without risk: 2 episodes per year, 10 in 5 years")
	public void frequencyOfAcuteManifestation() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H11");
		final DiseaseProgression manM = run.model().getDiseaseProgression("TD_H11_ManM");
		double sum = 0.0;
		for (Patient pat : run.comparatorPatients()) {
			sum += pat.getNDiseaseProgressions(manM);
		}
		// Standard error of the mean: sqrt(10 / 5000) = 0.045. Before phase 8.2, the frequency was ignored (no episodes)
		assertEquals(10.0, sum / run.comparatorPatients().length, 0.2, "Mean number of episodes");
	}

	@Test
	@DisplayName("H12. Risk modifiers: an odds ratio of 2 on the probability and a relative risk of 0.5 on the rate")
	public void riskModifiers() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H12");
		// p' = 0.3 * 2 / (1 - 0.3 + 0.6) = 0.461538; rate 0.5 * -ln(1 - p') = 0.309520; 1 - e^(-0.309520 * 5) = 0.787242
		assertEquals(0.787242, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H12_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}

	@Test
	@DisplayName("H13. A mean time to event of 10 years: 1 - e^(-5 / 10)")
	public void timeToEvent() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H13");
		assertEquals(0.393469, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H13_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}
	private static void assertNeverBoth(Patient[] patients, DiseaseProgression a, DiseaseProgression b) {
		for (Patient pat : patients) {
			assertTrue(!(pat.getState().contains(a) && pat.getState().contains(b)), "Patient " + pat.getIdentifier() + " ends with " + a.name() + " and " + b.name());
		}
	}

	@Test
	@DisplayName("H14. A pathway with origin ends its origin")
	public void pathwayWithOrigin() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H14");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H14_ManA");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H14_ManB");
		// lA = -ln(0.7), lB = ln(2): P(ManB) = 1 - (e^(-lA T) + lA e^(-lB T) (e^((lB - lA) T) - 1) / (lB - lA)) = 0.686895
		assertEquals(0.686895, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
		assertNeverBoth(run.comparatorPatients(), manA, manB);
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manB) > 0) {
				assertTrue(pat.getNDiseaseProgressions(manA) > 0, "ManB without ManA in patient " + pat.getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("H15. The duration of an element is an exit transition: it may appear again afterwards")
	public void durationIsAnExit() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H15");
		final DiseaseProgression manE = run.model().getDiseaseProgression("TD_H15_ManE");
		double sum = 0.0;
		for (Patient pat : run.comparatorPatients()) {
			sum += pat.getNDiseaseProgressions(manE);
		}
		// Onsets at about 0.01, 2.02 and 4.03 years (rate 100): 3 onsets in 5 years
		assertEquals(3.0, sum / run.comparatorPatients().length, 0.05, "Mean number of onsets of ManE");
	}

	@Test
	@DisplayName("H15. The annual payoffs of an element apply until its exit transition (P-78)")
	public void payoffsUntilTheExit() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H15");
		final DiseaseProgression manE = run.model().getDiseaseProgression("TD_H15_ManE");
		for (Patient pat : run.comparatorPatients()) {
			final double years = DESTestSupport.yearsLived(run.model(), pat);
			final int onsets = pat.getNDiseaseProgressions(manE);
			// Every episode lasts 2 years, except the last one, which the death or the time horizon may cut
			final double withManE = (onsets == 0) ? 0.0
				: 2.0 * (onsets - 1) + Math.min(2.0, years - DESTestSupport.toYears(run.model(), pat, pat.getTimeToDiseaseProgression(manE)));
			assertEquals(1000 * years + 100 * withManE, run.costs()[run.comparator().ordinal()][pat.getIdentifier()], 1e-6,
				"Cost of patient " + pat.getIdentifier() + " (" + onsets + " onsets of ManE, " + years + " years)");
		}
	}

	@Test
	@DisplayName("H16. A sequence of three steps: the time to the last one is an Erlang(3, ln 2), and the patient is in a single step")
	public void sequence() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H16");
		final DiseaseProgression s1 = run.model().getDiseaseProgression("TD_H16_S1");
		final DiseaseProgression s2 = run.model().getDiseaseProgression("TD_H16_S2");
		final DiseaseProgression s3 = run.model().getDiseaseProgression("TD_H16_S3");
		// With l T = 5 ln 2: 1 - e^(-l T) (1 + l T + (l T)^2 / 2) = 0.672769
		assertEquals(0.672769, proportionWith(run.comparatorPatients(), s3), 0.02, "Proportion of patients with S3 after 5 years");
		assertNeverBoth(run.comparatorPatients(), s1, s2);
		assertNeverBoth(run.comparatorPatients(), s2, s3);
		assertNeverBoth(run.comparatorPatients(), s1, s3);
	}

	@Test
	@DisplayName("H17. A symmetric pair of supersedes does not block: each one appears with its own risk, and the latest one replaces the previous one (C7)")
	public void symmetricSupersedes() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H17");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H17_ManA");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H17_ManB");
		// 1 - 0.7^5 = 0.83193 for each one
		assertEquals(0.83193, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA after 5 years");
		assertEquals(0.83193, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
		assertNeverBoth(run.comparatorPatients(), manA, manB);
	}
	@Test
	@DisplayName("H18. An element without risk is always present in its context, from its onset age")
	public void elementWithoutRisk() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H18");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H18_ManA");
		// Every patient alive at 22 years old has ManA from then on (the mortality before is neglected); before phase 8.4, it never occurred
		assertEquals(1.0, proportionWith(run.comparatorPatients(), manA), 0.01, "Proportion of patients with ManA after 5 years");
		final long twoYears = Math.round(2.0 * run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR));
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manA) > 0) {
				assertEquals(twoYears, pat.getTimeToDiseaseProgression(manA), 1, "Onset of ManA of patient " + pat.getIdentifier());
				assertEquals(1, pat.getNDiseaseProgressions(manA), "Onsets of ManA of patient " + pat.getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("H19. The members of an alternative combination rule are chosen when entering its context, with their proportions")
	public void alternatives() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H19");
		final DiseaseProgression stage = run.model().getDiseaseProgression("TD_H19_P");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H19_ManA");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H19_ManB");
		// P(P) = 1 - 0.5^5 = 0.96875: ManA 0.3 * 0.96875 = 0.290625; ManB 0.7 * 0.96875 = 0.678125
		assertEquals(0.290625, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA after 5 years");
		assertEquals(0.678125, proportionWith(run.comparatorPatients(), manB), 0.02, "Proportion of patients with ManB after 5 years");
		for (Patient pat : run.comparatorPatients()) {
			final boolean hasA = pat.getNDiseaseProgressions(manA) > 0;
			final boolean hasB = pat.getNDiseaseProgressions(manB) > 0;
			assertTrue(!(hasA && hasB), "Both members in patient " + pat.getIdentifier());
			if (hasA || hasB) {
				assertEquals(pat.getTimeToDiseaseProgression(stage), pat.getTimeToDiseaseProgression(hasA ? manA : manB), "The member appears with its context in patient " + pat.getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("H20. An initial proportion is a prevalence at the start; the rest may develop the element with its risk")
	public void initialProportion() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H20");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H20_ManA");
		// 1 - 0.8 * 0.7^5 = 0.865544
		assertEquals(0.865544, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA after 5 years");
		int atStart = 0;
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manA) > 0 && pat.getTimeToDiseaseProgression(manA) == 0) {
				atStart++;
			}
		}
		assertTrue((double) atStart / run.comparatorPatients().length >= 0.18, "Proportion of patients with ManA at the start: " + atStart);
	}

	@Test
	@DisplayName("H21. The null progression of an alternative combination rule takes the rest")
	public void nullProgression() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H21");
		// 0.4 * 0.96875 = 0.3875
		assertEquals(0.3875, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H21_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}
	private static double proportionDead(Patient[] patients) {
		int dead = 0;
		for (Patient pat : patients) {
			if (pat.isDead()) {
				dead++;
			}
		}
		return (double) dead / patients.length;
	}

	@Test
	@DisplayName("H22. A pathway triggered by the episodes of an acute manifestation is evaluated in each episode (C5)")
	public void triggeredPathway() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H22");
		// Episodes with rate 2, each one triggers ManB with 0.1: rate 0.2, 1 - e^(-1) = 0.632121. Before phase 8.5, it never happened
		assertEquals(0.632121, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H22_ManB")), 0.02, "Proportion of patients with ManB after 5 years");
	}

	@Test
	@DisplayName("H23. An acute manifestation triggered by the episodes of another one: 0.5 * 2 * 5 = 5 episodes")
	public void triggeredAcuteManifestation() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H23");
		final DiseaseProgression manN = run.model().getDiseaseProgression("TD_H23_ManN");
		double sum = 0.0;
		for (Patient pat : run.comparatorPatients()) {
			sum += pat.getNDiseaseProgressions(manN);
		}
		assertEquals(5.0, sum / run.comparatorPatients().length, 0.15, "Mean number of episodes of ManN");
	}

	@Test
	@DisplayName("H24. A death transition with a rate competes with the background mortality")
	public void deathTransition() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H24");
		// 1 - e^(-0.5) = 0.393469, plus the background mortality (about 0.15%)
		assertEquals(0.395, proportionDead(run.comparatorPatients()), 0.02, "Proportion of dead patients after 5 years");
	}

	@Test
	@DisplayName("H25. An instant death effect is a death transition triggered by the onset of its element (A6)")
	public void instantDeathEffect() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H25");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H25_ManA");
		// 0.5 * (1 - e^(-1)) = 0.316060, plus the background mortality (about 0.15%)
		assertEquals(0.3175, proportionDead(run.comparatorPatients()), 0.02, "Proportion of dead patients after 5 years");
		// Almost every death comes from the onset of ManA: the rest is the background mortality (about 0.15%)
		int deadWithoutManA = 0;
		for (Patient pat : run.comparatorPatients()) {
			if (pat.isDead() && pat.getNDiseaseProgressions(manA) == 0) {
				deadWithoutManA++;
			}
		}
		assertTrue((double) deadWithoutManA / run.comparatorPatients().length < 0.01, "Dead patients without ManA: " + deadWithoutManA);
	}
	@Test
	@DisplayName("H26. A declared life expectancy defines the background mortality: every patient dies when it expires")
	public void lifeExpectancy() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H26");
		// Every patient dies 30 years after the start, so the cost of the disease (1000 per year, no discount) is 30000
		assertEquals(1.0, proportionDead(run.comparatorPatients()), 1e-9, "Proportion of dead patients after 50 years");
		for (Patient pat : run.comparatorPatients()) {
			assertEquals(30000.0, run.costs()[run.comparator().ordinal()][pat.getIdentifier()], 1.0, "Cost of patient " + pat.getIdentifier());
		}
	}

	@Test
	@DisplayName("H27. The value of an attribute is registered with the name of the attribute, and the effects of the interventions apply to it")
	public void attributeAndEffect() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H27");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H27_ManA");
		// Comparator: 0.1 * 0.8^2 = 0.064, 1 - e^(-0.32) = 0.273851. Assessed (HbA1c 8 - 1 = 7): 0.1 * 0.7^2 = 0.049, 1 - e^(-0.245) = 0.217340
		assertEquals(0.273851, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA without the intervention");
		assertEquals(0.217340, proportionWith(run.assessedPatients(), manA), 0.02, "Proportion of patients with ManA with the intervention");
	}

	@Test
	@DisplayName("H28. The attribute of the sex is the sex of each patient")
	public void attributeOfSex() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H28");
		// Half women (rate 0.2) and half men (rate 0.1): 0.5 * (1 - e^(-1)) + 0.5 * (1 - e^(-0.5)) = 0.512795
		assertEquals(0.512795, proportionWith(run.comparatorPatients(), run.model().getDiseaseProgression("TD_H28_ManA")), 0.02, "Proportion of patients with ManA after 5 years");
	}

	@Test
	@DisplayName("H29. A life expectancy reduction effect of the intervention reduces the life expectancy of its patients")
	public void lifeExpectancyReductionOfIntervention() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H29");
		// Without the intervention, every patient dies after 30 years (cost 30 * 1000, no discount); with it, after 30 - 5 = 25 years (cost 25000)
		assertDeathCosts(run, 30000.0, 25000.0);
	}

	@Test
	@DisplayName("H30. An increased mortality rate effect of the intervention divides the life expectancy of its patients")
	public void increasedMortalityRateOfIntervention() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H30");
		// Without the intervention, every patient dies after 30 years (cost 30000); with it, after 30 / 2 = 15 years (cost 15000)
		assertDeathCosts(run, 30000.0, 15000.0);
	}

	@Test
	@DisplayName("H31. An increased mortality rate effect of a progression divides the remaining life expectancy of the patients that have it")
	public void increasedMortalityRateOfProgression() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H31");
		// ManA is present from the start in every patient, who dies after 30 / 2 = 15 years (cost 15000) in both arms
		assertDeathCosts(run, 15000.0, 15000.0);
	}

	@Test
	@DisplayName("H32. A life expectancy reduction effect of a progression reduces the remaining life expectancy of the patients that have it")
	public void lifeExpectancyReductionOfProgression() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H32");
		// ManA is present from the start in every patient, who dies after 30 - 5 = 25 years (cost 25000) in both arms
		assertDeathCosts(run, 25000.0, 25000.0);
	}

	@Test
	@DisplayName("H33. The mortality of a patient increases when a progression with an increased mortality rate appears")
	public void increasedMortalityRateAtOnset() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H33");
		// ManA appears at t ~ Exp(0.1); the patient then dies at t + (30 - t) / 2 = (30 + t) / 2, or at 30 without ManA. Mean time to death:
		// 15 (1 - e^-3) + (5 - 20 e^-3) + 30 e^-3 = 20 - 5 e^-3 = 19.751065 years, so the mean cost (1000 per year, no discount) is 19751.06
		double total = 0.0;
		for (Patient pat : run.comparatorPatients()) {
			total += run.costs()[run.comparator().ordinal()][pat.getIdentifier()];
		}
		assertEquals(1.0, proportionDead(run.comparatorPatients()), 1e-9, "Proportion of dead patients");
		assertEquals(19751.06, total / run.comparatorPatients().length, 300.0, "Mean cost (mean time to death) of the patients");
	}

	@Test
	@DisplayName("H34. A pathway with a duration happens after that time in its origin, and its duration is a parameter of the model (P-61)")
	public void pathwayWithDuration() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H34");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H34_ManA");
		final DiseaseProgression manB = run.model().getDiseaseProgression("TD_H34_ManB");
		final es.ull.simulation.hta.params.Parameter duration = run.model().getParameters().get("TD_H34_ManB_DurationFromA");
		assertNotNull(duration, "The duration must be a parameter of the model");
		assertEquals(es.ull.simulation.hta.params.ParameterGroup.RISK, duration.getGroup(), "The pathway registers its duration as a parameter of its risk");
		final double unitsPerYear = run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		// ManA appears at about 0.01 years (rate 100) and ManB exactly 2 years later
		assertEquals(1.0, proportionWith(run.comparatorPatients(), manB), 0.01, "Proportion of patients with ManB after 5 years");
		assertNeverBoth(run.comparatorPatients(), manA, manB);
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manB) > 0) {
				final double years = (pat.getTimeToDiseaseProgression(manB) - pat.getTimeToDiseaseProgression(manA)) / unitsPerYear;
				assertEquals(2.0, years, 0.01, "Time in ManA before ManB of patient " + pat.getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("H35. An increased mortality rate effect of the disease divides the life expectancy of its patients (P-77)")
	public void increasedMortalityRateOfDisease() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H35");
		// Every patient has the disease, and dies after 30 / 2 = 15 years (cost 15000) in both arms
		assertDeathCosts(run, 15000.0, 15000.0);
	}

	@Test
	@DisplayName("H36. A life expectancy reduction effect of the disease reduces the life expectancy of its patients (P-77)")
	public void lifeExpectancyReductionOfDisease() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H36");
		// Every patient has the disease, and dies after 30 - 5 = 25 years (cost 25000) in both arms
		assertDeathCosts(run, 25000.0, 25000.0);
	}

	@Test
	@DisplayName("H37. An instant death effect of the disease kills its patients at time 0, the same patients in both arms (P-77)")
	public void instantDeathOfDisease() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H37");
		int deadAtStart = 0;
		for (Patient pat : run.comparatorPatients()) {
			final double comparatorCost = run.costs()[run.comparator().ordinal()][pat.getIdentifier()];
			final double assessedCost = run.costs()[run.assessed().ordinal()][pat.getIdentifier()];
			// Dead at time 0 (no cost) or after 30 years (cost 30000), and the same in both arms
			assertTrue(Math.abs(comparatorCost) < 1.0 || Math.abs(comparatorCost - 30000.0) < 1.0, "Cost of patient " + pat.getIdentifier() + ": " + comparatorCost);
			assertEquals(comparatorCost, assessedCost, 1.0, "Cost of patient " + pat.getIdentifier() + " in both arms");
			if (Math.abs(comparatorCost) < 1.0) {
				assertEquals(0L, pat.getTimeToDeath(), "Time of death of patient " + pat.getIdentifier());
				deadAtStart++;
			}
		}
		assertEquals(0.2, (double) deadAtStart / run.comparatorPatients().length, 0.02, "Proportion of patients dead at time 0");
	}

	@Test
	@DisplayName("H38. A population that declares an age of 0 but no minimum age starts at birth, so what happens in the first year of life happens")
	public void populationWithoutMinimumAge() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H38");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H38_ManA");
		for (Patient pat : run.comparatorPatients()) {
			assertEquals(0.0, pat.getInitAge(), 1e-9, "Initial age of patient " + pat.getIdentifier());
		}
		// The whole window (from 0 to 1 year old) is within the horizon: 0.6. With an initial age of 18, the window was over at the start: 0
		assertEquals(0.6, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA");
		assertOnsetsBetween(run, manA, 0.0, 1.0);
	}

	@Test
	@DisplayName("H39. The ages of a pathway are the window of its risk, and each pathway towards an element may have its own")
	public void agesOfThePathways() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H39");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H39_ManA");
		final double unitsPerYear = run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		int first = 0;
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manA) > 0 && pat.getTimeToDiseaseProgression(manA) < 3.0 * unitsPerYear) {
				first++;
			}
		}
		// 0.6 between 22 and 23 years old, and half of the remaining 0.4 between 23 and 24
		assertEquals(0.6, (double) first / run.comparatorPatients().length, 0.02, "Proportion of patients with ManA before 23 years old");
		assertEquals(0.8, proportionWith(run.comparatorPatients(), manA), 0.02, "Proportion of patients with ManA after 5 years: 1 - 0.4 * 0.5");
		assertOnsetsBetween(run, manA, 2.0, 4.0);
	}

	@Test
	@DisplayName("H40. The ages of a death transition are the window of its risk")
	public void agesOfADeathTransition() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H40");
		final double unitsPerYear = run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		int dead = 0;
		for (Patient pat : run.comparatorPatients()) {
			// The rest of the patients die when their life expectancy of 60 years expires, after the horizon
			final double years = pat.getTimeToDeath() / unitsPerYear;
			if (years < 5.0) {
				dead++;
				assertTrue(years >= 1.0 - 0.01 && years <= 3.0 + 0.01, "Patient " + pat.getIdentifier() + " dies out of the window, after " + years + " years");
			}
		}
		assertEquals(0.3, (double) dead / run.comparatorPatients().length, 0.02, "Proportion of patients dead after 5 years");
	}

	@Test
	@DisplayName("H41. A pathway with a duration of 0 and its own onset age happens at that age")
	public void onsetAgeOfAPathwayWithoutRisk() throws Exception {
		final DESTestSupport.Run run = DESTestSupport.run(PATH, "H41");
		final DiseaseProgression manA = run.model().getDiseaseProgression("TD_H41_ManA");
		assertEquals(1.0, proportionWith(run.comparatorPatients(), manA), 1e-9, "Proportion of patients with ManA after 5 years");
		assertOnsetsBetween(run, manA, 2.0, 2.0);
	}

	@Test
	@DisplayName("H42. The one-time costs of a death transition are paid at the death by those who die from it (P-89)")
	public void costOfADeathTransition() throws Exception {
		final OSDiExperiment experiment = DESTestSupport.createExperiment(PATH, "H42");
		final java.util.List<String> messages;
		try (LogCapture log = LogCapture.start()) {
			experiment.initializeModel();
			messages = java.util.List.copyOf(log.getMessages());
		}
		final OSDiDESModel model = (OSDiDESModel) experiment.getModel();
		final Discount discount = new Discount(0.03);
		final CostListener costs = new CostListener(experiment, new CostCollector(experiment, true, "Costs", Discount.ZERO_DISCOUNT), Discount.ZERO_DISCOUNT);
		final CostListener discountedCosts = new CostListener(experiment, new CostCollector(experiment, true, "Discounted costs", discount), discount);
		final Intervention arm = model.getIntervention("TD_H42_InterventionNone");
		final DiseaseProgressionSimulation simulation = new DiseaseProgressionSimulation(0, arm, model);
		simulation.registerListener(costs);
		simulation.registerListener(discountedCosts);
		simulation.run(model.getSimulationTimeUnit().convert(experiment.getYearsHorizon(), es.ull.simulation.model.TimeUnit.YEAR));
		int dead = 0;
		for (Patient pat : simulation.getGeneratedPatients()) {
			// The disease costs 1000 per year of life. The rest of the patients die after the horizon of 5 years, so they do not pay the cost of the death
			final boolean dies = pat.isDead();
			final double years = dies ? DESTestSupport.toYears(model, pat, pat.getTimeToDeath()) : 5.0;
			dead += dies ? 1 : 0;
			assertEquals(1000.0 * years + (dies ? 7000.0 : 0.0), costs.getValues()[arm.ordinal()][pat.getIdentifier()], 0.01, "Cost of patient " + pat.getIdentifier());
			// Discounted continuously, the annual cost; at the moment of the death, that of the death
			final double factor = Math.pow(1.03, -years);
			assertEquals(1000.0 * (1.0 - factor) / Math.log(1.03) + (dies ? 7000.0 * factor : 0.0), discountedCosts.getValues()[arm.ordinal()][pat.getIdentifier()], 0.01,
				"Discounted cost of patient " + pat.getIdentifier());
		}
		assertEquals(0.3, (double) dead / simulation.getGeneratedPatients().length, 0.02, "Proportion of patients dead after 5 years");
		assertTrue(messages.stream().anyMatch(message -> message.startsWith("WARN ") && message.contains("The death transition TD_H42_Death defines annual costs")),
			"A warning must be logged: " + messages);
	}

	/**
	 * Checks that the onsets of a progression happen within a window of years since the start of the simulation (tolerance: rounding to days)
	 */
	private static void assertOnsetsBetween(DESTestSupport.Run run, DiseaseProgression progression, double start, double end) {
		final double unitsPerYear = run.model().getSimulationTimeUnit().getConversionFactor(es.ull.simulation.model.TimeUnit.YEAR);
		for (Patient pat : run.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(progression) > 0) {
				final double years = pat.getTimeToDiseaseProgression(progression) / unitsPerYear;
				assertTrue(years >= start - 0.01 && years <= end + 0.01, progression.name() + " of patient " + pat.getIdentifier() + " appears after " + years + " years");
			}
		}
	}

	private static void assertDeathCosts(DESTestSupport.Run run, double comparatorCost, double assessedCost) {
		assertEquals(1.0, proportionDead(run.comparatorPatients()), 1e-9, "Proportion of dead patients without the intervention");
		assertEquals(1.0, proportionDead(run.assessedPatients()), 1e-9, "Proportion of dead patients with the intervention");
		for (Patient pat : run.comparatorPatients()) {
			assertEquals(comparatorCost, run.costs()[run.comparator().ordinal()][pat.getIdentifier()], 1.0, "Cost of patient " + pat.getIdentifier() + " without the intervention");
		}
		for (Patient pat : run.assessedPatients()) {
			assertEquals(assessedCost, run.costs()[run.assessed().ordinal()][pat.getIdentifier()], 1.0, "Cost of patient " + pat.getIdentifier() + " with the intervention");
		}
	}
}

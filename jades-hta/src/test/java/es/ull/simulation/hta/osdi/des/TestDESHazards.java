package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Tests of the scheduling of the progression by cumulative hazard in discrete event simulation models (phase 8.1 of
 * docs/plan_OSDi_1.4_transiciones.md), compared with analytical solutions. The models are in OSDi_test_des_hazards.ttl: 5000 patients of 20 years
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
}

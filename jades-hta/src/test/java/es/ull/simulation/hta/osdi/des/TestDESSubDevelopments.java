package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * Checks the sub-developments in the discrete event simulation (OSDi-A22, P-73; ontology OSDi_test_des.ttl): a sub-development only appears within
 * its parent, its context, and its risk and its initial proportion are proportions of the patients who present the parent. Both cases have 2000
 * patients of 20 years old who have the disease at time 0, a time horizon of 5 years and two arms that do nothing:
 * <ul>
 * <li>D29: Severe (0.3) or Mild; within Severe, SevereA (0.6) or SevereB; within Mild, the coexistent MildX (0.5). As the tree S26 and S30.</li>
 * <li>D30: DevC (0.5) is a sub-development of DevA (0.4) and DevB (0.5), which appears once with any of them: (1 - 0.6 * 0.5) * 0.5 = 0.35, as the
 * tree S28: with both parents, it is drawn once (the pathway of one parent overrides that of the other). DevA1 has no risk and an initial proportion of 0.4 within DevA: 0.16, as the tree S31.</li>
 * <li>D74: DevC is a sub-development of DevA (0.5) and DevB (0.5), with a pathway that requires each of them (0.5 and 0.3), which only compete with both parents: 0.65. As the tree R28.</li>
 * </ul>
 * The tolerance of the proportions is about four standard errors.
 */
@OSDiTest
@DisplayName("Sub-developments in the discrete event simulation (P-73)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESSubDevelopments {
	private static final double PROPORTION_TOLERANCE = 0.045;

	private Run d29;
	private Run d30;
	private Run d74;

	@BeforeAll
	public void setUp() throws Exception {
		d29 = DESTestSupport.run("D29");
		d30 = DESTestSupport.run("D30");
		d74 = DESTestSupport.run("D74");
	}

	private static DiseaseProgression get(Run run, String code, String name) {
		return run.model().getDiseaseProgression("TD_" + code + "_" + name);
	}

	private static boolean has(Patient pat, DiseaseProgression progression) {
		return pat.getNDiseaseProgressions(progression) > 0;
	}

	private static double proportion(Patient[] patients, DiseaseProgression progression) {
		int count = 0;
		for (Patient pat : patients) {
			if (has(pat, progression)) {
				count++;
			}
		}
		return (double) count / patients.length;
	}

	@Test
	@DisplayName("D29. The alternatives among sub-developments only apply within their parent, and a coexistent sub-development of a member too")
	public void alternativesWithinTheParent() {
		final DiseaseProgression severe = get(d29, "D29", "Severe");
		final DiseaseProgression mild = get(d29, "D29", "Mild");
		final DiseaseProgression severeA = get(d29, "D29", "SevereA");
		final DiseaseProgression severeB = get(d29, "D29", "SevereB");
		final DiseaseProgression mildX = get(d29, "D29", "MildX");
		for (Patient[] patients : new Patient[][] { d29.comparatorPatients(), d29.assessedPatients() }) {
			for (Patient pat : patients) {
				final String id = "Patient " + pat.getIdentifier();
				assertTrue(has(pat, severe) != has(pat, mild), id + " must present either Severe or Mild");
				assertEquals(has(pat, severe), has(pat, severeA) != has(pat, severeB), id + " must present either SevereA or SevereB if and only if Severe");
				assertTrue(!has(pat, mildX) || has(pat, mild), id + " presents MildX without Mild");
				for (DiseaseProgression development : new DiseaseProgression[] { severe, mild, severeA, severeB, mildX }) {
					assertTrue(!has(pat, development) || pat.getTimeToDiseaseProgression(development) == pat.getStartTs(), id + " presents " + development.name() + " after time 0");
				}
			}
		}
		final Patient[] patients = d29.comparatorPatients();
		assertEquals(0.3, proportion(patients, severe), PROPORTION_TOLERANCE, "Proportion of Severe");
		assertEquals(0.18, proportion(patients, severeA), PROPORTION_TOLERANCE, "Proportion of SevereA");
		assertEquals(0.12, proportion(patients, severeB), PROPORTION_TOLERANCE, "Proportion of SevereB");
		assertEquals(0.35, proportion(patients, mildX), PROPORTION_TOLERANCE, "Proportion of MildX");
	}

	@Test
	@DisplayName("D29. The sub-developments are the same in both arms (common random numbers)")
	public void sameSubDevelopmentsInBothArms() {
		for (String name : new String[] { "Severe", "SevereA", "SevereB", "MildX" }) {
			final DiseaseProgression development = get(d29, "D29", name);
			for (int i = 0; i < d29.comparatorPatients().length; i++) {
				assertEquals(has(d29.comparatorPatients()[i], development), has(d29.assessedPatients()[i], development), name + " of patient " + i);
			}
		}
	}

	@Test
	@DisplayName("D31. A sub-development is not supported as the target of the interventions")
	public void rejectsSubDevelopmentAsTarget() throws Exception {
		DESTestSupport.assertRejected("D31", es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException.class,
			"The interventions of the model target the development TD_D31_DevA1, which is a sub-development of TD_D31_DevA");
	}

	@Test
	@DisplayName("D30. A sub-development of two parents appears once with any of them")
	public void subDevelopmentOfSeveralParents() {
		final DiseaseProgression devA = get(d30, "D30", "DevA");
		final DiseaseProgression devB = get(d30, "D30", "DevB");
		final DiseaseProgression devC = get(d30, "D30", "DevC");
		for (Patient pat : d30.comparatorPatients()) {
			assertTrue(!has(pat, devC) || has(pat, devA) || has(pat, devB), "Patient " + pat.getIdentifier() + " presents DevC without DevA or DevB");
			assertTrue(pat.getNDiseaseProgressions(devC) <= 1, "Patient " + pat.getIdentifier() + " presents DevC twice");
		}
		// With both parents, the pathway that requires DevB overrides the one that requires DevA (OSDi-A8), so DevC is drawn once: 0.5, not 0.75
		int withBoth = 0;
		int devCWithBoth = 0;
		for (Patient pat : d30.comparatorPatients()) {
			if (has(pat, devA) && has(pat, devB)) {
				withBoth++;
				if (has(pat, devC)) {
					devCWithBoth++;
				}
			}
		}
		// About 400 patients with both parents: the standard deviation of the proportion is about 0.025
		assertEquals(0.5, (double) devCWithBoth / withBoth, 0.1, "Proportion of DevC among the patients with DevA and DevB");
		assertEquals(0.35, proportion(d30.comparatorPatients(), devC), PROPORTION_TOLERANCE, "Proportion of DevC");
	}

	@Test
	@DisplayName("D74. A pathway that requires one of the parents only applies with that parent (P-87)")
	public void pathwaysThatRequireOneOfTheParents() {
		final DiseaseProgression devA = get(d74, "D74", "DevA");
		final DiseaseProgression devB = get(d74, "D74", "DevB");
		final DiseaseProgression devC = get(d74, "D74", "DevC");
		// About 500 patients in each group: the standard deviation of the proportion is at most 0.0225
		assertEquals(0.5, proportionWithin(d74, devC, devA, true, devB, false), 0.09, "Proportion of DevC with only DevA");
		assertEquals(0.3, proportionWithin(d74, devC, devA, false, devB, true), 0.09, "Proportion of DevC with only DevB");
		assertEquals(0.65, proportionWithin(d74, devC, devA, true, devB, true), 0.09, "Proportion of DevC with both parents: 1 - 0.5 * 0.7");
		assertEquals(0.0, proportionWithin(d74, devC, devA, false, devB, false), "Proportion of DevC without its parents");
	}

	/** The proportion of a development among the patients who present, or not, each of two others */
	private static double proportionWithin(Run run, DiseaseProgression development, DiseaseProgression a, boolean withA, DiseaseProgression b, boolean withB) {
		int group = 0;
		int count = 0;
		for (Patient pat : run.comparatorPatients()) {
			if (has(pat, a) == withA && has(pat, b) == withB) {
				group++;
				if (has(pat, development)) {
					count++;
				}
			}
		}
		return (double) count / group;
	}

	@Test
	@DisplayName("D30. The initial proportion of a sub-development is a proportion within its parent")
	public void initialProportionWithinTheParent() {
		final DiseaseProgression devA = get(d30, "D30", "DevA");
		final DiseaseProgression devA1 = get(d30, "D30", "DevA1");
		for (Patient pat : d30.comparatorPatients()) {
			assertTrue(!has(pat, devA1) || has(pat, devA), "Patient " + pat.getIdentifier() + " presents DevA1 without DevA");
			assertTrue(!has(pat, devA1) || pat.getTimeToDiseaseProgression(devA1) == pat.getStartTs(), "Patient " + pat.getIdentifier() + " presents DevA1 after time 0");
		}
		assertEquals(0.16, proportion(d30.comparatorPatients(), devA1), PROPORTION_TOLERANCE, "Proportion of DevA1");
	}
}

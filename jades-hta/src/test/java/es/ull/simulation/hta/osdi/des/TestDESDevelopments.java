package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * Checks the developments in the discrete event simulation, as forms of presentation of the disease
 * ([OSDi-A22](docs/adr/osdi-a22-development-is-a-form-of-the-disease.md); ontology OSDi_test_des.ttl). D24 has 5000 patients of 20 years old who
 * have the disease at time 0, no discount and a time horizon of 5 years, and two arms that do nothing:
 * <ul>
 * <li>DevA: a proportion of 0.4 (DI_Proportion), and an annual cost of 1000.</li>
 * <li>DevB: no risk, so always present; a one-time cost of 10.</li>
 * <li>DevC and DevD: a rule of alternatives, DevC with 0.3 and DevD the rest; DevC has an annual cost of 100.</li>
 * <li>ManX: a chronic manifestation whose pathway requires DevA, with an annual rate of 0.5.</li>
 * </ul>
 * D25 has the same population and arms, and two developments in a coexistent combination rule: DevA (proportion 0.4, annual cost 1000) and DevB
 * (proportion 0.5, annual cost 100). Coexistent developments are independent, as in the tree (S05). The tolerance of the proportions is about
 * four standard errors.
 */
@OSDiTest
@DisplayName("Developments in the discrete event simulation (OSDi-A22)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESDevelopments {
	private static final double TOLERANCE = 1e-6;

	private Run d24;
	private Run d25;
	private DiseaseProgression devA;
	private DiseaseProgression devB;
	private DiseaseProgression devC;
	private DiseaseProgression devD;
	private DiseaseProgression manX;

	@BeforeAll
	public void setUp() throws Exception {
		d24 = DESTestSupport.run("D24");
		d25 = DESTestSupport.run("D25");
		devA = d24.model().getDiseaseProgression("TD_D24_DevA");
		devB = d24.model().getDiseaseProgression("TD_D24_DevB");
		devC = d24.model().getDiseaseProgression("TD_D24_DevC");
		devD = d24.model().getDiseaseProgression("TD_D24_DevD");
		manX = d24.model().getDiseaseProgression("TD_D24_ManX");
		assertAll("Progressions of the model",
			() -> assertNotNull(devA), () -> assertNotNull(devB), () -> assertNotNull(devC), () -> assertNotNull(devD), () -> assertNotNull(manX));
	}

	private static double proportion(Patient[] patients, DiseaseProgression progression) {
		int count = 0;
		for (Patient pat : patients) {
			if (pat.getNDiseaseProgressions(progression) > 0) {
				count++;
			}
		}
		return (double) count / patients.length;
	}

	@Test
	@DisplayName("D24. A development is a progression of its own type")
	public void developmentsHaveTheirOwnType() {
		for (DiseaseProgression development : new DiseaseProgression[] { devA, devB, devC, devD }) {
			assertEquals(DiseaseProgression.Type.DEVELOPMENT, development.getType(), development.name());
		}
	}

	@Test
	@DisplayName("D24. A development appears once, when the patient enters its context, and with its proportion")
	public void developmentAppearsAtTheEntryWithItsProportion() {
		assertAll("DevA",
			() -> assertEquals(0.4, proportion(d24.comparatorPatients(), devA), 0.03, "Proportion of patients with DevA"),
			() -> {
				for (Patient pat : d24.comparatorPatients()) {
					if (pat.getNDiseaseProgressions(devA) > 0) {
						assertEquals(1, pat.getNDiseaseProgressions(devA), "Onsets of DevA of patient " + pat.getIdentifier());
						assertEquals(0L, pat.getTimeToDiseaseProgression(devA), "Onset of DevA of patient " + pat.getIdentifier());
					}
				}
			});
	}

	@Test
	@DisplayName("D24. The development of each patient is the same in both arms (common random numbers)")
	public void developmentIsTheSameInBothArms() {
		final Patient[] comparator = d24.comparatorPatients();
		final Patient[] assessed = d24.assessedPatients();
		for (int i = 0; i < comparator.length; i++) {
			for (DiseaseProgression development : new DiseaseProgression[] { devA, devC }) {
				assertEquals(comparator[i].getNDiseaseProgressions(development), assessed[i].getNDiseaseProgressions(development),
					development.name() + " of patient " + comparator[i].getIdentifier());
			}
		}
	}

	@Test
	@DisplayName("D24. A development without risk is always present in its context")
	public void developmentWithoutRiskIsAlwaysPresent() {
		for (Patient pat : d24.comparatorPatients()) {
			assertEquals(1, pat.getNDiseaseProgressions(devB), "Onsets of DevB of patient " + pat.getIdentifier());
			assertEquals(0L, pat.getTimeToDiseaseProgression(devB), "Onset of DevB of patient " + pat.getIdentifier());
		}
	}

	@Test
	@DisplayName("D24. Each patient presents one of the developments of a rule of alternatives, according to their proportions")
	public void alternativeDevelopmentsExcludeEachOther() {
		for (Patient pat : d24.comparatorPatients()) {
			assertEquals(1, pat.getNDiseaseProgressions(devC) + pat.getNDiseaseProgressions(devD), "DevC or DevD of patient " + pat.getIdentifier());
		}
		assertEquals(0.3, proportion(d24.comparatorPatients(), devC), 0.03, "Proportion of patients with DevC");
	}

	@Test
	@DisplayName("D24. A pathway that requires a development only happens in the patients that present it")
	public void pathwayRequiresDevelopment() {
		int withA = 0;
		int withX = 0;
		for (Patient pat : d24.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(manX) > 0) {
				assertTrue(pat.getNDiseaseProgressions(devA) > 0, "Patient " + pat.getIdentifier() + " with ManX but without DevA");
				withX++;
			}
			if (pat.getNDiseaseProgressions(devA) > 0) {
				withA++;
			}
		}
		// 1 - exp(-0.5 * 5) = 0.918, neglecting the mortality
		assertEquals(0.918, (double) withX / withA, 0.03, "Proportion of patients with DevA that present ManX");
	}

	@Test
	@DisplayName("D24. The payoffs of a development apply while the patient presents it: one-time at the entry, annual from the entry")
	public void payoffsOfDevelopmentsApplyFromTheEntry() {
		// 10 (DevB) + (1000 * DevA + 100 * DevC) * years lived
		assertAll("Cost of each patient",
			() -> {
				for (Patient pat : d24.comparatorPatients()) {
					final double annual = 1000.0 * pat.getNDiseaseProgressions(devA) + 100.0 * pat.getNDiseaseProgressions(devC);
					final double expected = 10.0 + annual * DESTestSupport.yearsLived(d24.model(), pat);
					assertEquals(expected, d24.costs()[d24.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier());
				}
			});
	}

	@Test
	@DisplayName("D25. Coexistent developments are independent: a patient presents both with the product of their proportions")
	public void coexistentDevelopmentsAreIndependent() {
		final DiseaseProgression coexA = d25.model().getDiseaseProgression("TD_D25_DevA");
		final DiseaseProgression coexB = d25.model().getDiseaseProgression("TD_D25_DevB");
		assertNotNull(coexA);
		assertNotNull(coexB);
		int both = 0;
		for (Patient pat : d25.comparatorPatients()) {
			if (pat.getNDiseaseProgressions(coexA) > 0 && pat.getNDiseaseProgressions(coexB) > 0) {
				both++;
			}
		}
		final double withBoth = (double) both / d25.comparatorPatients().length;
		final Patient[] comparator = d25.comparatorPatients();
		final Patient[] assessed = d25.assessedPatients();
		assertAll("DevA and DevB",
			() -> assertEquals(0.4, proportion(comparator, coexA), 0.03, "Proportion of patients with DevA"),
			() -> assertEquals(0.5, proportion(comparator, coexB), 0.03, "Proportion of patients with DevB"),
			// 0.4 * 0.5
			() -> assertEquals(0.2, withBoth, 0.025, "Proportion of patients with both"),
			() -> {
				for (int i = 0; i < comparator.length; i++) {
					assertEquals(comparator[i].getNDiseaseProgressions(coexA), assessed[i].getNDiseaseProgressions(coexA), "DevA of patient " + comparator[i].getIdentifier());
					assertEquals(comparator[i].getNDiseaseProgressions(coexB), assessed[i].getNDiseaseProgressions(coexB), "DevB of patient " + comparator[i].getIdentifier());
				}
			},
			() -> {
				for (Patient pat : comparator) {
					final double annual = 1000.0 * pat.getNDiseaseProgressions(coexA) + 100.0 * pat.getNDiseaseProgressions(coexB);
					assertEquals(annual * DESTestSupport.yearsLived(d25.model(), pat), d25.costs()[d25.comparator().ordinal()][pat.getIdentifier()], TOLERANCE,
						"Cost of patient " + pat.getIdentifier());
				}
			});
	}
}

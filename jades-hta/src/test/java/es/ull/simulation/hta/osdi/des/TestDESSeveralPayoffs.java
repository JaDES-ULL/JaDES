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
 * Checks that several costs or utilities of the same type are added in the discrete event simulation, as in decision trees (P-18; ontology
 * OSDi_test_des.ttl). D26 has 50 patients of 20 years old who have the disease at time 0, a base utility of 0.85, no discount, a time horizon of 5
 * years and the method ADD to combine the disutilities:
 * <ul>
 * <li>The disease: two annual costs (100 and 50) and two annual disutilities (0.05 and 0.03).</li>
 * <li>ManX, a chronic manifestation without risk, so present from time 0: two one-time costs (200 and 300), two annual costs (1000 and 500) and
 * two one-time disutilities (0.1 and 0.2).</li>
 * <li>The assessed intervention, without effects: two one-time costs (10 and 20), two annual costs (30 and 40), two one-time disutilities (0.04
 * and 0.05) and two annual disutilities (0.01 and 0.02).</li>
 * </ul>
 */
@OSDiTest
@DisplayName("Several costs and utilities of the same type in the discrete event simulation (P-18)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESSeveralPayoffs {
	private static final double TOLERANCE = 1e-6;

	private Run d26;

	@BeforeAll
	public void setUp() throws Exception {
		d26 = DESTestSupport.run("D26");
	}

	@Test
	@DisplayName("D26. The costs of the same type of the disease, a manifestation and an intervention are added")
	public void addsCostsOfTheSameType() {
		assertAll("Cost of each patient",
			() -> {
				// 200 + 300 + (100 + 50 + 1000 + 500) * years lived
				for (Patient pat : d26.comparatorPatients()) {
					final double expected = 500.0 + 1650.0 * DESTestSupport.yearsLived(d26.model(), pat);
					assertEquals(expected, d26.costs()[d26.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " without intervention");
				}
			},
			() -> {
				// The comparator plus 10 + 20 + (30 + 40) * years lived
				for (Patient pat : d26.assessedPatients()) {
					final double expected = 530.0 + 1720.0 * DESTestSupport.yearsLived(d26.model(), pat);
					assertEquals(expected, d26.costs()[d26.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " with the intervention");
				}
			});
	}

	@Test
	@DisplayName("D26. The utilities of the same type of the disease, a manifestation and an intervention are added")
	public void addsUtilitiesOfTheSameType() {
		assertAll("QALYs of each patient",
			() -> {
				// (0.85 - 0.05 - 0.03) * years lived - 0.1 - 0.2
				for (Patient pat : d26.comparatorPatients()) {
					final double expected = 0.77 * DESTestSupport.yearsLived(d26.model(), pat) - 0.3;
					assertEquals(expected, d26.qalys()[d26.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "QALYs of patient " + pat.getIdentifier() + " without intervention");
				}
			},
			() -> {
				// The comparator minus (0.01 + 0.02) * years lived and 0.04 + 0.05
				for (Patient pat : d26.assessedPatients()) {
					final double expected = 0.74 * DESTestSupport.yearsLived(d26.model(), pat) - 0.39;
					assertEquals(expected, d26.qalys()[d26.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "QALYs of patient " + pat.getIdentifier() + " with the intervention");
				}
			});
	}

	@Test
	@DisplayName("D26. Several costs or utilities of the same type are not reported as ignored")
	public void doesNotWarnAboutSeveralPayoffs() {
		assertFalse(d26.messages().stream().anyMatch(message -> message.contains("Only the first will be used")), "Unexpected warning: " + d26.messages());
	}
}

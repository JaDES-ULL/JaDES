package es.ull.simulation.hta.progression.calculator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests the age at death of the Spanish mortality tables, with and without an increased mortality rate (phase 8.7 of
 * docs/archive/osdi-1.4-transitions-plan.md). The expected ages are computed by hand from the tables: the patient dies at the first age x whose survival
 * S(x) is below S(age) · u^(1 / IMR).
 */
public class TestEmpiricalSpainDeathSubmodel {

	@Test
	@DisplayName("Without an increased mortality rate, the age at death is that of the tables")
	public void withoutIncreasedMortality() {
		// Men aged 40: S(40) = 9824.88. With u = 0.5, the threshold is 4912.44, between S(83) = 4742.12 and S(82) = 5102.51
		assertEquals(82, EmpiricalSpainDeathSubmodel.ageToDeath(0, 40.0, 0.5, 1.0));
	}

	@Test
	@DisplayName("An increased mortality rate advances the death")
	public void increasedMortalityAdvancesDeath() {
		// Men aged 40, u = 0.5, IMR = 2: the threshold is 9824.88 · 0.5^(1/2) = 6947.2, between S(76) = 6859.61 and S(75) = 7078.35
		assertEquals(75, EmpiricalSpainDeathSubmodel.ageToDeath(0, 40.0, 0.5, 2.0));
		// Women aged 40, u = 0.5, IMR = 4: the threshold is 9895.13 · 0.5^(1/4) = 8320.9, between S(77) = 8317.73 and S(76) = 8464.71
		assertEquals(76, EmpiricalSpainDeathSubmodel.ageToDeath(1, 40.0, 0.5, 4.0));
		for (int sex = 0; sex < 2; sex++) {
			for (double u : new double[] { 0.2, 0.5, 0.8 }) {
				final int base = EmpiricalSpainDeathSubmodel.ageToDeath(sex, 40.0, u, 1.0);
				assertTrue(EmpiricalSpainDeathSubmodel.ageToDeath(sex, 40.0, u, 2.0) <= base, "An increased mortality rate cannot delay the death");
			}
		}
	}
}

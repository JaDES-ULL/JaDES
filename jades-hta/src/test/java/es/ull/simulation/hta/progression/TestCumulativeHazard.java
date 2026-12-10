package es.ull.simulation.hta.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the state of a pathway when scheduling by cumulative hazard (phase 8.1 of docs/archive/osdi-1.4-transitions-plan.md), with time in years
 * (one simulation unit per year) and a threshold of 1. The values were computed by hand.
 */
public class TestCumulativeHazard {

	@Test
	@DisplayName("A constant hazard of 0.5 reaches a threshold of 1 after 2 years")
	public void constantHazard() {
		final CumulativeHazard hazard = new CumulativeHazard(1.0, 0);
		assertEquals(2, hazard.schedule(0.5, 1.0));
		// Recalculating later with the same hazard does not change the moment
		hazard.accumulate(1, 1.0);
		assertEquals(2, hazard.schedule(0.5, 1.0));
	}

	@Test
	@DisplayName("A hazard that decreases or increases at 1 year: the hazard accumulated before the change counts")
	public void changingHazard() {
		CumulativeHazard hazard = new CumulativeHazard(1.0, 0);
		hazard.schedule(0.5, 1.0);
		// At 1 year, 0.5 accumulated; with 0.25 the remaining 0.5 takes 2 years more: 3
		hazard.accumulate(1, 1.0);
		assertEquals(3, hazard.schedule(0.25, 1.0));
		hazard = new CumulativeHazard(1.0, 0);
		hazard.schedule(0.5, 1.0);
		// With 1.0, the remaining 0.5 takes half a year (1.5, which rounds to 2 in years: use 10 units per year)
		hazard = new CumulativeHazard(1.0, 0);
		hazard.schedule(0.5, 10.0);
		hazard.accumulate(10, 10.0);
		assertEquals(15, hazard.schedule(1.0, 10.0));
	}

	@Test
	@DisplayName("A pathway that stops applying does not accumulate hazard, and resumes with the remaining threshold")
	public void suspendedPathway() {
		final CumulativeHazard hazard = new CumulativeHazard(1.0, 0);
		hazard.schedule(0.5, 1.0);
		// At 1 year (0.5 accumulated) the pathway stops applying until 4 years
		hazard.accumulate(1, 1.0);
		assertEquals(Long.MAX_VALUE, hazard.schedule(0.0, 1.0));
		hazard.accumulate(4, 1.0);
		assertEquals(0.5, hazard.getAccumulated(), 1e-12);
		// The remaining 0.5 with 0.5: 1 year more
		assertEquals(5, hazard.schedule(0.5, 1.0));
	}

	@Test
	@DisplayName("A new attempt starts from zero with its own threshold")
	public void restart() {
		final CumulativeHazard hazard = new CumulativeHazard(1.0, 0);
		hazard.schedule(0.5, 1.0);
		hazard.accumulate(2, 1.0);
		hazard.restart(2.0, 2);
		assertEquals(1, hazard.getAttempt());
		assertEquals(0.0, hazard.getAccumulated(), 1e-12);
		assertEquals(6, hazard.schedule(0.5, 1.0));
	}
}

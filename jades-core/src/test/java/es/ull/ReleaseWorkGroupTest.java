package es.ull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import es.ull.simulation.experiment.CommonArguments;
import es.ull.simulation.model.Simulation;

/**
 * Runs the model of {@link TestReleaseWorkGroup}: a package seizes a location, two operators and
 * two machines at once and releases them in two steps with different work groups.
 */
class ReleaseWorkGroupTest {

	@Test
	void releasesTheResourcesInTwoSteps() {
		final Simulation model = new TestReleaseWorkGroup(new CommonArguments()).new ModelReleaseManagement(0);
		final ResourceBalanceListener balance = new ResourceBalanceListener();
		model.registerListener(balance);
		model.run(0, TestReleaseWorkGroup.END_TIME);

		assertEquals(5, balance.getCaught("Request location A"));
		// A location and a machine
		assertEquals(2, balance.getReleased("Release location A 1"));
		// The other machine and the two operators
		assertEquals(3, balance.getReleased("Release location A 2"));
		assertEquals(0, balance.getResourcesInUse());
		assertEquals(1, balance.getStarted());
		assertEquals(1, balance.getFinished());
	}
}

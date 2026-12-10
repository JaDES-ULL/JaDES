package es.ull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Function;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import es.ull.simulation.experiment.CommonArguments;
import es.ull.simulation.model.Simulation;

/**
 * Runs the models of {@link TestResourcesManagement}, where two packages seize and release
 * resources with separate request and release flows. Every package must finish and every
 * resource must be released.
 */
class ResourcesManagementTest {

	enum Model {
		RESOURCE_GROUPS(exp -> exp.new ModelResourceManagement(0)),
		DEFAULT_GROUP(exp -> exp.new ModelResourceManagementDefaultGroup(0)),
		SIMPLE(exp -> exp.new ModelResourceManagementSimple(0)),
		CHECKING_RESOURCE_TYPES(exp -> exp.new ModelResourceManagementCheckingRTs(0));

		private final Function<TestResourcesManagement, Simulation> factory;

		Model(Function<TestResourcesManagement, Simulation> factory) {
			this.factory = factory;
		}
	}

	@ParameterizedTest
	@EnumSource(Model.class)
	void everyPackageFinishesAndReleasesItsResources(Model model) {
		final Simulation simul = model.factory.apply(new TestResourcesManagement(new CommonArguments()));
		final ResourceBalanceListener balance = new ResourceBalanceListener();
		simul.registerListener(balance);
		simul.run(TestResourcesManagement.END_TIME);

		assertEquals(2, balance.getStarted());
		assertEquals(2, balance.getFinished());
		assertEquals(0, balance.getResourcesInUse());
	}
}

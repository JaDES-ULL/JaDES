package es.ull.simulation.hta.osdi.des;

import java.util.List;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.outcomes.OneTimePayoff;
import es.ull.simulation.hta.params.Discount;
import es.ull.simulation.model.TimeUnit;

/**
 * The one-time costs of a death transition (hasCost), paid at the death by the patients who die from it, as in decision trees (P-89)
 * @param costs The one-time costs
 */
public record DeathCostPayoff(List<ParameterWrapper> costs) implements OneTimePayoff {

	@Override
	public double getCost(Patient pat, Discount discountRate) {
		// The listeners value the payoff when it is notified, i.e., at the moment of the death
		final HTAModel model = pat.getSimulation().getModel();
		final double time = model.simulationTimeToYears(TimeUnit.DAY.convert(pat.getTs(), pat.getSimulation().getTimeUnit()));
		double cost = 0.0;
		for (ParameterWrapper param : costs) {
			cost += discountRate.applyPunctualDiscount(model.getParameterValue(param.getShortName(), pat), time);
		}
		return cost;
	}

	@Override
	public double getQALYs(Patient pat, Discount discountRate) {
		return 0.0;
	}
}

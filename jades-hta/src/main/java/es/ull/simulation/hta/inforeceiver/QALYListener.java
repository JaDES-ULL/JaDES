/**
 * 
 */
package es.ull.simulation.hta.inforeceiver;

import es.ull.simulation.hta.HTAExperiment;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.info.PatientInfo;
import es.ull.simulation.hta.outcomes.DisutilityCombinationMethod;
import es.ull.simulation.hta.params.Discount;

/**
 * @author Iván Castilla Rodríguez
 *
 */
public class QALYListener extends OutcomeListener {
	protected final DisutilityCombinationMethod method;

	/**
	 * @param description
	 */
	public QALYListener(HTAExperiment exp, QALYCollector collector, Discount discountRate, DisutilityCombinationMethod method) {
		this(exp, collector, "Quality adjusted life expectancy listener", discountRate, method);
	}

	/**
	 * @param description
	 */
	public QALYListener(HTAExperiment exp, QALYCollector collector, String description, Discount discountRate, DisutilityCombinationMethod method) {
		super(exp, collector, description, discountRate);
		this.method = method;
	}

	@Override
	public double getPeriodValue(Patient pat, double initYear, double endYear) {
		return discountRate.applyDiscount(pat.getUtilityValue(method), initYear, endYear);
	}

	@Override
	public double getOneTimeValue(Patient pat, PatientInfo pInfo, double ts) {
		double value = 0.0;
		switch(pInfo.getType()) {
			case PAYOFF:
				// Already discounted to the moment when each payoff applies
				return pInfo.getPayoff().getQALYs(pat, discountRate);
			case DIAGNOSIS:
				// A false positive suffers the diagnosis disutility of the screened disease, not that of HEALTHY
				value = -pat.getDiseaseOfDiagnosis().getStartingDisutility(pat);
				break;
			case SCREEN:
				// Detection interventions apply their one-time disutility with each test
				value = -pat.getIntervention().getStartingDisutility(pat);
				break;
			case START_MANIF:
				value = -pInfo.getDiseaseProgression().getStartingDisutility(pat);
				// The one-time disutility of an intervention that is applied with each onset of the progression (e.g., each episode it treats)
				if (pat.getIntervention().appliesOneTimePayoffsOn(pInfo.getDiseaseProgression()))
					value -= pat.getIntervention().getStartingDisutility(pat);
				break;
			case DEATH:
				break;
			case START:
				// The one-time disutility of the intervention is applied once, unless it is applied with each test (detection interventions) or with each onset of a progression
				if (pat.getIntervention().appliesOneTimePayoffsAtStart())
					value = -pat.getIntervention().getStartingDisutility(pat);
				// ...plus the one-time disutility that the disease applies at the start (e.g., that of its strategies)
				value -= pat.getDisease().getStartOfSimulationDisutility(pat);
				break;
			default:
				break;			
		}
		return discountRate.applyPunctualDiscount(value, ts);
	}

	@Override
	public double getPendingValue(Patient pat, es.ull.simulation.hta.outcomes.OneTimePayoff payoff) {
		return payoff.getQALYs(pat, discountRate);
	}
}

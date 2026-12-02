/**
 * 
 */
package es.ull.simulation.hta.progression.calculator;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.model.TimeUnit;
import es.ull.simulation.utils.Statistics;

/**
 * Calculates years to an event based on annual risk. 
 * @author Iván Castilla Rodríguez
 *
 */
public class AnnualRiskBasedTimeToEventCalculator implements HazardBasedTimeToEventCalculator {
	/** Incidence rate ratio calculator */
	private final String rrParamName;
	/** Manifestation to which progress */
	private final DiseaseProgression destManifestation;
	/** Name of the parameter that defines the patients-year rate */
	private final String riskParamName;
	
	/**
	 * 
	 * @param destManifestation Manifestation to which progress
	 * @param riskParamName Name of the parameter that defines the annual risk
	 * @param rrParamName Name of the parameter that defines the relative riek
	 */
	public AnnualRiskBasedTimeToEventCalculator(DiseaseProgression destManifestation, String riskParamName, String rrParamName) {
		this.rrParamName = rrParamName;
		this.destManifestation = destManifestation;
		this.riskParamName = riskParamName;
	}
	
	/**
	 * 
	 * @param destManifestation Manifestation to which progress
	 * @param riskParamName Name of the parameter that defines the annual risk
	 */
	public AnnualRiskBasedTimeToEventCalculator(DiseaseProgression destManifestation, String riskParamName) {
		this(destManifestation, riskParamName, null);
	}

	@Override
	public TimeUnit getTimeUnit() {
		return TimeUnit.YEAR;
	}
	
	/**
	 * Returns the exact rate of an annual probability p, modified by the relative risk: -RR * ln(1 - p)
	 */
	@Override
	public double getHazard(Patient pat) {
		final double p = destManifestation.getModel().getParameterValue(riskParamName, pat);
		if (p <= 0.0) {
			return 0.0;
		}
		final double rrValue = (rrParamName == null) ? 1.0 : destManifestation.getModel().getParameterValue(rrParamName, pat);
		return (p >= 1.0) ? Double.POSITIVE_INFINITY : -rrValue * Math.log(1.0 - p);
	}

	@Override
	public double getTimeToEvent(Patient pat) {
		final double rndValue = Math.log(pat.getRandomNumberForIncidence(destManifestation));
		final double rrValue = (rrParamName == null) ? 1.0 : destManifestation.getModel().getParameterValue(rrParamName, pat);
		return Statistics.getAnnualBasedTimeToEvent(destManifestation.getModel().getParameterValue(riskParamName, pat), rndValue, rrValue);
	}		
}

package es.ull.simulation.hta.osdi.ontology;

import java.util.OptionalDouble;
import java.util.TreeMap;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.vocab.OWL2Datatype;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.utils.Statistics;

/**
 * Enumeration of the probability distribution expressions defined in the OSDi ontology.
 * A distribution is defined by its own parameters (see {@link #getParameters()}) or, if it does not define all of them, by its mean
 * (hasAverageParameter) and, for the distributions with two parameters, its standard deviation (hasStandardDeviationParameter), from which its
 * parameters are computed by the method of moments (see {@link #getParameterValuesFromMoments(IRI, double, OptionalDouble)}).
 * @author Iván Castilla Rodríguez
 */
public enum ProbabilityDistributionExpressionType implements WrapsOSDiClass {
	NORMAL(OSDiClass.NORMAL_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_AVERAGE_PARAMETER, OSDiDataProperty.HAS_STANDARD_DEVIATION_PARAMETER}),
	UNIFORM(OSDiClass.UNIFORM_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_LOWER_LIMIT_PARAMETER, OSDiDataProperty.HAS_UPPER_LIMIT_PARAMETER}),
	BETA(OSDiClass.BETA_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_ALFA_PARAMETER, OSDiDataProperty.HAS_BETA_PARAMETER}),
	/** Shape (k) and scale (theta): mean = k * theta */
	GAMMA(OSDiClass.GAMMA_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_ALFA_PARAMETER, OSDiDataProperty.HAS_THETA_PARAMETER}),
	/** Rate (lambda): mean = 1 / lambda */
	EXPONENTIAL(OSDiClass.EXPONENTIAL_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_LAMBDA_PARAMETER}),
	POISSON(OSDiClass.POISSON_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_LAMBDA_PARAMETER}),
	BERNOULLI(OSDiClass.BERNOULLI_DISTRIBUTION_EXPRESSION, new OSDiDataProperty[] {OSDiDataProperty.HAS_PROBABILITY_PARAMETER});
	private final static TreeMap<OSDiClass, ProbabilityDistributionExpressionType> reverseDistribution = new TreeMap<>(); 
	static {
		for (ProbabilityDistributionExpressionType dist : ProbabilityDistributionExpressionType.values()) {
			reverseDistribution.put(dist.clazz, dist);
		}
	}

	private final OSDiClass clazz;
	private final OSDiDataProperty[] parameters;
	
	private ProbabilityDistributionExpressionType(OSDiClass clazz, OSDiDataProperty[] parameters) {
		this.clazz = clazz;
		this.parameters = parameters;
	}
	
	/**
	 * Returns the data properties that define the parameters of this distribution.
	 * @return An array of OSDiDataProperties that represent the parameters of the distribution.
	 */
	public OSDiDataProperty[] getParameters() {
		return parameters;
	}

	/**
	 * Returns the values of the parameters for the given instance IRI, which must be of the type defined by this distribution.
	 * @param wrap The wrapper for the OSDi model.
	 * @param individualIRI The IRI of the instance that represents the probability distribution.
	 * @return An array of parameter values as doubles.
	 * @throws MalformedOSDiModelException 
	 */
	public double[] getParameterValues(OSDiWrapper wrap, IRI individualIRI) throws MalformedOSDiModelException {
		double [] result = new double[parameters.length];
		for (int i = 0; i < parameters.length; i++) {
			final OptionalDouble value = wrap.getDoubleValue(individualIRI, parameters[i]);
			if (value.isEmpty()) {
				// OSDi 1.2 called the scale of a gamma distribution hasLambdaParameter
				if (OSDiDataProperty.HAS_THETA_PARAMETER.equals(parameters[i]) && wrap.getDoubleValue(individualIRI, OSDiDataProperty.HAS_LAMBDA_PARAMETER).isPresent()) {
					throw new MalformedOSDiModelException("The individual " + individualIRI + " of distribution " + name() + " defines its scale with "
						+ "hasLambdaParameter, as in OSDi 1.2. Since OSDi 1.3, the scale (theta, mean = alpha * theta) of a gamma distribution is "
						+ "hasThetaParameter, and hasLambdaParameter only applies to exponential and Poisson distributions.");
				}
				throw new MalformedOSDiModelException("The individual " + individualIRI + " of distribution " + name() + " is missing value for parameter " + parameters[i]);
			}
			result[i] = value.getAsDouble();
		}
		return result;
	}	

	/**
	 * Returns true if the individual defines at least one of the parameters of this distribution
	 * @param wrap The wrapper for the OSDi model.
	 * @param individualIRI The IRI of the instance that represents the probability distribution.
	 * @param all True to check that it defines all of them
	 * @return true if the individual defines any (or all) of the parameters of this distribution
	 */
	public boolean definesParameters(OSDiWrapper wrap, IRI individualIRI, boolean all) {
		for (OSDiDataProperty parameter : parameters) {
			final boolean defined = wrap.getDoubleValue(individualIRI, parameter).isPresent();
			if (all && !defined) {
				return false;
			}
			if (!all && defined) {
				return true;
			}
		}
		return all;
	}

	/**
	 * Returns true if the parameters of this distribution need its standard deviation, besides its mean, to be computed by the method of moments
	 * @return true for the distributions with two parameters
	 */
	public boolean needsStandardDeviation() {
		return parameters.length > 1;
	}

	/**
	 * Computes the parameters of this distribution from its mean and standard deviation, by the method of moments (P-50): normal (mean, sd); uniform
	 * (mean -/+ sqrt(3) sd); beta and gamma (see {@link Statistics}); exponential (1 / mean); Poisson and Bernoulli (mean). The standard deviation
	 * is only used by the distributions with two parameters.
	 * @param individualIRI The IRI of the instance that represents the probability distribution, for the messages.
	 * @param mean The mean of the distribution (hasAverageParameter), before its scale and offset
	 * @param sd The standard deviation of the distribution (hasStandardDeviationParameter), if defined
	 * @return An array of parameter values as doubles.
	 * @throws MalformedOSDiModelException If the standard deviation is missing, or the mean and standard deviation are not valid for this distribution
	 */
	public double[] getParameterValuesFromMoments(IRI individualIRI, double mean, OptionalDouble sd) throws MalformedOSDiModelException {
		if (needsStandardDeviation() && sd.isEmpty()) {
			throw new MalformedOSDiModelException("The individual " + individualIRI + " of distribution " + name() + " does not define its parameters " + java.util.Arrays.toString(parameters)
				+ ", and its mean (hasAverageParameter) is not enough to compute them: it also needs its standard deviation (hasStandardDeviationParameter).");
		}
		final double sdValue = sd.orElse(Double.NaN);
		final String values = "mean " + mean + (needsStandardDeviation() ? " and standard deviation " + sdValue : "");
		final double[] result;
		boolean valid;
		switch (this) {
			case NORMAL:
				valid = sdValue >= 0.0;
				result = new double[] {mean, sdValue};
				break;
			case UNIFORM:
				valid = sdValue >= 0.0;
				result = new double[] {mean - Math.sqrt(3.0) * sdValue, mean + Math.sqrt(3.0) * sdValue};
				break;
			case BETA:
				valid = mean > 0.0 && mean < 1.0 && sdValue > 0.0 && sdValue * sdValue < mean * (1.0 - mean);
				result = valid ? Statistics.betaParametersFromNormal(mean, sdValue) : new double[0];
				break;
			case GAMMA:
				valid = mean > 0.0 && sdValue > 0.0;
				result = valid ? Statistics.gammaParametersFromNormal(mean, sdValue) : new double[0];
				break;
			case EXPONENTIAL:
				valid = mean > 0.0;
				result = new double[] {1.0 / mean};
				break;
			case POISSON:
				valid = mean > 0.0;
				result = new double[] {mean};
				break;
			case BERNOULLI:
				valid = mean >= 0.0 && mean <= 1.0;
				result = new double[] {mean};
				break;
			default:
				throw new IllegalStateException("Unknown distribution " + name());
		}
		if (!valid) {
			throw new MalformedOSDiModelException("The individual " + individualIRI + " of distribution " + name() + " defines its " + values
				+ ", which are not valid for that distribution, so its parameters cannot be computed from them.");
		}
		return result;
	}

	/**
	 * Returns the mean of this distribution with some parameters, before its scale and offset
	 * @param parameterValues The values of the parameters of the distribution
	 * @return The mean of the distribution
	 */
	public double getMean(double[] parameterValues) {
		switch (this) {
			case UNIFORM:
				return (parameterValues[0] + parameterValues[1]) / 2.0;
			case BETA:
				return parameterValues[0] / (parameterValues[0] + parameterValues[1]);
			case GAMMA:
				return parameterValues[0] * parameterValues[1];
			case EXPONENTIAL:
				return 1.0 / parameterValues[0];
			case NORMAL:
			case POISSON:
			case BERNOULLI:
			default:
				return parameterValues[0];
		}
	}

	@Override
	public OSDiClass getClazz() {
		return clazz;
	}

	/**
	 * @return the nParameters
	 */
	public int getnParameters() {
		return parameters.length;
	}
	
	/**
	 * Adds a new instance of this probability distribution to the OSDi model.
	 * @param wrap The wrapper for the OSDi model.
	 * @param instanceId The IRI of the instance to be created.
	 * @param parameterValues An array of parameter values for the distribution. The length of this array must match the number of parameters defined for this distribution.
	 * @throws IllegalArgumentException If the length of the parameterValues array does not match the number of parameters defined for this distribution.
	 */
	public void add(OSDiWrapper wrap, IRI instanceId, double[] parameterValues) {
		if (parameters.length != parameterValues.length)
			throw new IllegalArgumentException("Creating a " + name() + " probability distribution requires " + parameters.length + " parameters. Passed " + parameterValues.length);

		wrap.createIndividual(clazz, instanceId);
		for (int i = 0; i < parameterValues.length; i++) {
			wrap.assertDataProperty(instanceId, this.parameters[i], "" + parameterValues[i], OWL2Datatype.XSD_DOUBLE);
		}
	}

	/**
	 * Returns the OSDiProbabilityDistributionExpression associated with the given OSDiClass.
	 * @param clazz The OSDiClass to get the OSDiProbabilityDistributionExpressions for.
	 * @return The OSDiProbabilityDistributionExpression associated with the given OSDiClass.
	 */
	public static ProbabilityDistributionExpressionType fromOSDiClass(OSDiClass clazz) {
		return reverseDistribution.get(clazz);
	}
}
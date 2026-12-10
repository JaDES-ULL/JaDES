package es.ull.simulation.hta.osdi.des;

import es.ull.simulation.hta.HTAModel;
import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.params.modifiers.ParameterModifier;
import es.ull.simulation.hta.progression.calculator.EmpiricalSpainDeathSubmodel;
import es.ull.simulation.hta.progression.calculator.MortalityModifiers;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;
import es.ull.simulation.model.TimeUnit;

/**
 * The background mortality of a population of OSDi in a discrete event simulation model (phase 8 of docs/archive/osdi-1.4-transitions-plan.md). If the
 * population declares its life expectancy (hasLifeExpectancy, registered as the attribute Attribute_LifeExpectancy, see {@link OSDiPopulation}),
 * the patient dies when the remaining life expectancy expires, adjusted by the mortality modifiers of its progressions and of the intervention:
 * MAX(0, MIN(LE / IMR - LER, LE)), with LE the remaining life expectancy, as the decision trees do. Otherwise, the mortality comes from the
 * Spanish life tables (the behaviour by default, divergence C9 until version 1.5).
 * @author Iván Castilla Rodríguez
 */
public class OSDiDeathSubmodel implements TimeToEventCalculator {
	/** The name of the attribute of the remaining life expectancy */
	public static final String LIFE_EXPECTANCY = "Attribute_LifeExpectancy";
	private final HTAModel model;
	private final EmpiricalSpainDeathSubmodel tables;

	/**
	 * Creates the background mortality of a population
	 * @param model The model
	 */
	public OSDiDeathSubmodel(HTAModel model) {
		this.model = model;
		this.tables = new EmpiricalSpainDeathSubmodel(model);
	}

	@Override
	public TimeUnit getTimeUnit() {
		return TimeUnit.YEAR;
	}

	@Override
	public double getTimeToEvent(Patient pat) {
		if (!model.getParameters().containsKey(LIFE_EXPECTANCY)) {
			return tables.getTimeToEvent(pat);
		}
		final double remaining = Math.max(0.0, model.getParameterValue(LIFE_EXPECTANCY, pat));
		// Combines the mortality modifiers of the active progressions according to the methods defined in the experiment
		final MortalityModifiers modifiers = MortalityModifiers.of(pat);
		final ParameterModifier imrModif = pat.getIntervention().getMortalityRiskModification();
		final double imr = imrModif.getModifiedValue(pat, modifiers.increasedMortalityRate());
		final ParameterModifier leModif = pat.getIntervention().getLifeExpectancyModification();
		return Math.max(0.0, Math.min(leModif.getModifiedValue(pat, remaining / imr) - modifiers.lifeExpectancyReduction(), remaining));
	}
}

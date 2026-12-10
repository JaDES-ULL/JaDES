package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;
import es.ull.simulation.hta.progression.calculator.TimeToEventCalculator;

public class OSDiManifestationPathway extends DiseaseProgressionPathway {
	private final ArrayList<ParameterWrapper> riskWrappers;

	/**
	 * Creates a pathway of the discrete event simulation model from a canonical pathway of OSDi (phase 8.1)
	 */
	public OSDiManifestationPathway(OSDiDESModel model, String name, String description, OSDiDiseaseProgression destManifestation, TimeToEventCalculator timeToEvent,
			AbstractCondition<DiseaseProgressionPathway.ConditionInformation> condition, ArrayList<ParameterWrapper> riskWrappers) {
		super(model, name, description, destManifestation, timeToEvent, condition);
		this.riskWrappers = riskWrappers;
	}

	@Override
	public void createParameters() {
		// Every pathway of the canonical form (phase 8) registers the parameters of its risk: the risk, its reference period and its modifiers,
		// or its duration (phase 8.3)
		for (ParameterWrapper riskWrapper : riskWrappers) {
			model.addParameter(ParameterFactory.getParameterInstance((OSDiDESModel)model, riskWrapper, ParameterGroup.RISK));
		}
	}
	
}
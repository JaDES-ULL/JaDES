package es.ull.simulation.hta.osdi.des;

import java.util.ArrayList;
import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.hta.osdi.des.factories.ParameterFactory;
import es.ull.simulation.hta.osdi.ontology.OSDiDataItemType;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.params.ParameterGroup;
import es.ull.simulation.hta.params.StandardParameter;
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
		// The pathways of the canonical form (phase 8) register every parameter of their risk: the risk, its reference period and its modifiers
		if (getTimeToEventCalculator() instanceof OSDiHazardCalculator) {
			for (ParameterWrapper riskWrapper : riskWrappers) {
				model.addParameter(ParameterFactory.getParameterInstance((OSDiDESModel)model, riskWrapper, ParameterGroup.RISK));
			}
			return;
		}
		for (ParameterWrapper riskWrapper : riskWrappers) {
			final OSDiDataItemType dataItems = riskWrapper.getDataItemType();
			if (dataItems.equals(OSDiDataItemType.DI_PROBABILITY)) {
				StandardParameter.PROBABILITY.addToModel(model, ParameterFactory.getParameterInstance((OSDiDESModel)model, riskWrapper, ParameterGroup.RISK));
			}
			else if (dataItems.equals(OSDiDataItemType.DI_PROPORTION)) {
				StandardParameter.PROPORTION.addToModel(model, ParameterFactory.getParameterInstance((OSDiDESModel)model, riskWrapper, ParameterGroup.RISK));
			}
			else if (dataItems.equals(OSDiDataItemType.DI_RELATIVE_RISK)) {
				StandardParameter.RELATIVE_RISK.addToModel(model, ParameterFactory.getParameterInstance((OSDiDESModel)model, riskWrapper, ParameterGroup.RISK));
			}

		}
	}
	
}
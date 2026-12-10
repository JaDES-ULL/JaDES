package es.ull.simulation.hta.osdi.des.factories;

import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;

import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.des.OSDiDESModel;
import es.ull.simulation.hta.osdi.des.OSDiDisease;
import es.ull.simulation.hta.osdi.des.OSDiDiseaseProgression;
import es.ull.simulation.hta.osdi.des.TargetEpisodePathways;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionType;
import es.ull.simulation.hta.osdi.ontology.ClinicalProgressionWrapper;
import es.ull.simulation.hta.osdi.ontology.DiseaseWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty;
import es.ull.simulation.hta.osdi.ontology.ParameterWrapper;
import es.ull.simulation.hta.osdi.ontology.PopulationWrapper;
import es.ull.simulation.hta.osdi.ontology.ProgressionCombinationRuleWrapper;
import es.ull.simulation.hta.progression.DiseaseProgression;
import es.ull.simulation.hta.progression.DiseaseProgressionPathway;

/**
 * Allows the creation of a {@link StandardDisease} based on the information stored in the ontology
 * @author Iván Castilla Rodríguez
 * @author David Prieto González
 */
public interface DiseaseFactory extends DESModelComponentFactory {
	final static OSDiLogger log = OSDiLogger.getLogger(DiseaseFactory.class);

	/**
	 * Creates an instance of a disease from the information stored in the ontology. The population is required because some parameters are population-dependant; 
	 * e.g. initial proportion of manifestations should be related both to a manifestation and a population.
	 * @param model Common parameters repository
	 * @param diseaseIRI Name of the disease, used as IRI in the ontology
	 * @param populationIRI Name of the population, used as IRI in the ontology. 
	 * @return An instance of a disease 
	 * @throws MalformedOSDiModelException 
	 * @throws UnsupportedOSDiFeatureException 
	 */
	public static OSDiDisease getDiseaseInstance(OSDiDESModel model, DiseaseWrapper diseaseWrapper, PopulationWrapper populationWrapper) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		final OSDiDisease disease = new OSDiDisease(model, diseaseWrapper);
		// The combination rules are read in their canonical form since phase 8: sequential rules are pathways (8.3), and the members of alternative
		// rules are chosen when the patient enters their context (8.4). Coexistent rules impose nothing
		// Build developments
		final Set<ClinicalProgressionWrapper> developments = diseaseWrapper.getDevelopments();
		for (ClinicalProgressionWrapper developmentWrapper : developments) {
			DevelopmentFactory.getDevelopmentInstance(model, developmentWrapper, disease);
			// TODO(P-17): developments are not simulated yet in the DES, so their payoffs and effects are not applied
			if (!developmentWrapper.getCosts().isEmpty() || !developmentWrapper.getStrategies().isEmpty()
				|| !developmentWrapper.getUtilities().isEmpty() || !developmentWrapper.getEffects().isEmpty()) {
				log.warn("The costs, utilities and effects of the development " + developmentWrapper.getShortName() + " are ignored by the DES.");
			}
		}
		// Build manifestations
		final Set<ClinicalProgressionWrapper> progressions = diseaseWrapper.getManifestations();
		for (ClinicalProgressionWrapper progressionWrapper : progressions) {
			DiseaseProgressionFactory.getDiseaseProgressionInstance(model, progressionWrapper, disease, populationWrapper);
		}
		// Build stages
		final Set<ClinicalProgressionWrapper> stages = diseaseWrapper.getStages();
		for (ClinicalProgressionWrapper stageWrapper : stages) {
			DiseaseProgressionFactory.getDiseaseProgressionInstance(model, stageWrapper, disease, populationWrapper);
		}

		// Build progression pathways after creating all the manifestations and stages (before phase 8.4, the stages had no pathways)
		final Set<ClinicalProgressionWrapper> progressionsAndStages = new java.util.TreeSet<>(progressions);
		progressionsAndStages.addAll(stages);
		// The members of the alternative combination rules appear through the choice of the rule (see createAlternativeInstances)
		final Set<org.semanticweb.owlapi.model.IRI> alternativeMembers = new java.util.TreeSet<>();
		for (org.semanticweb.owlapi.model.IRI item : model.getOwlWrapper().getValues(model.getModelWrapper().getIndividualIRI(), es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.INCLUDES_MODEL_ITEM)) {
			if (model.getOwlWrapper().isInstanceOf(item, es.ull.simulation.hta.osdi.ontology.OSDiClass.ALTERNATIVE_COMBINATION_RULE) && model.getOwlWrapper().isProgressionCombinationRule(item)) {
				alternativeMembers.addAll(model.getOwlWrapper().getValues(item, es.ull.simulation.hta.osdi.ontology.OSDiObjectProperty.AFFECTS_PROGRESSION_ELEMENT));
			}
		}
		for (ClinicalProgressionWrapper progressionWrapper : progressionsAndStages) {
			final DiseaseProgression progression = disease.getDiseaseProgression(progressionWrapper.getShortName());
			if (model.isTarget(progressionWrapper) && model.hasAcuteTarget()) {
				createTargetEpisodePathways(model, progressionWrapper, (OSDiDiseaseProgression) progression);
			}
			else {
				final ArrayList<DiseaseProgressionPathway> pathways = DiseaseProgressionRiskFactory.getPathwayInstances(model, (OSDiDiseaseProgression) progression);
				// Acute manifestations never get an initial proportion in the DES (see OSDiDiseaseProgression). A chronic target of the interventions
				// is present in every patient at time 0 (D1)
				final boolean hasInitialProportion = model.isTarget(progressionWrapper) || (!ClinicalProgressionType.ACUTE_MANIFESTATION.equals(progressionWrapper.getClinicalProgressionType())
					&& populationWrapper.getInitialProportions().containsKey(progressionWrapper));
				if (pathways.isEmpty() && !hasInitialProportion && !alternativeMembers.contains(progressionWrapper.getIndividualIRI())) {
					log.warn("The manifestation " + progressionWrapper.getShortName() + " has neither risk characterization nor initial proportion, so it will never occur in the DES.");
				}
			}
			// The exclusions of supersedesClinicalProgression are expressed by the canonical pathways since phase 8.3: the pathways towards the
			// superseding element end the superseded one and, in a one-way pair, the pathways towards the superseded element require the absence of
			// the superseding one (A9), so a symmetric pair does not block (C7)
		}
		// The transitions out of a progression without a new one (phase 8.3)
		DiseaseProgressionRiskFactory.createExitInstances(model, disease);
		// The members of the alternative combination rules (phase 8.4)
		DiseaseProgressionRiskFactory.createAlternativeInstances(model, disease);
		// The death transitions of the disease (phase 8.5)
		DiseaseProgressionRiskFactory.createDeathInstances(model, disease);
		return disease;
	}

	/**
	 * Creates the pathways of an acute manifestation that is the target of the interventions (decision D1 of docs/archive/osdi-1.3-design.md): every
	 * patient suffers an episode at time 0, and the next ones come from the frequency of the manifestation (hasFrequency) or, if it has none, from
	 * its risk (see {@link TargetEpisodePathways}). If the manifestation defines both, its risk is ignored with a warning, since every patient
	 * suffers its episodes.
	 * @param model The model
	 * @param targetWrapper The acute manifestation that the interventions target
	 * @param target The disease progression of the acute manifestation
	 * @throws MalformedOSDiModelException If the ontology is malformed
	 * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
	 */
	private static void createTargetEpisodePathways(OSDiDESModel model, ClinicalProgressionWrapper targetWrapper, OSDiDiseaseProgression target) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
		TargetEpisodePathways.createFirstEpisodePathway(model, target);
		final Optional<ParameterWrapper> frequency = model.getModelWrapper().getWrapperForPropertyAs(targetWrapper.getIndividualIRI(), OSDiObjectProperty.HAS_FREQUENCY, ParameterWrapper.class);
		if (frequency.isPresent()) {
			if (!targetWrapper.getProgressionRisks().isEmpty()) {
				log.warn("The acute manifestation " + targetWrapper.getShortName() + ", the target of the interventions, defines both a frequency (" + frequency.get().getShortName()
					+ ") and a risk (" + targetWrapper.getProgressionRisks() + "). Every patient suffers its episodes, so the risk is ignored and the next episodes come from the frequency.");
			}
			TargetEpisodePathways.createFrequencyPathway(model, target, frequency.get());
		}
		else if (DiseaseProgressionRiskFactory.getPathwayInstances(model, target).isEmpty()) {
			log.warn("The acute manifestation " + targetWrapper.getShortName() + ", the target of the interventions, defines neither a frequency nor a risk, so every patient only suffers the episode at time 0.");
		}
	}
}

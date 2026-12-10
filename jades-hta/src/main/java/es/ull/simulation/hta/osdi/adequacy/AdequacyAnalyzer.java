package es.ull.simulation.hta.osdi.adequacy;

import java.util.List;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.ModelWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;

/**
 * Analyzes which types of model can represent the knowledge of a model of OSDi (phase 6 of docs/archive/osdi-1.4-transitions-plan.md). It validates
 * and normalizes the model, finds the features of its knowledge ({@link FeatureExtractor}) and compares them with the profile of each type
 * of model ({@link GeneratorProfile}): the type is adequate, adequate with approximations (which ones, with their assumptions and evidence),
 * or not adequate (because of which features).
 * <p>
 * The class of the individual of the model (e.g., DecisionTreeModel) is ignored: it is only the type of model that the user requests by
 * default, and the report gives the verdict for every type, so the type can also be chosen after the analysis. The analyzer does not reject
 * anything because of the features: the generators decide what to do with the report.
 * </p>
 * @author Iván Castilla Rodríguez
 */
public final class AdequacyAnalyzer {

	private AdequacyAnalyzer() {
	}

	/**
	 * Analyzes the adequacy of every type of model ({@link GeneratorProfile#ALL}) for the knowledge of a model
	 * @param wrap The wrapper of the ontology
	 * @param modelIRI The individual of the model, which delimits the knowledge to analyze (its class is ignored)
	 * @return The verdict for each type of model
	 * @throws MalformedOSDiModelException If the conceptual validator finds errors in the knowledge
	 */
	public static AdequacyReport analyze(OSDiWrapper wrap, IRI modelIRI) throws MalformedOSDiModelException {
		return analyze(wrap, modelIRI, GeneratorProfile.ALL);
	}

	/**
	 * Analyzes the adequacy of some types of model for the knowledge of a model
	 * @param wrap The wrapper of the ontology
	 * @param modelIRI The individual of the model, which delimits the knowledge to analyze (its class is ignored)
	 * @param profiles The profiles of the types of model to analyze
	 * @return The verdict for each type of model
	 * @throws MalformedOSDiModelException If the conceptual validator finds errors in the knowledge
	 */
	public static AdequacyReport analyze(OSDiWrapper wrap, IRI modelIRI, List<GeneratorProfile> profiles) throws MalformedOSDiModelException {
		return new AdequacyReport(FeatureExtractor.extract(wrap, modelIRI), profiles);
	}

	/**
	 * Analyzes the adequacy of every type of model for the knowledge of a model
	 * @param modelWrapper The model, which delimits the knowledge to analyze (its type is ignored)
	 * @return The verdict for each type of model
	 * @throws MalformedOSDiModelException If the conceptual validator finds errors in the knowledge
	 */
	public static AdequacyReport analyze(ModelWrapper modelWrapper) throws MalformedOSDiModelException {
		return analyze(modelWrapper.getOSDiWrapper(), modelWrapper.getIndividualIRI());
	}
}

package es.ull.simulation.hta.osdi.adequacy;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import es.ull.simulation.hta.osdi.ontology.OSDiClass;

/**
 * The capabilities of a type of model: how it represents each feature of the knowledge ({@link KnowledgeFeature}). The profiles are the target
 * ones of version 1.4 (phase 6 of docs/archive/osdi-1.4-transitions-plan.md): the decision trees reach theirs in phase 7 and the discrete event
 * simulation in phase 8. Each profile is mirrored in
 * docs/generators/&lt;type&gt;.md, which explains the assumptions.
 * @author Iván Castilla Rodríguez
 */
public final class GeneratorProfile {
	/** Decision trees exported to Excel (docs/generators/decision-tree.md) */
	public static final GeneratorProfile DECISION_TREE = new GeneratorProfile("Decision tree", OSDiClass.DECISION_TREE_MODEL, true, profile(
		FeatureSupport.supported("a branch at the root for each initial state"),
		FeatureSupport.approximated("probabilities over the whole horizon; the temporal order is lost"),
		FeatureSupport.approximated("nested branches, without times"),
		FeatureSupport.unsupported(),
		FeatureSupport.approximated("expected number of episodes times the payoffs of an episode"),
		FeatureSupport.supported("the path is the history"),
		FeatureSupport.approximated("age windows"),
		FeatureSupport.unsupported(),
		// An attribute is a characteristic of each individual, and a tree is not an individual model: the mean value would be a weak analysis (phase 7.6)
		FeatureSupport.unsupported(),
		FeatureSupport.approximated("death transitions with a risk over time reduce the life expectancy, with a constant rate; those triggered by an event are a branch of death at the event; those with a lifetime probability within a window of ages, a branch of death at the start of the window")));
	/** Markov models: there is no generator yet, so the profile is only informative (docs/generators/markov.md) */
	public static final GeneratorProfile MARKOV = new GeneratorProfile("Markov model", OSDiClass.MARKOV_MODEL, false, profile(
		FeatureSupport.supported(),
		FeatureSupport.supported("per cycle"),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.approximated("probability of an episode per cycle"),
		FeatureSupport.approximated("tunnel states, with an explosion of the number of states"),
		FeatureSupport.supported("tables per cycle"),
		FeatureSupport.approximated("tunnel states"),
		FeatureSupport.approximated("mean values of the cohort"),
		FeatureSupport.supported()));
	/** Discrete event simulation (docs/generators/des.md) */
	public static final GeneratorProfile DISCRETE_EVENT_SIMULATION = new GeneratorProfile("Discrete event simulation", OSDiClass.DISCRETE_EVENT_SIMULATION_MODEL,
		true, profile(
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported(),
		FeatureSupport.supported()));
	/** All the profiles, from the simplest type of model to the most expressive one */
	public static final List<GeneratorProfile> ALL = List.of(DECISION_TREE, MARKOV, DISCRETE_EVENT_SIMULATION);

	private final String name;
	private final OSDiClass modelClass;
	private final boolean generatorAvailable;
	private final Map<KnowledgeFeature, FeatureSupport> supports;

	private GeneratorProfile(String name, OSDiClass modelClass, boolean generatorAvailable, Map<KnowledgeFeature, FeatureSupport> supports) {
		this.name = name;
		this.modelClass = modelClass;
		this.generatorAvailable = generatorAvailable;
		this.supports = Collections.unmodifiableMap(supports);
	}

	/** Builds the supports of a profile, in the order of the features (F1 to F10) */
	private static Map<KnowledgeFeature, FeatureSupport> profile(FeatureSupport... supports) {
		final KnowledgeFeature[] features = KnowledgeFeature.values();
		if (supports.length != features.length) {
			throw new IllegalArgumentException("A profile must declare the support of the " + features.length + " features");
		}
		final Map<KnowledgeFeature, FeatureSupport> result = new EnumMap<>(KnowledgeFeature.class);
		for (int i = 0; i < features.length; i++) {
			result.put(features[i], supports[i]);
		}
		return result;
	}

	/**
	 * Returns the profile of a type of model
	 * @param modelClass The class of the model in OSDi (e.g., DecisionTreeModel)
	 * @return the profile of the type of model, if there is one
	 */
	public static Optional<GeneratorProfile> forModelClass(OSDiClass modelClass) {
		return ALL.stream().filter(p -> p.modelClass == modelClass).findFirst();
	}

	/**
	 * Returns the name of the type of model
	 * @return the name of the type of model
	 */
	public String getName() {
		return name;
	}

	/**
	 * Returns the class of the model in OSDi
	 * @return the class of the model in OSDi
	 */
	public OSDiClass getModelClass() {
		return modelClass;
	}

	/**
	 * Returns true if JaDES has a generator for this type of model; otherwise, the profile is only informative
	 * @return true if JaDES has a generator for this type of model
	 */
	public boolean isGeneratorAvailable() {
		return generatorAvailable;
	}

	/**
	 * Returns how the type of model represents a feature
	 * @param feature The feature
	 * @return how the type of model represents the feature
	 */
	public FeatureSupport getSupport(KnowledgeFeature feature) {
		return supports.get(feature);
	}

	@Override
	public String toString() {
		return name;
	}
}

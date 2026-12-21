package es.ull.simulation.hta.osdi.decisiontree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

/**
 * Catalog of the test cases for the decision trees generated from OSDi. Every case points to an experiment of one of the test 
 * ontologies (OSDi_test_tree_*.ttl) and states what the generated tree must represent:
 * <ul>
 * <li>its leaves: every feasible combination of developments and manifestations, with its probability (see {@link #leaf(double, String...)});</li> 
 * <li>its outcomes: expected cost, life years and QALYs for the assessed and the comparator interventions.</li>
 * </ul>
 * The expected values do not come from the generator. They were computed independently, by enumerating the combinations of 
 * progressions of each model and computing the payoffs of each combination from the values of the ontology:
 * life years = max(0, LE / increased mortality rate - life expectancy reduction); annual costs and disutilities apply while the patient 
 * is alive and within the onset and end ages of the progression; one-time costs and disutilities apply once. With discount rate r, 
 * an annual payoff x that lasts n years and starts at year s is worth x * (1 - (1 + r)^-n) / r / (1 + r)^s (Excel's PV).
 * <p>
 * Common values (unless the model states otherwise): life expectancy 65 (80 for newborns), base utility 0.85, annual cost of the 
 * disease 1000, annual cost of the assessed intervention 100, no discount.
 * </p>
 * <p>
 * Some cases are marked with a {@link KnownIssue}: according to a review of the code, the generator does not yet produce the expected 
 * result for them. They are run by separate test methods, tagged as "known-issue", so that they can be excluded 
 * (<code>mvn test -DexcludedGroups=known-issue</code>). When an issue is fixed, simply remove the mark from the case.
 * </p>
 */
public final class DecisionTreeCatalog {
    /** Test ontology with different combinations of developments */
    public static final String DEVELOPMENTS = "/OSDi_test_tree_developments.ttl";
    /** Test ontology with different combinations of manifestations and developments */
    public static final String MANIFESTATIONS = "/OSDi_test_tree_manifestations.ttl";
    /** Test ontology with models that test one feature of costs, utilities, life expectancy or effects */
    public static final String PAYOFFS = "/OSDi_test_tree_payoffs.ttl";
    /** Test ontology with models that combine several features */
    public static final String SCENARIOS = "/OSDi_test_tree_scenarios.ttl";
    /** Test ontology with models whose elements have pathways (phase 7 of docs/archive/osdi-1.4-transitions-plan.md) */
    public static final String PATHWAYS = "/OSDi_test_tree_pathways.ttl";
    /** Test ontology with models that must be rejected */
    public static final String MALFORMED = "/OSDi_test_tree_malformed.ttl";
    /** The basic test ontology, also used by other tests */
    public static final String BASIC = "/OSDi_test.ttl";
    /** Key of the leaf where no development or manifestation appears */
    public static final String NO_PROGRESSION = "";
    /** Key of the leaf that represents the death at the onset of the disease */
    public static final String DEATH = "DEATH";

    /**
     * Reasons why the current generator is not expected to produce the right tree for a case.
     * <p>
     * A case marked with a known issue (see {@link TreeCase#knownIssue} and {@link TreeCase#knownOutcomesIssue}) is not checked by the regular
     * tests, but by the "...KnownIssues" tests, which are tagged as "known-issue" and are expected to fail until the defect is fixed. This way,
     * a defect can be documented with a test case before fixing it. Once fixed, the mark is removed from the case and its value from this enum.
     * </p>
     * There are no known issues at the moment, so the enum is empty and the "...KnownIssues" tests have no cases to run.
     */
    public enum KnownIssue {
        ;

        private final String description;

        private KnownIssue(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * A probability and the developments and manifestations that are active in a leaf of the tree 
     */
    public record Leaf(double probability, boolean death, String... progressions) {
    }

    /**
     * A decision tree model that must be generated correctly
     * @param ontology The resource with the ontology
     * @param experiment The name of the experiment
     * @param title What the case tests
     * @param leaves The expected leaves of each arm of the tree: the key identifies the developments and manifestations that are active 
     * in the leaf (names sorted and joined with '+'); the value is the probability of the leaf for the comparator intervention
     * @param assessed Expected cost, life years and QALYs for the assessed intervention (null if they are not checked)
     * @param comparator Expected cost, life years and QALYs for the comparator intervention (null if they are not checked)
     * @param structureIssue The reason why the leaves are not expected to be right with the current generator (null if they are)
     * @param outcomesIssue The reason why the outcomes are not expected to be right with the current generator (null if they are)
     * @param assessedLeaves The expected leaves of the arm of the assessed intervention, when they differ from those of the comparator (e.g., when the
     * intervention replaces a strategy with outcomes or adverse events); null if both arms have the same leaves
     */
    public record TreeCase(String ontology, String experiment, String title, Map<String, Double> leaves, double[] assessed, double[] comparator, 
            KnownIssue structureIssue, KnownIssue outcomesIssue, Map<String, Double> assessedLeaves) {

        /** Marks the case: neither its leaves nor its outcomes are expected to be right with the current generator */
        public TreeCase knownIssue(KnownIssue issue) {
            return new TreeCase(ontology, experiment, title, leaves, assessed, comparator, issue, issue, assessedLeaves);
        }

        /** Marks the case: its leaves are expected to be right, but not its outcomes */
        public TreeCase knownOutcomesIssue(KnownIssue issue) {
            return new TreeCase(ontology, experiment, title, leaves, assessed, comparator, structureIssue, issue, assessedLeaves);
        }

        /** Declares the leaves of the arm of the assessed intervention, when they differ from those of the comparator */
        public TreeCase withAssessedLeaves(Map<String, Double> assessedLeaves) {
            return new TreeCase(ontology, experiment, title, leaves, assessed, comparator, structureIssue, outcomesIssue, assessedLeaves);
        }

        @Override
        public final String toString() {
            return experiment + ": " + title;
        }
    }

    /**
     * A model that must be rejected when generating the decision tree
     * @param ontology The resource with the ontology
     * @param experiment The name of the experiment
     * @param title What the case tests
     * @param expectedException The exception that must be thrown
     */
    /**
     * A model that must be rejected
     * @param ontology The resource with the ontology
     * @param experiment The name of the experiment
     * @param title What the case tests
     * @param expectedException The type of the exception that must be thrown
     * @param expectedMessage A fragment of the message of the exception, which checks that the model is rejected for the right reason
     */
    public record MalformedCase(String ontology, String experiment, String title, Class<? extends Exception> expectedException, String expectedMessage) {
        @Override
        public final String toString() {
            return experiment + ": " + title;
        }
    }

    private DecisionTreeCatalog() {
    }

    /**
     * Creates a leaf where the specified developments and manifestations are active
     * @param probability Probability of the leaf for the comparator intervention
     * @param progressions Names of the active developments and manifestations (without the prefix of the case). None if no progression appears
     * @return a leaf
     */
    static Leaf leaf(double probability, String... progressions) {
        return new Leaf(probability, false, progressions);
    }

    /**
     * Creates the leaf that represents the death at the onset of the disease
     * @param probability Probability of the leaf for the comparator intervention
     * @return a leaf
     */
    static Leaf death(double probability) {
        return new Leaf(probability, true);
    }

    /**
     * Creates the expected leaves of a tree
     * @param prefix Common prefix of the names of the individuals of the case
     * @param leaves The leaves
     * @return A map from the key of each leaf to its probability
     */
    static Map<String, Double> leaves(String prefix, Leaf... leaves) {
        final Map<String, Double> map = new TreeMap<>();
        for (Leaf leaf : leaves) {
            final String key = leaf.death() ? DEATH : leafKey(Arrays.stream(leaf.progressions()).map(name -> prefix + name).collect(Collectors.toList()));
            if (map.put(key, leaf.probability()) != null) {
                throw new IllegalArgumentException("Duplicated leaf: " + key);
            }
        }
        return map;
    }

    /**
     * Creates the key that identifies a leaf from the names of the developments and manifestations that are active in it
     * @param progressions Names of the active developments and manifestations
     * @return The names, sorted and joined with '+'
     */
    public static String leafKey(List<String> progressions) {
        return progressions.stream().sorted().collect(Collectors.joining("+"));
    }

    /** Expected cost, life years and QALYs of an intervention */
    private static double[] outcomes(double cost, double lifeYears, double qalys) {
        return new double[] {cost, lifeYears, qalys};
    }

    private static TreeCase tc(String ontology, String experiment, String title, Map<String, Double> leaves, double[] assessed, double[] comparator) {
        return new TreeCase(ontology, experiment, title, leaves, assessed, comparator, null, null, null);
    }

    /**
     * Returns all the cases of the catalog
     * @return all the cases of the catalog
     */
    public static List<TreeCase> allCases() {
        final List<TreeCase> cases = new ArrayList<>();

        // ---- Structure: developments ----
        // The disease defines neither developments nor manifestations.
        cases.add(tc(DEVELOPMENTS, "TT_S01_Experiment", "No progression: each arm is a single payoff",
                leaves("TT_S01_", leaf(1.0)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // One development not affected by any rule: it either appears (0.3) or not.
        cases.add(tc(DEVELOPMENTS, "TT_S02_Experiment", "Single development with risk",
                leaves("TT_S02_", leaf(0.3, "DevA"), leaf(0.7)),
                outcomes(76450.0, 62.0, 51.05), outcomes(70250.0, 62.0, 51.05)));
        // A development without risk that does not belong to a group of alternatives is always active: there is no chance node.
        cases.add(tc(DEVELOPMENTS, "TT_S03_Experiment", "Single development without risk (always active, no chance node)",
                leaves("TT_S03_", leaf(1.0, "DevA")),
                outcomes(88000.0, 55.0, 41.25), outcomes(82500.0, 55.0, 41.25)));
        // Developments not affected by any rule are independent: 4 combinations.
        cases.add(tc(DEVELOPMENTS, "TT_S04_Experiment", "Two coexistent developments (no rule)",
                leaves("TT_S04_", leaf(0.15, "DevA", "DevB"), leaf(0.15, "DevA"), leaf(0.35, "DevB"), leaf(0.35)),
                outcomes(83790.0, 60.6, 48.38), outcomes(77730.0, 60.6, 48.38)));
        // Same as S04, but the developments are grouped by an explicit CoexistentCombinationRule.
        cases.add(tc(DEVELOPMENTS, "TT_S05_Experiment", "Two coexistent developments (explicit coexistent rule)",
                leaves("TT_S05_", leaf(0.15, "DevA", "DevB"), leaf(0.15, "DevA"), leaf(0.35, "DevB"), leaf(0.35)),
                outcomes(83790.0, 60.6, 48.38), outcomes(77730.0, 60.6, 48.38)));
        // Three mutually exclusive developments whose probabilities sum 1.
        cases.add(tc(DEVELOPMENTS, "TT_S06_Experiment", "Three alternative developments",
                leaves("TT_S06_", leaf(0.5, "DevA"), leaf(0.3, "DevB"), leaf(0.2, "DevC")),
                outcomes(86520.0, 58.8, 46.055), outcomes(80640.0, 58.8, 46.055)));
        // Two mutually exclusive developments plus a 'none of them' option (0.2).
        cases.add(tc(DEVELOPMENTS, "TT_S07_Experiment", "Alternative developments with null progression",
                leaves("TT_S07_", leaf(0.5, "DevA"), leaf(0.3, "DevB"), leaf(0.2)),
                outcomes(83920.0, 58.8, 46.315), outcomes(78040.0, 58.8, 46.315)));
        // Two independent sets of alternatives: {DevA, DevB (default)} x {DevC, DevD}.
        cases.add(tc(DEVELOPMENTS, "TT_S08_Experiment", "Two sets of alternative developments",
                leaves("TT_S08_", leaf(0.18, "DevA", "DevC"), leaf(0.42, "DevA", "DevD"), leaf(0.12, "DevB", "DevC"), leaf(0.28, "DevB", "DevD")),
                outcomes(94422.0, 57.4, 43.5238), outcomes(88682.0, 57.4, 43.5238)));
        // DevE is independent of the set of alternatives {DevA, DevB, none}.
        cases.add(tc(DEVELOPMENTS, "TT_S09_Experiment", "Coexistent development plus alternative developments with null progression",
                leaves("TT_S09_", leaf(0.2, "DevA", "DevE"), leaf(0.3, "DevA"), leaf(0.12, "DevB", "DevE"), leaf(0.18, "DevB"), leaf(0.08, "DevE"),
                    leaf(0.12)),
                outcomes(92176.0, 58.08, 43.891), outcomes(86368.0, 58.08, 43.891)));
        // The disease may cause sudden death (0.1); survivors may suffer DevA.
        cases.add(tc(DEVELOPMENTS, "TT_S10_Experiment", "Instant death at the onset of the disease plus one development",
                leaves("TT_S10_", death(0.1), leaf(0.27, "DevA"), leaf(0.63)),
                outcomes(69305.0, 55.8, 45.945), outcomes(63725.0, 55.8, 45.945)));
        // DevA has no risk and is not affected by any rule, so it is always active; DevB (0.5) either appears or not.
        cases.add(tc(DEVELOPMENTS, "TT_S20_Experiment", "Always active development (no risk) plus a coexistent development with risk",
                leaves("TT_S20_", leaf(0.5, "DevA", "DevB"), leaf(0.5, "DevA")),
                outcomes(96250.0, 55.0, 39.875), outcomes(90750.0, 55.0, 39.875)));
        // Same as S20, but with an explicit CoexistentCombinationRule: DevA is still always active.
        cases.add(tc(DEVELOPMENTS, "TT_S21_Experiment", "Always active development (no risk) plus a development with risk (explicit coexistent rule)",
                leaves("TT_S21_", leaf(0.5, "DevA", "DevB"), leaf(0.5, "DevA")),
                outcomes(96250.0, 55.0, 39.875), outcomes(90750.0, 55.0, 39.875)));
        // DevA is always active; DevC has no risk but belongs to a group of alternatives, so it takes the remaining probability.
        cases.add(tc(DEVELOPMENTS, "TT_S24_Experiment", "Always active development (no risk) plus alternative developments, one of them without risk",
                leaves("TT_S24_", leaf(0.5, "DevA", "DevB"), leaf(0.5, "DevA", "DevC")),
                outcomes(101750.0, 55.0, 39.325), outcomes(96250.0, 55.0, 39.325)));
        // Sub-developments (P-73): the risk of a sub-development is the proportion of its parent, its context, that presents it (OSDi-A22). No
        // discount; 65 life years; base cost 1000 per year (+ 100 in the assessed arm). Annual cost of the developments:
        // S26: 0.3 * 1000 (Severe) + 0.7 * 100 (Mild) + 0.18 * 500 (SevereA) + 0.12 * 200 (SevereB) + 0.09 * 300 (ManX) = 511; QALYs: 55.25 - 0.18 * 0.1 * 65
        cases.add(tc(DEVELOPMENTS, "TT_S26_Experiment", "Sub-developments: alternative developments within an alternative development, with a manifestation",
                leaves("TT_S26_", leaf(0.09, "Severe", "SevereA", "ManX"), leaf(0.09, "Severe", "SevereA"), leaf(0.12, "Severe", "SevereB"), leaf(0.7, "Mild")),
                outcomes(104715.0, 65.0, 54.08), outcomes(98215.0, 65.0, 54.08)));
        // S27: 0.4 * 1000 (DevA) + 0.4 * 500 (DevA1, always with DevA) + 0.2 * 200 (DevA2) = 640
        cases.add(tc(DEVELOPMENTS, "TT_S27_Experiment", "Sub-developments: one without risk, always present with its parent, and another one with risk",
                leaves("TT_S27_", leaf(0.2, "DevA", "DevA1", "DevA2"), leaf(0.2, "DevA", "DevA1"), leaf(0.6)),
                outcomes(113100.0, 65.0, 55.25), outcomes(106600.0, 65.0, 55.25)));
        // S28: DevC appears once with DevA or DevB: (1 - 0.6 * 0.5) * 0.5 = 0.35. 0.4 * 1000 + 0.5 * 500 + 0.35 * 200 = 720
        cases.add(tc(DEVELOPMENTS, "TT_S28_Experiment", "Sub-developments: a sub-development of two coexistent developments appears once with any of them",
                leaves("TT_S28_", leaf(0.1, "DevA", "DevB", "DevC"), leaf(0.1, "DevA", "DevB"), leaf(0.1, "DevA", "DevC"), leaf(0.1, "DevA"),
                    leaf(0.15, "DevB", "DevC"), leaf(0.15, "DevB"), leaf(0.3)),
                outcomes(118300.0, 65.0, 55.25), outcomes(111800.0, 65.0, 55.25)));
        // S29: 0.5 * 1000 + 0.25 * 500 + 0.125 * 200 = 650
        cases.add(tc(DEVELOPMENTS, "TT_S29_Experiment", "Sub-developments: three levels",
                leaves("TT_S29_", leaf(0.125, "DevA", "DevA1", "DevA1x"), leaf(0.125, "DevA", "DevA1"), leaf(0.25, "DevA"), leaf(0.5)),
                outcomes(113750.0, 65.0, 55.25), outcomes(107250.0, 65.0, 55.25)));
        // S30: 0.4 * 1000 (DevA) + 0.6 * 500 (DevB) + 0.2 * 200 (DevA1) = 740
        cases.add(tc(DEVELOPMENTS, "TT_S30_Experiment", "Sub-developments: a coexistent sub-development of a member of an alternative rule",
                leaves("TT_S30_", leaf(0.2, "DevA", "DevA1"), leaf(0.2, "DevA"), leaf(0.6, "DevB")),
                outcomes(119600.0, 65.0, 55.25), outcomes(113100.0, 65.0, 55.25)));
        // S31: the initial proportion of DevA1 (0.4) is a proportion within DevA (0.5). 0.5 * 1000 + 0.2 * 500 = 600
        cases.add(tc(DEVELOPMENTS, "TT_S31_Experiment", "Sub-developments: the initial proportion of a sub-development is a proportion within its parent",
                leaves("TT_S31_", leaf(0.2, "DevA", "DevA1"), leaf(0.3, "DevA"), leaf(0.5)),
                outcomes(110500.0, 65.0, 55.25), outcomes(104000.0, 65.0, 55.25)));
        // S32: the interventions target DevA, so the tree starts with the patients that present it, and its sub-development DevA1 (0.5) is decided within
        // it; the independent DevB is excluded. (1000 + 1000 + 0.5 * 500) * 65 = 146250
        cases.add(tc(DEVELOPMENTS, "TT_S32_Experiment", "Sub-developments: the interventions target a development, whose sub-developments are decided within it",
                leaves("TT_S32_", leaf(0.5, "DevA", "DevA1"), leaf(0.5, "DevA")),
                outcomes(152750.0, 65.0, 55.25), outcomes(146250.0, 65.0, 55.25)));

        // ---- Structure: manifestations and their relationship with developments ----
        // Manifestations not linked to any development and not affected by any rule are independent.
        cases.add(tc(MANIFESTATIONS, "TT_S11_Experiment", "Two coexistent manifestations without developments",
                leaves("TT_S11_", leaf(0.1, "ManX", "ManY"), leaf(0.1, "ManX"), leaf(0.4, "ManY"), leaf(0.4)),
                outcomes(80195.0, 64.0, 52.126), outcomes(73795.0, 64.0, 52.126)));
        // Two mutually exclusive manifestations plus 'none of them' (0.2).
        cases.add(tc(MANIFESTATIONS, "TT_S12_Experiment", "Alternative manifestations with null progression, without developments",
                leaves("TT_S12_", leaf(0.5, "ManY"), leaf(0.3, "ManZ"), leaf(0.2)),
                outcomes(85100.0, 64.0, 51.73), outcomes(78700.0, 64.0, 51.73)));
        // ManX is independent of the set of alternatives {ManY, ManZ, none}: 6 combinations.
        cases.add(tc(MANIFESTATIONS, "TT_S13_Experiment", "Coexistent manifestation plus alternative manifestations",
                leaves("TT_S13_", leaf(0.2, "ManX", "ManY"), leaf(0.3, "ManY"), leaf(0.12, "ManX", "ManZ"), leaf(0.18, "ManZ"), leaf(0.08, "ManX"),
                    leaf(0.12)),
                outcomes(88940.0, 64.0, 50.962), outcomes(82540.0, 64.0, 50.962)));
        // ManY is a sub-progression of DevA: it can only appear together with DevA.
        cases.add(tc(MANIFESTATIONS, "TT_S14_Experiment", "Development with a linked manifestation",
                leaves("TT_S14_", leaf(0.15, "DevA", "ManY"), leaf(0.15, "DevA"), leaf(0.7)),
                outcomes(78512.5, 62.0, 50.555), outcomes(72312.5, 62.0, 50.555)));
        // Same knowledge as S14, declared from the manifestation (ManY isSubProgressionOf DevA, the inverse of hasSubProgression): same tree
        // and outcomes as S14.
        cases.add(tc(MANIFESTATIONS, "TT_S25_Experiment", "Development with a linked manifestation declared with isSubProgressionOf",
                leaves("TT_S25_", leaf(0.15, "DevA", "ManY"), leaf(0.15, "DevA"), leaf(0.7)),
                outcomes(78512.5, 62.0, 50.555), outcomes(72312.5, 62.0, 50.555)));
        // ManY only appears with DevA and ManZ only with DevB: 9 combinations.
        cases.add(tc(MANIFESTATIONS, "TT_S15_Experiment", "Two coexistent developments, each one with its own manifestation",
                leaves("TT_S15_", leaf(0.03, "DevA", "DevB", "ManY", "ManZ"), leaf(0.045, "DevA", "DevB", "ManY"), leaf(0.03, "DevA", "DevB", "ManZ"),
                    leaf(0.045, "DevA", "DevB"), leaf(0.075, "DevA", "ManY"), leaf(0.075, "DevA"), leaf(0.14, "DevB", "ManZ"),
                    leaf(0.21, "DevB"), leaf(0.35)),
                outcomes(89996.5, 60.6, 47.4114), outcomes(83936.5, 60.6, 47.4114)));
        // DevA (0.6) may lead to ManY; DevB (default, 0.4) may lead to ManZ.
        cases.add(tc(MANIFESTATIONS, "TT_S16_Experiment", "Alternative developments, each one with its own manifestation",
                leaves("TT_S16_", leaf(0.3, "DevA", "ManY"), leaf(0.3, "DevA"), leaf(0.16, "DevB", "ManZ"), leaf(0.24, "DevB")),
                outcomes(94501.0, 57.4, 42.8896), outcomes(88761.0, 57.4, 42.8896)));
        // ManX appears whatever the development; ManY only with DevA: 6 combinations.
        cases.add(tc(MANIFESTATIONS, "TT_S17_Experiment", "Development with a linked manifestation plus an independent manifestation",
                leaves("TT_S17_", leaf(0.03, "DevA", "ManX", "ManY"), leaf(0.03, "DevA", "ManX"), leaf(0.12, "DevA", "ManY"), leaf(0.12, "DevA"),
                    leaf(0.14, "ManX"), leaf(0.56)),
                outcomes(80372.5, 62.0, 50.183), outcomes(74172.5, 62.0, 50.183)));
        // ManZ may appear if DevA, DevB or both are present (once): 7 combinations.
        cases.add(tc(MANIFESTATIONS, "TT_S18_Experiment", "Manifestation shared by two coexistent developments",
                leaves("TT_S18_", leaf(0.06, "DevA", "DevB", "ManZ"), leaf(0.09, "DevA", "DevB"), leaf(0.06, "DevA", "ManZ"), leaf(0.09, "DevA"),
                    leaf(0.14, "DevB", "ManZ"), leaf(0.21, "DevB"), leaf(0.35)),
                outcomes(89089.0, 60.6, 47.7744), outcomes(83029.0, 60.6, 47.7744)));
        // DevA (0.6) leads to ManY, ManZ or none of them; DevB (default) has no manifestations.
        cases.add(tc(MANIFESTATIONS, "TT_S19_Experiment", "Alternative developments, one of them with alternative manifestations",
                leaves("TT_S19_", leaf(0.3, "DevA", "ManY"), leaf(0.18, "DevA", "ManZ"), leaf(0.12, "DevA"), leaf(0.4, "DevB")),
                outcomes(94550.0, 57.4, 42.884), outcomes(88810.0, 57.4, 42.884)));
        // DevA has no risk, so it is always active; ManY (0.5) is a sub-progression of DevA.
        cases.add(tc(MANIFESTATIONS, "TT_S22_Experiment", "Always active development (no risk) with a linked manifestation",
                leaves("TT_S22_", leaf(0.5, "DevA", "ManY"), leaf(0.5, "DevA")),
                outcomes(94875.0, 55.0, 39.6), outcomes(89375.0, 55.0, 39.6)));
        // ManX is a sub-progression of DevB (0.5) without risk: it is always active when DevB is active.
        cases.add(tc(MANIFESTATIONS, "TT_S23_Experiment", "Development with a linked manifestation without risk",
                leaves("TT_S23_", leaf(0.5, "DevB", "ManX"), leaf(0.5)),
                outcomes(83025.0, 63.0, 51.11), outcomes(76725.0, 63.0, 51.11)));

        // ---- Costs, utilities, life expectancy and effects: one feature per case ----
        // A relative risk on a probability is applied to the equivalent rate: p' = 1 - (1 - 0.8)^0.5 = 0.552786404500042.
        // Assessed arm: cost = 71500 + 23000 p'; life years = 65 - 20 p'; QALYs = 55.25 - 35 p'
        cases.add(tc(PAYOFFS, "TT_P01_Experiment", "Intervention effect on a risk: relative risk (0.5), applied to the equivalent rate",
                leaves("TT_P01_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(84214.087303501, 53.944271910, 35.902475842), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P02_Experiment", "Intervention effect on a risk: difference (-0.3)",
                leaves("TT_P02_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(83000.0, 55.0, 37.75), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P03_Experiment", "Intervention effect on a risk: new value (0.25)",
                leaves("TT_P03_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(77250.0, 60.0, 46.5), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P04_Experiment", "Intervention effect on a cost: factor (x0.5)",
                leaves("TT_P04_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(71900.0, 49.0, 27.25), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P05_Experiment", "Intervention effect on a cost: difference (-300)",
                leaves("TT_P05_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(79100.0, 49.0, 27.25), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P06_Experiment", "Intervention effect on a disutility: difference (-0.1)",
                leaves("TT_P06_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(89900.0, 49.0, 30.85), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P07_Experiment", "Intervention effect on a life expectancy reduction: factor (x0.5)",
                leaves("TT_P07_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(106700.0, 57.0, 30.85), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P08_Experiment", "Intervention effect on a life expectancy reduction: difference (-5)",
                leaves("TT_P08_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(98300.0, 53.0, 29.05), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P09_Experiment", "Intervention effect on an increased mortality rate: factor (x0.75)",
                leaves("TT_P09_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(87100.0, 47.666666667, 26.65), outcomes(65000.0, 39.0, 22.75)));
        cases.add(tc(PAYOFFS, "TT_P10_Experiment", "One-time cost of a development",
                leaves("TT_P10_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(93900.0, 49.0, 27.25), outcomes(89000.0, 49.0, 27.25)));
        // Disutilities are added
        cases.add(tc(PAYOFFS, "TT_P11_Experiment", "One-time disutility of a development",
                leaves("TT_P11_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(89900.0, 49.0, 26.85), outcomes(85000.0, 49.0, 26.85)));
        // Annual disutilities take the maximum; one-time disutilities are always added
        cases.add(tc(PAYOFFS, "TT_P11_ExperimentMax", "One-time disutility of a development, with MAX combination of annual disutilities",
                leaves("TT_P11_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(89900.0, 49.0, 26.85), outcomes(85000.0, 49.0, 26.85)));
        cases.add(tc(PAYOFFS, "TT_P12_Experiment", "Utility (instead of disutility) of a development",
                leaves("TT_P12_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(89900.0, 49.0, 32.65), outcomes(85000.0, 49.0, 32.65)));
        cases.add(tc(PAYOFFS, "TT_P13_Experiment", "Costs and disutility of the intervention",
                leaves("TT_P13_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(91900.0, 49.0, 24.8), outcomes(85000.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P14_Experiment", "Cost from a different year (CPI update from 2013 to 2026)",
                leaves("TT_P14_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(100088.0, 49.0, 27.25), outcomes(95188.0, 49.0, 27.25)));
        cases.add(tc(PAYOFFS, "TT_P15_Experiment", "Discount rates (3% costs, 1.5% effects)",
                leaves("TT_P15_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(47451.073203228, 34.309426978, 18.746265035), outcomes(44920.518369566, 34.309426978, 18.746265035)));
        cases.add(tc(PAYOFFS, "TT_P16_ExperimentAdd", "Shared cost and disutility are added once per item (ADD)",
                leaves("TT_P16_", leaf(0.3, "DevA", "ManY"), leaf(0.3, "DevA"), leaf(0.4, "DevB")),
                outcomes(100750.0, 65.0, 49.4), outcomes(94250.0, 65.0, 49.4)));
        cases.add(tc(PAYOFFS, "TT_P16_ExperimentDistinct", "Shared cost and disutility are counted only once (ADD_DISTINCT)",
                leaves("TT_P16_", leaf(0.3, "DevA", "ManY"), leaf(0.3, "DevA"), leaf(0.4, "DevB")),
                outcomes(91000.0, 65.0, 51.35), outcomes(84500.0, 65.0, 51.35)));
        // No discount
        cases.add(tc(PAYOFFS, "TT_P17_Experiment", "Manifestation between two ages (newborns, 10 to 30 years)",
                leaves("TT_P17_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(98000.0, 80.0, 67.0), outcomes(90000.0, 80.0, 67.0)));
        // Costs and disutilities that start in the future must be discounted to the present
        cases.add(tc(PAYOFFS, "TT_P17_ExperimentDiscount", "Manifestation between two ages, with discount (3%)",
                leaves("TT_P17_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(38755.959046756, 30.200763446, 25.117137003), outcomes(35735.882702173, 30.200763446, 25.117137003)));
        cases.add(tc(PAYOFFS, "TT_P18_Experiment", "Manifestation from an onset age until death (newborns, from 10 years)",
                leaves("TT_P18_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(123000.0, 80.0, 64.5), outcomes(115000.0, 80.0, 64.5)));
        cases.add(tc(PAYOFFS, "TT_P19_Experiment", "One-time cost at the onset age of a manifestation, with discount (newborns)",
                leaves("TT_P19_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(35081.074577651, 30.200763446, 25.670648929), outcomes(32060.998233068, 30.200763446, 25.670648929)));
        // The onset is an age (30): for a population that starts at 20, it happens 10 years after the start of the model
        cases.add(tc(PAYOFFS, "TT_P20_Experiment", "One-time cost at the onset age of a manifestation, with discount (population starting at 20 years)",
                leaves("TT_P20_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(33158.415457451, 28.452891518, 24.184957791), outcomes(30313.126305614, 28.452891518, 24.184957791)));
        // Life expectancy is 80: costs and disutilities stop at death
        cases.add(tc(PAYOFFS, "TT_P21_Experiment", "Manifestation whose end age exceeds the life expectancy (newborns, 70 to 90 years)",
                leaves("TT_P21_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(93000.0, 80.0, 67.5), outcomes(85000.0, 80.0, 67.5)));
        // Life expectancy is 80: neither the annual payoffs nor the one-time cost of a manifestation that starts at 85 are accounted
        cases.add(tc(PAYOFFS, "TT_P22_Experiment", "Manifestation whose onset age exceeds the life expectancy (newborns, from 85 years)",
                leaves("TT_P22_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(88000.0, 80.0, 68.0), outcomes(80000.0, 80.0, 68.0)));
        // The population starts at 20: the annual payoffs are accounted from the start, and the one-time cost (at 10 years) is not accounted
        cases.add(tc(PAYOFFS, "TT_P23_Experiment", "Manifestation whose onset age is lower than the initial age of the population (population starting at 20 years, from 10 years)",
                leaves("TT_P23_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(104000.0, 65.0, 52.0), outcomes(97500.0, 65.0, 52.0)));
        // Assessed arm of P24-P27 (same payoffs as P01): cost = 71500 + 23000 p'; life years = 65 - 20 p'; QALYs = 55.25 - 35 p'.
        // Comparator arm: cost = 65000 + 25000 p; life years = 65 - 20 p; QALYs = 55.25 - 35 p
        // p' = 1 - (1 - 0.8)^0.25 = 0.331259695023
        cases.add(tc(PAYOFFS, "TT_P24_Experiment", "Intervention effect on a risk: hazard ratio (0.25), applied to the equivalent rate",
                leaves("TT_P24_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(79118.972985542, 58.374806100, 43.655910674), outcomes(85000.0, 49.0, 27.25)));
        // p' = 0.8 * 0.5 / (1 - 0.8 + 0.8 * 0.5) = 2/3
        cases.add(tc(PAYOFFS, "TT_P25_Experiment", "Intervention effect on a risk: odds ratio (0.5), applied to the odds",
                leaves("TT_P25_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(86833.333333333, 51.666666667, 31.916666667), outcomes(85000.0, 49.0, 27.25)));
        // The risk is a time to event T = 2, whose probability is 1 - e^(-1/T). The hazard ratio divides the time: T' = 2 / 0.5 = 4.
        // p = 1 - e^(-1/2) = 0.393469340287; p' = 1 - e^(-1/4) = 0.221199216929
        cases.add(tc(PAYOFFS, "TT_P26_Experiment", "Intervention effect on a time to event: hazard ratio (0.5), which divides the time",
                leaves("TT_P26_", leaf(0.3934693402873666, "Severe"), leaf(0.6065306597126334, "Normal")),
                outcomes(76587.581989358, 60.576015661, 47.508027407), outcomes(74836.733507184, 57.130613194, 41.478573090)));
        // Effects are applied in the order: replace, multiply, subtract. p' = 0.6 * 0.5 - 0.1 = 0.2
        cases.add(tc(PAYOFFS, "TT_P27_Experiment", "Several intervention effects on the same risk: new value (0.6), factor (x0.5) and difference (-0.1)",
                leaves("TT_P27_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(76100.0, 61.0, 48.25), outcomes(85000.0, 49.0, 27.25)));
        // Acute manifestations (P28-P32): ManA is a single episode within the lifetime, with a one-time cost (2000) and a one-time QALY loss (0.5). No discount.
        // Comparator arm with a risk p: cost = 65 * 1000 + 2000 p; life years = 65; QALYs = 0.85 * 65 - 0.5 p. Assessed arm: + 65 * 100 = 6500 of cost.
        // p = 0.2: cost = 65400 (71900); QALYs = 55.15
        cases.add(tc(PAYOFFS, "TT_P28_Experiment", "Acute manifestation with a risk, a one-time cost and a one-time QALY loss: one episode within the lifetime",
                leaves("TT_P28_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(71900.0, 65.0, 55.15), outcomes(65400.0, 65.0, 55.15)));
        // Same as P28: the annual cost (500) and the annual disutility (0.1) of an acute manifestation are ignored
        cases.add(tc(PAYOFFS, "TT_P29_Experiment", "Acute manifestation with annual payoffs, which are ignored with a warning",
                leaves("TT_P29_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(71900.0, 65.0, 55.15), outcomes(65400.0, 65.0, 55.15)));
        // P28 with a frequency (0.1 episodes per year, phase 11): the risk is the probability of the first episode, and the next ones happen with the
        // frequency (decision 3b of phase 5). The tree assumes the first episode in the middle of the window (option E2 of phase 7): the expected number
        // of episodes in the lifetime is E = 1 + 0.1 * 65 / 2 = 4.25 (6.5 before phase 7). Comparator: 65000 + 0.2 * 4.25 * 2000 = 66700;
        // QALYs 55.25 - 0.2 * 4.25 * 0.5 = 54.825. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P30_Experiment", "Acute manifestation with a risk and a frequency (0.1 episodes per year, no horizon): the one-time payoffs are multiplied by the expected number of episodes in the lifetime",
                leaves("TT_P30_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(73200.0, 65.0, 54.825), outcomes(66700.0, 65.0, 54.825)));
        // p = 1: cost = 65000 + 2000 = 67000 (73500); QALYs = 55.25 - 0.5 = 54.75
        cases.add(tc(PAYOFFS, "TT_P31_Experiment", "Acute manifestation without risk: the episode always happens",
                leaves("TT_P31_", leaf(1.0, "ManA")),
                outcomes(73500.0, 65.0, 54.75), outcomes(67000.0, 65.0, 54.75)));
        // p' = 0.2 * 0.5 = 0.1: cost = 65000 + 6500 + 200 = 71700; QALYs = 55.25 - 0.05 = 55.2
        cases.add(tc(PAYOFFS, "TT_P32_Experiment", "Intervention effect on the risk of an acute manifestation: factor (x0.5)",
                leaves("TT_P32_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(71700.0, 65.0, 55.2), outcomes(65400.0, 65.0, 55.15)));
        // Strategies (P33-P41). No discount; life years = 65 and QALYs = 0.85 * 65 = 55.25 in both arms, since the strategies have no utilities.
        // The costs of the strategies are added to the own costs of the disease (1000 per year). Assessed arm: + 100 per year.
        // Disease with S1 (follow-up, 200) and L1 (treatment, 300): comparator = 65 * 1500 = 97500
        cases.add(tc(PAYOFFS, "TT_P33_Experiment", "Strategy of the disease: its costs are added to the own costs of the disease",
                leaves("TT_P33_", leaf(1.0)),
                outcomes(104000.0, 65.0, 55.25), outcomes(97500.0, 65.0, 55.25)));
        // The new follow-up strategy S2 (50) replaces S1 and keeps L1: 65 * (1000 + 50 + 300 + 100) = 94250
        cases.add(tc(PAYOFFS, "TT_P34_Experiment", "Strategy replacement by type: a new follow-up strategy replaces the follow-up strategy of the disease and keeps its treatment strategy",
                leaves("TT_P34_", leaf(1.0)),
                outcomes(94250.0, 65.0, 55.25), outcomes(97500.0, 65.0, 55.25)));
        // S2 is assigned to a disease without strategies: 65 * (1000 + 50 + 100) = 74750
        cases.add(tc(PAYOFFS, "TT_P35_Experiment", "Strategy replacement on a health condition without strategies: the new strategy is assigned to it",
                leaves("TT_P35_", leaf(1.0)),
                outcomes(74750.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // T1: 10 per application, 1 every 730 hours = 12 per year, during 2 years = 240. T2 without guideline: 5 per year = 325.
        // Assessed: 65000 + 6500 + 240 + 325 = 72065
        cases.add(tc(PAYOFFS, "TT_P36_Experiment", "Costs of the health technologies of a strategy: with a guideline (frequency, period and duration) and without guideline",
                leaves("TT_P36_", leaf(1.0)),
                outcomes(72065.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // Only hasCount (3): 3 * 10 = 30 at the start. Assessed: 65000 + 6500 + 30 = 71530
        cases.add(tc(PAYOFFS, "TT_P37_Experiment", "Guideline with only a number of applications (hasCount): one-time cost at the start",
                leaves("TT_P37_", leaf(1.0)),
                outcomes(71530.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // 12 per year; L = MIN(2, 6 / 12) = 0.5 years: 6 * 10 = 60. Assessed: 71560
        cases.add(tc(PAYOFFS, "TT_P38_Experiment", "Guideline with frequency, duration and number of applications: the guideline ends with whatever comes first",
                leaves("TT_P38_", leaf(1.0)),
                outcomes(71560.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // 12 per year during [64, 66], limited by death at 65: 1 year * 12 * 10 = 120. Assessed: 71620
        cases.add(tc(PAYOFFS, "TT_P39_Experiment", "Guideline with a start offset: the applications after death are not accounted",
                leaves("TT_P39_", leaf(1.0)),
                outcomes(71620.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // T1 without its own guideline uses the guideline of the strategy (hasCount 3): 30. Assessed: 71530
        cases.add(tc(PAYOFFS, "TT_P40_Experiment", "Guideline of the strategy, used by a health technology without its own guideline",
                leaves("TT_P40_", leaf(1.0)),
                outcomes(71530.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // The coexistent rule of strategies replaces S1 by S2 (50) and L1 by L2 (20): 65 * (1000 + 50 + 20 + 100) = 76050
        cases.add(tc(PAYOFFS, "TT_P41_Experiment", "Strategy replacement by a coexistent rule of strategies: each member replaces the strategies of its type",
                leaves("TT_P41_", leaf(1.0)),
                outcomes(76050.0, 65.0, 55.25), outcomes(97500.0, 65.0, 55.25)));
        // Strategy outcomes (P42-P46). No discount. L1: 300 per year; success 0.6 (continues L1) or failure 0.4 (followed by L2, 500 per year), evaluated at 2 years.
        // Success: L1 during 65 years = 19500. Failure: L1 during 2 years (600) + L2 during 63 years (31500) = 32100.
        // Comparator: 65000 + 0.6 * 19500 + 0.4 * 32100 = 89540. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P42_Experiment", "Strategy with a success that continues the treatment and a failure followed by another strategy, evaluated at 2 years",
                leaves("TT_P42_", leaf(0.6, "L1_Success"), leaf(0.4, "L1_Failure")),
                outcomes(96040.0, 65.0, 55.25), outcomes(89540.0, 65.0, 55.25)));
        // The failure also costs 1000 and loses 0.5 QALYs, once: + 0.4 * 1000 = 400; QALYs = 55.25 - 0.4 * 0.5 = 55.05
        cases.add(tc(PAYOFFS, "TT_P43_Experiment", "Strategy outcome with a one-time cost and a one-time QALY loss",
                leaves("TT_P43_", leaf(0.6, "L1_Success"), leaf(0.4, "L1_Failure")),
                outcomes(96440.0, 65.0, 55.05), outcomes(89940.0, 65.0, 55.05)));
        // The success cures the disease at 2 years: its annual cost and L1 stop. Success: 2 * 1000 + 2 * 300 = 2600. Failure: 65000 + 32100 = 97100.
        // Comparator: 0.6 * 2600 + 0.4 * 97100 = 40400. Assessed: + 6500 (the intervention applies during the whole life)
        cases.add(tc(PAYOFFS, "TT_P44_Experiment", "Strategy outcome that resolves (cures) a chronic disease at the evaluation time",
                leaves("TT_P44_", leaf(0.6, "L1_Success"), leaf(0.4, "L1_Failure")),
                outcomes(46900.0, 65.0, 55.25), outcomes(40400.0, 65.0, 55.25)));
        // L1 fails if DevA (0.3) appears, at time 0 (no evaluation time), and is followed by L2. DevA: LE 55; costs 55 * (1000 + 500 + 500) = 110000;
        // QALYs 55 * 0.75 = 41.25. No DevA: L1 during the whole life: 65000 + 19500 = 84500; QALYs 55.25.
        // Comparator: 92150; LE 0.3 * 55 + 0.7 * 65 = 62; QALYs 51.05. Assessed: + 0.3 * 5500 + 0.7 * 6500 = 6200
        cases.add(tc(PAYOFFS, "TT_P45_Experiment", "Short form of the outcomes: the strategy fails when a development appears (failsIf a health condition)",
                leaves("TT_P45_", leaf(0.3, "DevA", "L1_Failure"), leaf(0.7, "L1_Success")),
                outcomes(98350.0, 62.0, 51.05), outcomes(92150.0, 62.0, 51.05)));
        // Acute episode (2000, 0.5 QALYs), always present, treated with T (20): success 0.7 (resolves) or failure 0.3, followed by a rescue R (50) and losing 0.2 QALYs.
        // Comparator: 65000 + 2000 + 20 + 0.3 * 50 = 67035; QALYs 55.25 - 0.5 - 0.3 * 0.2 = 54.69. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P46_Experiment", "Treatment of an acute episode: the success resolves it and the failure is followed by a rescue treatment",
                leaves("TT_P46_", leaf(0.7, "ManA", "T_Success"), leaf(0.3, "ManA", "T_Failure")),
                outcomes(73535.0, 65.0, 54.69), outcomes(67035.0, 65.0, 54.69)));
        // Adverse events (P47-P49, D8). No discount. They happen each time a strategy is applied, independently of its outcome, with one-time payoffs.
        // P47 (as in Coco 2007): acute episode (2000, 0.5 QALYs), always present. Antibiotic A (20) with two independent adverse events:
        // diarrhoea (0.1; 30; 0.01 QALYs) and rash (0.05; 60; 0.02 QALYs). Expected per application of A: 20 + 0.1 * 30 + 0.05 * 60 = 26; 0.1 * 0.01 + 0.05 * 0.02 = 0.002 QALYs.
        // Assessed (immediate antibiotic, replaces W): 65000 + 2000 + 26 = 67026; QALYs 55.25 - 0.5 - 0.002 = 54.748.
        // Comparator: watchful waiting W (10): success 0.7 (resolves) or failure 0.3 (0.05 QALYs), followed by A.
        // 65000 + 2000 + 10 + 0.3 * 26 = 67017.8; QALYs 55.25 - 0.5 - 0.3 * 0.05 - 0.3 * 0.002 = 54.7344
        cases.add(tc(PAYOFFS, "TT_P47_Experiment", "Adverse events of an antibiotic, given at once or after the failure of watchful waiting (otitis media, as in Coco 2007)",
                // Comparator (watchful waiting): success 0.7; failure 0.3 * (0.1 * 0.05, 0.1 * 0.95, 0.9 * 0.05, 0.9 * 0.95)
                leaves("TT_P47_", leaf(0.7, "ManA", "W_Success"), leaf(0.0015, "ManA", "W_Failure", "Diarrhoea", "Rash"), leaf(0.0285, "ManA", "W_Failure", "Diarrhoea"),
                    leaf(0.0135, "ManA", "W_Failure", "Rash"), leaf(0.2565, "ManA", "W_Failure")),
                outcomes(67026.0, 65.0, 54.748), outcomes(67017.8, 65.0, 54.7344))
                // Immediate antibiotic: 0.1 * 0.05; 0.1 * 0.95; 0.9 * 0.05; 0.9 * 0.95
                .withAssessedLeaves(leaves("TT_P47_", leaf(0.005, "ManA", "Diarrhoea", "Rash"), leaf(0.095, "ManA", "Diarrhoea"), leaf(0.045, "ManA", "Rash"), leaf(0.855, "ManA"))));
        // P48: the episode (2000, 0.5 QALYs) is treated with A (20), which is abandoned if diarrhoea (0.1; 30; 0.01 QALYs) appears (failsIf), and then followed by B (40).
        // Comparator: 65000 + 2000 + 20 + 0.1 * (30 + 40) = 67027; QALYs 55.25 - 0.5 - 0.1 * 0.01 = 54.749. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P48_Experiment", "Abandonment of a treatment because of an adverse event (failsIf the adverse event), followed by another treatment",
                leaves("TT_P48_", leaf(0.1, "Diarrhoea", "ManA", "A_Failure"), leaf(0.9, "ManA", "A_Success")),
                outcomes(73527.0, 65.0, 54.749), outcomes(67027.0, 65.0, 54.749)));
        // P49: the disease is treated with A (20), whose anaphylaxis (0.01; 500) is fatal with probability 0.1 (at the start: life expectancy 0).
        // No adverse event (0.99): 65000 + 20 = 65020. Anaphylaxis, alive (0.009): 65520. Anaphylaxis, death (0.001): 20 + 500 = 520 (one-time costs at time 0).
        // Comparator: 64369.8 + 589.68 + 0.52 = 64960; life years 0.999 * 65 = 64.935; QALYs 0.999 * 55.25 = 55.19475. Assessed: + 100 * 64.935 = 71453.5
        cases.add(tc(PAYOFFS, "TT_P49_Experiment", "Fatal adverse event of a treatment of the disease (InstantDeathEffect of the adverse event)",
                leaves("TT_P49_", death(0.001), leaf(0.009, "Anaphylaxis"), leaf(0.99)),
                outcomes(71453.5, 64.935, 55.19475), outcomes(64960.0, 64.935, 55.19475)));
        // Relapse after the response (P50, D9). No discount. Acute episode (2000, 0.5 QALYs), always present, treated with A (100): failure 0.3 (failsIf),
        // followed by a rescue R (300) without follow-up; success (resolves), followed by the follow-up F (50), whose failure is the relapse (0.4 among
        // those who responded; 0.1 QALYs, once), followed by a second dose D (80).
        // Comparator: 65000 + 2000 + 100 + 0.3 * 300 + 0.7 * (50 + 0.4 * 80) = 67247.4; QALYs 55.25 - 0.5 - 0.7 * 0.4 * 0.1 = 54.722. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P50_Experiment", "Relapse after the response: the success is followed by a follow-up whose failure is the relapse, treated with a second dose; no relapse after the rescue",
                leaves("TT_P50_", leaf(0.3, "ManA", "A_Failure"), leaf(0.28, "ManA", "A_Success", "F_Relapse"), leaf(0.42, "ManA", "A_Success", "F_NoRelapse")),
                outcomes(73747.4, 65.0, 54.722), outcomes(67247.4, 65.0, 54.722)));
        // Time horizon (P51-P52). No discount. The life years of each leaf are limited to the horizon, and so are the payoffs that depend on them.
        // P51: horizon of 10 years. ManX (0.2): 500 and 0.1 of disutility per year, and 10 years of life lost (55 > 10, so it does not matter).
        // ManY (0.5) starts at 35 years, 15 years after the start, beyond the horizon: neither its one-time cost (2000) nor its annual cost (250) are accounted.
        // Comparator: 10 * 1000 + 0.2 * 10 * 500 = 11000; life years 10; QALYs 10 * 0.85 - 0.2 * 10 * 0.1 = 8.3. Assessed: + 10 * 100
        cases.add(tc(PAYOFFS, "TT_P51_Experiment", "Time horizon (10 years) shorter than the life expectancy: annual payoffs and QALYs limited to the horizon, and a manifestation that starts after it",
                leaves("TT_P51_", leaf(0.4), leaf(0.1, "ManX"), leaf(0.4, "ManY"), leaf(0.1, "ManX", "ManY")),
                outcomes(12000.0, 10.0, 8.3), outcomes(11000.0, 10.0, 8.3)));
        // P52: horizon of 24 hours (h = 1/365 years), as in Evans. Comparator: 1000 h; life years h; QALYs 0.85 h. Assessed: 1100 h
        cases.add(tc(PAYOFFS, "TT_P52_Experiment", "Time horizon of 24 hours (1/365 years), as in Evans: the annual payoffs and QALYs of the disease are limited to the horizon",
                leaves("TT_P52_", leaf(1.0)),
                outcomes(3.0136986301369864, 0.0027397260273972603, 0.002328767123287671), outcomes(2.73972602739726, 0.0027397260273972603, 0.002328767123287671)));
        // Times to event with a horizon (P53-P54, D6). A time to event T becomes the probability of the event within a period: 1 - exp(-period / T).
        // P53: P26 with a horizon of 10 years. p = 1 - exp(-10 / 2) = 0.993262053; with the hazard ratio (0.5), T' = 4: p' = 1 - exp(-10 / 4) = 0.917915001.
        // The life years of both leaves are 10 (Severe: 45; Normal: 65). Severe adds 1000 per year and 0.4 of disutility per year.
        // Comparator: 10000 + 10000 p = 19932.62053; QALYs 8.5 - 4 p = 4.526951788. Assessed: 11000 + 10000 p' = 20179.150014; QALYs 8.5 - 4 p' = 4.828339994
        cases.add(tc(PAYOFFS, "TT_P53_Experiment", "Time to event with a time horizon (10 years): the probability of the event within the horizon, 1 - exp(-H / T), with T divided by a hazard ratio (0.5)",
                leaves("TT_P53_", leaf(0.9932620530009145, "Severe"), leaf(0.006737946999085476, "Normal")),
                outcomes(20179.150013761013, 10.0, 4.828339994495595), outcomes(19932.620530009146, 10.0, 4.526951787996342)));
        // P54: P42 whose failure has a time to event T = 5, evaluated at 2 years (no horizon): p = 1 - exp(-2 / 5) = 0.329679954; the success is the default outcome.
        // Comparator: 65000 + (1 - p) * 19500 + p * 32100 = 84500 + 12600 p = 88653.96742. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P54_Experiment", "Strategy outcome whose risk is a time to event (5 years), evaluated at 2 years: probability 1 - exp(-2 / 5)",
                leaves("TT_P54_", leaf(0.6703200460356393, "L1_Success"), leaf(0.3296799539643607, "L1_Failure")),
                outcomes(95153.96741995095, 65.0, 55.25), outcomes(88653.96741995095, 65.0, 55.25)));
        // Frequency of an acute manifestation (P55-P56, phase 11): it does not change the tree; the one-time payoffs of the episode, of the strategies of the
        // acute manifestation and of their outcomes and adverse events are multiplied by the expected number of episodes, E = f * duration of the window of the leaf.
        // P55: horizon of 10 years; ManA (0.2) with 3 episodes per year, 200 and 0.01 QALYs per episode; T (20 per episode) with nausea (0.1; 10). The first
        // episode according to the risk, in the middle of the window (E2, phase 7): E = 1 + 3 * 10 / 2 = 16 (30 before phase 7).
        // ManA with nausea: 10000 + 16 * (200 + 20 + 10) = 13680; ManA without nausea: 10000 + 16 * 220 = 13520; no ManA: 10000. QALYs: 8.5 - 16 * 0.01 = 8.34 with ManA.
        // Comparator: 0.02 * 13680 + 0.18 * 13520 + 0.8 * 10000 = 10707.2; life years 10; QALYs 0.2 * 8.34 + 0.8 * 8.5 = 8.468. Assessed: + 10 * 100
        cases.add(tc(PAYOFFS, "TT_P55_Experiment", "Acute manifestation with a risk and a frequency (3 episodes per year, horizon of 10 years): the one-time payoffs of the episode, of its strategy and of the adverse event of the strategy are multiplied by the expected number of episodes",
                leaves("TT_P55_", leaf(0.02, "ManA", "Nausea"), leaf(0.18, "ManA"), leaf(0.8)),
                outcomes(11707.2, 10.0, 8.468), outcomes(10707.2, 10.0, 8.468)));
        // P56 (formerly N06): only a frequency (2 per year), so ManA is always present; horizon of 5 years: E = 10, 300 per episode.
        // Comparator: 5 * 1000 + 10 * 300 = 8000; life years 5; QALYs 4.25. Assessed: + 5 * 100
        cases.add(tc(PAYOFFS, "TT_P56_Experiment", "Acute manifestation characterized only by a frequency (2 episodes per year, horizon of 5 years): always present, with the expected number of episodes",
                leaves("TT_P56_", leaf(1.0, "ManA")),
                outcomes(8500.0, 5.0, 4.25), outcomes(8000.0, 5.0, 4.25)));
        // P57: costs in Canadian dollars of 1997, the year of the study (phase 12): they are not updated (the CPI table of the template starts in 2002).
        // Comparator: 65 * 1000 = 65000; assessed: 65 * (1000 + 100) = 71500. No discount.
        cases.add(tc(PAYOFFS, "TT_P57_Experiment", "Costs in Canadian dollars of 1997, the year of the study: they are not updated with the CPI",
                leaves("TT_P57_", leaf(1.0)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // P58 (phase 12; a group in OSDi 1.3, a rule of alternatives since OSDi 1.4): a rule of alternative strategies as the next strategy of an outcome. Acute
        // episode (2000), always present, treated with T (20): success 0.6 (resolves) or failure 0.4 (0.1 QALYs), followed by the rule {R1 (0.7; 50), R2 (the
        // rest; 300)}; R2 fails with 0.1, followed by H (1000).
        // Comparator: 65000 + 2000 + 20 + 0.4 * (0.7 * 50 + 0.3 * (300 + 0.1 * 1000)) = 67082; QALYs 55.25 - 0.4 * 0.1 = 55.21. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P58_Experiment", "Rule of alternative rescue strategies after the failure of a treatment: R1 (0.7) or R2 (the rest), which has its own outcomes",
                leaves("TT_P58_", leaf(0.6, "ManA", "T_Success"), leaf(0.28, "ManA", "T_Failure", "R1"), leaf(0.108, "ManA", "T_Failure", "R2", "R2_Success"),
                    leaf(0.012, "ManA", "T_Failure", "R2", "R2_Failure")),
                outcomes(73582.0, 65.0, 55.21), outcomes(67082.0, 65.0, 55.21)));
        // P59 (phase 13, D10): the population declares neither age nor sex, so an initial age of 18 years is assumed (sex is not used by decision trees).
        // ManY (0.5) starts at 30 years, i.e., 12 years after the start; it lasts 53 years (life expectancy 65): 0.5 * (2000 + 53 * 250) = 7625. No discount.
        // Comparator: 65000 + 7625 = 72625 (70375 with the former initial age of 0: 0.5 * (2000 + 35 * 250)). Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P59_Experiment", "Population without age or sex (D10): an initial age of 18 years is assumed to interpret the onset age of a manifestation",
                leaves("TT_P59_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(79125.0, 65.0, 55.25), outcomes(72625.0, 65.0, 55.25)));
        // P60: the population does not declare a life expectancy, so a synthetic one of 100 years is assumed, with a warning. It must be written in the Excel
        // file, like any other parameter. Comparator: 100 * 1000 = 100000; life years 100; QALYs 100 * 0.85 = 85. Assessed: + 100 * 100
        cases.add(tc(PAYOFFS, "TT_P60_Experiment", "Population without life expectancy: a default life expectancy of 100 years is assumed, with a warning",
                leaves("TT_P60_", leaf(1.0)),
                outcomes(110000.0, 100.0, 85.0), outcomes(100000.0, 100.0, 85.0)));
        // P61 (phase 13, D5): P45 with DevA from 40 years (20 years after the start). L1 fails when DevA appears: at T = MAX(start of L1, 40 - 20) = 20.
        // DevA (0.3): LE 55; 55 * 1000 + 35 * 500 (DevA from 20 to 55) + 20 * 300 (L1 until 20) + 35 * 500 (L2 from 20) = 96000; QALYs 55 * 0.85 - 35 * 0.1 = 43.25.
        // No DevA (0.7): 84500; 65; 55.25. Comparator: 87950; life years 62; QALYs 51.65. Assessed: + 0.3 * 5500 + 0.7 * 6500 = 6200
        cases.add(tc(PAYOFFS, "TT_P61_Experiment", "The strategy fails when a development appears at 40 years (failsIf a health condition with an onset age, D5)",
                leaves("TT_P61_", leaf(0.3, "DevA", "L1_Failure"), leaf(0.7, "L1_Success")),
                outcomes(94150.0, 62.0, 51.65), outcomes(87950.0, 62.0, 51.65)));
        // P62 (phase 13): the assessed intervention does not declare its target, so it targets the disease, with a warning (see TestDecisionTreeWarnings).
        // Comparator: 65000; assessed: 65 * (1000 + 100) = 71500
        cases.add(tc(PAYOFFS, "TT_P62_Experiment", "Intervention without target in the model: it is assumed to target the disease, with a warning",
                leaves("TT_P62_", leaf(1.0)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // P63: the population does not declare a base utility, so a base utility of 1 is assumed, with a warning. Comparator: 65000; QALYs 65. Assessed: 71500
        cases.add(tc(PAYOFFS, "TT_P63_Experiment", "Population without base utility: a base utility of 1 is assumed, with a warning",
                leaves("TT_P63_", leaf(1.0)),
                outcomes(71500.0, 65.0, 65.0), outcomes(65000.0, 65.0, 65.0)));
        // P64 (phase 15): P56 with ManA as the target of the interventions. The tree evaluates a single episode, the one at time 0, and ignores the
        // frequency with a warning (see TestDecisionTreeWarnings); the DES also simulates the next episodes (accepted divergence).
        // Horizon of 5 years: comparator 5 * 1000 + 300 = 5300; life years 5; QALYs 4.25. Assessed: + 50 (one-time cost of the intervention).
        // With the frequency (10 episodes), the comparator would be 8000, as in P56.
        cases.add(tc(PAYOFFS, "TT_P64_Experiment", "Acute manifestation with a frequency that is the target of the interventions: the tree evaluates a single episode",
                leaves("TT_P64_", leaf(1.0, "ManA")),
                outcomes(5350.0, 5.0, 4.25), outcomes(5300.0, 5.0, 4.25)));
        // P65 (phase 16): fatal adverse event of a strategy that starts later. No discount. L1 (20, once): failure 0.4, evaluated at 10 years and followed
        // by R (200, once), whose anaphylaxis (0.05; 500, once) is fatal with probability 0.2; success, the default. The death happens at the start of R (T = 10).
        // Success (0.6): 65020; 65; 55.25. Failure without anaphylaxis (0.38): 65220. Anaphylaxis, alive (0.016): 65720.
        // Anaphylaxis, death (0.004): 10 * 1000 + 20 + 200 + 500 = 10720; life years 10; QALYs 8.5.
        // Comparator: 39012 + 24783.6 + 1051.52 + 42.88 = 64890; life years 0.996 * 65 + 0.004 * 10 = 64.78; QALYs 0.996 * 55.25 + 0.004 * 8.5 = 55.063.
        // Assessed: + 100 * 64.78 = 71368
        cases.add(tc(PAYOFFS, "TT_P65_Experiment", "Fatal adverse event of a strategy that starts at 10 years: the death happens at the start of the strategy",
                leaves("TT_P65_", death(0.004), leaf(0.016, "L1_Failure", "Anaphylaxis"), leaf(0.38, "L1_Failure"), leaf(0.6, "L1_Success")),
                outcomes(71368.0, 64.78, 55.063), outcomes(64890.0, 64.78, 55.063)));
        // P66 (phase 16): ManX (0.2), from 40 years (T = 40 - 20 = 20), 150 per year, with an instant death of probability 0.1 at its onset. No discount.
        // No ManX (0.8): 65000; 65; 55.25. ManX, alive (0.18): 65000 + 150 * 45 = 71750; 65; 55.25. ManX, death (0.02): life years MIN(20, 65) = 20; 20000; QALYs 17.
        // Comparator: 52000 + 12915 + 400 = 65315; life years 0.98 * 65 + 0.02 * 20 = 64.1; QALYs 54.145 + 0.34 = 54.485. Assessed: + 100 * 64.1 = 71725
        cases.add(tc(PAYOFFS, "TT_P66_Experiment", "Instant death at the onset of a chronic manifestation from 40 years: the life years are cut at its onset",
                leaves("TT_P66_", death(0.02), leaf(0.18, "ManX"), leaf(0.8)),
                outcomes(71725.0, 64.1, 54.485), outcomes(65315.0, 64.1, 54.485)));
        // P67 (phase 16): ManX, chronic, with an instant death (0.1), is the target of the interventions. The patients present it at time 0, so they survived its
        // onset: the death is ignored with a warning, as that of the disease (see TestDecisionTreeWarnings). Comparator: 65 * (1000 + 150) = 74750; 65; 55.25.
        // Assessed: + 65 * 100 = 81250
        cases.add(tc(PAYOFFS, "TT_P67_Experiment", "Chronic target with an instant death: the patients survived its onset, so the death is ignored",
                leaves("TT_P67_", leaf(1.0, "ManX")),
                outcomes(81250.0, 65.0, 55.25), outcomes(74750.0, 65.0, 55.25)));
        // P68 (phase 16): ManA, acute, with an instant death (0.1), is the target of the interventions. Every patient suffers the episode at time 0, within
        // the model, so the death applies at T = 0. Alive (0.9): 65 * 1000 + 300 = 65300; 65; 55.25. Death (0.1): life years 0; 300 (the one-time cost of the
        // episode, at time 0); QALYs 0. Comparator: 58770 + 30 = 58800; life years 58.5; QALYs 49.725. Assessed: + 50 (one-time cost of the intervention) = 58850
        cases.add(tc(PAYOFFS, "TT_P68_Experiment", "Acute target with an instant death: the episode happens at time 0, so the death applies at time 0",
                leaves("TT_P68_", death(0.1), leaf(0.9, "ManA")),
                outcomes(58850.0, 58.5, 49.725), outcomes(58800.0, 58.5, 49.725)));
        // P69 (phase 18): P43 with a QALY loss of -0.5 in the failure, which is a gain, accepted without clipping (phase 12; it was only covered by I05).
        // Costs as in P43; QALYs = 55.25 + 0.4 * 0.5 = 55.45
        cases.add(tc(PAYOFFS, "TT_P69_Experiment", "Strategy outcome with a negative one-time QALY loss, which is a gain",
                leaves("TT_P69_", leaf(0.6, "L1_Success"), leaf(0.4, "L1_Failure")),
                outcomes(96440.0, 65.0, 55.45), outcomes(89940.0, 65.0, 55.45)));
        // P70 (OSDi 1.4): P58 with a rule of alternatives with a null option: R1 (0.7; 50), R2 (0.2; 300, fails with 0.1, followed by H: 1000) or no rescue
        // (the rest, 0.1). Comparator: 65000 + 2000 + 20 + 0.4 * (0.7 * 50 + 0.2 * (300 + 0.1 * 1000) + 0.1 * 0) = 67066; QALYs 55.25 - 0.4 * 0.1 = 55.21.
        // Assessed: + 6500. Computed independently from the ontology.
        cases.add(tc(PAYOFFS, "TT_P70_Experiment", "Rule of alternative rescue strategies with a null option: R1 (0.7), R2 (0.2) or no rescue (the rest)",
                leaves("TT_P70_", leaf(0.6, "ManA", "T_Success"), leaf(0.28, "ManA", "T_Failure", "R1"), leaf(0.072, "ManA", "T_Failure", "R2", "R2_Success"),
                    leaf(0.008, "ManA", "T_Failure", "R2", "R2_Failure"), leaf(0.04, "ManA", "T_Failure", "Rescue_NullOption")),
                outcomes(73566.0, 65.0, 55.21), outcomes(67066.0, 65.0, 55.21)));
        // P71-P74 (phase 9, BD; values computed independently from the ontology): a rule of alternative strategies as the strategy of an element (hasStrategy). ManA: chronic, 0.5, from 30 years (Age0 20, so
        // its window lasts 65 - 10 = 55 years). P71: TA (0.3; annual 200 and annual disutility 0.1) or TB (the rest; one-time 1000).
        // Comparator: 65000 + 0.5 * (0.3 * 55 * 200 + 0.7 * 1000) = 67000; QALYs 55.25 - 0.15 * 55 * 0.1 = 54.425. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P71_Experiment", "Rule of alternative treatments as the strategy of a chronic manifestation: a branch per treatment, with its proportion",
                leaves("TT_P71_", leaf(0.15, "ManA", "TA"), leaf(0.35, "ManA", "TB"), leaf(0.5)),
                outcomes(73500.0, 65.0, 54.425), outcomes(67000.0, 65.0, 54.425)));
        // P72: TA (0.3; as in P71), TB (0.5; a device of 400 every 5 years: 0.2 * 400 * 55 = 4400) or none (null option, 0.2).
        // Comparator: 65000 + 0.5 * (0.3 * 11000 + 0.5 * 4400) = 67750; QALYs 54.425. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P72_Experiment", "Rule of alternative treatments with a null option as the strategy of a manifestation, with a guideline in a member",
                leaves("TT_P72_", leaf(0.15, "ManA", "TA"), leaf(0.25, "ManA", "TB"), leaf(0.1, "ManA", "Treatment_NullOption"), leaf(0.5)),
                outcomes(74250.0, 65.0, 54.425), outcomes(67750.0, 65.0, 54.425)));
        // P73: TA (0.4; annual 200) or TC (the rest; one-time 500, fails with 0.25 followed by H: 1000; no evaluation time, so at the onset of ManA).
        // Comparator: 65000 + 0.5 * (0.4 * 11000 + 0.6 * (500 + 0.25 * 1000)) = 67425; QALYs 55.25. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P73_Experiment", "Rule of alternative treatments as the strategy of a manifestation, with a member that has outcomes",
                leaves("TT_P73_", leaf(0.2, "ManA", "TA"), leaf(0.225, "ManA", "TC", "TC_Success"), leaf(0.075, "ManA", "TC", "TC_Failure"), leaf(0.5)),
                outcomes(73925.0, 65.0, 55.25), outcomes(67425.0, 65.0, 55.25)));
        // P74: P71, but the assessed intervention replaces the treatments of ManA with TR (annual 50): the replacement replaces the whole rule.
        // Comparator: as P71. Assessed: 65000 + 6500 + 0.5 * 55 * 50 = 72875; QALYs 55.25
        cases.add(tc(PAYOFFS, "TT_P74_Experiment", "Rule of alternative treatments replaced by a single treatment in the assessed arm",
                leaves("TT_P74_", leaf(0.15, "ManA", "TA"), leaf(0.35, "ManA", "TB"), leaf(0.5)),
                outcomes(72875.0, 65.0, 55.25), outcomes(67000.0, 65.0, 54.425))
                .withAssessedLeaves(leaves("TT_P74_", leaf(0.5, "ManA"), leaf(0.5))));
        // P75-P77 (phase 9, BD; values computed independently from the ontology): guidelines with application ages and composite guidelines, in the follow-up strategy of the disease (both arms; the disease
        // lasts the whole life, from 20 to 85 years). P75: T1 (100) every year from 30 to 50 years: 20 * 100 = 2000; T2 (500) once from 25 years: 500;
        // T3 (700) once before 18 years: never. Comparator: 65000 + 2500 = 67500. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P75_Experiment", "Guidelines with application ages: the minimum age delays the start and the maximum age ends the guideline",
                leaves("TT_P75_", leaf(1.0)),
                outcomes(74000.0, 65.0, 55.25), outcomes(67500.0, 65.0, 55.25)));
        // P76: T (120) every 4 years until 36 years (16 years: 0.25 * 16 * 120 = 480) and then every 6 years until death (49 years: 49 / 6 * 120 = 980).
        // Comparator: 65000 + 1460 = 66460. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P76_Experiment", "Sequential composite guideline: each sub-guideline starts when the previous one ends (at its maximum age)",
                leaves("TT_P76_", leaf(1.0)),
                outcomes(72960.0, 65.0, 55.25), outcomes(66460.0, 65.0, 55.25)));
        // P77: T (60) every year during 10 years (600), together with 2 per year from year 3 until 10 applications (5 years: 2 * 5 * 60 = 600).
        // Comparator: 65000 + 1200 = 66200. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P77_Experiment", "Coexistent composite guideline: its sub-guidelines apply together",
                leaves("TT_P77_", leaf(1.0)),
                outcomes(72700.0, 65.0, 55.25), outcomes(66200.0, 65.0, 55.25)));
        // P78: P02 with second-order parameters (exponential cost, Poisson years of life lost, Bernoulli risk, beta disutility): the deterministic
        // values are the expected ones, so the results are those of P02
        cases.add(tc(PAYOFFS, "TT_P78_Experiment", "Second-order parameters with distributions of one and two parameters",
                leaves("TT_P78_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(83000.0, 55.0, 37.75), outcomes(85000.0, 49.0, 27.25)));
        // P79: P39 with discount (3% costs, 1.5% effects). With PV(r, n, c) = c * (1 - (1 + r)^-n) / r: comparator PV(0.03, 65, 1000);
        // assessed PV(0.03, 65, 1100) + PV(0.03, 1, 120) / 1.03^64 (12 applications of 10 during the only year of the guideline before death,
        // discounted from its start). Life years PV(0.015, 65, 1); QALYs 0.85 * life years
        cases.add(tc(PAYOFFS, "TT_P79_Experiment", "Guideline with a start offset, with discount: its cost is discounted from the start of the guideline",
                leaves("TT_P79_", leaf(1.0)),
                outcomes(31315.750260743, 41.337786183, 35.137118256), outcomes(28452.891518372, 41.337786183, 35.137118256)));
        // P80: DevA (0.6) or DevB; ManY (0.5) below DevA. The strategies of DevA and ManY use T: 12 applications of 10 per year during 2 years = 240.
        // ADD: 240 for each strategy, 65000 + 0.3 * 480 + 0.3 * 240 = 65216. ADD_DISTINCT: 240 once, 65000 + 0.6 * 240 = 65144. Assessed: + 6500
        cases.add(tc(PAYOFFS, "TT_P80_ExperimentAdd", "Health technology with a guideline shared by two strategies of a path: its cost is added for each one (ADD)",
                leaves("TT_P80_", leaf(0.3, "DevA", "ManY"), leaf(0.3, "DevA"), leaf(0.4, "DevB")),
                outcomes(71716.0, 65.0, 55.25), outcomes(65216.0, 65.0, 55.25)));
        cases.add(tc(PAYOFFS, "TT_P80_ExperimentDistinct", "Health technology with a guideline shared by two strategies of a path: its cost is counted once (ADD_DISTINCT)",
                leaves("TT_P80_", leaf(0.3, "DevA", "ManY"), leaf(0.3, "DevA"), leaf(0.4, "DevB")),
                outcomes(71644.0, 65.0, 55.25), outcomes(65144.0, 65.0, 55.25)));
        // P81: as P17 (ManY, 0.5, from 10 to 30 years; newborns with a life expectancy of 80), without the payoffs of ManY. Its strategy uses T:
        // 12 applications of 10 per year during 30 years, cut to the 20 years of ManY = 2400. Comparator: 80000 + 0.5 * 2400 = 81200. Assessed: + 8000
        cases.add(tc(PAYOFFS, "TT_P81_Experiment", "Guideline in the strategy of a manifestation with an end age: the guideline ends with the manifestation",
                leaves("TT_P81_", leaf(0.5, "ManY"), leaf(0.5)),
                outcomes(89200.0, 80.0, 68.0), outcomes(81200.0, 80.0, 68.0)));
        // P82: P02 with calculated parameters: the risk of Severe is 0.4 * 2 = 0.8, and its cost is 50 * visits per year, a calculated parameter
        // (5 * 4 = 20) written after it in alphabetical order, so the dependencies decide the order. The results are those of P02
        cases.add(tc(PAYOFFS, "TT_P82_Experiment", "Calculated parameters: a risk and a cost computed with Excel expressions, the cost from another calculated parameter",
                leaves("TT_P82_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(83000.0, 55.0, 37.75), outcomes(85000.0, 49.0, 27.25)));
        // P83 (P-19): P01 without the effect on the risk; the assessed intervention has a one-time cost of 2000 and kills 10% of the patients when it
        // is applied, at the start of the model. Survivors: 89900 + 2000 = 91900, 49, 27.25. Dead: only the one-time cost, 2000, 0, 0.
        // Assessed: 0.9 * survivors + 0.1 * dead = 82910, 44.1, 24.525
        cases.add(tc(PAYOFFS, "TT_P83_Experiment", "Instant death caused by an intervention: its patients die when it is applied, with its one-time payoffs",
                leaves("TT_P83_", leaf(0.8, "Severe"), leaf(0.2, "Normal")),
                outcomes(82910.0, 44.1, 24.525), outcomes(85000.0, 49.0, 27.25))
                .withAssessedLeaves(leaves("TT_P83_", death(0.1), leaf(0.72, "Severe"), leaf(0.18, "Normal"))));

        // ---- Scenarios: several features together ----
        // DevA (0.6) or DevB (default). DevA may lead to ManY; ManX may always appear. DevA and ManY share the cost of the follow-up visits (counted once). Disutilities take the maximum.
        cases.add(tc(SCENARIOS, "TT_I01_Experiment", "Chronic disease: alternative developments, linked and independent manifestations, shared costs, effects and discount",
                leaves("TT_I01_", leaf(0.06, "DevA", "ManX", "ManY"), leaf(0.06, "DevA", "ManX"), leaf(0.24, "DevA", "ManY"), leaf(0.24, "DevA"),
                    leaf(0.08, "DevB", "ManX"), leaf(0.32, "DevB")),
                outcomes(49179.593997019, 35.587273275, 25.253833187), outcomes(56068.863600865, 35.371309585, 23.047094457)));
        // Sudden death (0.05). Survivors may suffer ManX (from 0 to 10 years) and ManY (from 5 years until death, with a one-time cost at onset and 10 years of life lost). No discount.
        cases.add(tc(SCENARIOS, "TT_I02_Experiment", "Newborns: sudden death, coexistent manifestations with temporal constraints and intervention effects",
                leaves("TT_I02_", death(0.05), leaf(0.057, "ManX", "ManY"), leaf(0.228, "ManX"), leaf(0.133, "ManY"), leaf(0.532)),
                outcomes(92929.131474625, 77.22, 62.901293426), outcomes(84765.0, 74.1, 60.23)));
        // Target: the acute manifestation ManC. The tree starts with an episode (probability 1, its risk is ignored), and DevA and ManX are excluded. No discount.
        // Comparator: cost = 65 * 1000 + 2000 = 67000; QALYs = 0.85 * 65 - 0.5 = 54.75. Assessed: + 300 (one-time); the QALY loss is halved: 55.25 - 0.25 = 55
        cases.add(tc(SCENARIOS, "TT_I03_Experiment", "Interventions whose target is an acute manifestation: the tree starts with an episode and excludes the rest of the progressions",
                leaves("TT_I03_", leaf(1.0, "ManC")),
                outcomes(67300.0, 65.0, 55.0), outcomes(67000.0, 65.0, 54.75)));
        // Target: the development DevA (its risk is ignored). Its own manifestation ManY (0.5) is included; the independent ManX is excluded. No discount.
        // Life years = 65 - MAX(10, 2) = 55 in both leaves. DevA + ManY: cost = 55 * 1750 = 96250; QALYs = 55 * 0.69 = 37.95. DevA: cost = 55 * 1500 = 82500; QALYs = 55 * 0.75 = 41.25.
        // Comparator: cost = 89375; QALYs = 39.6. Assessed: + 55 * 100 = 5500 of cost
        cases.add(tc(SCENARIOS, "TT_I04_Experiment", "Interventions whose target is a development: the tree starts with the patients that present it and only includes its own manifestations",
                leaves("TT_I04_", leaf(0.5, "DevA", "ManY"), leaf(0.5, "DevA")),
                outcomes(94875.0, 55.0, 39.6), outcomes(89375.0, 55.0, 39.6)));
        // I05 (Evans et al., 1997) moved to the validation example jades-hta/examples/evans1997-migraine in phase 18 (see TestValidationExamples).

        // ---- Models of OSDi_test.ttl (their outcomes are checked in TestHTAExcelGeneration) ----
        cases.add(tc(BASIC, "TEST_Experiment1", "Test model 1: alternative developments",
                leaves("TEST_", leaf(0.8, "SevereDevelopment"), leaf(0.2, "NormalDevelopment")),
                null, null));
        cases.add(tc(BASIC, "TEST_Experiment2", "Test model 2: coexistent developments",
                leaves("TEST_", leaf(0.64, "CoexistentDevelopment1", "CoexistentDevelopment2"), leaf(0.16, "CoexistentDevelopment1"),
                    leaf(0.16, "CoexistentDevelopment2"), leaf(0.04)),
                null, null));
        cases.add(tc(BASIC, "TEST_Experiment3", "Test model 3: coexistent and alternative developments",
                leaves("TEST_", leaf(0.512, "CoexistentDevelopment1", "CoexistentDevelopment2", "SevereDevelopment"),
                    leaf(0.128, "CoexistentDevelopment1", "SevereDevelopment"), leaf(0.128, "CoexistentDevelopment2", "SevereDevelopment"),
                    leaf(0.032, "SevereDevelopment"), leaf(0.128, "CoexistentDevelopment1", "CoexistentDevelopment2", "NormalDevelopment"),
                    leaf(0.032, "CoexistentDevelopment1", "NormalDevelopment"), leaf(0.032, "CoexistentDevelopment2", "NormalDevelopment"),
                    leaf(0.008, "NormalDevelopment")),
                null, null));
        cases.add(tc(BASIC, "TEST_Experiment4Max", "Test model 4: coexistent developments that increase mortality",
                leaves("TEST_", leaf(0.64, "MortalityDevelopment1", "MortalityDevelopment2"), leaf(0.16, "MortalityDevelopment1"),
                    leaf(0.16, "MortalityDevelopment2"), leaf(0.04)),
                null, null));
        // Pathways (phase 7.2): the elements have no payoffs, so the outcomes are those of the base: 65 * 1000 = 65000 (71500 with the intervention),
        // 65 life years and 0.85 * 65 = 55.25 QALYs. A branch decides an element after the elements that the conditions of its pathways mention.
        // The values of R02, R03, R04 and R07 (competing risks and precedence) were also computed by a subagent that had not seen the implementation.
        // R01: ManA (0.2); ManB only with ManA (0.5): {A, B} 0.1, {A} 0.1, {} 0.8
        cases.add(tc(PATHWAYS, "TT_R01_Experiment", "Pathway that requires another manifestation",
                leaves("TT_R01_", leaf(0.1, "ManA", "ManB"), leaf(0.1, "ManA"), leaf(0.8)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R02: ManB's risk parameter (0.1) only applies without ManA, where its pathway (0.5) does not (C3): {A, B} 0.1, {A} 0.1, {B} 0.8 * 0.1 = 0.08, {} 0.72
        cases.add(tc(PATHWAYS, "TT_R02_Experiment", "Risk parameter that only applies when no pathway applies (C3)",
                leaves("TT_R02_", leaf(0.1, "ManA", "ManB"), leaf(0.1, "ManA"), leaf(0.08, "ManB"), leaf(0.72)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R03: ManA (0.2), ManC (0.3); ManB with ManA (0.5) and with ManC (0.4), competing when both (C2): 1 - 0.5 * 0.6 = 0.7.
        // {A, B, C} 0.06 * 0.7 = 0.042, {A, C} 0.018, {A, B} 0.14 * 0.5 = 0.07, {A} 0.07, {B, C} 0.24 * 0.4 = 0.096, {C} 0.144, {} 0.56 (no pathway applies)
        cases.add(tc(PATHWAYS, "TT_R03_Experiment", "Two pathways towards the same manifestation that compete when both apply (C2)",
                leaves("TT_R03_", leaf(0.042, "ManA", "ManB", "ManC"), leaf(0.018, "ManA", "ManC"), leaf(0.07, "ManA", "ManB"), leaf(0.07, "ManA"),
                    leaf(0.096, "ManB", "ManC"), leaf(0.144, "ManC"), leaf(0.56)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R04: ManB (0.3) supersedes ManA (0.2) one way: ManA requires the absence of ManB, over the whole life. {B} 0.3, {A} 0.7 * 0.2 = 0.14, {} 0.56
        cases.add(tc(PATHWAYS, "TT_R04_Experiment", "One-way supersedes: the superseded manifestation only appears where the other one does not",
                leaves("TT_R04_", leaf(0.3, "ManB"), leaf(0.14, "ManA"), leaf(0.56)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R05: as R01, with requiresHistoryOf: the path is the history
        cases.add(tc(PATHWAYS, "TT_R05_Experiment", "Pathway that requires the history of another manifestation",
                leaves("TT_R05_", leaf(0.1, "ManA", "ManB"), leaf(0.1, "ManA"), leaf(0.8)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R06: as R01, with an acute manifestation ManM that triggers the pathway (C5)
        cases.add(tc(PATHWAYS, "TT_R06_Experiment", "Pathway triggered by an episode of an acute manifestation",
                leaves("TT_R06_", leaf(0.1, "ManM", "ManB"), leaf(0.1, "ManM"), leaf(0.8)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R07: with ManA, P1 (0.5) overrides P2 (0.1) and competes with P3 (0.3): 1 - 0.5 * 0.7 = 0.65; without ManA, only P2 (0.1).
        // {A, B} 0.2 * 0.65 = 0.13, {A} 0.07, {B} 0.08, {} 0.72
        cases.add(tc(PATHWAYS, "TT_R07_Experiment", "Explicit precedence between pathways (overridesPathway) together with competing pathways",
                leaves("TT_R07_", leaf(0.13, "ManA", "ManB"), leaf(0.07, "ManA"), leaf(0.08, "ManB"), leaf(0.72)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R08: ManB (0.3) only without ManA (0.2): {A} 0.2, {B} 0.8 * 0.3 = 0.24, {} 0.56
        cases.add(tc(PATHWAYS, "TT_R08_Experiment", "Pathway that requires the absence of another manifestation",
                leaves("TT_R08_", leaf(0.2, "ManA"), leaf(0.24, "ManB"), leaf(0.56)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // Pathways with origin (phase 7.3): the leaf represents the final state (option C1), so the payoffs of the ended elements do not apply.
        // R09: ManA (0.2; 500 per year) may progress to ManB (0.5; 2000 per year), which supersedes it. {A, B} 0.1: 65000 + 2000 * 65 = 195000 (ManA has
        // no payoffs); {A} 0.1: 65000 + 500 * 65 = 97500; {} 0.8: 65000. Comparator: 19500 + 9750 + 52000 = 81250. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R09_Experiment", "Pathway with origin: the origin ends, and the leaf has the payoffs of the final state",
                leaves("TT_R09_", leaf(0.1, "ManA", "ManB"), leaf(0.1, "ManA"), leaf(0.8)),
                outcomes(87750.0, 65.0, 55.25), outcomes(81250.0, 65.0, 55.25)));
        // R10: sequence S1 (0.2; 100 per year), S2 (0.5 from S1; 1000) and S3 (0.4 from S2; 3000): {S1, S2, S3} 0.04: 65000 + 3000 * 65 = 260000;
        // {S1, S2} 0.06: 130000; {S1} 0.1: 71500; {} 0.8: 65000. Comparator: 10400 + 7800 + 7150 + 52000 = 77350. Assessed: + 6500
        // Initial proportion (phase 7.4). N07 (formerly rejected): ManX (risk 0.2; 150 and 0.03 per year) is already present in 10% of the population at the
        // start. A tree applies the payoffs of an element from the start, prevalent or incident: P(ManX) = 1 - 0.9 * 0.8 = 0.28.
        // Comparator: 0.28 * (65000 + 150 * 65) + 0.72 * 65000 = 20930 + 46800 = 67730; QALYs 0.28 * 0.82 * 65 + 0.72 * 55.25 = 14.924 + 39.78 = 54.704. Assessed: + 6500
        cases.add(tc(MALFORMED, "TT_N07_Experiment", "Initial proportion of a manifestation with a risk: prevalent or incident",
                leaves("TT_N07_", leaf(0.28, "ManX"), leaf(0.72)),
                outcomes(74230.0, 65.0, 54.704), outcomes(67730.0, 65.0, 54.704)));
        // R11: ManY, without risk (200 per year), present in 30% at the start; it does not appear later (no pathway). P(ManY) = 0.3.
        // Comparator: 0.3 * (65000 + 200 * 65) + 0.7 * 65000 = 23400 + 45500 = 68900. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R11_Experiment", "Initial proportion of a manifestation without risk",
                leaves("TT_R11_", leaf(0.3, "ManY"), leaf(0.7)),
                outcomes(75400.0, 65.0, 55.25), outcomes(68900.0, 65.0, 55.25)));
        // Time references of the risks (phase 7.5, decision D): a rate, or a probability over a period, becomes the probability within the window of the
        // pathway, 1 - exp(-lambda * W); a lifetime probability is used as it is.
        // N37 (formerly rejected): S02 with a lifetime probability (0.3). DevA: LE 65 - 10 = 55, cost 1500 * 55 = 82500, QALYs 0.75 * 55 = 41.25.
        // Comparator: 0.3 * 82500 + 0.7 * 65000 = 70250; life years 0.3 * 55 + 0.7 * 65 = 62; QALYs 0.3 * 41.25 + 0.7 * 55.25 = 51.05. Assessed: + 100 * 62
        cases.add(tc(MALFORMED, "TT_N37_Experiment", "Risk characterized by a lifetime probability (OSDi 1.4), used as it is",
                leaves("TT_N37_", leaf(0.3, "DevA"), leaf(0.7)),
                outcomes(76450.0, 62.0, 51.05), outcomes(70250.0, 62.0, 51.05)));
        // R13: rate 0.01 per year, no horizon: W = LE = 65, P = 1 - exp(-0.65) = 0.4779542232. Comparator: 65000 + P * 100 * 65 = 68106.70245. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R13_Experiment", "Rate: probability within the lifetime of the population",
                leaves("TT_R13_", leaf(0.4779542232, "ManA"), leaf(0.5220457768)),
                outcomes(74606.70245, 65.0, 55.25), outcomes(68106.70245, 65.0, 55.25)));
        // R14: probability 0.1 within 5 years, horizon of 10 years: lambda = -ln(0.9) / 5, P = 1 - exp(-lambda * 10) = 1 - 0.9^2 = 0.19.
        // Comparator: 10 * 1000 + 0.19 * 100 * 10 = 10190; life years 10; QALYs 8.5. Assessed: + 10 * 100
        cases.add(tc(PATHWAYS, "TT_R14_Experiment", "Probability over a reference period: probability within the time horizon",
                leaves("TT_R14_", leaf(0.19, "ManA"), leaf(0.81)),
                outcomes(11190.0, 10.0, 8.5), outcomes(10190.0, 10.0, 8.5)));
        // R15: rate 0.02 per year between 40 and 60 (Age0 20): W = MIN(65, 40) - MAX(0, 20) = 20, P = 1 - exp(-0.4) = 0.3296799540.
        // ManA's cost within its window: 100 * 20 = 2000. Comparator: 65000 + P * 2000 = 65659.35991. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R15_Experiment", "Rate within an age window",
                leaves("TT_R15_", leaf(0.3296799540, "ManA"), leaf(0.6703200460)),
                outcomes(72159.35991, 65.0, 55.25), outcomes(65659.35991, 65.0, 55.25)));
        // Windows of appearance declared by the pathways of an element without ages (Vallejo-Torres et al., 2015): the element appears at the start of
        // the window of its pathway (40, an approximation F7) and lasts for life, since it declares no end age: its annual cost of 100 applies from 40 to
        // 85 (Age0 20, LE 65), 4500. Values computed independently from the ontology.
        // R24: lifetime probability 0.3 within the window. Comparator: 65000 + 0.3 * 4500 = 66350. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R24_Experiment", "Lifetime probability within the window of appearance of the pathway of an element without ages",
                leaves("TT_R24_", leaf(0.3, "ManA"), leaf(0.7)),
                outcomes(72850.0, 65.0, 55.25), outcomes(66350.0, 65.0, 55.25)));
        // R25: rate 0.02 within the window of 20 years: P = 1 - exp(-0.4) = 0.3296799540, as R15. Comparator: 65000 + P * 4500 = 66483.55979
        cases.add(tc(PATHWAYS, "TT_R25_Experiment", "Rate within the window of appearance of the pathway of an element without ages",
                leaves("TT_R25_", leaf(0.3296799540, "ManA"), leaf(0.6703200460)),
                outcomes(72983.55979, 65.0, 55.25), outcomes(66483.55979, 65.0, 55.25)));
        // R26: a death transition with a lifetime probability of 0.1 within the ages of 30 and 40 is a branch of death at the start of its window
        // (Age0 20: 10 years), with a cost of 1000 at the death. LY: 0.1 * 10 + 0.9 * 65 = 59.5. Comparator: 0.1 * (10 * 1000 + 1000) + 0.9 * 65000 =
        // 59600; QALYs 0.85 * 59.5 = 50.575. Assessed: + 100 * 59.5. Values computed independently from the ontology.
        cases.add(tc(PATHWAYS, "TT_R26_Experiment", "Death transition with a lifetime probability within a window of ages: a branch of death at its start",
                leaves("TT_R26_", death(0.1), leaf(0.9)),
                outcomes(65550.0, 59.5, 50.575), outcomes(59600.0, 59.5, 50.575)));
        // Risk modifiers (phase 7.5b): a relative risk multiplies a rate; on a probability, it multiplies the underlying constant rate, 1 - (1 - p)^RR.
        // R16: lifetime probability 0.2 with RR 1.5: P = 1 - 0.8^1.5 = 0.2844582472. Comparator: 65000 + P * 6500 = 66848.97861. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R16_Experiment", "Relative risk on a lifetime probability",
                leaves("TT_R16_", leaf(0.2844582472, "ManA"), leaf(0.7155417528)),
                outcomes(73348.97861, 65.0, 55.25), outcomes(66848.97861, 65.0, 55.25)));
        // R17: rate 0.01 with RR 2: rate 0.02, W = 65, P = 1 - exp(-1.3) = 0.7274682068. Comparator: 65000 + P * 6500 = 69728.54334. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R17_Experiment", "Relative risk on a rate",
                leaves("TT_R17_", leaf(0.7274682068, "ManA"), leaf(0.2725317932)),
                outcomes(76228.54334, 65.0, 55.25), outcomes(69728.54334, 65.0, 55.25)));
        // Death as a transition (phase 7.5c, option F): a death transition with a constant rate adds it to the mortality of the leaves where its conditions
        // hold: LE / (IMR + rate * LE). R18: ManA (0.2); death with 0.01 per year that requires ManA: LE = 65 / (1 + 0.65) = 39.39393939 with ManA.
        // Life years: 0.2 * 39.39393939 + 0.8 * 65 = 59.87878788; cost 1000 * LY = 59878.78788; QALYs 0.85 * LY = 50.89696970. Assessed: + 100 * LY = 65866.66667
        cases.add(tc(PATHWAYS, "TT_R18_Experiment", "Death transition with a constant rate that requires a manifestation",
                leaves("TT_R18_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(65866.66667, 59.87878788, 50.89696970), outcomes(59878.78788, 59.87878788, 50.89696970)));
        // R27: the disease of R18 in another model, which does not include the death transition: it must be ignored, so LE = 65 in every leaf.
        // Comparator: 1000 * 65 = 65000; QALYs 0.85 * 65 = 55.25. Assessed: + 100 * 65 = 71500
        cases.add(tc(PATHWAYS, "TT_R27_Experiment", "Death transition of the disease that is not included in the model",
                leaves("TT_R18_", leaf(0.2, "ManA"), leaf(0.8)),
                outcomes(71500.0, 65.0, 55.25), outcomes(65000.0, 65.0, 55.25)));
        // R28: ManZ (100 per year) has a pathway for each parent, 0.2 with DevA (0.3) and 0.4 with DevB (0.5), which only compete with both parents:
        // 1 - 0.8 * 0.6 = 0.52. {A, Z} 0.15 * 0.2, {B, Z} 0.35 * 0.4, {A, B, Z} 0.15 * 0.52: P(ManZ) = 0.248. Comparator: 65000 + 0.248 * 6500 = 66612.
        // Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R28_Experiment", "Sub-progression with a pathway that requires each of its coexistent parents",
                leaves("TT_R28_", leaf(0.03, "DevA", "ManZ"), leaf(0.12, "DevA"), leaf(0.14, "DevB", "ManZ"), leaf(0.21, "DevB"),
                        leaf(0.078, "DevA", "DevB", "ManZ"), leaf(0.072, "DevA", "DevB"), leaf(0.35)),
                outcomes(73112.0, 65.0, 55.25), outcomes(66612.0, 65.0, 55.25)));
        // R29: three alternative parents. ManZ (100 per year) has a risk of 0.1, and a pathway of 0.4 that requires DevB, which replaces it only there:
        // P(ManZ) = 0.3 * 0.1 + 0.5 * 0.4 + 0.2 * 0.1 = 0.25. Comparator: 65000 + 0.25 * 6500 = 66625. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R29_Experiment", "Sub-progression with a pathway that requires one of its three alternative parents",
                leaves("TT_R29_", leaf(0.03, "DevA", "ManZ"), leaf(0.27, "DevA"), leaf(0.2, "DevB", "ManZ"), leaf(0.3, "DevB"),
                        leaf(0.02, "DevC", "ManZ"), leaf(0.18, "DevC")),
                outcomes(73125.0, 65.0, 55.25), outcomes(66625.0, 65.0, 55.25)));
        // R30 and R31: two models share the disease, DevB (0.5) and ManZ (100 per year), each one with its own risk of ManZ (P-86); R31 also includes DevA
        // (0.3), another parent of ManZ. R30: P(ManZ) = 0.5 * 0.4 = 0.2. Comparator: 65000 + 0.2 * 6500 = 66300. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R30_Experiment", "Elements shared with another model, which has another risk and another parent for one of them",
                leaves("TT_R30_", leaf(0.2, "DevB", "ManZ"), leaf(0.3, "DevB"), leaf(0.5)),
                outcomes(72800.0, 65.0, 55.25), outcomes(66300.0, 65.0, 55.25)));
        // R31: the risk of ManZ applies once with any of its parents: P(ManZ) = (1 - 0.7 * 0.5) * 0.2 = 0.13. Comparator: 65000 + 0.13 * 6500 = 65845.
        // Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R31_Experiment", "Elements shared with another model, which has another risk for one of them and lacks one of its parents",
                leaves("TT_R30_", leaf(0.03, "DevA", "ManZ"), leaf(0.12, "DevA"), leaf(0.07, "DevB", "ManZ"), leaf(0.28, "DevB"),
                        leaf(0.03, "DevA", "DevB", "ManZ"), leaf(0.12, "DevA", "DevB"), leaf(0.35)),
                outcomes(72345.0, 65.0, 55.25), outcomes(65845.0, 65.0, 55.25)));
        // Pathways triggered by the episodes of an acute manifestation with a frequency f, each one with probability p (phase 7.6): rate p * f.
        // R19: ManM always present with 3 episodes per year; ManB (100 per year) with p = 0.01: P = 1 - exp(-0.03 * 65) = 0.8577259284.
        // Comparator: 65000 + P * 6500 = 70575.21853. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R19_Experiment", "Chronic manifestation triggered by the episodes of an acute manifestation with a frequency",
                leaves("TT_R19_", leaf(0.8577259284, "ManM", "ManB"), leaf(0.1422740716, "ManM")),
                outcomes(77075.21853, 65.0, 55.25), outcomes(70575.21853, 65.0, 55.25)));
        // R20: ManM (0.4), its first episode according to its risk and the next ones with 3 per year (E2): P(ManB | ManM) = 1 - (1 - 0.01) * exp(-0.03 * 65 / 2)
        // = 0.6265795700. {M, B} 0.4 * P = 0.2506318280, {M} 0.1493681720, {} 0.6. Comparator: 65000 + 0.2506318280 * 6500 = 66629.10688. Assessed: + 6500
        cases.add(tc(PATHWAYS, "TT_R20_Experiment", "Chronic manifestation triggered by the episodes of an acute manifestation with a risk and a frequency",
                leaves("TT_R20_", leaf(0.2506318280, "ManM", "ManB"), leaf(0.1493681720, "ManM"), leaf(0.6)),
                outcomes(73129.10688, 65.0, 55.25), outcomes(66629.10688, 65.0, 55.25)));
        cases.add(tc(PATHWAYS, "TT_R10_Experiment", "Sequence of stages: each leaf has the payoffs of its last stage",
                leaves("TT_R10_", leaf(0.04, "S1", "S2", "S3"), leaf(0.06, "S1", "S2"), leaf(0.1, "S1"), leaf(0.8)),
                outcomes(83850.0, 65.0, 55.25), outcomes(77350.0, 65.0, 55.25)));
        return cases;
    }

    /**
     * Returns the cases whose leaves must be right
     * @return the cases whose leaves must be right
     */
    public static Stream<TreeCase> structureCases() {
        return allCases().stream().filter(tc -> tc.structureIssue() == null);
    }

    /**
     * Returns the cases whose leaves are not expected to be right with the current generator
     * @return the cases whose leaves are not expected to be right with the current generator
     */
    public static Stream<TreeCase> structureKnownIssues() {
        return allCases().stream().filter(tc -> tc.structureIssue() != null);
    }

    /**
     * Returns the cases whose outcomes must be right
     * @return the cases whose outcomes must be right
     */
    public static Stream<TreeCase> outcomeCases() {
        return allCases().stream().filter(tc -> tc.assessed() != null && tc.outcomesIssue() == null);
    }

    /**
     * Returns the cases whose outcomes are not expected to be right with the current generator
     * @return the cases whose outcomes are not expected to be right with the current generator
     */
    public static Stream<TreeCase> outcomeKnownIssues() {
        return allCases().stream().filter(tc -> tc.assessed() != null && tc.outcomesIssue() != null);
    }

    /**
     * Returns the models that must be rejected
     * @return the models that must be rejected
     */
    public static Stream<MalformedCase> malformedCases() {
        return Stream.of(
            // Only one development of an alternative set can lack a risk (it takes the remaining probability).
            // N01 and N02 are rejected by the conceptual validator (V12) before generating the tree (phase 7)
            new MalformedCase(MALFORMED, "TT_N01_Experiment", "Alternative developments: two of them without risk", MalformedOSDiModelException.class,
                "V12 Several members of the alternative combination rule TT_N01_AlternativeDevs declare no proportion"),
            // The remaining probability cannot be assigned both to a default development and to the null progression.
            new MalformedCase(MALFORMED, "TT_N02_Experiment", "Alternative developments: null progression and a development without risk", MalformedOSDiModelException.class,
                "V12"),
            // A combination rule must affect progressions of the same type.
            new MalformedCase(MALFORMED, "TT_N03_Experiment", "Combination rule that mixes a development and a manifestation", MalformedOSDiModelException.class,
                "TT_N03_MixedRule affects progressions of different types"),
            // Only probabilities, proportions, incidences... can characterize a risk in a decision tree.
            new MalformedCase(MALFORMED, "TT_N04_Experiment", "Risk of a development characterized by a parameter that is not a probability", UnsupportedOSDiFeatureException.class,
                "for the parameter TT_N04_DevA_Risk cannot be used as a probability in the decision tree"),
            // A shared cost cannot be counted once if it applies in different periods.
            new MalformedCase(MALFORMED, "TT_N05_Experiment", "ADD_DISTINCT with a cost shared by manifestations with different temporal constraints", UnsupportedOSDiFeatureException.class,
                "The cost parameter TT_N05_SharedCost is shared by several items with different temporal constraints"),
            // N06 (acute manifestation with only a frequency) became P56 when the frequency was supported in decision trees (phase 11).
            // N07 (initial proportion of a manifestation) is supported since phase 7.4: see its case among the cases of pathways.
            // The initial proportion of a sub-progression is conditional on its context (phase 7.4): see R12, at the end.
            // Two replacements of the same parameter are ambiguous.
            new MalformedCase(MALFORMED, "TT_N08_Experiment", "Two intervention effects replace the same risk", MalformedOSDiModelException.class,
                "modify TT_N08_Severe_Risk, and 2 of them replace its value"),
            // Odds ratios and hazard ratios only apply to probabilities (and hazard ratios, also to times to event).
            new MalformedCase(MALFORMED, "TT_N09_Experiment", "Odds ratio applied to a cost", MalformedOSDiModelException.class,
                "on TT_N09_Severe_Cost (of type Currency_Euro): an odds ratio can only modify a probability"),
            new MalformedCase(MALFORMED, "TT_N10_Experiment", "Hazard ratio applied to a cost", MalformedOSDiModelException.class,
                "on TT_N10_Severe_Cost (of type Currency_Euro): a hazard ratio can only modify a probability or a time to event"),
            // Statistics of the uncertainty are not effect magnitudes.
            new MalformedCase(MALFORMED, "TT_N11_Experiment", "Effect magnitude defined as a standard deviation", MalformedOSDiModelException.class,
                "a statistic of the uncertainty cannot be the magnitude of an effect"),
            // A relative risk is not defined on a time to event (a hazard ratio must be used instead).
            new MalformedCase(MALFORMED, "TT_N12_Experiment", "Relative risk applied to a time to event", UnsupportedOSDiFeatureException.class,
                "a relative risk cannot modify a time to event"),
            // N13 (hazard ratio on a time to event) became P26 again when times to event were supported in decision trees.
            // The compared interventions must have the same target (D1).
            new MalformedCase(MALFORMED, "TT_N14_Experiment", "Compared interventions with different targets", MalformedOSDiModelException.class,
                "The compared interventions must have the same target"),
            // Every intervention has exactly one target.
            new MalformedCase(MALFORMED, "TT_N15_Experiment", "Intervention with two targets", MalformedOSDiModelException.class,
                "The intervention TT_N15_InterventionTreat defines more than one target in the model"),
            // A patient that presents a manifestation of a development also presents the development, but the manifestation may depend on several developments.
            new MalformedCase(MALFORMED, "TT_N16_Experiment", "Interventions whose target is a manifestation that depends on a development (not supported in decision trees)", UnsupportedOSDiFeatureException.class,
                "The interventions of the model target the manifestation TT_N16_ManY, which depends on the development TT_N16_DevA"),
            new MalformedCase(DEVELOPMENTS, "TT_S33_Experiment", "Interventions whose target is a sub-development (not supported, P-73)", UnsupportedOSDiFeatureException.class,
                "The interventions of the model target the development TT_S33_DevA1, which is a sub-development of TT_S33_DevA"),
            // At most one strategy replacement per health condition and arm (D2).
            new MalformedCase(MALFORMED, "TT_N17_Experiment", "Two strategy replacements of the same health condition in the same arm", MalformedOSDiModelException.class,
                "defines two strategy replacements (TT_N17_Replacement1 and TT_N17_Replacement2) of the same health condition"),
            // Only a strategy replacement effect can affect a health condition.
            new MalformedCase(MALFORMED, "TT_N18_Experiment", "Generic effect that affects a health condition", MalformedOSDiModelException.class,
                "Only a strategy replacement effect (StrategyReplacementEffect) can affect a health condition"),
            // The decision tree does not support yet sub-guidelines, condition expressions or application ages in a guideline.
            new MalformedCase(MALFORMED, "TT_N19_Experiment", "Composite guideline with its own scheduling (a count; not supported yet)", UnsupportedOSDiFeatureException.class,
                "The composite guideline TT_N19_G1 defines hasCount"),
            new MalformedCase(MALFORMED, "TT_N40_Experiment", "Sequential composite guideline without its first sub-guideline (hasFirst)", MalformedOSDiModelException.class,
                "The sequential composite guideline TT_N40_G must declare one of its sub-guidelines as its first one (hasFirst)"),
            new MalformedCase(MALFORMED, "TT_N41_Experiment", "Alternative composite guideline (not supported yet)", UnsupportedOSDiFeatureException.class,
                "The composite guideline TT_N41_G is an alternative combination rule of guidelines"),
            // The decision tree does not apply the effects of the strategies themselves yet (P-40), so it rejects them instead of ignoring them
            new MalformedCase(MALFORMED, "TT_N42_Experiment", "Effect of a strategy (not supported yet)", UnsupportedOSDiFeatureException.class,
                "The strategy TT_N42_S has the effects [TT_N42_Effect]"),
            // Detection properties are declared by the detection strategies, and the disease detected by an intervention is its target.
            new MalformedCase(MALFORMED, "TT_N20_Experiment", "Screening intervention with a sensitivity", MalformedOSDiModelException.class,
                "The detection intervention TT_N20_Screening declares hasSensitivity"),
            // Phase 9: the tree does not know which manifestation of a branch appears first, so it supports one clinical diagnosis strategy per branch
            new MalformedCase("/OSDi_test_tree_nbs.ttl", "TT_B09_Experiment", "Two manifestations of a branch that diagnose the disease with different strategies", UnsupportedOSDiFeatureException.class,
                "diagnose the disease with different strategies"),
            new MalformedCase(MALFORMED, "TT_N21_Experiment", "Screening strategy in the arm without screening", MalformedOSDiModelException.class,
                "uses the screening strategy TT_N21_ScreeningStrategy, but it is not a screening intervention"),
            new MalformedCase(MALFORMED, "TT_N22_Experiment", "Detection intervention that declares the disease it detects", MalformedOSDiModelException.class,
                "The detection intervention TT_N22_Screening declares detects"),
            // Strategy outcomes (phase 7a): decision trees cannot expand cycles nor times to event, and outcomes must be well defined.
            new MalformedCase(MALFORMED, "TT_N23_Experiment", "Cycle in the chain of strategies", UnsupportedOSDiFeatureException.class,
                "goes back to the strategy TT_N23_L1. Cycles are not supported in decision trees"),
            new MalformedCase(MALFORMED, "TT_N24_Experiment", "Strategy outcome whose risk is a time to event, without evaluation time or time horizon", UnsupportedOSDiFeatureException.class,
                "is a time to event, but neither the outcome defines an evaluation time (hasEvaluationTime) nor the experiment a time horizon"),
            new MalformedCase(MALFORMED, "TT_N25_Experiment", "Two strategy outcomes without risk", MalformedOSDiModelException.class,
                "The strategy TT_N25_L1 has 2 outcomes without risk"),
            new MalformedCase(MALFORMED, "TT_N26_Experiment", "Short form (failsIf) combined with explicit strategy outcomes", MalformedOSDiModelException.class,
                "The strategy TT_N26_L1 combines the short form (failsIf) with explicit outcomes"),
            new MalformedCase(MALFORMED, "TT_N27_Experiment", "Two detection outcomes without risk for the patients with the disease", MalformedOSDiModelException.class,
                "The detection strategy TT_N27_S1 has 2 outcomes without risk for the individuals with the disease"),
            new MalformedCase(MALFORMED, "TT_N28_Experiment", "Inconclusive detection outcome followed by a strategy that is not a detection strategy", MalformedOSDiModelException.class,
                "is followed by the strategy TT_N28_FollowUp, which is not a detection strategy"),
            new MalformedCase(MALFORMED, "TT_N29_Experiment", "Cycle in the chain of detection strategies", UnsupportedOSDiFeatureException.class,
                "goes back to the strategy TT_N29_S1. Cycles are not supported in decision trees"),
            new MalformedCase(MALFORMED, "TT_N30_Experiment", "Confirmation of the positive results with a diagnosis strategy with explicit outcomes (not supported yet)", UnsupportedOSDiFeatureException.class,
                "The diagnosis strategy TT_N30_Diagnosis of the arm of the intervention TT_N30_NoScreening defines explicit outcomes"),
            // The risk of an adverse event is mandatory (D8).
            new MalformedCase(MALFORMED, "TT_N31_Experiment", "Adverse event without risk", MalformedOSDiModelException.class,
                "The adverse event TT_N31_Diarrhoea does not define a risk"),
            // The risk of an adverse event is a probability per application of the strategy in decision trees (D6, D8).
            new MalformedCase(MALFORMED, "TT_N32_Experiment", "Adverse event whose risk is a time to event (not supported in decision trees)", UnsupportedOSDiFeatureException.class,
                "The risk of the adverse event TT_N32_Diarrhoea of the strategy TT_N32_A is a time to event"),
            // Since OSDi 1.4, a group only classifies items: a group of strategies is not a strategy (it was a choice among alternatives in phase 12).
            new MalformedCase(MALFORMED, "TT_N33_Experiment", "Group of strategies as the next strategy of an outcome (not a strategy since OSDi 1.4)", MalformedOSDiModelException.class,
                "refers to the group TT_N33_Rescue. Since OSDi 1.4, a group (Group) only classifies items and is not a strategy"),
            new MalformedCase(MALFORMED, "TT_N34_Experiment", "Rule of alternative strategies whose proportions do not add up to 1, without a member without proportion or a null option",
                MalformedOSDiModelException.class, "and neither a strategy nor a null option (hasNullOption) takes the rest"),
            new MalformedCase(MALFORMED, "TT_N39_Experiment", "Rule of alternative treatments as the strategy of a manifestation whose proportions do not add up to 1",
                MalformedOSDiModelException.class, "The rule of alternative strategies TT_N39_Treatment, which is the strategy of TT_N39_ManA, has proportions that add up to"),
            new MalformedCase(MALFORMED, "TT_N38_Experiment", "Group of strategies as the replacement of a strategy replacement effect (not a strategy since OSDi 1.4)",
                MalformedOSDiModelException.class, "refers to the group TT_N38_NewStrategies. Since OSDi 1.4, a group (Group) only classifies items and is not a strategy"),
            // Every patient presents the target of the interventions at time 0 (D1, phase 15), so the target cannot define an onset or end age (as in the DES).
            new MalformedCase(MALFORMED, "TT_N35_Experiment", "Interventions whose target defines a temporal constraint (onset age)", UnsupportedOSDiFeatureException.class,
                "The interventions of the model target TT_N35_ManX, which defines a temporal constraint (onset or end age)"),
            // The effects of an acute manifestation on the life expectancy are not multiplied by its expected number of episodes (phase 16).
            new MalformedCase(MALFORMED, "TT_N36_Experiment", "Acute manifestation with a frequency and a life expectancy reduction", UnsupportedOSDiFeatureException.class,
                "The acute manifestation TT_N36_ManA defines a frequency (TT_N36_ManA_Frequency) and an effect on the life expectancy (TT_N36_ManA_LER)"),
            // Decision trees reject the vocabulary of transitions of OSDi 1.4 until they support it (phase 7 of docs/archive/osdi-1.4-transitions-plan.md).
            // N37 (a lifetime probability, OSDi 1.4) is supported since phase 7.5: see its case among the cases of pathways
            // An acute manifestation triggered by the episodes of an acute manifestation with a frequency (phase 7.6)
            new MalformedCase(PATHWAYS, "TT_R21_Experiment", "Acute manifestation triggered by the episodes of an acute manifestation with a frequency", UnsupportedOSDiFeatureException.class,
                "an acute manifestation triggered by the episodes of an acute manifestation with a frequency"),
            // The adequacy analysis rejects the models with features that decision trees do not support (phase 7.6): F8 and F9
            new MalformedCase(PATHWAYS, "TT_R22_Experiment", "Dependence on the time spent in a state (F8)", UnsupportedOSDiFeatureException.class,
                "not supported: F8"),
            new MalformedCase(PATHWAYS, "TT_R23_Experiment", "Risk modifier that depends on an attribute of the individual (F9)", UnsupportedOSDiFeatureException.class,
                "not supported: F9"),
            new MalformedCase(PATHWAYS, "TT_R12_Experiment", "Initial proportion of a sub-progression (not supported yet in decision trees)", UnsupportedOSDiFeatureException.class,
                "The sub-progression TT_R12_ManC of TT_R12_DevP has an initial proportion")
        );
    }
}

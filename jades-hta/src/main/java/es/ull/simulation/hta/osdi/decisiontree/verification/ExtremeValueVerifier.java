package es.ull.simulation.hta.osdi.decisiontree.verification;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import es.ull.simulation.hta.MalformedSimulationModelException;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;
import es.ull.simulation.hta.osdi.decisiontree.BaseModel;
import es.ull.simulation.hta.osdi.decisiontree.BranchDestinationNode;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.decisiontree.SingleDiseaseAndPopulationModel;
import es.ull.simulation.hta.osdi.decisiontree.excelport.HTAExcelModelFactory;
import es.ull.simulation.hta.osdi.decisiontree.excelport.ModelSheet;
import es.ull.simulation.hta.osdi.decisiontree.excelport.ParamSheet;
import es.ull.simulation.hta.osdi.decisiontree.excelport.ProcessSheet;
import es.ull.simulation.hta.osdi.decisiontree.factories.CentralModelFactory;
import es.ull.simulation.hta.osdi.ontology.DetectionInterventionWrapper;
import es.ull.simulation.hta.osdi.ontology.ExperimentWrapper;
import es.ull.simulation.hta.osdi.ontology.InterventionWrapper;
import es.ull.simulation.hta.osdi.decisiontree.verification.VerificationReport.Status;

/**
 * Applies the extreme value scenarios of {@link ExtremeValueScenario} to the Excel model of a decision tree, and checks the property of the
 * results of each one (see ADR-021). The scenarios that only change values work on a copy of the workbook: the workbook that is verified is
 * never modified. The scenarios that change the arms of the tree (identical and swapped arms) generate the tree and its workbook again.
 */
public final class ExtremeValueVerifier {
    /**
     * Creates the workbook of a decision tree model (e.g., {@link HTAExcelModelFactory#createWorkbook(SingleDiseaseAndPopulationModel)})
     */
    @FunctionalInterface
    public interface WorkbookFactory {
        /**
         * Creates the workbook of a decision tree model
         * @param model A decision tree model
         * @return The workbook of the model; the caller closes it
         * @throws IOException If the workbook cannot be created
         * @throws MalformedSimulationModelException If the model is malformed
         * @throws MalformedOSDiModelException If the model is malformed
         * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
         */
        Workbook create(SingleDiseaseAndPopulationModel model) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException;
    }

    /** Relative tolerance of the comparisons between results */
    public static final double TOLERANCE = 1e-9;
    /** Increment of the discount rates of the model in the second step of {@link ExtremeValueScenario#NO_DISCOUNT} */
    static final double DISCOUNT_INCREMENT = 0.03;
    /** Increment of the costs and utilities that must not matter in {@link ExtremeValueScenario#IMPOSSIBLE_STRATEGY_RESULTS} */
    static final double PAYOFF_INCREMENT = 0.25;
    /** Maximum number of cells with an error, or of probabilities out of range, listed in the details of a scenario */
    private static final int MAX_LISTED_CELLS = 5;
    /** Names of the results of each arm, in the order of {@link Model.PayoffType} */
    private static final String[] PAYOFF_NAMES = {"cost", "life years", "QALYs"};
    /** Named ranges of the discount rates */
    private static final HTAExcelModelFactory.CommonNamedRanges[] DISCOUNTS = {HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_COSTS,
        HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_LE, HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_QALE};

    /** The model to verify */
    private final SingleDiseaseAndPopulationModel model;
    /** Creates the workbook of the trees generated again */
    private final WorkbookFactory factory;

    /**
     * Creates a verifier for a model, whose trees are generated again from the template of the generator
     * @param model The model to verify
     */
    public ExtremeValueVerifier(SingleDiseaseAndPopulationModel model) {
        this(model, HTAExcelModelFactory::createWorkbook);
    }

    /**
     * Creates a verifier for a model
     * @param model The model to verify
     * @param factory Creates the workbook of the trees generated again (identical and swapped arms)
     */
    public ExtremeValueVerifier(SingleDiseaseAndPopulationModel model, WorkbookFactory factory) {
        this.model = model;
        this.factory = factory;
    }

    /**
     * Verifies the workbook of the model created by the factory of this verifier
     * @return The report of the verification
     * @throws IOException If the workbook cannot be created or evaluated, or the tree cannot be generated again
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    public VerificationReport verify() throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        // The workbook is created here, so the scenarios can change it without a copy
        try (Workbook workbook = factory.create(model)) {
            return run(workbook);
        }
    }

    /**
     * Verifies the workbook of the model. The workbook is not modified: the scenarios work on a copy.
     * @param workbook The workbook generated from the model of this verifier
     * @return The report of the verification
     * @throws IOException If the workbook cannot be copied or evaluated, or the tree cannot be generated again
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    public VerificationReport verify(Workbook workbook) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        try (Workbook copy = copy(workbook)) {
            return run(copy);
        }
    }

    /**
     * Runs the scenarios on a workbook, whose changes are restored after each scenario
     * @param workbook The workbook generated from the model of this verifier, which the scenarios change
     * @return The report of the verification
     * @throws IOException If the workbook cannot be evaluated, or the tree cannot be generated again
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private VerificationReport run(Workbook workbook) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final VerificationReport report = new VerificationReport(model.getExperimentWrapper().getShortName());
        final ParameterRoles roles = new ParameterRoles(model);
        report.addUnclassified(roles.getUnclassified());
        final List<String> arms = armNames(model);
        final Session session = new Session(workbook, arms.size());
        final Map<String, double[]> base = session.results(arms);
        noDiscount(report, session, arms, base);
        zeroCosts(report, session, roles, arms, base);
        perfectHealth(report, session, roles, arms);
        noDiseaseRisk(report, session, roles, arms);
        certainDiseaseRisk(report, session, roles);
        strategyResults(report, session, roles, arms);
        neutralEffects(report, session, roles, arms);
        identicalArms(report);
        swappedArms(report, arms, base);
        return report;
    }

    /**
     * {@link ExtremeValueScenario#NO_DISCOUNT}
     */
    private void noDiscount(VerificationReport report, Session session, List<String> arms, Map<String, double[]> base) {
        final List<String> details = new ArrayList<>();
        final double[] rates = new double[DISCOUNTS.length];
        for (int i = 0; i < DISCOUNTS.length; i++) {
            rates[i] = session.getNumber(DISCOUNTS[i].getName());
        }
        for (HTAExcelModelFactory.CommonNamedRanges discount : DISCOUNTS) {
            session.set(discount.getName(), 0.0);
        }
        session.checkCells(details);
        final Map<String, double[]> undiscounted = session.results(arms);
        for (int i = 0; i < DISCOUNTS.length; i++) {
            session.set(DISCOUNTS[i].getName(), rates[i] + DISCOUNT_INCREMENT);
        }
        session.checkCells(details);
        final Map<String, double[]> higher = session.results(arms);
        session.restore();
        for (String arm : arms) {
            for (int p = 0; p < PAYOFF_NAMES.length; p++) {
                final double value = base.get(arm)[p];
                if (undiscounted.get(arm)[p] < value - tolerance(value)) {
                    details.add(String.format("%s of %s without discount (%s) is lower than with the discount of the model (%s)", PAYOFF_NAMES[p], arm, undiscounted.get(arm)[p], value));
                }
                if (higher.get(arm)[p] > value + tolerance(value)) {
                    details.add(String.format("%s of %s with a higher discount (%s) is greater than with the discount of the model (%s)", PAYOFF_NAMES[p], arm, higher.get(arm)[p], value));
                }
            }
        }
        report.add(ExtremeValueScenario.NO_DISCOUNT, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#ZERO_COSTS}
     */
    private void zeroCosts(VerificationReport report, Session session, ParameterRoles roles, List<String> arms, Map<String, double[]> base) {
        final List<String> details = new ArrayList<>();
        session.setAll(roles.getCosts(), 0.0, details);
        session.setAll(roles.getZeroCostMagnitudes(), details);
        session.checkCells(details);
        final Map<String, double[]> results = session.results(arms);
        session.restore();
        for (String arm : arms) {
            final double[] value = results.get(arm);
            if (Math.abs(value[0]) > TOLERANCE) {
                details.add(String.format("The cost of %s is %s", arm, value[0]));
            }
            for (int p = 1; p < PAYOFF_NAMES.length; p++) {
                if (!close(base.get(arm)[p], value[p])) {
                    details.add(String.format("%s of %s change from %s to %s", PAYOFF_NAMES[p], arm, base.get(arm)[p], value[p]));
                }
            }
        }
        report.add(ExtremeValueScenario.ZERO_COSTS, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#PERFECT_HEALTH}
     */
    private void perfectHealth(VerificationReport report, Session session, ParameterRoles roles, List<String> arms) {
        final List<String> details = new ArrayList<>();
        if (!close(session.getNumber(HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_LE.getName()),
                session.getNumber(HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_QALE.getName()))) {
            report.add(ExtremeValueScenario.PERFECT_HEALTH, Status.NOT_APPLICABLE, List.of("Life years and QALYs have different discount rates"));
            return;
        }
        session.setAll(roles.getUtilities(), 1.0, details);
        session.setAll(roles.getDisutilities(), 0.0, details);
        session.setAll(roles.getPerfectHealthMagnitudes(), details);
        session.checkCells(details);
        final Map<String, double[]> results = session.results(arms);
        session.restore();
        for (String arm : arms) {
            final double[] value = results.get(arm);
            if (!close(value[1], value[2])) {
                details.add(String.format("%s has %s life years and %s QALYs", arm, value[1], value[2]));
            }
        }
        report.add(ExtremeValueScenario.PERFECT_HEALTH, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#NO_DISEASE_RISK}
     */
    private void noDiseaseRisk(VerificationReport report, Session session, ParameterRoles roles, List<String> arms) {
        final List<String> reasons = new ArrayList<>();
        if (roles.getDiseaseRisks().isEmpty() && roles.getRisksWithoutZero().isEmpty()) {
            reasons.add("The disease has no risk");
        }
        if (!roles.getRisksWithoutZero().isEmpty()) {
            reasons.add("Risks that cannot be set to 0: " + String.join(", ", roles.getRisksWithoutZero()));
        }
        if (!roles.getReplacingEffects().isEmpty()) {
            reasons.add("Effects that replace the value of a parameter: " + String.join(", ", roles.getReplacingEffects()));
        }
        if (!roles.getExhaustiveAlternatives().isEmpty()) {
            reasons.add("Alternatives without null progression, one of which always happens: " + String.join(", ", roles.getExhaustiveAlternatives()));
        }
        if (roles.getTargetProgression().isPresent()) {
            reasons.add("The interventions target " + roles.getTargetProgression().get() + ", which always happens");
        }
        if (!reasons.isEmpty()) {
            report.add(ExtremeValueScenario.NO_DISEASE_RISK, Status.NOT_APPLICABLE, reasons);
            return;
        }
        final List<String> details = new ArrayList<>();
        session.setAll(roles.getDiseaseRisks().keySet(), 0.0, details);
        session.checkCells(details);
        final Map<String, double[]> results = session.results(arms);
        session.restore();
        compareArms(results, arms, roles, details);
        report.add(ExtremeValueScenario.NO_DISEASE_RISK, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#CERTAIN_DISEASE_RISK}
     */
    private void certainDiseaseRisk(VerificationReport report, Session session, ParameterRoles roles) {
        final List<String> probabilities = roles.getDiseaseRisks().values().stream().filter(ParameterRoles.DiseaseRisk::probability)
            .map(ParameterRoles.DiseaseRisk::name).toList();
        if (probabilities.isEmpty()) {
            report.add(ExtremeValueScenario.CERTAIN_DISEASE_RISK, Status.NOT_APPLICABLE, List.of("The disease has no risk that is a probability"));
            return;
        }
        // One risk at a time, since several risks of 1 may be impossible together (e.g., alternatives): the risks of its alternatives are 0
        final List<String> details = new ArrayList<>();
        for (String name : probabilities) {
            final List<String> riskDetails = new ArrayList<>();
            session.set(name, 1.0, riskDetails);
            session.setAll(roles.getDiseaseRisks().get(name).alternatives(), 0.0, riskDetails);
            session.checkCells(riskDetails);
            session.restore();
            riskDetails.forEach(detail -> details.add(detail.startsWith(NOT_CHECKED) ? detail : name + " = 1: " + detail));
        }
        report.add(ExtremeValueScenario.CERTAIN_DISEASE_RISK, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#CERTAIN_STRATEGY_RESULTS} and {@link ExtremeValueScenario#IMPOSSIBLE_STRATEGY_RESULTS}: both use the same values, one
     * option of a choice at a time
     */
    private void strategyResults(VerificationReport report, Session session, ParameterRoles roles, List<String> arms) {
        final StrategyChoices choices = roles.getStrategyChoices();
        final Set<String> certainDetails = new LinkedHashSet<>();
        final Set<String> impossibleDetails = new LinkedHashSet<>();
        choices.getNotChecked().forEach(reason -> certainDetails.add(NOT_CHECKED + reason));
        boolean applied = false;
        boolean payoffsChanged = false;
        for (StrategyChoices.Setting setting : choices.getSettings()) {
            final Optional<String> outOfRange = subtractedOutOfRange(session, setting);
            if (outOfRange.isPresent()) {
                certainDetails.add(NOT_CHECKED + setting.name() + ", since " + outOfRange.get());
                continue;
            }
            applied = true;
            final List<String> details = new ArrayList<>();
            // Read before any change: these risks may be calculated from the ones of the setting
            final Map<String, Double> unchanged = new LinkedHashMap<>();
            setting.unchanged().stream().filter(session::isDefined).forEach(risk -> unchanged.put(risk, session.getNumber(risk)));
            session.setAll(unchanged, details);
            session.setAll(setting.certain(), 1.0, details);
            session.setAll(setting.impossible(), 0.0, details);
            session.checkCells(details);
            details.forEach(detail -> certainDetails.add(detail.startsWith(NOT_CHECKED) ? detail : setting.name() + " is certain: " + detail));
            setting.notChecked().forEach(reason -> impossibleDetails.add(NOT_CHECKED + reason));
            if (!setting.irrelevantPayoffs().isEmpty()) {
                if (status(details) == Status.FAILED) {
                    impossibleDetails.add(NOT_CHECKED + setting.name() + ", which fails when it is certain");
                }
                else {
                    payoffsChanged = true;
                    final List<String> payoffDetails = new ArrayList<>();
                    checkIrrelevantPayoffs(session, setting, arms, payoffDetails);
                    impossibleDetails.addAll(payoffDetails);
                }
            }
            session.restore();
        }
        addStrategyResults(report, ExtremeValueScenario.CERTAIN_STRATEGY_RESULTS, certainDetails, applied,
            "The strategies have no outcome, adverse event or alternative with a probability");
        addStrategyResults(report, ExtremeValueScenario.IMPOSSIBLE_STRATEGY_RESULTS, impossibleDetails, payoffsChanged,
            "No cost or utility belongs only to an outcome, adverse event or alternative that can be made impossible");
    }

    /**
     * Returns the reason why an effect that subtracts its magnitude from a risk (a risk difference) would turn a risk of 0 or 1 into a value out of
     * [0, 1], which is not truncated (OSDi-D3, P-69), so the scenario has no meaning
     * @param session The session, without changes
     * @param setting The certain and impossible results
     * @return The reason, or empty if no effect does it
     */
    private static Optional<String> subtractedOutOfRange(Session session, StrategyChoices.Setting setting) {
        for (Map.Entry<String, Set<String>> risk : setting.subtracted().entrySet()) {
            final boolean certain = setting.certain().contains(risk.getKey());
            for (String magnitude : risk.getValue()) {
                if (session.isDefined(magnitude) && (certain ? session.getNumber(magnitude) < 0.0 : session.getNumber(magnitude) > 0.0)) {
                    return Optional.of("subtracting " + magnitude + " from " + risk.getKey() + " = " + (certain ? 1 : 0) + " gives a value out of [0, 1]");
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Adds the result of a scenario on the results of the strategies to the report
     * @param report The report
     * @param scenario The scenario
     * @param details The details of the scenario
     * @param applied True if some value was checked
     * @param reason Why the scenario is not applicable, if nothing was checked
     */
    private static void addStrategyResults(VerificationReport report, ExtremeValueScenario scenario, Set<String> details, boolean applied, String reason) {
        final List<String> list = new ArrayList<>(details);
        if (applied) {
            report.add(scenario, status(list), list);
        }
        else {
            list.add(0, reason);
            report.add(scenario, Status.NOT_APPLICABLE, list);
        }
    }

    /**
     * Changes the costs and utilities that belong only to impossible results of the strategies, and checks that no result changes
     * @param session The session, with the values that make the results impossible
     * @param setting The certain and impossible results
     * @param arms The names of the arms
     * @param details The details of the scenario, where the differences are added
     */
    private static void checkIrrelevantPayoffs(Session session, StrategyChoices.Setting setting, List<String> arms, List<String> details) {
        final Map<String, double[]> before = session.results(arms);
        for (String payoff : setting.irrelevantPayoffs()) {
            if (session.isDefined(payoff)) {
                session.set(payoff, session.getNumber(payoff) + PAYOFF_INCREMENT);
            }
        }
        final Map<String, double[]> after = session.results(arms);
        for (String arm : arms) {
            for (int p = 0; p < PAYOFF_NAMES.length; p++) {
                if (!close(before.get(arm)[p], after.get(arm)[p])) {
                    details.add(String.format("%s is certain: %s of %s change from %s to %s with %s", setting.name(), PAYOFF_NAMES[p], arm,
                        before.get(arm)[p], after.get(arm)[p], String.join(", ", setting.irrelevantPayoffs())));
                }
            }
        }
    }

    /**
     * {@link ExtremeValueScenario#NEUTRAL_EFFECTS}
     */
    private void neutralEffects(VerificationReport report, Session session, ParameterRoles roles, List<String> arms) {
        final List<String> reasons = new ArrayList<>(roles.getEffectsWithoutNeutral());
        for (InterventionWrapper intervention : model.getInterventions()) {
            if (intervention instanceof DetectionInterventionWrapper) {
                reasons.add("The arms differ in their structure: " + intervention.getShortName() + " is a detection intervention");
                break;
            }
        }
        if (roles.getNeutralMagnitudes().isEmpty()) {
            reasons.add("The model has no effect");
        }
        if (!reasons.isEmpty()) {
            report.add(ExtremeValueScenario.NEUTRAL_EFFECTS, Status.NOT_APPLICABLE, reasons);
            return;
        }
        final List<String> details = new ArrayList<>();
        session.setAll(roles.getNeutralMagnitudes(), details);
        session.checkCells(details);
        final Map<String, double[]> results = session.results(arms);
        session.restore();
        // The effects on the mortality are neutral too
        compareArms(results, arms, roles, details, false);
        report.add(ExtremeValueScenario.NEUTRAL_EFFECTS, status(details), details);
    }

    /** Prefix of the details that explain why something was not checked, which do not make a scenario fail */
    private static final String NOT_CHECKED = "Not checked: ";

    /**
     * Returns the status of a scenario from its details: it fails if a detail is not something that was not checked
     * @param details The details of the scenario
     * @return The status of the scenario
     */
    private static Status status(List<String> details) {
        return details.stream().anyMatch(detail -> !detail.startsWith(NOT_CHECKED)) ? Status.FAILED : Status.PASSED;
    }

    /**
     * Compares the life years and QALYs of both arms, as {@link #compareArms(Map, List, ParameterRoles, List, boolean)} with the effects on
     * the mortality of the model
     */
    private static void compareArms(Map<String, double[]> results, List<String> arms, ParameterRoles roles, List<String> details) {
        compareArms(results, arms, roles, details, true);
    }

    /**
     * Compares the life years and QALYs of both arms. The life years are not compared if an intervention or a strategy changes the mortality,
     * and the QALYs are not compared if an intervention or a strategy has utilities, since those results depend on something else than the disease.
     * @param results The results of each arm
     * @param arms The names of the arms
     * @param roles The roles of the parameters
     * @param details The details of the scenario, where the differences are added
     * @param mortalityEffects True if the effects on the mortality of the model apply
     */
    private static void compareArms(Map<String, double[]> results, List<String> arms, ParameterRoles roles, List<String> details, boolean mortalityEffects) {
        final double[] first = results.get(arms.get(0));
        final double[] second = results.get(arms.get(1));
        final boolean lifeYears = !mortalityEffects || roles.getMortalityEffects().isEmpty();
        if (!lifeYears) {
            details.add(NOT_CHECKED + "life years and QALYs, since some effects change the mortality: " + String.join(", ", roles.getMortalityEffects()));
            return;
        }
        if (!close(first[1], second[1])) {
            details.add(String.format("Life years differ: %s in %s and %s in %s", first[1], arms.get(0), second[1], arms.get(1)));
        }
        if (!roles.getArmUtilities().isEmpty()) {
            details.add(NOT_CHECKED + "QALYs, since some interventions or strategies have utilities: " + String.join(", ", roles.getArmUtilities()));
        }
        else if (!close(first[2], second[2])) {
            details.add(String.format("QALYs differ: %s in %s and %s in %s", first[2], arms.get(0), second[2], arms.get(1)));
        }
    }

    /**
     * {@link ExtremeValueScenario#IDENTICAL_ARMS}
     */
    private void identicalArms(VerificationReport report) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<String> details = new ArrayList<>();
        final SingleDiseaseAndPopulationModel identical = regenerate(BaseModel.ArmArrangement.COMPARATOR_TWICE, details);
        if (identical == null) {
            report.add(ExtremeValueScenario.IDENTICAL_ARMS, Status.NOT_APPLICABLE, details);
            return;
        }
        final List<String> arms = armNames(identical);
        try (Workbook workbook = factory.create(identical)) {
            final Session session = new Session(workbook, arms.size());
            session.checkCells(details);
            final Map<String, double[]> results = session.results(arms);
            for (int p = 0; p < PAYOFF_NAMES.length; p++) {
                final double first = results.get(arms.get(0))[p];
                final double second = results.get(arms.get(1))[p];
                if (!close(first, second)) {
                    details.add(String.format("%s differ: %s in %s and %s in %s", PAYOFF_NAMES[p], first, arms.get(0), second, arms.get(1)));
                }
            }
        }
        report.add(ExtremeValueScenario.IDENTICAL_ARMS, status(details), details);
    }

    /**
     * {@link ExtremeValueScenario#SWAPPED_ARMS}
     */
    private void swappedArms(VerificationReport report, List<String> arms, Map<String, double[]> base) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<String> details = new ArrayList<>();
        final SingleDiseaseAndPopulationModel swapped = regenerate(BaseModel.ArmArrangement.SWAPPED, details);
        if (swapped == null) {
            report.add(ExtremeValueScenario.SWAPPED_ARMS, Status.NOT_APPLICABLE, details);
            return;
        }
        final List<String> swappedArms = armNames(swapped);
        if (!swappedArms.equals(List.of(arms.get(1), arms.get(0)))) {
            details.add("The arms are " + swappedArms + " instead of " + List.of(arms.get(1), arms.get(0)));
        }
        else {
            try (Workbook workbook = factory.create(swapped)) {
                final Session session = new Session(workbook, swappedArms.size());
                session.checkCells(details);
                final Map<String, double[]> results = session.results(swappedArms);
                for (String arm : arms) {
                    for (int p = 0; p < PAYOFF_NAMES.length; p++) {
                        if (!close(base.get(arm)[p], results.get(arm)[p])) {
                            details.add(String.format("%s of %s change from %s to %s", PAYOFF_NAMES[p], arm, base.get(arm)[p], results.get(arm)[p]));
                        }
                    }
                }
            }
        }
        report.add(ExtremeValueScenario.SWAPPED_ARMS, status(details), details);
    }

    /**
     * Generates again the model of this verifier from its experiment, with another arrangement of its arms
     * @param arrangement The arrangement of the arms
     * @param details The details of the scenario, where the reason is added if the model cannot be generated again
     * @return The model generated again, or null if it cannot be generated again with another arrangement of its arms
     * @throws IOException If the experiment cannot be built or the model cannot be created
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private SingleDiseaseAndPopulationModel regenerate(BaseModel.ArmArrangement arrangement, List<String> details) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        if (!(model instanceof BaseModel)) {
            details.add("The arms of a " + model.getClass().getSimpleName() + " cannot be arranged");
            return null;
        }
        final ExperimentWrapper experiment = model.getOSDiWrapper().buildExperiment(model.getExperimentWrapper().getIndividualIRI());
        final Model regenerated = CentralModelFactory.create(experiment);
        if (!(regenerated instanceof BaseModel baseModel) || !(regenerated instanceof SingleDiseaseAndPopulationModel singleModel)) {
            details.add("The model generated again is a " + regenerated.getClass().getSimpleName());
            return null;
        }
        baseModel.setArmArrangement(arrangement);
        return singleModel;
    }

    /**
     * Returns the names of the arms of the tree of a model
     * @param model A decision tree model
     * @return The names of the arms, in order
     * @throws IOException If the tree cannot be generated
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private static List<String> armNames(SingleDiseaseAndPopulationModel model) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        return model.getTree().getSuccessors().stream().map(BranchDestinationNode::name).toList();
    }

    /**
     * Returns a copy of a workbook
     * @param workbook A workbook
     * @return A copy of the workbook; the caller closes it
     * @throws IOException If the workbook cannot be written or read
     * @throws MalformedSimulationModelException If the model is malformed
     * @throws MalformedOSDiModelException If the model is malformed
     * @throws UnsupportedOSDiFeatureException If the model contains unsupported features
     */
    private static Workbook copy(Workbook workbook) throws IOException, MalformedSimulationModelException, MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()));
    }

    /**
     * Returns the tolerance of a comparison with a value
     * @param value A value
     * @return The tolerance of a comparison with the value
     */
    private static double tolerance(double value) {
        return TOLERANCE * Math.max(1.0, Math.abs(value));
    }

    /**
     * Checks whether two values are equal, with the relative tolerance {@link #TOLERANCE}
     * @param expected The expected value
     * @param actual The actual value
     * @return true if both values are equal
     */
    private static boolean close(double expected, double actual) {
        return Math.abs(expected - actual) <= tolerance(expected);
    }

    /**
     * Changes the values of the named cells of a workbook, evaluates it and restores the changes
     */
    private static final class Session {
        /** The workbook */
        private final Workbook workbook;
        /** The evaluator of the formulas of the workbook */
        private final FormulaEvaluator evaluator;
        /** The changes to restore, the last one first */
        private final Deque<Runnable> undo = new ArrayDeque<>();

        /** The number of arms of the tree */
        private final int nArms;

        Session(Workbook workbook, int nArms) {
            this.workbook = workbook;
            this.nArms = nArms;
            this.evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        }

        /**
         * Returns the cell of a name of the workbook
         * @param name The name
         * @return The cell of the name, or null if the workbook does not define the name
         */
        private Cell getCell(String name) {
            final Name named = workbook.getName(name);
            if (named == null) {
                return null;
            }
            final CellReference reference = new AreaReference(named.getRefersToFormula(), SpreadsheetVersion.EXCEL2007).getFirstCell();
            final Sheet sheet = workbook.getSheet(reference.getSheetName());
            final Row row = sheet.getRow(reference.getRow()) == null ? sheet.createRow(reference.getRow()) : sheet.getRow(reference.getRow());
            return row.getCell(reference.getCol()) == null ? row.createCell(reference.getCol()) : row.getCell(reference.getCol());
        }

        /**
         * Returns true if the workbook defines a name
         * @param name The name
         * @return true if the workbook defines the name
         */
        boolean isDefined(String name) {
            return workbook.getName(name) != null;
        }

        /**
         * Evaluates the cell of a name
         * @param name The name
         * @return The value of the cell
         * @throws IllegalStateException If the workbook does not define the name, or its cell is not a number
         */
        double getNumber(String name) {
            final Cell cell = getCell(name);
            if (cell == null) {
                throw new IllegalStateException("The workbook does not define the name " + name);
            }
            final CellValue value = evaluator.evaluate(cell);
            if (value == null || value.getCellType() != CellType.NUMERIC) {
                throw new IllegalStateException("The cell " + name + " is not a number: " + (value == null ? "empty" : value.formatAsString()));
            }
            return value.getNumberValue();
        }

        /**
         * Sets the value of the cell of a name, which replaces its formula
         * @param name The name
         * @param value The new value
         * @throws IllegalStateException If the workbook does not define the name
         */
        void set(String name, double value) {
            final List<String> details = new ArrayList<>();
            set(name, value, details);
            if (!details.isEmpty()) {
                throw new IllegalStateException(details.get(0));
            }
        }

        /**
         * Sets the value of the cell of a name, which replaces its formula
         * @param name The name (the short name of a parameter)
         * @param value The new value
         * @param details The details of the scenario, where a name without cell is added
         */
        void set(String name, double value, List<String> details) {
            final Cell cell = getCell(name);
            if (cell == null) {
                details.add(NOT_CHECKED + "the parameter " + name + " is not in the " + ParamSheet.SHEET_NAME + " sheet");
                return;
            }
            final Runnable restore;
            if (cell.getCellType() == CellType.FORMULA) {
                final String formula = cell.getCellFormula();
                restore = () -> cell.setCellFormula(formula);
            }
            else if (cell.getCellType() == CellType.NUMERIC) {
                final double old = cell.getNumericCellValue();
                restore = () -> cell.setCellValue(old);
            }
            else if (cell.getCellType() == CellType.STRING) {
                final String old = cell.getStringCellValue();
                restore = () -> cell.setCellValue(old);
            }
            else {
                restore = cell::setBlank;
            }
            undo.push(restore);
            // Setting the value of a formula cell only changes its cached result: the formula must be removed first
            if (cell.getCellType() == CellType.FORMULA) {
                cell.removeFormula();
            }
            cell.setCellValue(value);
        }

        /**
         * Sets the value of the cells of several names
         * @param names The names (short names of parameters)
         * @param value The new value
         * @param details The details of the scenario, where a name without cell is added
         */
        void setAll(Iterable<String> names, double value, List<String> details) {
            for (String name : names) {
                set(name, value, details);
            }
        }

        /**
         * Sets the value of the cells of several names, each one to its own value
         * @param values The new value of each name (short names of parameters)
         * @param details The details of the scenario, where a name without cell is added
         */
        void setAll(Map<String, Double> values, List<String> details) {
            for (Map.Entry<String, Double> value : values.entrySet()) {
                set(value.getKey(), value.getValue(), details);
            }
        }

        /**
         * Restores every change since the last restoration
         */
        void restore() {
            while (!undo.isEmpty()) {
                undo.pop().run();
            }
            evaluator.clearAllCachedResultValues();
        }

        /**
         * Returns the results of the arms
         * @param arms The names of the arms
         * @return The cost, life years and QALYs of each arm, by name
         */
        Map<String, double[]> results(List<String> arms) {
            evaluator.clearAllCachedResultValues();
            final Map<String, double[]> results = new LinkedHashMap<>();
            for (String arm : arms) {
                final double[] values = new double[Model.PayoffType.values().length];
                for (Model.PayoffType payoff : Model.PayoffType.values()) {
                    values[payoff.ordinal()] = getNumber(payoff.getPrefix() + arm);
                }
                results.put(arm, values);
            }
            return results;
        }

        /**
         * Checks that no formula cell of the sheets of the model, of the parameters and of the results evaluates to an error, and that the
         * probabilities of the leaves of each arm are in [0, 1] and add up to 1
         * @param details The details of the scenario, where the cells that fail are added
         */
        void checkCells(List<String> details) {
            evaluator.clearAllCachedResultValues();
            final List<String> errors = new ArrayList<>();
            for (Row row : workbook.getSheet(ModelSheet.SHEET_NAME)) {
                for (Cell cell : row) {
                    checkCell(cell, errors);
                }
            }
            // The live values of the parameters. The probabilistic values are not checked: they are not used in a deterministic evaluation, and
            // some of their functions cannot be evaluated outside Excel
            for (Row row : workbook.getSheet(ParamSheet.SHEET_NAME)) {
                final Cell cell = row.getCell(ParamSheet.LIVE_VALUE_COLUMN_INDEX);
                if (cell != null) {
                    checkCell(cell, errors);
                }
            }
            // The results of the arms in the Process sheet. The rest of the row (incremental ratios, values of the parameters for the PSA) is
            // not checked: an incremental ratio has no value if both arms have the same effects
            final Row results = workbook.getSheet(ProcessSheet.SHEET_NAME).getRow(ProcessSheet.RESULTS_ROW_INDEX);
            if (results != null) {
                for (int col = ProcessSheet.FIRST_PAYOFF_COL_INDEX; col < ProcessSheet.FIRST_PAYOFF_COL_INDEX + nArms * Model.PayoffType.values().length; col++) {
                    final Cell cell = results.getCell(col);
                    if (cell != null) {
                        checkCell(cell, errors);
                    }
                }
            }
            if (!errors.isEmpty()) {
                details.add(errors.size() + " cells with an error, e.g., " + String.join("; ", errors.subList(0, Math.min(MAX_LISTED_CELLS, errors.size()))));
            }
            checkProbabilities(details);
        }

        /**
         * Adds a cell to a list of errors if it is a formula that evaluates to an error
         * @param cell A cell
         * @param errors The list of errors
         */
        private void checkCell(Cell cell, List<String> errors) {
            if (cell.getCellType() != CellType.FORMULA) {
                return;
            }
            final String where = cell.getSheet().getSheetName() + "!" + new CellReference(cell).formatAsString(false);
            try {
                final CellValue value = evaluator.evaluate(cell);
                if (value != null && value.getCellType() == CellType.ERROR) {
                    errors.add(where + " = " + value.formatAsString() + " (" + cell.getCellFormula() + ")");
                }
            } catch (RuntimeException e) {
                errors.add(where + " cannot be evaluated: " + e.getMessage());
            }
        }

        /**
         * Checks that the probabilities of the leaves of each arm are in [0, 1] and add up to 1. The leaves of each arm are the range of the
         * formula of the summary of the model sheet (SUM(range)=1).
         * @param details The details of the scenario, where the arms that fail are added
         */
        private void checkProbabilities(List<String> details) {
            final Sheet sheet = workbook.getSheet(ModelSheet.SHEET_NAME);
            for (int arm = 0; ; arm++) {
                final Row row = sheet.getRow(ModelSheet.SUMMARY_ROW_INDEX + 1 + arm);
                final Cell check = row == null ? null : row.getCell(ModelSheet.SUMMARY_COLUMN_INDEX + 1);
                if (check == null || check.getCellType() != CellType.FORMULA) {
                    return;
                }
                final String formula = check.getCellFormula();
                final String range = formula.substring(formula.indexOf('(') + 1, formula.indexOf(')'));
                checkLeaves(sheet, row.getCell(ModelSheet.SUMMARY_COLUMN_INDEX).getStringCellValue(), CellRangeAddress.valueOf(range), details);
            }
        }

        /**
         * Checks that the probabilities of the leaves of an arm are in [0, 1] and add up to 1
         * @param sheet The model sheet
         * @param armName The name of the arm
         * @param leaves The range of the probabilities of the leaves of the arm
         * @param details The details of the scenario, where the arm is added if it fails
         */
        private void checkLeaves(Sheet sheet, String armName, CellRangeAddress leaves, List<String> details) {
            double sum = 0.0;
            final List<String> outOfRange = new ArrayList<>();
            for (int r = leaves.getFirstRow(); r <= leaves.getLastRow(); r++) {
                final Row leafRow = sheet.getRow(r);
                final Cell leaf = leafRow == null ? null : leafRow.getCell(leaves.getFirstColumn());
                final OptionalDouble value = numericValue(leaf);
                if (value.isPresent()) {
                    final double p = value.getAsDouble();
                    sum += p;
                    if (p < -TOLERANCE || p > 1.0 + TOLERANCE) {
                        outOfRange.add(new CellReference(leaf).formatAsString(false) + " = " + p);
                    }
                }
            }
            if (!outOfRange.isEmpty()) {
                details.add("Probabilities out of [0, 1] in " + armName + ": " + String.join("; ", outOfRange.subList(0, Math.min(MAX_LISTED_CELLS, outOfRange.size()))));
            }
            if (Math.abs(sum - 1.0) > 1e-6) {
                details.add("The probabilities of the leaves of " + armName + " add up to " + sum);
            }
        }

        /**
         * Returns the numeric value of a cell
         * @param cell A cell, or null
         * @return The value of the cell, or empty if it has no number or formula, or its formula does not give a number
         */
        private OptionalDouble numericValue(Cell cell) {
            if (cell == null || (cell.getCellType() != CellType.FORMULA && cell.getCellType() != CellType.NUMERIC)) {
                return OptionalDouble.empty();
            }
            final CellValue value = evaluator.evaluate(cell);
            return (value == null || value.getCellType() != CellType.NUMERIC) ? OptionalDouble.empty() : OptionalDouble.of(value.getNumberValue());
        }
    }
}

package es.ull.simulation.hta.osdi.decisiontree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import es.ull.simulation.hta.osdi.decisiontree.excelport.HTAExcelModelFactory;
import es.ull.simulation.hta.osdi.decisiontree.excelport.ModelSheet;
import es.ull.simulation.hta.osdi.decisiontree.verification.ExtremeValueScenario;
import es.ull.simulation.hta.osdi.decisiontree.verification.ExtremeValueVerifier;
import es.ull.simulation.hta.osdi.decisiontree.verification.VerificationReport;
import es.ull.simulation.hta.osdi.decisiontree.verification.VerificationReport.Status;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.utils.ExcelTools;

/**
 * Extreme value verification of the decision trees (ADR-021): every case of {@link TestHTAExcelGeneration} and a selection of the cases of
 * {@link DecisionTreeCatalog} must pass every scenario that applies to them, except the known findings. {@link TestExtremeValueCatalog} verifies
 * every case of the catalog in the validation profile. The verifier itself is checked with workbooks altered on purpose: each property must fail
 * when the formulas are wrong.
 */
@OSDiTest
class TestExtremeValueVerification {
    /**
     * Scenarios that fail in a case because of a known defect, with the backlog item that records it. The test checks that they still fail, so
     * that the entry is removed when the defect is fixed.
     */
    static final Map<String, Map<ExtremeValueScenario, String>> KNOWN_FINDINGS = Map.of();

    /**
     * Cases of the catalog that cover what the cases of the Excel generation do not: alternatives with and without null progression (S07, S08),
     * effects on a risk, a cost and a disutility (P02, P05, P06), utilities of an intervention (P13), a time to event (P26), an intervention with a
     * target (I03), an initial proportion (R11), probabilities over a reference period and within a window (R14, R24), and the results of the
     * strategies (P47, P50, P54, P65, P70, P72)
     */
    private static final Set<String> SELECTED_CATALOG_CASES = Set.of("TT_S07_Experiment", "TT_S08_Experiment", "TT_P02_Experiment",
        "TT_P05_Experiment", "TT_P06_Experiment", "TT_P13_Experiment", "TT_P26_Experiment", "TT_I03_Experiment", "TT_R11_Experiment",
        "TT_R14_Experiment", "TT_R24_Experiment", "TT_P47_Experiment", "TT_P50_Experiment", "TT_P54_Experiment", "TT_P65_Experiment",
        "TT_P70_Experiment", "TT_P72_Experiment");
    /** The scenarios on the results of the strategies */
    private static final Set<ExtremeValueScenario> STRATEGY_SCENARIOS = Set.of(ExtremeValueScenario.CERTAIN_STRATEGY_RESULTS,
        ExtremeValueScenario.IMPOSSIBLE_STRATEGY_RESULTS);
    /** The ontology of the newborn screening cases */
    private static final String NBS = "/OSDi_test_tree_nbs.ttl";
    /** The experiment of the example of Evans et al. (1997) */
    private static final String EVANS_EXPERIMENT = "EVANS_Experiment";
    /** A case of the Excel generation used to alter the workbook on purpose: a simple model with two arms and no discount */
    private static final String[] ALTERED_CASE = {"/OSDi_test.ttl", "TEST_Experiment2"};

    static Stream<Arguments> excelCases() {
        return TestHTAExcelGeneration.cases().map(tc -> Arguments.of(tc.ontologyResource(), tc.modelName()));
    }

    static Stream<Arguments> catalogCases() {
        return DecisionTreeCatalog.allCases().stream().filter(tc -> SELECTED_CATALOG_CASES.contains(tc.experiment()))
            .map(tc -> Arguments.of(tc.ontology(), tc.experiment()));
    }

    /**
     * Verifies a case: no scenario fails, except the known findings, which must still fail
     * @param ontology The resource with the ontology
     * @param experiment The name of the experiment
     * @return The report of the verification
     * @throws Exception If the model cannot be loaded or verified
     */
    static VerificationReport verify(String ontology, String experiment) throws Exception {
        final SingleDiseaseAndPopulationModel model = DecisionTreeTestSupport.loadModel(ontology, experiment);
        final VerificationReport report = new ExtremeValueVerifier(model, DecisionTreeTestSupport::createWorkbookInMemory).verify();
        final Map<ExtremeValueScenario, String> known = KNOWN_FINDINGS.getOrDefault(experiment, Map.of());
        for (VerificationReport.Result result : report.getResults()) {
            if (known.containsKey(result.scenario())) {
                assertEquals(Status.FAILED, result.status(), experiment + ": the scenario " + result.scenario() + " passes now. Remove it from KNOWN_FINDINGS ("
                    + known.get(result.scenario()) + ")\n" + report);
            }
            else {
                assertNotEquals(Status.FAILED, result.status(), report.toString());
            }
        }
        return report;
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("excelCases")
    void excelCasesPassEveryScenario(String ontology, String experiment) throws Exception {
        verify(ontology, experiment);
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("catalogCases")
    void selectedCatalogCasesPassEveryScenario(String ontology, String experiment) throws Exception {
        verify(ontology, experiment);
    }

    @Test
    void everyScenarioAppliesToAlternativesWithNullProgression() throws Exception {
        // Two alternative developments and a null progression, with costs, disutilities and effects on the life expectancy
        final VerificationReport report = verify(DecisionTreeCatalog.DEVELOPMENTS, "TT_S07_Experiment");
        for (ExtremeValueScenario scenario : ExtremeValueScenario.values()) {
            // The model has no strategy
            assertEquals(STRATEGY_SCENARIOS.contains(scenario) ? Status.NOT_APPLICABLE : Status.PASSED, report.getResult(scenario).orElseThrow().status(), report.toString());
        }
    }

    /**
     * The scenarios on the results of the strategies apply, and pass, in models with adverse events and outcomes (P47), chains of outcomes (P50), a
     * strategy that fails because of a risk and has a fatal adverse event (P65), rules of alternatives with a null option after an outcome (P70) and in
     * a manifestation (P72), and explicit outcomes of the detection strategies of newborn screening, with a retest after an inconclusive result (B05)
     */
    @ParameterizedTest
    @CsvSource({DecisionTreeCatalog.PAYOFFS + ",TT_P47_Experiment", DecisionTreeCatalog.PAYOFFS + ",TT_P50_Experiment", DecisionTreeCatalog.PAYOFFS + ",TT_P65_Experiment",
        DecisionTreeCatalog.PAYOFFS + ",TT_P70_Experiment", DecisionTreeCatalog.PAYOFFS + ",TT_P72_Experiment", NBS + ",TT_B05_Experiment"})
    void strategyResultsAreChecked(String ontology, String experiment) throws Exception {
        final VerificationReport report = verify(ontology, experiment);
        for (ExtremeValueScenario scenario : STRATEGY_SCENARIOS) {
            final VerificationReport.Result result = report.getResult(scenario).orElseThrow();
            assertEquals(Status.PASSED, result.status(), report.toString());
            assertEquals(List.of(), result.details(), report.toString());
        }
        assertTrue(report.getUnclassified().stream().noneMatch(name -> name.contains("Risk") || name.contains("Proportion")), report.toString());
    }

    @Test
    void outcomeWithTimeToEventIsNotChecked() throws Exception {
        final VerificationReport report = verify(DecisionTreeCatalog.PAYOFFS, "TT_P54_Experiment");
        final VerificationReport.Result result = report.getResult(ExtremeValueScenario.CERTAIN_STRATEGY_RESULTS).orElseThrow();
        assertEquals(Status.NOT_APPLICABLE, result.status(), report.toString());
        assertTrue(result.details().stream().anyMatch(detail -> detail.contains("TT_P54_FailureTime is not a probability")), report.toString());
        assertTrue(report.getUnclassified().contains("TT_P54_FailureTime"), report.toString());
    }

    @Test
    void riskDifferencesDoNotMakeTheStrategyResultsFail() throws Exception {
        // The relief with cafergot is that of sumatriptan minus a difference, and an effect subtracts another difference from the risk of recurrence
        final SingleDiseaseAndPopulationModel model = DecisionTreeTestSupport.loadModelFromFile(Paths.get("examples/evans1997-migraine/evans1997-migraine.ttl"), EVANS_EXPERIMENT);
        final VerificationReport report = new ExtremeValueVerifier(model, DecisionTreeTestSupport::createWorkbookInMemory).verify();
        final VerificationReport.Result certain = report.getResult(ExtremeValueScenario.CERTAIN_STRATEGY_RESULTS).orElseThrow();
        assertEquals(Status.PASSED, certain.status(), report.toString());
        // Only a recurrence risk of 0 is left out
        assertEquals(2, certain.details().size(), report.toString());
        assertTrue(certain.details().stream().allMatch(detail -> detail.contains("subtracting EVANS_RecurrenceRiskDifference from EVANS_RecurrenceRisk = 0")), report.toString());
        assertEquals(Status.PASSED, report.getResult(ExtremeValueScenario.IMPOSSIBLE_STRATEGY_RESULTS).orElseThrow().status(), report.toString());
    }

    /**
     * Verifies the altered case, whose workbooks (including those of the trees generated again) are altered on purpose
     * @param alteration Alters a workbook, given the name of its first arm
     * @return The report of the verification
     * @throws Exception If the model cannot be loaded or verified
     */
    private static VerificationReport verifyAltered(BiConsumer<Workbook, String> alteration) throws Exception {
        return verifyAltered(ALTERED_CASE[0], ALTERED_CASE[1], alteration);
    }

    /**
     * Verifies a case whose workbooks (including those of the trees generated again) are altered on purpose
     * @param ontology The resource with the ontology
     * @param experiment The name of the experiment
     * @param alteration Alters a workbook, given the name of its first arm
     * @return The report of the verification
     * @throws Exception If the model cannot be loaded or verified
     */
    private static VerificationReport verifyAltered(String ontology, String experiment, BiConsumer<Workbook, String> alteration) throws Exception {
        final SingleDiseaseAndPopulationModel model = DecisionTreeTestSupport.loadModel(ontology, experiment);
        return new ExtremeValueVerifier(model, m -> {
            final Workbook workbook = DecisionTreeTestSupport.createWorkbookInMemory(m);
            alteration.accept(workbook, m.getTree().getSuccessors().get(0).name());
            return workbook;
        }).verify();
    }

    /**
     * Returns the cell of a name of a workbook
     * @param workbook A workbook
     * @param name The name
     * @return The cell of the name
     */
    private static Cell namedCell(Workbook workbook, String name) {
        final CellReference reference = new AreaReference(workbook.getName(name).getRefersToFormula(), SpreadsheetVersion.EXCEL2007).getFirstCell();
        return ExcelTools.getOrCreateCell(workbook.getSheet(reference.getSheetName()), reference.getRow(), reference.getCol());
    }

    /**
     * Returns the first leaf of the first arm, from the range of the check of its probabilities in the summary (SUM(range)=1)
     * @param workbook A workbook
     * @return The cell with the probability of the leaf
     */
    private static Cell firstLeaf(Workbook workbook) {
        final String check = ExcelTools.getOrCreateCell(workbook.getSheet(ModelSheet.SHEET_NAME), ModelSheet.SUMMARY_ROW_INDEX + 1,
            ModelSheet.SUMMARY_COLUMN_INDEX + 1).getCellFormula();
        final CellRangeAddress leaves = CellRangeAddress.valueOf(check.substring(check.indexOf('(') + 1, check.indexOf(')')));
        final Cell leaf = ExcelTools.getOrCreateCell(workbook.getSheet(ModelSheet.SHEET_NAME), leaves.getFirstRow(), leaves.getFirstColumn());
        assertEquals(CellType.FORMULA, leaf.getCellType(), "The first leaf is expected to be a formula");
        return leaf;
    }

    /**
     * Asserts that a scenario fails
     * @param report The report of the verification
     * @param scenario The scenario
     */
    private static void assertFails(VerificationReport report, ExtremeValueScenario scenario) {
        assertEquals(Status.FAILED, report.getResult(scenario).orElseThrow().status(), report.toString());
    }

    @Test
    void unalteredCasePasses() throws Exception {
        final VerificationReport report = verifyAltered((workbook, arm) -> { });
        assertFalse(report.hasFailures(), report.toString());
    }

    @Test
    void costThatDoesNotDependOnTheCostsFails() throws Exception {
        final VerificationReport report = verifyAltered((workbook, arm) -> {
            final Cell cost = namedCell(workbook, Model.PayoffType.COST.getPrefix() + arm);
            cost.setCellFormula(cost.getCellFormula() + " + 100");
        });
        assertFails(report, ExtremeValueScenario.ZERO_COSTS);
        // Only the first arm is altered, wherever it is
        assertFails(report, ExtremeValueScenario.IDENTICAL_ARMS);
        assertFails(report, ExtremeValueScenario.SWAPPED_ARMS);
    }

    @Test
    void qalysThatAddAConstantFail() throws Exception {
        final VerificationReport report = verifyAltered((workbook, arm) -> {
            final Cell qalys = namedCell(workbook, Model.PayoffType.QALY.getPrefix() + arm);
            qalys.setCellFormula(qalys.getCellFormula() + " + 0.5");
        });
        assertFails(report, ExtremeValueScenario.PERFECT_HEALTH);
    }

    @Test
    void costThatGrowsWithTheDiscountFails() throws Exception {
        final VerificationReport report = verifyAltered((workbook, arm) -> {
            final Cell cost = namedCell(workbook, Model.PayoffType.COST.getPrefix() + arm);
            // The leaves are discounted, so the cost must grow faster than they decrease
            cost.setCellFormula("(" + cost.getCellFormula() + ") * (1 + 100 * " + HTAExcelModelFactory.CommonNamedRanges.DISCOUNT_COSTS.getName() + ")");
        });
        assertFails(report, ExtremeValueScenario.NO_DISCOUNT);
    }

    @Test
    void probabilitiesThatDoNotAddUpToOneFail() throws Exception {
        final VerificationReport report = verifyAltered((workbook, arm) -> {
            final Cell leaf = firstLeaf(workbook);
            leaf.setCellFormula("(" + leaf.getCellFormula() + ") + 0.5");
        });
        for (ExtremeValueScenario scenario : Set.of(ExtremeValueScenario.NO_DISCOUNT, ExtremeValueScenario.ZERO_COSTS, ExtremeValueScenario.PERFECT_HEALTH)) {
            assertFails(report, scenario);
            assertTrue(report.getResult(scenario).orElseThrow().details().stream().anyMatch(detail -> detail.contains("add up to")), report.toString());
        }
    }

    /** Only the certain results reveal a probability that is wrong when the risk of an adverse event or a proportion is 1, or when it is 0 */
    @ParameterizedTest
    @CsvSource({"TT_P47_Experiment,TT_P47_Rash_Risk,1", "TT_P47_Experiment,TT_P47_Rash_Risk,0", "TT_P70_Experiment,TT_P70_R2_Proportion,1"})
    void probabilityWrongWithACertainResultFails(String experiment, String risk, int value) throws Exception {
        final VerificationReport report = verifyAltered(DecisionTreeCatalog.PAYOFFS, experiment, (workbook, arm) -> {
            final Cell leaf = firstLeaf(workbook);
            leaf.setCellFormula("(" + leaf.getCellFormula() + ") + IF(" + risk + "=" + value + ",0.5,0)");
        });
        assertOnlyFails(report, ExtremeValueScenario.CERTAIN_STRATEGY_RESULTS);
    }

    /** Only the impossible results reveal a cost that is counted without its probability: of an adverse event, of the strategy that follows an outcome,
     * of an alternative and of the test that follows an inconclusive result */
    @ParameterizedTest
    @CsvSource({DecisionTreeCatalog.PAYOFFS + ",TT_P47_Experiment,TT_P47_Rash_Cost", DecisionTreeCatalog.PAYOFFS + ",TT_P50_Experiment,TT_P50_R_Cost",
        DecisionTreeCatalog.PAYOFFS + ",TT_P70_Experiment,TT_P70_R2_Cost", NBS + ",TT_B05_Experiment,TT_B05_S2_Cost"})
    void costOfAnImpossibleResultFails(String ontology, String experiment, String costName) throws Exception {
        final VerificationReport report = verifyAltered(ontology, experiment, (workbook, arm) -> {
            // In both arms, so that the scenarios that change them do not notice it
            for (Name name : workbook.getAllNames()) {
                if (name.getNameName().startsWith(Model.PayoffType.COST.getPrefix()) && namedCell(workbook, name.getNameName()).getSheet().getSheetName().equals(ModelSheet.SHEET_NAME)) {
                    final Cell cost = namedCell(workbook, name.getNameName());
                    cost.setCellFormula(cost.getCellFormula() + " + 0.1 * " + costName);
                }
            }
        });
        assertOnlyFails(report, ExtremeValueScenario.IMPOSSIBLE_STRATEGY_RESULTS);
    }

    /**
     * Asserts that a scenario fails, and the rest do not
     * @param report The report of the verification
     * @param failing The scenario
     */
    private static void assertOnlyFails(VerificationReport report, ExtremeValueScenario failing) {
        for (VerificationReport.Result result : report.getResults()) {
            assertEquals(result.scenario() == failing, result.status() == Status.FAILED, result.scenario() + "\n" + report);
        }
    }
}

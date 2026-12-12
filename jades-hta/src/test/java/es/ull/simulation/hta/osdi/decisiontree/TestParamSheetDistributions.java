package es.ull.simulation.hta.osdi.decisiontree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellAddress;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import es.ull.simulation.hta.osdi.decisiontree.excelport.ParamSheet;

/**
 * Checks the columns of the second-order parameters in the sheet of parameters of the Excel model, with distributions of one and two
 * parameters (case P78: P02 with an exponential cost, Poisson years of life lost, a Bernoulli risk and a beta disutility).
 */
@DisplayName("Distributions of the second-order parameters in the Excel model")
class TestParamSheetDistributions {
    /** Columns of the sheet of parameters (see ParamSheet.ColumnNames) */
    private static final int NAME = 1;
    private static final int PROBABILISTIC_VALUE = 6;
    private static final int DETERMINISTIC_VALUE = 7;
    private static final int DISTRIBUTION = 9;
    private static final int DIST_PARAM1 = 10;
    private static final int DIST_PARAM2 = 11;

    private static Workbook workbook;

    @BeforeAll
    static void createWorkbook() throws Exception {
        workbook = DecisionTreeTestSupport.createWorkbookInMemory(DecisionTreeTestSupport.loadModel(DecisionTreeCatalog.PAYOFFS, "TT_P78_Experiment"));
    }

    @AfterAll
    static void closeWorkbook() throws Exception {
        workbook.close();
    }

    static Stream<Arguments> parameters() {
        return Stream.of(
            Arguments.of("TT_P78_Severe_Cost", "EXPONENTIAL", 1000.0, new double[] {0.001}),
            Arguments.of("TT_P78_Severe_LERMagnitude", "POISSON", 20.0, new double[] {20.0}),
            Arguments.of("TT_P78_Severe_Risk", "BERNOULLI", 0.8, new double[] {0.8}),
            Arguments.of("TT_P78_Severe_Disutility", "BETA", 0.4, new double[] {4.0, 6.0}));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("parameters")
    @DisplayName("Each distribution writes its parameters, and leaves blank the column it does not use")
    void writesTheParametersOfTheDistribution(String name, String distribution, double expected, double[] distParams) {
        final Row row = findRow(name);
        assertEquals(distribution, row.getCell(DISTRIBUTION).getStringCellValue(), name);
        assertEquals(expected, row.getCell(DETERMINISTIC_VALUE).getNumericCellValue(), 1e-12, name);
        assertEquals(distParams[0], row.getCell(DIST_PARAM1).getNumericCellValue(), 1e-12, name);
        final Cell param2 = row.getCell(DIST_PARAM2);
        if (distParams.length > 1) {
            assertEquals(distParams[1], param2.getNumericCellValue(), 1e-12, name);
        }
        else {
            assertTrue(param2 == null || CellType.BLANK.equals(param2.getCellType()), name + ": the second parameter must be blank");
        }
        final String formula = row.getCell(PROBABILISTIC_VALUE).getCellFormula();
        assertTrue(formula.contains(row.getCell(DIST_PARAM1).getAddress().formatAsString()), name + ": " + formula);
        final String param2Address = new CellAddress(row.getRowNum(), DIST_PARAM2).formatAsString();
        assertEquals(distParams.length > 1, formula.contains(param2Address), name + ": " + formula);
    }

    private static Row findRow(String name) {
        final Sheet sheet = workbook.getSheet(ParamSheet.SHEET_NAME);
        for (Row row : sheet) {
            final Cell cell = row.getCell(NAME);
            if (cell != null && CellType.STRING.equals(cell.getCellType()) && name.equals(cell.getStringCellValue())) {
                return row;
            }
        }
        return fail("The parameter " + name + " is not in the sheet of parameters");
    }
}

package es.ull.simulation.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelFormulaLibraryTest {

    @Test
    void shouldFormatFormulas() {
        assertEquals("SUM(A1:A3)", ExcelFormulaLibrary.SUM.getFormula("A1:A3"));
        assertEquals("ROUND(A1,0)", ExcelFormulaLibrary.ROUND0.getFormula("A1"));
        assertEquals("AND(A1 <= B1, B1 <= C1)", ExcelFormulaLibrary.AND.getFormula("A1 <= B1, B1 <= C1"));
    }

    @Test
    void shouldFormatWithCellReferences() {
        String formula = ExcelFormulaLibrary.COUNT.getFormula(new CellReference(0, 0));
        assertEquals("COUNT(A1)", formula);
    }

    @Test
    void shouldHandleUniformInverse() {
        String formula = ExcelFormulaLibrary.UNIFORM_INV.getFormula("RAND()", "A1", "B1");
        assertEquals("RAND() * (A1 - B1) + B1", formula);
    }

    @Test
    void shouldInvertTheExponentialDistribution() throws IOException {
        // Quantile of an exponential of rate 0.5: -ln(1 - u) / 0.5, from 0 when u = 0
        for (double u : new double[] {0.0, 0.1, 0.5, 0.9, 0.999}) {
            assertEquals(-Math.log(1 - u) / 0.5, evaluate(ExcelFormulaLibrary.EXPONENTIAL_INV, u, 0.5), 1e-12, "u = " + u);
        }
    }

    @Test
    void shouldInvertThePoissonDistribution() throws IOException {
        // POI does not evaluate POISSON over the array of SUMPRODUCT, so the formula is only checked to be well formed: it counts the values
        // k = 0, 1, ... below lambda + 10 * sqrt(lambda) + 10 whose cumulative probability is lower than u
        final String formula = ExcelFormulaLibrary.POISSON_INV.getFormula("A1", "B1");
        assertEquals("SUMPRODUCT(1*(POISSON(ROW(INDIRECT(\"1:\"&CEILING(B1+10*SQRT(B1)+10,1)))-1,B1,TRUE)<A1))", formula);
        try (Workbook workbook = new XSSFWorkbook()) {
            assertDoesNotThrow(() -> workbook.createSheet().createRow(0).createCell(0).setCellFormula(formula));
        }
    }

    /**
     * Evaluates with POI the inverse of a distribution of one parameter, with the uniform and the parameter in cells A1 and B1
     */
    static double evaluate(ExcelFormulaLibrary inverse, double u, double parameter) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            final Row row = workbook.createSheet().createRow(0);
            row.createCell(0).setCellValue(u);
            row.createCell(1).setCellValue(parameter);
            final Cell cell = row.createCell(2);
            cell.setCellFormula(inverse.getFormula("A1", "B1"));
            return workbook.getCreationHelper().createFormulaEvaluator().evaluate(cell).getNumberValue();
        }
    }
}

package es.ull.simulation.utils;

import java.util.Arrays;

public enum ExcelFormulaLibrary implements ExcelFormula {
    RAND("RAND()"),
    EXP("EXP(%s)"),
    POWER("POWER(%s,%s)"),
    INDIRECT("INDIRECT(%s)"),
    SUM("SUM(%s)"),
    PRODUCT("PRODUCT(%s)"),
    MIN("MIN(%s)"),
    MAX("MAX(%s)"),
    COUNT("COUNT(%s)"),
    COUNTIF("COUNTIF(%s,%s)"),
    AVERAGE("AVERAGE(%s)"),
    STD_DEV("STDEV(%s)"),
    OFFSET("OFFSET(%s,%s,%s,%s)"),
    PERCENTILE05("PERCENTILE(%s,0.5)"),
    PERCENTILE0025("PERCENTILE(%s,0.025)"),
    PERCENTILE0975("PERCENTILE(%s,0.975)"),
    R2("INDEX(LINEST(%s,%s,TRUE,TRUE),3,1)"),
    BETA_INV("_xlfn.BETA.INV(%s,%s,%s)"),
    GAMMA_INV("_xlfn.GAMMA.INV(%s,%s,%s)"),
    NORMAL_INV("_xlfn.NORM.INV(%s,%s,%s)"),
    /**
     * Inverse of the Poisson distribution of mean lambda for a uniform u in [0, 1): the smallest k such that P(X &le; k) &ge; u, computed as the
     * number of values k = 0, 1, ... with P(X &le; k) &lt; u (Excel has no inverse of the Poisson distribution). The values are bounded by
     * lambda + 10 * sqrt(lambda) + 10, beyond which P(X &le; k) is 1 within the precision of a double. Operands: u and lambda.
     */
    POISSON_INV("SUMPRODUCT(1*(POISSON(ROW(INDIRECT(\"1:\"&CEILING(%2$s+10*SQRT(%2$s)+10,1)))-1,%2$s,TRUE)<%1$s))"),
    /** Inverse of the exponential distribution of rate lambda for a uniform u in [0, 1): -LN(1 - u) / lambda (1 - u is never 0) */
    EXPONENTIAL_INV("-LN(1 - %s) / %s"),
    UNIFORM_INV("%s * (%s - %s) + %s") {
        @Override
        public String getFormula(Object... operands) {
            // The template expects four operands, but the uniform expression only requires rand, min and max.
            Object [] newOperands = new Object[operands.length + 1];
            newOperands = Arrays.copyOf(operands, operands.length + 1);
            // Hence, we replicate the last operand to fill the expected number of operands.
            newOperands[operands.length] = operands[operands.length - 1];
            return super.getFormula(newOperands);
        }
    },
    BERNOULLI_INV("(%s < %s) * 1"),
    VLOOKUP("VLOOKUP(%s,%s,%s,%s)"),
    HLOOKUP("HLOOKUP(%s,%s,%s,%s)"),
    VLOOKUP_EXACT("VLOOKUP(%s,%s,%s,FALSE)"),
    HLOOKUP_EXACT("HLOOKUP(%s,%s,%s,FALSE)"),
    IF("IF(%s,%s,%s)"),
    AND("AND(%s)"),
    ROUND("ROUND(%s,%s)"),
    ROUND0("ROUND(%s,0)");

    private final String template;

    private ExcelFormulaLibrary(String template) {
        this.template = template;
    }

    @Override
    public String getTemplate() {
        return template;
    }
}

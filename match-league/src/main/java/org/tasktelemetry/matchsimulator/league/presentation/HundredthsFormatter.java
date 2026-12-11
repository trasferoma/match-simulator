package org.tasktelemetry.matchsimulator.league.presentation;

public final class HundredthsFormatter {

    private static final int HUNDREDTHS_PER_UNIT = 100;
    private static final int FIRST_TWO_DIGIT_DECIMAL = 10;
    private static final String DECIMAL_SEPARATOR = ",";
    private static final String LEADING_ZERO = "0";

    public String format(int hundredths) {
        if (hundredths < 0) {
            throw new IllegalArgumentException("hundredths must not be negative, was " + hundredths);
        }
        int wholePart = hundredths / HUNDREDTHS_PER_UNIT;
        int decimalPart = hundredths % HUNDREDTHS_PER_UNIT;
        String decimalDigits = describeDecimalDigits(decimalPart);
        return wholePart + DECIMAL_SEPARATOR + decimalDigits;
    }

    private String describeDecimalDigits(int decimalPart) {
        String digits = String.valueOf(decimalPart);
        boolean needsLeadingZero = decimalPart < FIRST_TWO_DIGIT_DECIMAL;
        return needsLeadingZero ? LEADING_ZERO + digits : digits;
    }
}

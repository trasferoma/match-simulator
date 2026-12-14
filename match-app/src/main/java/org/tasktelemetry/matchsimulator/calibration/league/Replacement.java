package org.tasktelemetry.matchsimulator.calibration.league;

public record Replacement(int leaverSalaryThousands, int replacementSalaryThousands, double leaverLevel,
        double replacementLevel) {

    public boolean isCheaperThanTheLeaver() {
        return replacementSalaryThousands < leaverSalaryThousands;
    }
}

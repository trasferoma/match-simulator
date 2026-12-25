package org.tasktelemetry.matchsimulator.engine.config.agents;

public record InjuryRiskConfig(double runningSpeed, double perRunningSecond, double perChallenge,
        double tirednessSlope) {

    public InjuryRiskConfig {
        if (runningSpeed <= 0 || perRunningSecond < 0 || perChallenge < 0 || tirednessSlope < 0) {
            throw new IllegalArgumentException("the running speed must be positive and no injury risk negative, were "
                    + runningSpeed + ", " + perRunningSecond + ", " + perChallenge + " and " + tirednessSlope);
        }
    }

    public static InjuryRiskConfig defaults() {
        return new InjuryRiskConfig(2.5, 0.0000045, 0.0004, 1.5);
    }
}

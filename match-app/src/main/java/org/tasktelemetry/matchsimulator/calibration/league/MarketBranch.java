package org.tasktelemetry.matchsimulator.calibration.league;

public enum MarketBranch {
    WITH_MARKET("con mercato"),
    WITHOUT_MARKET("senza mercato");

    private final String label;

    MarketBranch(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

package org.tasktelemetry.matchsimulator.dugout;

public record RosterRow(int number, String name, String position, String role, int stars, boolean outOfPosition,
        String fatigue, String caution, String unavailableReason, String letter, boolean letterEnabled) {
}

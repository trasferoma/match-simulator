package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

public record ApprovalChange(ApprovalReason reason, int deltaTenths, List<String> arguments) {

    public ApprovalChange {
        Objects.requireNonNull(reason, "approval change reason must not be null");
        Objects.requireNonNull(arguments, "approval change arguments must not be null");
        arguments = List.copyOf(arguments);
        requireNonZeroDelta(deltaTenths);
    }

    private static void requireNonZeroDelta(int deltaTenths) {
        if (deltaTenths == 0) {
            throw new IllegalArgumentException("an approval change must not be zero");
        }
    }
}

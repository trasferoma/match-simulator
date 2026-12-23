package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;

public record ClubSizeVerdict(ClubSize previousSize, ClubSize size, ClubSizeChangeReason reason,
        ClubSizeTrack track, ClubSeasonOutcome outcome) {

    private static final int MAXIMUM_STEP = 1;

    public ClubSizeVerdict {
        Objects.requireNonNull(previousSize, "verdict previous size must not be null");
        Objects.requireNonNull(size, "verdict size must not be null");
        Objects.requireNonNull(reason, "verdict reason must not be null");
        Objects.requireNonNull(track, "verdict track must not be null");
        Objects.requireNonNull(outcome, "verdict outcome must not be null");
        requireReasonUnchangedOnlyWithoutChange(previousSize, size, reason);
        requireAtMostOneStep(previousSize, size);
    }

    public boolean isChange() {
        return size != previousSize;
    }

    private static void requireReasonUnchangedOnlyWithoutChange(ClubSize previousSize, ClubSize size,
            ClubSizeChangeReason reason) {
        boolean unchanged = size == previousSize;
        boolean reasonIsUnchanged = reason == ClubSizeChangeReason.UNCHANGED;
        if (unchanged != reasonIsUnchanged) {
            throw new IllegalArgumentException("the reason must be UNCHANGED if and only if the size does not"
                    + " change, found " + reason + " from " + previousSize + " to " + size);
        }
    }

    private static void requireAtMostOneStep(ClubSize previousSize, ClubSize size) {
        int ordinalDistance = size.ordinal() - previousSize.ordinal();
        int step = Math.abs(ordinalDistance);
        if (step > MAXIMUM_STEP) {
            throw new IllegalArgumentException("the size changes at most one step, found " + previousSize
                    + " to " + size);
        }
    }
}

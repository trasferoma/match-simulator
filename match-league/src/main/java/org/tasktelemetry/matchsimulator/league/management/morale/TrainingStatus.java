package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.Objects;
import java.util.Optional;

public record TrainingStatus(Optional<TrainingChoice> pendingChoice, int matchesUntilAvailable) {

    public TrainingStatus {
        Objects.requireNonNull(pendingChoice, "pending choice must not be null");
        requireNonNegative(matchesUntilAvailable);
        requireWaitWhenChoosing(pendingChoice, matchesUntilAvailable);
    }

    public static TrainingStatus free() {
        Optional<TrainingChoice> noChoice = Optional.empty();
        return new TrainingStatus(noChoice, 0);
    }

    public boolean isFree() {
        return matchesUntilAvailable == 0;
    }

    public TrainingStatus choosing(TrainingChoice choice, TrainingProfile profile) {
        Objects.requireNonNull(choice, "training choice must not be null");
        Objects.requireNonNull(profile, "training profile must not be null");
        if (!isFree()) {
            throw new IllegalStateException("a training choice is not available for " + matchesUntilAvailable
                    + " more matches");
        }
        Optional<TrainingChoice> pending = Optional.of(choice);
        int waitMatches = profile.pauseMatches() + 1;
        return new TrainingStatus(pending, waitMatches);
    }

    public TrainingStatus afterUserMatch() {
        int remaining = Math.max(0, matchesUntilAvailable - 1);
        Optional<TrainingChoice> noChoice = Optional.empty();
        return new TrainingStatus(noChoice, remaining);
    }

    private static void requireNonNegative(int matchesUntilAvailable) {
        if (matchesUntilAvailable < 0) {
            throw new IllegalArgumentException("matches until available must not be negative, found "
                    + matchesUntilAvailable);
        }
    }

    private static void requireWaitWhenChoosing(Optional<TrainingChoice> pendingChoice, int matchesUntilAvailable) {
        if (pendingChoice.isPresent() && matchesUntilAvailable < 1) {
            throw new IllegalArgumentException("a pending choice needs at least one match to wait, found "
                    + matchesUntilAvailable);
        }
    }
}

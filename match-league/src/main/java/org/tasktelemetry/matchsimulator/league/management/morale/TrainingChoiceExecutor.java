package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;

public final class TrainingChoiceExecutor {

    private final MoraleProfile moraleProfile;
    private final TrainingProfile trainingProfile;

    public TrainingChoiceExecutor(MoraleProfile moraleProfile, TrainingProfile trainingProfile) {
        this.moraleProfile = Objects.requireNonNull(moraleProfile, "morale profile must not be null");
        this.trainingProfile = Objects.requireNonNull(trainingProfile, "training profile must not be null");
    }

    public static TrainingChoiceExecutor standard() {
        MoraleProfile moraleProfile = MoraleProfile.defaults();
        TrainingProfile trainingProfile = TrainingProfile.defaults();
        return of(moraleProfile, trainingProfile);
    }

    public static TrainingChoiceExecutor of(MoraleProfile moraleProfile, TrainingProfile trainingProfile) {
        return new TrainingChoiceExecutor(moraleProfile, trainingProfile);
    }

    public void choose(Season season, TrainingChoice choice) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(choice, "training choice must not be null");
        requireChoiceAvailable(season);
        shiftUserMorale(season, choice);
        startPause(season, choice);
    }

    private void shiftUserMorale(Season season, TrainingChoice choice) {
        String userTeam = season.league().userTeam().orElseThrow();
        LeagueMorale morale = season.morale();
        TeamMorale current = morale.moraleOf(userTeam);
        int shiftTenths = trainingProfile.moraleShiftTenthsOf(choice);
        TeamMorale shifted = current.shiftedBy(shiftTenths, moraleProfile);
        LeagueMorale updated = morale.with(userTeam, shifted);
        season.recordMorale(updated);
    }

    private void startPause(Season season, TrainingChoice choice) {
        TrainingStatus chosen = TrainingStatus.free().choosing(choice, trainingProfile);
        season.recordTraining(chosen);
    }

    private void requireChoiceAvailable(Season season) {
        if (!season.canChooseTraining()) {
            throw new IllegalStateException("a training choice is not available: no user team, season over,"
                    + " or a choice already made and still pausing");
        }
    }
}

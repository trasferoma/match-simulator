package org.tasktelemetry.matchsimulator.calibration.knockout;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;

public record KnockoutMatchRecord(KnockoutStage decidedIn, int shootoutKicks, int shootoutKicksScored,
        int extraTimeGoals) {

    public KnockoutMatchRecord {
        Objects.requireNonNull(decidedIn, "decision stage must not be null");
    }

    public static KnockoutMatchRecord of(KnockoutResult result, List<MatchEvent> events) {
        long kicks = events.stream()
                .filter(KnockoutMatchRecord::isShootoutKick)
                .count();
        long scoredKicks = events.stream()
                .filter(KnockoutMatchRecord::isScoredShootoutKick)
                .count();
        long extraTimeGoals = events.stream()
                .filter(KnockoutMatchRecord::isExtraTimeGoal)
                .count();
        KnockoutStage decidedIn = result.decidedIn();
        return new KnockoutMatchRecord(decidedIn, (int) kicks, (int) scoredKicks, (int) extraTimeGoals);
    }

    public boolean reachedExtraTime() {
        return decidedIn != KnockoutStage.REGULATION_TIME;
    }

    private static boolean isShootoutKick(MatchEvent event) {
        return event.type() == EventType.SHOOTOUT_KICK;
    }

    private static boolean isScoredShootoutKick(MatchEvent event) {
        return event.detail() instanceof EventDetail.ShootoutKick kick
                && kick.outcome() == ShootoutKickOutcome.SCORED;
    }

    private static boolean isExtraTimeGoal(MatchEvent event) {
        return event.type() == EventType.GOAL && event.time().period().isExtraTime();
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchFormat;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.KnockoutConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.StoppageTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class MatchSchedule {

    public record Opening(MatchPeriod period, MatchSide kickingOff, EventType event) {
    }

    public record Closing(EventType event, MatchPeriod next) {
    }

    private final MatchFormat format;
    private final KnockoutConfig knockout;
    private final StoppageTime stoppage;

    public MatchSchedule(MatchFormat format, KnockoutConfig knockout, StoppageTime stoppage) {
        this.format = Objects.requireNonNull(format, "match format must not be null");
        this.knockout = Objects.requireNonNull(knockout, "knockout configuration must not be null");
        this.stoppage = Objects.requireNonNull(stoppage, "stoppage time must not be null");
    }

    public Opening openingAfter(MatchPeriod pause) {
        return switch (pause) {
            case BEFORE_KICK_OFF -> new Opening(MatchPeriod.FIRST_HALF, MatchSide.HOME, EventType.KICK_OFF);
            case HALF_TIME -> new Opening(MatchPeriod.SECOND_HALF, MatchSide.AWAY, EventType.SECOND_HALF_START);
            case REGULATION_BREAK ->
                    new Opening(MatchPeriod.EXTRA_TIME_FIRST_HALF, MatchSide.HOME, EventType.EXTRA_TIME_START);
            case EXTRA_TIME_BREAK -> new Opening(MatchPeriod.EXTRA_TIME_SECOND_HALF, MatchSide.AWAY,
                    EventType.EXTRA_TIME_SECOND_HALF_START);
            default -> throw new IllegalStateException("only a pause is followed by a kick-off, but the period is "
                    + pause);
        };
    }

    public Closing closingOf(MatchPeriod half, Score score) {
        return switch (half) {
            case FIRST_HALF -> new Closing(EventType.FIRST_HALF_END, MatchPeriod.HALF_TIME);
            case SECOND_HALF -> unlessSettled(score, EventType.REGULATION_TIME_END, MatchPeriod.REGULATION_BREAK);
            case EXTRA_TIME_FIRST_HALF ->
                    new Closing(EventType.EXTRA_TIME_FIRST_HALF_END, MatchPeriod.EXTRA_TIME_BREAK);
            case EXTRA_TIME_SECOND_HALF -> unlessSettled(score, EventType.EXTRA_TIME_END, MatchPeriod.SHOOTOUT);
            default -> throw new IllegalStateException("only a half can be closed, but the period is " + half);
        };
    }

    public int stoppageMinutesOf(List<MatchEvent> events, MatchPeriod half) {
        if (half.isExtraTime()) {
            return knockout.extraTimeStoppageMinutes();
        }
        return stoppage.announcedMinutes(events, half);
    }

    private Closing unlessSettled(Score score, EventType levelClosing, MatchPeriod playingOn) {
        boolean isLevelInAKnockout = format == MatchFormat.KNOCKOUT && score.home() == score.away();
        if (isLevelInAKnockout) {
            return new Closing(levelClosing, playingOn);
        }
        return new Closing(EventType.MATCH_END, MatchPeriod.FINISHED);
    }
}

package org.tasktelemetry.matchsimulator.engine.knockout;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class KnockoutResultReader {

    public KnockoutResult read(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        MatchEvent conclusion = findConclusion(events);
        if (conclusion.type() == EventType.MATCH_SUSPENDED) {
            return readSuspended(conclusion);
        }
        return readConcluded(events);
    }

    private MatchEvent findConclusion(List<MatchEvent> events) {
        if (events.isEmpty()) {
            throw new IllegalArgumentException("a knockout result needs the events of a concluded match, but there"
                    + " are none");
        }
        int lastIndex = events.size() - 1;
        MatchEvent last = events.get(lastIndex);
        boolean isConcluded = last.type() == EventType.MATCH_END || last.type() == EventType.MATCH_SUSPENDED;
        if (!isConcluded) {
            throw new IllegalArgumentException("a knockout result needs a match that ends with " + EventType.MATCH_END
                    + " or " + EventType.MATCH_SUSPENDED + ", but the last event is " + last.type());
        }
        return last;
    }

    private KnockoutResult readSuspended(MatchEvent suspension) {
        EventDetail.Suspension detail = suspensionDetailOf(suspension);
        MatchSide winner = detail.responsibleSide().opposite();
        Score official = detail.officialScore();
        if (official.leadOf(winner) <= 0) {
            throw new IllegalStateException("the official score of a suspended match must favour the side that is"
                    + " not responsible, but it is " + official + " with " + detail.responsibleSide()
                    + " responsible");
        }
        return new KnockoutResult(winner, official.home(), official.away(), KnockoutStage.REGULATION_TIME, 0, 0);
    }

    private EventDetail.Suspension suspensionDetailOf(MatchEvent suspension) {
        if (suspension.detail() instanceof EventDetail.Suspension detail) {
            return detail;
        }
        throw new IllegalArgumentException("a suspension event must carry the suspension detail, but the detail is "
                + suspension.detail());
    }

    private KnockoutResult readConcluded(List<MatchEvent> events) {
        int homeGoals = countGoals(events, MatchSide.HOME);
        int awayGoals = countGoals(events, MatchSide.AWAY);
        if (hasEvent(events, EventType.SHOOTOUT_START)) {
            return readShootout(events, homeGoals, awayGoals);
        }
        KnockoutStage stage = stageWithoutShootout(events);
        MatchSide winner = winnerByGoals(homeGoals, awayGoals);
        return new KnockoutResult(winner, homeGoals, awayGoals, stage, 0, 0);
    }

    private KnockoutResult readShootout(List<MatchEvent> events, int homeGoals, int awayGoals) {
        int homeShootoutGoals = countShootoutGoals(events, MatchSide.HOME);
        int awayShootoutGoals = countShootoutGoals(events, MatchSide.AWAY);
        MatchSide winner = winnerByShootout(homeShootoutGoals, awayShootoutGoals);
        return new KnockoutResult(winner, homeGoals, awayGoals, KnockoutStage.SHOOTOUT, homeShootoutGoals,
                awayShootoutGoals);
    }

    private KnockoutStage stageWithoutShootout(List<MatchEvent> events) {
        if (hasEvent(events, EventType.EXTRA_TIME_START)) {
            return KnockoutStage.EXTRA_TIME;
        }
        return KnockoutStage.REGULATION_TIME;
    }

    private MatchSide winnerByGoals(int homeGoals, int awayGoals) {
        if (homeGoals == awayGoals) {
            throw new IllegalArgumentException("a knockout match cannot end level without a shootout, but the goals"
                    + " were " + homeGoals + " and " + awayGoals);
        }
        if (homeGoals > awayGoals) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    private MatchSide winnerByShootout(int homeShootoutGoals, int awayShootoutGoals) {
        if (homeShootoutGoals == awayShootoutGoals) {
            throw new IllegalArgumentException("a shootout cannot end level, but the shootout goals were "
                    + homeShootoutGoals + " and " + awayShootoutGoals);
        }
        if (homeShootoutGoals > awayShootoutGoals) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    private boolean hasEvent(List<MatchEvent> events, EventType type) {
        return events.stream()
                .anyMatch(event -> event.type() == type);
    }

    private int countGoals(List<MatchEvent> events, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .filter(event -> event.side() == side)
                .count();
    }

    private int countShootoutGoals(List<MatchEvent> events, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.SHOOTOUT_KICK)
                .filter(event -> event.side() == side)
                .filter(this::isScoredKick)
                .count();
    }

    private boolean isScoredKick(MatchEvent kick) {
        return kick.detail() instanceof EventDetail.ShootoutKick detail
                && detail.outcome() == ShootoutKickOutcome.SCORED;
    }
}

package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public record MatchAnalysis(Score fieldScore, boolean decidedByShootout, SideAnalysis home, SideAnalysis away,
        BaseFigures baseFigures, SideLineup homeLineup, SideLineup awayLineup) {

    public MatchAnalysis {
        Objects.requireNonNull(fieldScore, "field score must not be null");
        Objects.requireNonNull(home, "home analysis must not be null");
        Objects.requireNonNull(away, "away analysis must not be null");
        Objects.requireNonNull(baseFigures, "base figures must not be null");
        Objects.requireNonNull(homeLineup, "home lineup must not be null");
        Objects.requireNonNull(awayLineup, "away lineup must not be null");
    }

    public SideAnalysis of(MatchSide side) {
        return switch (side) {
            case HOME -> home;
            case AWAY -> away;
        };
    }

    public SideLineup lineupOf(MatchSide side) {
        return switch (side) {
            case HOME -> homeLineup;
            case AWAY -> awayLineup;
        };
    }
}

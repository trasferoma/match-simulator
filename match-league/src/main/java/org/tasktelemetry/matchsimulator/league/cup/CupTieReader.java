package org.tasktelemetry.matchsimulator.league.cup;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResultReader;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;

public final class CupTieReader {

    private final KnockoutResultReader resultReader;

    public CupTieReader(KnockoutResultReader resultReader) {
        this.resultReader = Objects.requireNonNull(resultReader, "result reader must not be null");
    }

    public static CupTieReader standard() {
        KnockoutResultReader resultReader = new KnockoutResultReader();
        return new CupTieReader(resultReader);
    }

    public CupTie read(String home, String away, List<MatchEvent> events) {
        KnockoutResult result = resultReader.read(events);
        return from(home, away, result);
    }

    public CupTie from(String home, String away, KnockoutResult result) {
        Objects.requireNonNull(result, "knockout result must not be null");
        MatchSide winningSide = result.winner();
        String winner = nameOf(winningSide, home, away);
        KnockoutStage stage = result.decidedIn();
        CupDecision decision = decisionOf(stage);
        return new CupTie(home, away, result.homeGoals(), result.awayGoals(), result.homeShootoutGoals(),
                result.awayShootoutGoals(), winner, decision);
    }

    private String nameOf(MatchSide side, String home, String away) {
        return switch (side) {
            case HOME -> home;
            case AWAY -> away;
        };
    }

    private CupDecision decisionOf(KnockoutStage stage) {
        return switch (stage) {
            case REGULATION_TIME -> CupDecision.FULL_TIME;
            case EXTRA_TIME -> CupDecision.EXTRA_TIME;
            case SHOOTOUT -> CupDecision.PENALTIES;
        };
    }
}

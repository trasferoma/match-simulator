package org.tasktelemetry.matchsimulator.coach.human;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public interface DugoutSession {

    default void matchOpened(MatchSide side, Team home, Team away) {
    }

    default void eventsSeen(List<MatchEvent> newEvents) {
    }

    boolean isPauseRequested();

    default boolean opensAtHalfTime() {
        return false;
    }

    void prepareForPause();

    List<Intervention> open(TeamSheet sheet, PlannedMoves plannedMoves);

    void showOutcomes(List<Intervention> moves, List<InterventionResult> results);
}

package org.tasktelemetry.matchsimulator.engine.agents.event;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class PhaseTracker {

    private final TransitionTimer transitions;
    private boolean setPiece;

    public PhaseTracker(TransitionTimer transitions) {
        this.transitions = transitions;
    }

    public void timePasses() {
        transitions.advance();
    }

    public void restartAwarded() {
        setPiece = true;
    }

    public void playDeveloped() {
        setPiece = false;
    }

    public PlayPhase phaseOf(MatchSide side) {
        if (setPiece) {
            return PlayPhase.SET_PIECE;
        }
        return transitions.isBreaking(side) ? PlayPhase.COUNTER_ATTACK : PlayPhase.BUILD_UP;
    }
}

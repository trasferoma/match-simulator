package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.decision.CarrierDecider;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class PlayerExchange {

    private final BallInPlay ball;
    private final RestartRunner restarts;
    private final TakeOnResolver takeOns;
    private final CarrierDecider decider;
    private final PitchGeometry geometry;

    public PlayerExchange(BallInPlay ball, RestartRunner restarts, TakeOnResolver takeOns, CarrierDecider decider,
            PitchGeometry geometry) {
        this.ball = Objects.requireNonNull(ball, "ball must not be null");
        this.restarts = Objects.requireNonNull(restarts, "restart runner must not be null");
        this.takeOns = Objects.requireNonNull(takeOns, "take-on resolver must not be null");
        this.decider = Objects.requireNonNull(decider, "carrier decider must not be null");
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
    }

    public PitchAgents.Agent exchange(PitchAgents agents, PitchAgents.Agent leaving, Player entering, Role sector) {
        PitchAgents.Agent entrant = agents.replace(leaving, entering, sector);
        if (ball.isCarriedBy(leaving)) {
            ball.handOver(entrant);
        } else {
            double halfway = geometry.centreX();
            entrant.placeAt(halfway, 0);
        }
        forget(leaving);
        return entrant;
    }

    public void withdraw(PitchAgents agents, PitchAgents.Agent leaving) {
        agents.remove(leaving);
        forget(leaving);
    }

    public void regroup(PitchAgents agents) {
        restarts.reorganise(agents);
    }

    private void forget(PitchAgents.Agent leaving) {
        if (ball.lastPasser() == leaving) {
            ball.forgetPasser();
        }
        if (takeOns.involves(leaving)) {
            takeOns.forget();
            decider.forgetCarrier();
        }
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.shot;

import org.tasktelemetry.matchsimulator.engine.agents.ball.BallFlight;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;

public final class KeeperPositioner {

    private final PitchGeometry geometry;
    private final ChanceConfig.Keeper config;

    public KeeperPositioner(PitchGeometry geometry, ChanceConfig.Keeper config) {
        this.geometry = geometry;
        this.config = config;
    }

    public void position(PitchAgents agents, BallInPlay ball) {
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.isGoalkeeper() && !agent.actsOnBall() && !ball.isCarriedBy(agent)) {
                place(agent, ball);
            }
        }
    }

    private void place(PitchAgents.Agent keeper, BallInPlay ball) {
        BallFlight flight = ball.flight();
        if (flight != null && flight.carries(BallFlight.Kind.SHOT)) {
            dive(keeper, flight.delivery().shot());
            return;
        }
        stand(keeper, ball);
    }

    private void dive(PitchAgents.Agent keeper, ShotTaker.Shot shot) {
        if (shot.keeper() == keeper) {
            keeper.sprint();
            keeper.headTo(keeper.x(), shot.targetY(), config.diveSpeed());
        }
    }

    private void stand(PitchAgents.Agent keeper, BallInPlay ball) {
        double goalX = geometry.xAtDepth(keeper.side(), 0);
        double goalY = geometry.centreY();
        double depth = geometry.depthOf(keeper.side(), ball.x());
        double advance = PitchGeometry.clamp(depth * config.advanceShare(), config.minimumAdvance(),
                config.maximumAdvance());
        double toBall = PitchGeometry.distance(goalX, goalY, ball.x(), ball.y());
        double distance = Math.max(1, toBall);
        double offset = (ball.y() - goalY) * advance / distance * config.angleGain();
        double y = goalY + PitchGeometry.clamp(offset, -config.maximumOffset(), config.maximumOffset());
        double x = geometry.xAtDepth(keeper.side(), advance);
        keeper.headTo(x, y, config.jogSpeed());
    }
}

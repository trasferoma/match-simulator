package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class FlightResolver {

    public record Referee(AgentEventRecorder recorder, PhaseTracker phases, RestartRunner restarts,
            OutOfPlayRule outOfPlay, ZoneLocator locator) {
    }

    public record Actors(BallContest contest, Kicker kicker, ShotTaker shots, ProximityRanking ranking,
            MatchRandom random) {
    }

    private final PitchGeometry geometry;
    private final BallConfig config;
    private final ShotConfig shotRules;
    private final Referee referee;
    private final Actors actors;

    public FlightResolver(PitchGeometry geometry, BallConfig config, ShotConfig shotRules, Referee referee,
            Actors actors) {
        this.geometry = geometry;
        this.config = config;
        this.shotRules = shotRules;
        this.referee = referee;
        this.actors = actors;
    }

    public void resolve(PitchAgents agents, BallInPlay ball) {
        BallFlight flight = ball.flight();
        if (flight.carries(BallFlight.Kind.SHOT)) {
            if (ball.hasArrived()) {
                concludeShot(agents, ball);
            }
            return;
        }
        Optional<OutOfPlayRule.Restart> restart = referee.outOfPlay()
                .restartFor(ball.x(), ball.y(), ball.lastTouch().side());
        if (restart.isPresent()) {
            concludeOutOfPlay(agents, ball, restart.get());
            return;
        }
        noteTheAreaEntry(ball);
        double height = ball.height();
        if (height > config.flight().headHeight()) {
            return;
        }
        if (height > config.flight().footHeight()) {
            contestInTheAir(agents, ball);
            return;
        }
        contestOnTheGround(agents, ball);
    }

    private void noteTheAreaEntry(BallInPlay ball) {
        BallFlight flight = ball.flight();
        if (flight.carries(BallFlight.Kind.CROSS) && isInTheAttackedArea(ball, flight.delivery().author().side())) {
            flight.enterArea();
        }
    }

    private void contestOnTheGround(PitchAgents agents, BallInPlay ball) {
        Optional<PitchAgents.Agent> first = actors.contest().firstToReach(agents, ball);
        if (first.isEmpty()) {
            return;
        }
        PitchAgents.Agent agent = first.get();
        ball.flight().touch(agent);
        if (turnsTheCrossBehind(agents, ball, agent)) {
            return;
        }
        if (actors.contest().controls(ball, agent)) {
            receive(agents, ball, agent);
            return;
        }
        if (isFirstTouchOfATeammateOnACross(ball, agent)) {
            completeTheCross(agents, ball, agent);
            return;
        }
        if (isClearance(ball.flight(), agent)) {
            clearTheCross(ball, agent);
            return;
        }
        boolean opponent = agent.side() != ball.lastTouch().side();
        if (opponent && actors.contest().deflects(ball)) {
            actors.kicker().deflect(ball, agent);
            ball.forgetPasser();
        }
    }

    private boolean turnsTheCrossBehind(PitchAgents agents, BallInPlay ball, PitchAgents.Agent defender) {
        BallFlight flight = ball.flight();
        if (!isDefendingTheCross(flight, defender) || flight.hasReachedArea()
                || !actors.contest().turnsACrossBehind()) {
            return false;
        }
        BallFlight.Delivery delivery = flight.delivery();
        MatchSide attacking = delivery.author().side();
        OutOfPlayRule.Restart corner = referee.outOfPlay().cornerFor(attacking, ball.y());
        referee.restarts().award(agents, corner);
        referee.recorder().crossDeflectedToCorner(delivery.origin(), defender, delivery.author());
        return true;
    }

    private boolean isDefendingTheCross(BallFlight flight, PitchAgents.Agent agent) {
        return flight.carries(BallFlight.Kind.CROSS) && agent.side() != flight.delivery().author().side();
    }

    private boolean isFirstTouchOfATeammateOnACross(BallInPlay ball, PitchAgents.Agent agent) {
        BallFlight flight = ball.flight();
        if (!flight.carries(BallFlight.Kind.CROSS)) {
            return false;
        }
        BallFlight.Delivery delivery = flight.delivery();
        PitchAgents.Agent crosser = delivery.author();
        return ball.lastTouch() == crosser && agent.side() == crosser.side() && !delivery.offside().contains(agent);
    }

    private void completeTheCross(PitchAgents agents, BallInPlay ball, PitchAgents.Agent toucher) {
        BallFlight flight = ball.flight();
        BallFlight.Delivery delivery = flight.delivery();
        referee.recorder().crossCompleted(delivery.origin(), delivery.author());
        ball.rememberPasser(delivery.author());
        flight.conclude();
        referee.phases().playDeveloped();
        AgentEventRecorder.Origin origin = referee.recorder().originOf(toucher.side());
        List<PitchAgents.Agent> offside = actors.kicker().offsideAtTheKick(agents, toucher);
        BallFlight.SecondBall loose = new BallFlight.SecondBall(origin, toucher, offside);
        flight.leaveSecondBall(loose);
    }

    private boolean isClearance(BallFlight flight, PitchAgents.Agent agent) {
        return isDefendingTheCross(flight, agent) && flight.hasReachedArea() && !agent.isGoalkeeper();
    }

    private void clearTheCross(BallInPlay ball, PitchAgents.Agent defender) {
        BallFlight flight = ball.flight();
        BallFlight.Delivery delivery = flight.delivery();
        referee.recorder().crossCompleted(delivery.origin(), delivery.author());
        actors.kicker().clear(ball, defender);
        ball.forgetPasser();
        AgentEventRecorder.Origin origin = referee.recorder().originOf(delivery.author().side());
        referee.recorder().cleared(origin, defender, delivery.author());
        flight.conclude();
        referee.phases().playDeveloped();
    }

    private void contestInTheAir(PitchAgents agents, BallInPlay ball) {
        MatchSide attacking = ball.lastTouch().side();
        MatchSide defending = attacking.opposite();
        PitchAgents.Agent keeper = agents.keeperOf(defending);
        if (isInHisArea(keeper, ball) && actors.contest().keeperCatches(ball, keeper)) {
            receive(agents, ball, keeper);
            return;
        }
        Optional<PitchAgents.Agent> attacker = actors.contest().aerialContender(agents, ball, attacking);
        Optional<PitchAgents.Agent> defender = actors.contest().aerialContender(agents, ball, defending);
        if (attacker.isEmpty() && defender.isEmpty()) {
            return;
        }
        attacker.ifPresent(ball.flight()::touch);
        defender.ifPresent(ball.flight()::touch);
        boolean attackerWins = defender.isEmpty()
                || attacker.isPresent() && actors.contest().attackerWinsHeader(ball, attacker.get(), defender.get());
        if (attackerWins) {
            headByAttacker(agents, ball, attacker.get());
            return;
        }
        headByDefender(agents, ball, defender.get());
    }

    private void headByDefender(PitchAgents agents, BallInPlay ball, PitchAgents.Agent defender) {
        if (isClearance(ball.flight(), defender)) {
            clearTheCross(ball, defender);
            return;
        }
        receive(agents, ball, defender);
    }

    private void headByAttacker(PitchAgents agents, BallInPlay ball, PitchAgents.Agent attacker) {
        BallFlight.Delivery delivery = ball.flight().delivery();
        boolean onside = delivery != null && !delivery.offside().contains(attacker);
        if (!onside || !ball.flight().carries(BallFlight.Kind.CROSS)) {
            receive(agents, ball, attacker);
            return;
        }
        referee.recorder().crossCompleted(delivery.origin(), delivery.author());
        double depthToGoalLine = geometry.length() - geometry.depthOf(attacker.side(), ball.x());
        if (depthToGoalLine > config.aerial().headerDepth()) {
            ball.give(attacker);
            ball.rememberPasser(delivery.author());
            referee.phases().playDeveloped();
            return;
        }
        headAtGoal(agents, ball, attacker, delivery.author());
    }

    private void headAtGoal(PitchAgents agents, BallInPlay ball, PitchAgents.Agent attacker,
            PitchAgents.Agent crosser) {
        ball.claim(attacker.side());
        AgentEventRecorder.Origin origin = referee.recorder().originOf(attacker.side());
        ShotTaker.Shot shot = actors.shots().prepare(agents, attacker, ShotKind.HEADER, origin.phase());
        actors.kicker().shoot(ball, attacker, shot, origin, crosser);
    }

    private void receive(PitchAgents agents, BallInPlay ball, PitchAgents.Agent agent) {
        BallFlight flight = ball.flight();
        BallFlight.Delivery delivery = flight.delivery();
        referee.phases().playDeveloped();
        if (delivery == null && flight.isOffsideOnTheSecondBall(agent)) {
            BallFlight.SecondBall loose = flight.secondBall();
            penaliseOffside(agents, loose.origin(), loose.toucher(), agent);
        } else if (delivery == null) {
            ball.give(agent);
        } else if (agent.side() != delivery.author().side()) {
            ball.give(agent);
            recordLost(delivery, agent);
        } else if (delivery.offside().contains(agent)) {
            penaliseOffside(agents, delivery.origin(), delivery.author(), agent);
        } else {
            ball.give(agent);
            if (!flight.isDeflected()) {
                ball.rememberPasser(delivery.author());
            }
            recordCompleted(delivery, agent);
        }
    }

    private void recordLost(BallFlight.Delivery delivery, PitchAgents.Agent opponent) {
        if (delivery.kind() == BallFlight.Kind.CROSS) {
            referee.recorder().crossFailed(delivery.origin(), delivery.author());
            return;
        }
        referee.recorder().intercepted(delivery.origin(), opponent, delivery.author());
    }

    private void recordCompleted(BallFlight.Delivery delivery, PitchAgents.Agent receiver) {
        if (delivery.kind() == BallFlight.Kind.CROSS) {
            referee.recorder().crossCompleted(delivery.origin(), delivery.author());
            return;
        }
        referee.recorder().passCompleted(delivery.origin(), delivery.author(), receiver);
    }

    private void penaliseOffside(PitchAgents agents, AgentEventRecorder.Origin origin, PitchAgents.Agent passer,
            PitchAgents.Agent offender) {
        MatchSide defending = offender.side().opposite();
        OutOfPlayRule.Restart freeKick = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.OFFSIDE_FREE_KICK,
                defending, offender.x(), offender.y());
        referee.restarts().award(agents, freeKick);
        referee.recorder().offside(origin, offender, passer);
    }

    private void concludeOutOfPlay(PitchAgents agents, BallInPlay ball, OutOfPlayRule.Restart restart) {
        BallFlight.Delivery delivery = ball.flight().delivery();
        referee.restarts().award(agents, restart);
        if (delivery == null) {
            return;
        }
        if (delivery.kind() == BallFlight.Kind.CROSS) {
            referee.recorder().crossFailed(delivery.origin(), delivery.author());
            return;
        }
        referee.recorder().passOutOfPlay(delivery.origin(), delivery.author());
    }

    private void concludeShot(PitchAgents agents, BallInPlay ball) {
        BallFlight.Delivery delivery = ball.flight().delivery();
        ShotTaker.Shot shot = delivery.shot();
        referee.phases().playDeveloped();
        switch (shot.result()) {
            case GOAL -> concludeGoal(agents, delivery);
            case SAVED -> concludeSave(agents, ball, delivery);
            case OFF_TARGET -> concludeOffTarget(agents, ball, delivery);
            case BLOCKED -> concludeBlock(agents, ball, delivery);
        }
    }

    private void concludeGoal(PitchAgents agents, BallFlight.Delivery delivery) {
        PitchAgents.Agent scorer = delivery.author();
        ShotTaker.Shot shot = delivery.shot();
        referee.recorder().goal(delivery.origin(), scorer, delivery.assistant(), shot.profile());
        MatchSide conceding = scorer.side().opposite();
        double centreX = geometry.centreX();
        double centreY = geometry.centreY();
        OutOfPlayRule.Restart kickOff = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.KICK_OFF_AFTER_GOAL,
                conceding, centreX, centreY);
        Score score = referee.recorder().score();
        referee.restarts().awardAfterGoal(agents, kickOff, scorer, score);
    }

    private void concludeSave(PitchAgents agents, BallInPlay ball, BallFlight.Delivery delivery) {
        ShotTaker.Shot shot = delivery.shot();
        MatchSide attacking = delivery.author().side();
        if (actors.random().occurs(shotRules.savedToCornerShare())) {
            OutOfPlayRule.Restart corner = referee.outOfPlay().cornerFor(attacking, ball.y());
            referee.restarts().award(agents, corner);
        } else {
            ball.give(shot.keeper());
        }
        referee.recorder().shotSaved(delivery.origin(), delivery.author(), shot.keeper(), shot.profile(),
                shot.saveQuality());
    }

    private void concludeOffTarget(PitchAgents agents, BallInPlay ball, BallFlight.Delivery delivery) {
        MatchSide attacking = delivery.author().side();
        Optional<OutOfPlayRule.Restart> goalKick = referee.outOfPlay().restartFor(ball.x(), ball.y(), attacking);
        OutOfPlayRule.Restart restart = goalKick.orElseThrow();
        referee.restarts().award(agents, restart);
        recordMiss(EventType.SHOT_OFF_TARGET, delivery);
    }

    private void concludeBlock(PitchAgents agents, BallInPlay ball, BallFlight.Delivery delivery) {
        MatchSide attacking = delivery.author().side();
        double draw = actors.random().nextDouble();
        double cornerLimit = shotRules.blockedToCornerShare();
        if (draw < cornerLimit) {
            OutOfPlayRule.Restart corner = referee.outOfPlay().cornerFor(attacking, ball.y());
            referee.restarts().award(agents, corner);
        } else {
            boolean attackRecovers = draw < cornerLimit + shotRules.blockedRecoveredByAttackShare();
            MatchSide recovering = attackRecovers ? attacking : attacking.opposite();
            giveToNearest(agents, ball, recovering);
            ball.forgetPasser();
        }
        recordMiss(EventType.SHOT_BLOCKED, delivery);
    }

    private void recordMiss(EventType miss, BallFlight.Delivery delivery) {
        ShotTaker.Shot shot = delivery.shot();
        boolean fromCross = shot.profile().kind() == ShotKind.HEADER;
        PitchAgents.Agent crosser = fromCross ? delivery.assistant() : null;
        referee.recorder().shotMissed(miss, delivery.origin(), delivery.author(), crosser, shot.profile());
    }

    private void giveToNearest(PitchAgents agents, BallInPlay ball, MatchSide side) {
        List<PitchAgents.Agent> recoverers = agents.onSide(side);
        PitchAgents.Agent nearest = actors.ranking()
                .closest(recoverers, candidate -> recoveryCost(candidate, ball))
                .orElseThrow();
        ball.give(nearest);
    }

    private double recoveryCost(PitchAgents.Agent candidate, BallInPlay ball) {
        if (candidate.isGoalkeeper()) {
            return Double.POSITIVE_INFINITY;
        }
        return PitchGeometry.distance(candidate.x(), candidate.y(), ball.x(), ball.y());
    }

    private boolean isInHisArea(PitchAgents.Agent keeper, BallInPlay ball) {
        double depth = geometry.depthOf(keeper.side(), ball.x());
        return referee.locator().isInsideArea(depth, ball.y());
    }

    private boolean isInTheAttackedArea(BallInPlay ball, MatchSide attacking) {
        double depthToGoalLine = geometry.length() - geometry.depthOf(attacking, ball.x());
        return referee.locator().isInsideArea(depthToGoalLine, ball.y());
    }
}

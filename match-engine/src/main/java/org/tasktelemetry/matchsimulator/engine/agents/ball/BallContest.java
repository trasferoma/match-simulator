package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.duel.SkillCurve;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;

public final class BallContest {

    private final BallConfig config;
    private final AbilitySheet abilities;
    private final ProximityRanking ranking;
    private final MatchRandom random;
    private final SkillCurve headers;

    public BallContest(BallConfig config, AbilitySheet abilities, ProximityRanking ranking, MatchRandom random) {
        this.config = config;
        this.abilities = abilities;
        this.ranking = ranking;
        this.random = random;
        this.headers = new SkillCurve(config.aerial().steepness(), config.aerial().floor(), config.aerial().ceiling());
    }

    public Optional<PitchAgents.Agent> firstToReach(PitchAgents agents, BallInPlay ball) {
        BallFlight flight = ball.flight();
        double reach = config.control().reach();
        return ranking.closest(agents, candidate -> reachCost(candidate, ball, flight, reach));
    }

    public boolean controls(BallInPlay ball, PitchAgents.Agent agent) {
        BallFlight flight = ball.flight();
        double speed = flight.speed();
        BallConfig.Control control = config.control();
        if (speed < control.easySpeed()) {
            return true;
        }
        boolean fromTeammate = agent.side() == ball.lastTouch().side();
        double chance = fromTeammate ? receptionChance(agent, speed) : interceptionChance(ball, agent, speed);
        boolean high = flight.travelled() > config.flight().clearanceDistance();
        double difficulty = high ? control.highBallFactor() : 1;
        return random.occurs(chance * difficulty);
    }

    public Optional<PitchAgents.Agent> aerialContender(PitchAgents agents, BallInPlay ball, MatchSide side) {
        List<PitchAgents.Agent> contenders = agents.onSide(side);
        return ranking.closest(contenders, candidate -> contenderCost(candidate, ball));
    }

    public boolean attackerWinsHeader(BallInPlay ball, PitchAgents.Agent attacker, PitchAgents.Agent defender) {
        double advantage = aerialStrength(attacker, ball) - aerialStrength(defender, ball)
                - config.aerial().defenderEdge();
        double chance = headers.probability(advantage);
        return random.occurs(chance);
    }

    public boolean keeperCatches(BallInPlay ball, PitchAgents.Agent keeper) {
        double gap = PitchGeometry.distance(keeper.x(), keeper.y(), ball.x(), ball.y());
        if (gap > config.aerial().keeperReach() || !ball.flight().canBeReachedBy(keeper)) {
            return false;
        }
        ball.flight().touch(keeper);
        double skill = abilities.of(keeper).goalkeeping() - abilities.of(keeper).aerial();
        double chance = config.aerial().keeperCatchChance() + config.aerial().keeperSkillGain() * skill;
        return random.occurs(chance);
    }

    public boolean turnsACrossBehind() {
        return random.occurs(config.flight().deflectionChance());
    }

    public boolean deflects(BallInPlay ball) {
        boolean closeToTheKick = ball.flight().travelled() < config.flight().deflectionReach();
        return closeToTheKick && random.occurs(config.flight().deflectionChance());
    }

    private double reachCost(PitchAgents.Agent candidate, BallInPlay ball, BallFlight flight, double reach) {
        if (!flight.canBeReachedBy(candidate)) {
            return Double.POSITIVE_INFINITY;
        }
        double along = PitchGeometry.shareAlong(candidate.x(), candidate.y(), ball.previousX(), ball.previousY(),
                ball.x(), ball.y());
        double pathX = ball.previousX() + (ball.x() - ball.previousX()) * along;
        double pathY = ball.previousY() + (ball.y() - ball.previousY()) * along;
        double squaredGap = PitchGeometry.squaredDistance(candidate.x(), candidate.y(), pathX, pathY);
        if (squaredGap > reach * reach) {
            return Double.POSITIVE_INFINITY;
        }
        double travel = PitchGeometry.distance(ball.previousX(), ball.previousY(), ball.x(), ball.y());
        double gap = Math.sqrt(squaredGap);
        return along * travel + gap / reach;
    }

    private double receptionChance(PitchAgents.Agent agent, double speed) {
        BallConfig.Control control = config.control();
        double excess = Math.max(0, speed - control.cleanSpeed());
        double skill = abilities.of(agent).dribbling() - abilities.of(agent).positioning();
        return control.teammateChance() + control.teammateSkillGain() * skill
                - excess * control.teammateSpeedPenalty();
    }

    private double interceptionChance(BallInPlay ball, PitchAgents.Agent agent, double speed) {
        BallConfig.Control control = config.control();
        double gap = PitchGeometry.distance(agent.x(), agent.y(), ball.x(), ball.y());
        double spare = 1 - gap / control.reach() + (1 - speed / control.interceptionSpeedScale());
        double timing = PitchGeometry.clamp(
                (spare - control.interceptionBalance()) * control.interceptionSteepness(), 0, 1);
        double reading = (abilities.of(agent).positioning() + abilities.of(agent).tackling()) / 2;
        double judgement = 1 + control.interceptionSkillGain() * reading;
        return control.interceptionCeiling() * timing * judgement;
    }

    private double contenderCost(PitchAgents.Agent candidate, BallInPlay ball) {
        if (candidate.isGoalkeeper() || !ball.flight().canBeReachedBy(candidate)) {
            return Double.POSITIVE_INFINITY;
        }
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), ball.x(), ball.y());
        return distance <= config.aerial().radius() ? -aerialStrength(candidate, ball) : Double.POSITIVE_INFINITY;
    }

    private double aerialStrength(PitchAgents.Agent agent, BallInPlay ball) {
        double distance = PitchGeometry.distance(agent.x(), agent.y(), ball.x(), ball.y());
        return abilities.of(agent).aerial() - config.aerial().distanceWeight() * distance;
    }
}

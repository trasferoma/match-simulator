package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.BackLineRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;

public final class RestartPlacer {

    private final PitchGeometry geometry;
    private final RestartConfig config;
    private final ProximityRanking ranking;
    private final PlayerMotion motion;
    private final BackLineRule backLine;
    private final OffsideLine offsideLine;

    public RestartPlacer(PitchGeometry geometry, RestartConfig config, ProximityRanking ranking,
            PlayerMotion motion, BackLineRule backLine, OffsideLine offsideLine) {
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.config = Objects.requireNonNull(config, "restart configuration must not be null");
        this.ranking = Objects.requireNonNull(ranking, "proximity ranking must not be null");
        this.motion = Objects.requireNonNull(motion, "player motion must not be null");
        this.backLine = Objects.requireNonNull(backLine, "back line rule must not be null");
        this.offsideLine = Objects.requireNonNull(offsideLine, "offside line must not be null");
    }

    public List<PitchAgents.Agent> place(PitchAgents agents, OutOfPlayRule.Restart restart,
            PitchAgents.Agent taker) {
        sendTheKeepersHome(agents);
        List<PitchAgents.Agent> comingShort = arrange(agents, restart, taker);
        sendToTheBall(taker, restart);
        return comingShort;
    }

    public OutOfPlayRule.Restart penaltySpotFor(MatchSide kicking) {
        MatchSide defending = kicking.opposite();
        double penaltyDepth = config.spots().penaltyDepth();
        double spotX = geometry.xAtDepth(defending, penaltyDepth);
        double spotY = geometry.centreY();
        return new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.PENALTY, kicking, spotX, spotY);
    }

    public void placeForShootout(PitchAgents agents, OutOfPlayRule.Restart spot, PitchAgents.Agent taker) {
        MatchSide defending = spot.side().opposite();
        PitchAgents.Agent keeper = agents.keeperOf(defending);
        waitAtTheCentre(agents, MatchSide.HOME, taker, keeper);
        waitAtTheCentre(agents, MatchSide.AWAY, taker, keeper);
        double keeperDepth = config.setPiece().keeperDepth();
        double keeperX = geometry.xAtDepth(defending, keeperDepth);
        double centreY = geometry.centreY();
        keeper.placeAt(keeperX, centreY);
        double takingDistance = config.movement().takingDistance();
        double behindTheBall = spot.x() - geometry.forward(spot.side(), takingDistance);
        taker.placeAt(behindTheBall, spot.y());
    }

    private void waitAtTheCentre(PitchAgents agents, MatchSide side, PitchAgents.Agent taker,
            PitchAgents.Agent keeper) {
        List<PitchAgents.Agent> waiting = agents.all().stream()
                .filter(agent -> agent.side() == side && agent != taker && agent != keeper)
                .toList();
        double spacing = config.penalty().spacing();
        double depth = geometry.centreX() - spacing;
        double x = geometry.xAtDepth(side, depth);
        for (int index = 0; index < waiting.size(); index++) {
            double offCentre = (2 * index - (waiting.size() - 1)) * spacing / 2;
            double y = geometry.centreY() + offCentre;
            waiting.get(index).placeAt(x, y);
        }
    }

    private List<PitchAgents.Agent> arrange(PitchAgents agents, OutOfPlayRule.Restart restart,
            PitchAgents.Agent taker) {
        switch (restart.kind()) {
            case KICK_OFF, KICK_OFF_AFTER_GOAL -> placeForKickOff(agents, restart, taker);
            case THROW_IN -> {
                return placeForThrowIn(agents, restart, taker);
            }
            case GOAL_KICK -> placeForGoalKick(agents, restart, taker);
            case CORNER -> placeForCorner(agents, restart, taker);
            case FREE_KICK, OFFSIDE_FREE_KICK -> placeForFreeKick(agents, restart, taker);
            case PENALTY -> placeForPenalty(agents, restart, taker);
        }
        return List.of();
    }

    private void sendToTheBall(PitchAgents.Agent taker, OutOfPlayRule.Restart restart) {
        double speed = motion.topSpeed(taker);
        taker.headTo(restart.x(), restart.y(), speed);
    }

    private void sendTheKeepersHome(PitchAgents agents) {
        double depth = config.setPiece().keeperDepth();
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.isGoalkeeper()) {
                double x = geometry.xAtDepth(agent.side(), depth);
                send(agent, x, geometry.centreY());
            }
        }
    }

    private void placeForKickOff(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        RestartConfig.KickOff layout = config.kickOff();
        double halfway = geometry.centreX();
        double clearance = config.spots().opponentDistance();
        for (PitchAgents.Agent agent : agents.all()) {
            if (!agent.isGoalkeeper() && agent != taker) {
                double depth = layout.depth() + agent.depthShare() * layout.span();
                double y = widthSpot(agent, layout.widthShare());
                double x = geometry.xAtDepth(agent.side(), depth);
                boolean insideTheCircle = agent.side() != restart.side()
                        && PitchGeometry.distance(x, y, restart.x(), restart.y()) < clearance;
                double allowed = insideTheCircle ? geometry.xAtDepth(agent.side(), halfway - clearance) : x;
                send(agent, allowed, y);
            }
        }
        bringACompanion(agents, restart, taker);
    }

    private void bringACompanion(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        RestartConfig.KickOff layout = config.kickOff();
        Optional<PitchAgents.Agent> companion = closestMate(agents, restart, taker, null);
        if (companion.isPresent()) {
            double x = restart.x() - geometry.forward(restart.side(), layout.companionBack());
            send(companion.get(), x, restart.y() + layout.companionAside());
        }
    }

    private List<PitchAgents.Agent> placeForThrowIn(PitchAgents agents, OutOfPlayRule.Restart restart,
            PitchAgents.Agent taker) {
        RestartConfig.ThrowIn layout = config.throwIn();
        takeTheShape(agents, restart, taker, layout.opponentDistance());
        double inwards = restart.y() < geometry.centreY() ? 1 : -1;
        Optional<PitchAgents.Agent> first = closestMate(agents, restart, taker, null);
        if (first.isEmpty()) {
            return List.of();
        }
        PitchAgents.Agent ahead = first.get();
        double aheadX = restart.x() + geometry.forward(restart.side(), layout.ahead());
        send(ahead, aheadX, restart.y() + inwards * layout.aheadInside());
        Optional<PitchAgents.Agent> second = closestMate(agents, restart, taker, ahead);
        if (second.isEmpty()) {
            return List.of(ahead);
        }
        PitchAgents.Agent behind = second.get();
        double behindX = restart.x() - geometry.forward(restart.side(), layout.behind());
        send(behind, behindX, restart.y() + inwards * layout.behindInside());
        return List.of(ahead, behind);
    }

    private Optional<PitchAgents.Agent> closestMate(PitchAgents agents, OutOfPlayRule.Restart restart,
            PitchAgents.Agent taker, PitchAgents.Agent alreadyChosen) {
        return ranking.closest(agents, candidate -> mateCost(candidate, restart, taker, alreadyChosen));
    }

    private double mateCost(PitchAgents.Agent candidate, OutOfPlayRule.Restart restart, PitchAgents.Agent taker,
            PitchAgents.Agent alreadyChosen) {
        boolean eligible = candidate.side() == restart.side() && !candidate.isGoalkeeper() && candidate != taker
                && candidate != alreadyChosen;
        return eligible ? PitchGeometry.distance(candidate.x(), candidate.y(), restart.x(), restart.y())
                : Double.POSITIVE_INFINITY;
    }

    private void placeForGoalKick(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        RestartConfig.GoalKick layout = config.goalKick();
        for (PitchAgents.Agent agent : agents.all()) {
            if (!agent.isGoalkeeper() && agent != taker) {
                boolean kicking = agent.side() == restart.side();
                double base = kicking ? layout.depth() : layout.opponentDepth();
                double span = kicking ? layout.span() : layout.opponentSpan();
                double share = kicking ? layout.widthShare() : layout.opponentWidthShare();
                double x = geometry.xAtDepth(agent.side(), base + agent.depthShare() * span);
                double y = widthSpot(agent, share);
                send(agent, x, y);
            }
        }
    }

    private void placeForCorner(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        RestartConfig.SetPiece layout = config.setPiece();
        MatchSide defending = restart.side().opposite();
        sendTheAttackForward(agents, restart, taker, layout.cornerAttack());
        List<PitchAgents.Agent> defenders = outfieldFromTheBack(agents, defending, restart, taker);
        int inTheBox = Math.min(defenders.size(), layout.cornerDefence().size());
        List<PitchAgents.Agent> markers = defenders.subList(0, inTheBox);
        fill(markers, layout.cornerDefence(), restart);
        double outletX = geometry.xAtDepth(defending, layout.outletDepth());
        for (PitchAgents.Agent outlet : defenders.subList(inTheBox, defenders.size())) {
            send(outlet, outletX, geometry.centreY());
        }
    }

    private void placeForFreeKick(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        double toGoalLine = geometry.length() - geometry.depthOf(restart.side(), restart.x());
        if (toGoalLine > config.freeKick().nearGoalDistance()) {
            takeTheShape(agents, restart, taker, config.spots().opponentDistance());
            stayOnside(agents, restart);
            return;
        }
        RestartConfig.SetPiece layout = config.setPiece();
        sendTheAttackForward(agents, restart, taker, layout.freeKickAttack());
        MatchSide defending = restart.side().opposite();
        List<PitchAgents.Agent> defenders = outfieldFromTheBack(agents, defending, restart, taker);
        int outsideTheWall = Math.max(0, defenders.size() - config.freeKick().wallMen());
        List<PitchAgents.Agent> markers = defenders.subList(0, outsideTheWall);
        fill(markers, layout.freeKickDefence(), restart);
        keepAway(markers, restart, config.spots().opponentDistance());
        List<PitchAgents.Agent> wall = defenders.subList(outsideTheWall, defenders.size());
        buildTheWall(wall, restart);
    }

    private void stayOnside(PitchAgents agents, OutOfPlayRule.Restart restart) {
        double limit = onsideLimit(agents, restart);
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.side() == restart.side() && geometry.depthOf(agent.side(), agent.targetX()) > limit) {
                double x = geometry.xAtDepth(agent.side(), limit);
                send(agent, x, agent.targetY());
            }
        }
    }

    private double onsideLimit(PitchAgents agents, OutOfPlayRule.Restart restart) {
        MatchSide attacking = restart.side();
        double line = offsideLine.depthOnceArrivedFor(agents, attacking, restart.x());
        double ballDepth = geometry.depthOf(attacking, restart.x());
        double alwaysOnside = Math.max(ballDepth, geometry.centreX());
        return Math.max(line - config.freeKick().onsideMargin(), alwaysOnside);
    }

    private void sendTheAttackForward(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker,
            List<RestartConfig.Spot> spots) {
        List<PitchAgents.Agent> attackers = outfieldFromTheBack(agents, restart.side(), restart, taker);
        int back = Math.min(config.setPiece().attackersBack(), attackers.size());
        List<PitchAgents.Agent> stayingBack = attackers.subList(0, back);
        holdBack(stayingBack);
        List<PitchAgents.Agent> goingForward = attackers.subList(back, attackers.size());
        fill(goingForward, spots, restart);
    }

    private void buildTheWall(List<PitchAgents.Agent> wall, OutOfPlayRule.Restart restart) {
        MatchSide defending = restart.side().opposite();
        double goalX = geometry.xAtDepth(defending, 0);
        double towardsX = goalX - restart.x();
        double towardsY = geometry.centreY() - restart.y();
        double toGoal = PitchGeometry.distance(0, 0, towardsX, towardsY);
        double length = Math.max(1, toGoal);
        double unitX = towardsX / length;
        double unitY = towardsY / length;
        double distance = config.spots().opponentDistance();
        for (int index = 0; index < wall.size(); index++) {
            double aside = (2 * index - (wall.size() - 1)) * config.freeKick().wallSpacing() / 2;
            double x = restart.x() + unitX * distance - unitY * aside;
            double y = restart.y() + unitY * distance + unitX * aside;
            send(wall.get(index), x, y);
        }
    }

    private void placeForPenalty(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        RestartConfig.Penalty layout = config.penalty();
        MatchSide defending = restart.side().opposite();
        List<PitchAgents.Agent> attackers = outfieldFromTheBack(agents, restart.side(), restart, taker);
        double attackersX = geometry.xAtDepth(defending, layout.attackersDepth());
        lineAcross(attackers, attackersX);
        List<PitchAgents.Agent> defenders = outfieldFromTheBack(agents, defending, restart, taker);
        double defendersX = geometry.xAtDepth(defending, layout.defendersDepth());
        lineAcross(defenders, defendersX);
    }

    private void lineAcross(List<PitchAgents.Agent> line, double x) {
        for (int index = 0; index < line.size(); index++) {
            double offCentre = (2 * index - (line.size() - 1)) * config.penalty().spacing() / 2;
            send(line.get(index), x, geometry.centreY() + offCentre);
        }
    }

    private List<PitchAgents.Agent> outfieldFromTheBack(PitchAgents agents, MatchSide side,
            OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        Comparator<PitchAgents.Agent> fromTheBack = Comparator.comparingDouble(PitchAgents.Agent::depthShare)
                .thenComparingDouble(RestartPlacer::aerialOf)
                .thenComparingDouble(agent -> distanceFromTheBall(agent, restart));
        return agents.all().stream()
                .filter(agent -> agent.side() == side && !agent.isGoalkeeper() && agent != taker)
                .sorted(fromTheBack)
                .toList();
    }

    private static double aerialOf(PitchAgents.Agent agent) {
        return agent.player().attributes().aerial();
    }

    private static double distanceFromTheBall(PitchAgents.Agent agent, OutOfPlayRule.Restart restart) {
        return PitchGeometry.squaredDistance(agent.x(), agent.y(), restart.x(), restart.y());
    }

    private void holdBack(List<PitchAgents.Agent> men) {
        RestartConfig.SetPiece layout = config.setPiece();
        for (int index = 0; index < men.size(); index++) {
            PitchAgents.Agent man = men.get(index);
            double x = geometry.xAtDepth(man.side(), layout.backDepth());
            double offCentre = (2 * index - (men.size() - 1)) * layout.backSpread() / 2;
            send(man, x, geometry.centreY() + offCentre);
        }
    }

    private void fill(List<PitchAgents.Agent> men, List<RestartConfig.Spot> spots, OutOfPlayRule.Restart restart) {
        MatchSide defending = restart.side().opposite();
        double nearSide = restart.y() < geometry.centreY() ? -1 : 1;
        for (int index = 0; index < men.size(); index++) {
            RestartConfig.Spot spot = spots.get(index % spots.size());
            double x = geometry.xAtDepth(defending, spot.depthToGoalLine());
            double y = geometry.centreY() + nearSide * spot.offCentre();
            send(men.get(index), x, y);
        }
    }

    private void takeTheShape(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent taker,
            double opponentDistance) {
        RestartConfig.Shape shape = config.shape();
        for (PitchAgents.Agent agent : agents.all()) {
            if (!agent.isGoalkeeper() && agent != taker) {
                boolean restarting = agent.side() == restart.side();
                double depth = shapeDepth(agents, agent, restart, restarting);
                double x = geometry.xAtDepth(agent.side(), depth);
                double follow = (restart.y() - geometry.centreY()) * shape.ballFollow();
                double y = widthSpot(agent, shape.widthShare()) + follow;
                send(agent, x, y);
                if (!restarting) {
                    keepAway(agent, restart, opponentDistance);
                }
            }
        }
    }

    private double shapeDepth(PitchAgents agents, PitchAgents.Agent agent, OutOfPlayRule.Restart restart,
            boolean restarting) {
        RestartConfig.Shape shape = config.shape();
        double pivot = restarting ? shape.restartingPivot() : shape.defendingPivot();
        double ballDepth = geometry.depthOf(agent.side(), restart.x());
        double possessionShare = restarting ? 1 : 0;
        double lineDepth = backLine.depthFor(agent.side(), ballDepth, possessionShare);
        double length = backLine.lengthFor(possessionShare);
        double drop = backLine.dropFor(agents, agent.side(), possessionShare, length);
        double credibleRear = backLine.droppedBy(drop, lineDepth);
        double rear = Math.max(ballDepth - pivot * shape.span(), credibleRear);
        double front = ballDepth + (1 - pivot) * shape.span();
        return rear + agent.depthShare() * (front - rear);
    }

    private double widthSpot(PitchAgents.Agent agent, double share) {
        double lateral = agent.side() == MatchSide.HOME ? agent.widthShare() : -agent.widthShare();
        return geometry.centreY() + lateral * geometry.width() * share;
    }

    private void keepAway(List<PitchAgents.Agent> men, OutOfPlayRule.Restart restart, double distance) {
        for (PitchAgents.Agent man : men) {
            keepAway(man, restart, distance);
        }
    }

    private void keepAway(PitchAgents.Agent agent, OutOfPlayRule.Restart restart, double distance) {
        double alongX = agent.targetX() - restart.x();
        double alongY = agent.targetY() - restart.y();
        double gap = PitchGeometry.distance(0, 0, alongX, alongY);
        if (gap >= distance) {
            return;
        }
        if (gap == 0) {
            double ownHalfX = restart.x() - geometry.forward(agent.side(), distance);
            send(agent, ownHalfX, restart.y());
            return;
        }
        double stretch = distance / gap;
        send(agent, restart.x() + alongX * stretch, restart.y() + alongY * stretch);
    }

    private void send(PitchAgents.Agent agent, double x, double y) {
        double margin = config.shape().margin();
        double insideX = PitchGeometry.clamp(x, margin, geometry.length() - margin);
        double insideY = PitchGeometry.clamp(y, margin, geometry.width() - margin);
        double speed = motion.topSpeed(agent) * config.movement().runSpeedShare();
        agent.headTo(insideX, insideY, speed);
    }
}

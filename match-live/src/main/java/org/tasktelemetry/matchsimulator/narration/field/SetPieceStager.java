package org.tasktelemetry.matchsimulator.narration.field;

import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.facing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.SectorHeights;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Formation;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;
import org.tasktelemetry.matchsimulator.narration.field.SetPieceStaging.GoalKick;

final class SetPieceStager {

    private static final double MIDDLE = 0.5;

    private final ChoreographyConfig config;
    private final SetPieceStaging staging;
    private final Formation formation;
    private final ContestantPlacer contestantPlacer;
    private final WallPlacer wallPlacer;
    private final PenaltyPlacer penaltyPlacer;

    SetPieceStager(ChoreographyConfig config, Formation formation, ContestantPlacer contestantPlacer) {
        this.config = config;
        this.staging = config.setPieceStaging();
        this.formation = formation;
        this.contestantPlacer = contestantPlacer;
        this.wallPlacer = new WallPlacer(staging);
        this.penaltyPlacer = new PenaltyPlacer(staging, contestantPlacer);
    }

    SetPiecePreparations prepare(Team home, Team away, List<MatchEvent> events, List<PitchScene> scenes) {
        FieldLineups lineups = FieldLineups.startingWith(home, away);
        Map<Integer, SetPiecePreparation> byEventOrder = new LinkedHashMap<>();
        for (int index = 0; index < events.size(); index++) {
            MatchEvent event = events.get(index);
            lineups = lineups.after(event);
            PitchScene previous = scenes.get(index);
            Optional<SetPiecePreparation> preparation = prepareBefore(event, lineups, previous);
            if (preparation.isPresent()) {
                int order = event.order();
                SetPiecePreparation found = preparation.get();
                byEventOrder.put(order, found);
            }
        }
        return new SetPiecePreparations(byEventOrder);
    }

    private Optional<SetPiecePreparation> prepareBefore(MatchEvent event, FieldLineups lineups,
            PitchScene previous) {
        return switch (event.type()) {
            case GOAL_KICK -> goalKickPreparation(event, lineups);
            case CORNER_KICK -> cornerPreparation(event, lineups, previous);
            case FREE_KICK, FREE_KICK_CROSS, OFFSIDE_FREE_KICK -> freeKickPreparation(event, lineups, previous);
            case GOAL, SHOT_SAVED, SHOT_OFF_TARGET, SHOT_BLOCKED ->
                    shotFromAFixedBallPreparation(event, lineups, previous);
            default -> Optional.empty();
        };
    }

    private Optional<SetPiecePreparation> shotFromAFixedBallPreparation(MatchEvent event, FieldLineups lineups,
            PitchScene previous) {
        Optional<ShotProfile> found = shotProfileOf(event);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ShotProfile profile = found.get();
        if (profile.penalty()) {
            return penaltyPreparation(event, lineups);
        }
        if (profile.kind() == ShotKind.DIRECT_FREE_KICK) {
            return directFreeKickPreparation(event, lineups, previous);
        }
        return Optional.empty();
    }

    private Optional<ShotProfile> shotProfileOf(MatchEvent event) {
        return switch (event.detail()) {
            case EventDetail.Shot shot -> Optional.of(shot.profile());
            case EventDetail.Save save -> Optional.of(save.profile());
            case EventDetail.Goal goal -> Optional.of(goal.profile());
            default -> Optional.empty();
        };
    }

    private Optional<SetPiecePreparation> freeKickPreparation(MatchEvent event, FieldLineups lineups,
            PitchScene previous) {
        FieldPlayer taker = FieldLineups.requirePrimary(event);
        PitchPoint lastBall = previous.ball();
        Placement standing = standingBehindTheBall(taker, lineups, lastBall);
        PitchScene scene = standing.sceneHeldBy(taker);
        SetPiecePreparation preparation = SetPiecePreparation.routine(scene);
        return Optional.of(preparation);
    }

    private Optional<SetPiecePreparation> directFreeKickPreparation(MatchEvent event, FieldLineups lineups,
            PitchScene previous) {
        FieldPlayer shooter = FieldLineups.requirePrimary(event);
        MatchSide attackers = shooter.side();
        PitchPoint lastBall = previous.ball();
        Placement standing = standingBehindTheBall(shooter, lineups, lastBall);
        Placement withWall = wallPlacer.withWall(standing, attackers, lineups);
        PitchScene scene = withWall.sceneHeldBy(shooter);
        SetPiecePreparation preparation = SetPiecePreparation.decisive(scene);
        return Optional.of(preparation);
    }

    private Optional<SetPiecePreparation> penaltyPreparation(MatchEvent event, FieldLineups lineups) {
        FieldPlayer taker = FieldLineups.requirePrimary(event);
        MatchSide attackers = taker.side();
        PitchPoint spot = penaltyPlacer.spotFor(attackers);
        Map<FieldPlayer, PitchPoint> spots = formation.openPlay(lineups, attackers, spot);
        Placement base = new Placement(spots, spot);
        Placement everyoneInPlace = penaltyPlacer.withEveryoneInPlace(base, taker, lineups);
        PitchScene scene = everyoneInPlace.sceneHeldBy(taker);
        SetPiecePreparation preparation = SetPiecePreparation.decisive(scene);
        return Optional.of(preparation);
    }

    private Placement standingBehindTheBall(FieldPlayer taker, FieldLineups lineups, PitchPoint ball) {
        MatchSide attackers = taker.side();
        Map<FieldPlayer, PitchPoint> spots = formation.openPlay(lineups, attackers, ball);
        Offset takerOffset = staging.takerBehindBall();
        PitchPoint behindTheBall = contestantPlacer.behindThePoint(attackers, ball, takerOffset);
        Placement standing = new Placement(spots, ball);
        return standing.withPlayerAt(taker, behindTheBall);
    }

    private Optional<SetPiecePreparation> goalKickPreparation(MatchEvent event, FieldLineups lineups) {
        FieldPlayer goalkeeper = FieldLineups.requirePrimary(event);
        MatchSide restarting = goalkeeper.side();
        GoalKick goalKick = staging.goalKick();
        double ballMetres = goalKick.ballMetres();
        double ballHeight = staging.lengthFraction(ballMetres);
        PitchPoint ballInTeamFrame = new PitchPoint(MIDDLE, ballHeight);
        PitchPoint ball = facing(restarting, ballInTeamFrame);
        SectorHeights attackerHeights = goalKick.heights();
        double attackerWidth = goalKick.width();
        Map<FieldPlayer, PitchPoint> spots = formation.openPlayWithAttackers(lineups, restarting, ball,
                attackerHeights, attackerWidth);
        Placement standing = new Placement(spots, ball);
        Placement placement = standing.withPlayerAt(goalkeeper, ball);
        PitchScene scene = placement.sceneHeldBy(goalkeeper);
        SetPiecePreparation preparation = SetPiecePreparation.routine(scene);
        return Optional.of(preparation);
    }

    private Optional<SetPiecePreparation> cornerPreparation(MatchEvent event, FieldLineups lineups,
            PitchScene previous) {
        FieldPlayer taker = FieldLineups.requirePrimary(event);
        MatchSide attackers = taker.side();
        PitchPoint lastBall = previous.ball();
        PitchPoint flag = cornerFlagFor(event, attackers, lastBall);
        PitchPoint boxCentreInTeamFrame = config.specialPoints().boxCentre();
        PitchPoint boxCentre = facing(attackers, boxCentreInTeamFrame);
        Map<FieldPlayer, PitchPoint> spots = formation.openPlay(lineups, attackers, boxCentre);
        Placement standing = new Placement(spots, flag);
        Placement placement = standing.withPlayerAt(taker, flag);
        PitchScene scene = placement.sceneHeldBy(taker);
        SetPiecePreparation preparation = SetPiecePreparation.decisive(scene);
        return Optional.of(preparation);
    }

    private PitchPoint cornerFlagFor(MatchEvent event, MatchSide attackers, PitchPoint lastBall) {
        PitchPoint configured = config.specialPoints().cornerFlag();
        double configuredLateral = configured.x();
        double flagHeight = configured.y();
        double mirroredLateral = 1.0 - configuredLateral;
        PitchPoint mirrored = new PitchPoint(mirroredLateral, flagHeight);
        PitchPoint lastBallInTeamFrame = facing(attackers, lastBall);
        double lastLateral = lastBallInTeamFrame.x();
        boolean isCentral = Math.abs(lastLateral - MIDDLE) <= staging.cornerCentralBand();
        PitchPoint flag = isCentral
                ? alternatingFlag(event, configured, mirrored)
                : flagNearestTo(lastLateral, configured, mirrored);
        return facing(attackers, flag);
    }

    private PitchPoint alternatingFlag(MatchEvent event, PitchPoint configured, PitchPoint mirrored) {
        boolean isEvenOrder = event.order() % 2 == 0;
        return isEvenOrder ? configured : mirrored;
    }

    private PitchPoint flagNearestTo(double lateral, PitchPoint configured, PitchPoint mirrored) {
        double configuredLateral = configured.x();
        double mirroredLateral = mirrored.x();
        double distanceToConfigured = Math.abs(configuredLateral - lateral);
        double distanceToMirrored = Math.abs(mirroredLateral - lateral);
        return distanceToConfigured <= distanceToMirrored ? configured : mirrored;
    }
}

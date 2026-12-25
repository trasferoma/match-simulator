package org.tasktelemetry.matchsimulator.narration.field;

import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.clamp;
import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.facing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Posture;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.SectorHeights;

public final class FieldChoreographer {

    private static final double MIDDLE = 0.5;
    private static final PitchPoint PITCH_CENTRE = new PitchPoint(MIDDLE, MIDDLE);

    private final ChoreographyConfig config;
    private final Formation formation;
    private final ContestantPlacer contestantPlacer;
    private final SetPieceStager setPieceStager;
    private final NearestOpponentFinder nearestOpponentFinder = new NearestOpponentFinder();

    public FieldChoreographer(ChoreographyConfig config) {
        Objects.requireNonNull(config, "choreography config must not be null");
        this.config = config;
        this.formation = new Formation(config);
        this.contestantPlacer = new ContestantPlacer(config);
        this.setPieceStager = new SetPieceStager(config, formation, contestantPlacer);
    }

    public List<PitchScene> scenesOf(Team home, Team away, List<MatchEvent> events) {
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        Objects.requireNonNull(events, "events must not be null");
        FieldLineups lineups = FieldLineups.startingWith(home, away);
        PitchScene scene = kickOffScene(lineups);
        List<PitchScene> scenes = new ArrayList<>();
        scenes.add(scene);
        for (MatchEvent event : events) {
            FieldLineups after = lineups.after(event);
            scene = sceneAfter(event, lineups, after, scene);
            lineups = after;
            scenes.add(scene);
        }
        return List.copyOf(scenes);
    }

    public SetPiecePreparations preparationsOf(Team home, Team away, List<MatchEvent> events,
            List<PitchScene> scenes) {
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(scenes, "scenes must not be null");
        requireOneSceneBeforeAndAfterEachEvent(events, scenes);
        return setPieceStager.prepare(home, away, events, scenes);
    }

    private static void requireOneSceneBeforeAndAfterEachEvent(List<MatchEvent> events, List<PitchScene> scenes) {
        int expectedScenes = events.size() + 1;
        if (scenes.size() != expectedScenes) {
            throw new IllegalArgumentException("the scenes must be one before the first event and one after each of the "
                    + events.size() + " events, was " + scenes.size());
        }
    }

    private PitchScene sceneAfter(MatchEvent event, FieldLineups before, FieldLineups after, PitchScene previous) {
        return switch (event.type()) {
            case KICK_OFF, SECOND_HALF_START, EXTRA_TIME_START, EXTRA_TIME_SECOND_HALF_START,
                    KICK_OFF_AFTER_GOAL -> kickOffScene(after);
            case PASS_COMPLETED -> passScene(event, after);
            case DRIBBLE_COMPLETED, INTERCEPTION, TACKLE -> carriedUnderPressureScene(event, after);
            case BALL_CIRCULATED, GOAL_KICK, FREE_KICK,
                    OFFSIDE_FREE_KICK -> carriedByPrimaryScene(event, after);
            case FOUL -> foulScene(event, after);
            case SHOT_SAVED -> savedShotScene(event, after, previous);
            case CROSS_COMPLETED, CORNER_KICK, FREE_KICK_CROSS -> ballInTheBoxScene(event, after);
            case CROSS_FAILED -> failedCrossScene(event, after);
            case CLEARANCE -> clearanceScene(event, after);
            case CROSS_DEFLECTED_TO_CORNER -> ballAtTheCornerFlagScene(event, after);
            case OFFSIDE -> offsideScene(event, after);
            case SHOT_BLOCKED -> blockedShotScene(event, after, previous);
            case SHOT_OFF_TARGET -> shotWideScene(event, previous);
            case GOAL -> goalScene(event, previous);
            case STOPPAGE_ANNOUNCED, FIRST_HALF_END, REGULATION_TIME_END, EXTRA_TIME_FIRST_HALF_END,
                    EXTRA_TIME_END, SHOOTOUT_START, SHOOTOUT_KICK, MATCH_END, MATCH_SUSPENDED, YELLOW_CARD,
                    SECOND_YELLOW_CARD, RED_CARD, INJURY, SUBSTITUTION, PLAYER_MOVED, STYLE_CHANGED,
                    PLAYER_TIRED, PLAYER_RECOVERED, PASS_OUT_OF_PLAY -> samePlacesScene(event, before, after, previous);
        };
    }

    private PitchScene kickOffScene(FieldLineups lineups) {
        Map<FieldPlayer, PitchPoint> spots = formation.kickOff(lineups);
        Placement placement = new Placement(spots, PITCH_CENTRE);
        return placement.sceneWithLooseBall();
    }

    private PitchScene passScene(MatchEvent event, FieldLineups lineups) {
        FieldPlayer receiver = receiverOf(event, lineups);
        return carriedBy(event, lineups, receiver);
    }

    private PitchScene carriedByPrimaryScene(MatchEvent event, FieldLineups lineups) {
        FieldPlayer carrier = FieldLineups.requirePrimary(event);
        return carriedBy(event, lineups, carrier);
    }

    private PitchScene carriedBy(MatchEvent event, FieldLineups lineups, FieldPlayer carrier) {
        Placement placement = placeOnTheBall(event, lineups, carrier);
        return placement.sceneHeldBy(carrier);
    }

    private PitchScene carriedUnderPressureScene(MatchEvent event, FieldLineups lineups) {
        FieldPlayer carrier = FieldLineups.requirePrimary(event);
        MatchSide carrierSide = carrier.side();
        MatchSide opponents = carrierSide.opposite();
        Placement placement = placeOnTheBall(event, lineups, carrier);
        Placement contested = withOpponentBesideBall(placement, lineups, opponents, carrierSide);
        return contested.sceneHeldBy(carrier);
    }

    private Placement withOpponentBesideBall(Placement placement, FieldLineups lineups,
            MatchSide opponents, MatchSide referenceSide) {
        return nearestOpponentFinder.closestToBall(placement, opponents, lineups)
                .map(opponent -> contestantPlacer.besideTheBall(placement, opponent, referenceSide))
                .orElse(placement);
    }

    private PitchScene foulScene(MatchEvent event, FieldLineups lineups) {
        FieldPlayer fouler = FieldLineups.requirePrimary(event);
        FieldPlayer fouled = FieldLineups.requireSecondary(event);
        Placement onTheBall = placeOnTheBall(event, lineups, fouled);
        MatchSide referenceSide = fouled.side();
        Placement withFouler = contestantPlacer.besideTheBall(onTheBall, fouler, referenceSide);
        return withFouler.sceneHeldBy(fouled);
    }

    private PitchScene savedShotScene(MatchEvent event, FieldLineups lineups, PitchScene previous) {
        FieldPlayer shooter = FieldLineups.requirePrimary(event);
        FieldPlayer goalkeeper = FieldLineups.requireSecondary(event);
        PitchPoint savedBall = config.specialPoints().savedBall();
        PitchPoint ball = facing(shooter.side(), savedBall);
        Placement around = aroundTheBall(lineups, shooter.side(), ball);
        PitchPoint shooterSpot = positionBefore(event, previous, shooter);
        Placement withGoalkeeper = around.withPlayerAt(goalkeeper, ball);
        Placement withShooterWhereHeWas = withGoalkeeper.withPlayerAt(shooter, shooterSpot);
        return withShooterWhereHeWas.sceneHeldBy(goalkeeper);
    }

    private PitchScene ballInTheBoxScene(MatchEvent event, FieldLineups lineups) {
        MatchSide attackers = event.ball().possession();
        PitchPoint boxCentre = config.specialPoints().boxCentre();
        PitchPoint ball = facing(attackers, boxCentre);
        Placement placement = aroundTheBall(lineups, attackers, ball);
        return placement.sceneWithLooseBall();
    }

    private PitchScene failedCrossScene(MatchEvent event, FieldLineups lineups) {
        Placement placement = formationAroundTheZoneBall(event, lineups);
        Optional<FieldPlayer> crosser = FieldLineups.primaryOf(event);
        Placement contested = crosser.map(FieldPlayer::side)
                .map(MatchSide::opposite)
                .map(defenders -> withOpponentBesideBall(placement, lineups, defenders, defenders))
                .orElse(placement);
        return contested.sceneWithLooseBall();
    }

    private PitchScene clearanceScene(MatchEvent event, FieldLineups lineups) {
        Placement placement = formationAroundTheZoneBall(event, lineups);
        return looseBallBesideNamedDefender(event, placement);
    }

    private Placement formationAroundTheZoneBall(MatchEvent event, FieldLineups lineups) {
        BallPosition eventBall = event.ball();
        MatchSide possession = eventBall.possession();
        double zoneCentre = zoneCentreOf(eventBall);
        PitchPoint ball = new PitchPoint(MIDDLE, zoneCentre);
        return aroundTheBall(lineups, possession, ball);
    }

    private PitchScene ballAtTheCornerFlagScene(MatchEvent event, FieldLineups lineups) {
        MatchSide attackers = event.ball().possession();
        PitchPoint cornerFlag = config.specialPoints().cornerFlag();
        PitchPoint ball = facing(attackers, cornerFlag);
        Placement placement = aroundTheBall(lineups, attackers, ball);
        return looseBallBesideNamedDefender(event, placement);
    }

    private PitchScene looseBallBesideNamedDefender(MatchEvent event, Placement placement) {
        Optional<FieldPlayer> defender = FieldLineups.primaryOf(event);
        Placement contested = defender.map(player -> besideNamedDefender(placement, player))
                .orElse(placement);
        return contested.sceneWithLooseBall();
    }

    private Placement besideNamedDefender(Placement placement, FieldPlayer defender) {
        MatchSide defenderSide = defender.side();
        return contestantPlacer.besideTheBall(placement, defender, defenderSide);
    }

    private PitchScene offsideScene(MatchEvent event, FieldLineups lineups) {
        FieldPlayer receiver = FieldLineups.requirePrimary(event);
        Placement onTheBall = placeOnTheBall(event, lineups, receiver);
        return onTheBall.sceneWithLooseBall();
    }

    private PitchScene blockedShotScene(MatchEvent event, FieldLineups lineups, PitchScene previous) {
        FieldPlayer shooter = FieldLineups.requirePrimary(event);
        PitchPoint shooterSpot = positionBefore(event, previous, shooter);
        Offset besideTheShooter = config.ballBesideShooter();
        MatchSide attackers = shooter.side();
        PitchPoint ball = contestantPlacer.besideThePoint(attackers, shooterSpot, besideTheShooter);
        MatchSide defenders = attackers.opposite();
        Placement placement = Placement.withPreviousPositions(previous, ball);
        Placement blocked = nearestOpponentFinder.closestToBall(placement, defenders, lineups)
                .map(opponent -> placement.withPlayerAt(opponent, ball))
                .orElse(placement);
        return blocked.sceneWithLooseBall();
    }

    private PitchScene shotWideScene(MatchEvent event, PitchScene previous) {
        PitchPoint wideOfGoal = config.specialPoints().wideOfGoal();
        PitchPoint ball = inFrameOfShooter(event, wideOfGoal);
        return looseBallAt(previous, ball);
    }

    private PitchScene goalScene(MatchEvent event, PitchScene previous) {
        PitchPoint goalMouth = config.specialPoints().goalMouth();
        PitchPoint ball = inFrameOfShooter(event, goalMouth);
        return looseBallAt(previous, ball);
    }

    private PitchScene samePlacesScene(MatchEvent event, FieldLineups before, FieldLineups after,
            PitchScene previous) {
        MatchSide possession = event.ball().possession();
        Map<FieldPlayer, PitchPoint> reformed = formation.openPlay(after, possession, previous.ball());
        Map<FieldPlayer, PitchPoint> kept = positionsKept(before, after, previous);
        Map<FieldPlayer, PitchPoint> positions = new LinkedHashMap<>(reformed);
        positions.putAll(kept);
        Placement placement = new Placement(positions, previous.ball());
        List<PlayerSpot> spots = placement.spots();
        Optional<FieldPlayer> holder = previous.holder().filter(after::isOnPitch);
        return new PitchScene(spots, previous.ball(), holder);
    }

    private PitchScene looseBallAt(PitchScene previous, PitchPoint ball) {
        Optional<FieldPlayer> nobody = Optional.empty();
        return new PitchScene(previous.players(), ball, nobody);
    }

    private Placement placeOnTheBall(MatchEvent event, FieldLineups lineups, FieldPlayer player) {
        double zoneCentre = zoneCentreOf(event.ball());
        PitchPoint centred = new PitchPoint(MIDDLE, zoneCentre);
        Map<FieldPlayer, PitchPoint> centredFormation = formation.openPlay(lineups, player.side(), centred);
        PitchPoint inHisLane = centredFormation.get(player);
        PitchPoint ball = new PitchPoint(inHisLane.x(), zoneCentre);
        Placement around = aroundTheBall(lineups, player.side(), ball);
        return around.withPlayerAt(player, ball);
    }

    private Placement aroundTheBall(FieldLineups lineups, MatchSide attackers, PitchPoint ball) {
        Map<FieldPlayer, PitchPoint> spots = formation.openPlay(lineups, attackers, ball);
        return new Placement(spots, ball);
    }

    private Map<FieldPlayer, PitchPoint> positionsKept(FieldLineups before, FieldLineups after,
            PitchScene previous) {
        Map<FieldPlayer, PitchPoint> kept = new LinkedHashMap<>();
        for (PlayerSpot spot : previous.players()) {
            FieldPlayer player = spot.player();
            if (keepsHisPlace(player, before, after, previous)) {
                kept.put(player, spot.position());
            }
        }
        return kept;
    }

    private boolean keepsHisPlace(FieldPlayer player, FieldLineups before, FieldLineups after,
            PitchScene previous) {
        boolean isStillOnThePitch = after.isOnPitch(player);
        Optional<Role> sectorBefore = before.sectorOf(player);
        Optional<Role> sectorAfter = after.sectorOf(player);
        boolean staysInHisSector = sectorBefore.equals(sectorAfter);
        boolean holdsTheBall = previous.holder().filter(player::equals).isPresent();
        return isStillOnThePitch && (staysInHisSector || holdsTheBall);
    }

    private static PitchPoint positionBefore(MatchEvent event, PitchScene previous, FieldPlayer player) {
        return previous.positionOf(player).orElseThrow(() -> FieldLineups.incoherentEvent(event,
                player.player().name() + " (" + player.side() + ") has no place in the scene before it"));
    }

    private static FieldPlayer receiverOf(MatchEvent event, FieldLineups lineups) {
        if (event.detail() instanceof EventDetail.Pass pass) {
            FieldPlayer receiver = new FieldPlayer(pass.receiver(), pass.receiverSide());
            return lineups.requireOnPitch(event, receiver);
        }
        FieldPlayer passer = FieldLineups.requirePrimary(event);
        throw FieldLineups.incoherentEvent(event,
                "a completed pass must carry its receiver, the pass is by " + passer.player().name());
    }

    private static PitchPoint inFrameOfShooter(MatchEvent event, PitchPoint point) {
        FieldPlayer shooter = FieldLineups.requirePrimary(event);
        return facing(shooter.side(), point);
    }

    private static double zoneCentreOf(BallPosition ball) {
        int zoneCount = ZoneRole.values().length;
        int ordinal = ball.zoneRole().ordinal();
        int column = switch (ball.possession()) {
            case HOME -> ordinal;
            case AWAY -> zoneCount - 1 - ordinal;
        };
        return (column + MIDDLE) / zoneCount;
    }

    record Placement(Map<FieldPlayer, PitchPoint> positions, PitchPoint ball) {

        static Placement withPreviousPositions(PitchScene previous, PitchPoint ball) {
            Map<FieldPlayer, PitchPoint> positions = new LinkedHashMap<>();
            for (PlayerSpot spot : previous.players()) {
                positions.put(spot.player(), spot.position());
            }
            return new Placement(positions, ball);
        }

        Placement withPlayerAt(FieldPlayer player, PitchPoint point) {
            Map<FieldPlayer, PitchPoint> moved = new LinkedHashMap<>(positions);
            moved.put(player, point);
            return new Placement(moved, ball);
        }

        PitchScene sceneHeldBy(FieldPlayer holder) {
            List<PlayerSpot> spots = spots();
            Optional<FieldPlayer> carrier = Optional.of(holder);
            return new PitchScene(spots, ball, carrier);
        }

        PitchScene sceneWithLooseBall() {
            List<PlayerSpot> spots = spots();
            Optional<FieldPlayer> nobody = Optional.empty();
            return new PitchScene(spots, ball, nobody);
        }

        List<PlayerSpot> spots() {
            return positions.entrySet().stream()
                    .map(entry -> new PlayerSpot(entry.getKey(), entry.getValue()))
                    .toList();
        }
    }

    static final class Formation {

        private static final double NO_DROP = 0.0;

        private final ChoreographyConfig config;

        Formation(ChoreographyConfig config) {
            this.config = config;
        }

        Map<FieldPlayer, PitchPoint> kickOff(FieldLineups lineups) {
            Shape shape = new Shape(config.kickOffHeights(), config.kickOffWidth());
            Map<MatchSide, Shape> shapes = Map.of(MatchSide.HOME, shape, MatchSide.AWAY, shape);
            return spotsOf(lineups, shapes, PITCH_CENTRE);
        }

        Map<FieldPlayer, PitchPoint> openPlay(FieldLineups lineups, MatchSide attackers, PitchPoint ball) {
            Map<MatchSide, Shape> shapes = openPlayShapes(attackers, ball);
            return spotsOf(lineups, shapes, ball);
        }

        Map<FieldPlayer, PitchPoint> openPlayWithAttackers(FieldLineups lineups, MatchSide attackers, PitchPoint ball,
                SectorHeights attackerHeights, double attackerWidth) {
            MatchSide defenders = attackers.opposite();
            Shape attacking = new Shape(attackerHeights, attackerWidth);
            Posture defendingPosture = config.withoutBall();
            Shape defending = shapeOf(defendingPosture, defenders, ball);
            Map<MatchSide, Shape> shapes = Map.of(attackers, attacking, defenders, defending);
            return spotsOf(lineups, shapes, ball);
        }

        private Map<MatchSide, Shape> openPlayShapes(MatchSide attackers, PitchPoint ball) {
            MatchSide defenders = attackers.opposite();
            Shape attacking = shapeOf(config.withBall(), attackers, ball);
            Shape defending = shapeOf(config.withoutBall(), defenders, ball);
            Shape attackingBehindTheLastLine = keepForwardsBehindTheLastLine(attacking, defending);
            return Map.of(attackers, attackingBehindTheLastLine, defenders, defending);
        }

        private Shape shapeOf(Posture posture, MatchSide side, PitchPoint ball) {
            PitchPoint ballInTeamFrame = facing(side, ball);
            SectorHeights heights = heightsOf(posture, ballInTeamFrame.y());
            return new Shape(heights, posture.width());
        }

        private SectorHeights heightsOf(Posture posture, double progress) {
            double goalkeeper = config.goalkeeperSlide().heightAt(progress, NO_DROP);
            double defenders = config.defenceSlide().heightAt(progress, posture.defenceDrop());
            double midfielders = defenders + posture.midfieldGap();
            double forwards = midfielders + posture.forwardGap();
            return new SectorHeights(goalkeeper, defenders, midfielders, forwards);
        }

        private Shape keepForwardsBehindTheLastLine(Shape attacking, Shape defending) {
            double lastLine = 1.0 - defending.heights().defenders();
            double limit = lastLine - config.forwardsDistanceFromLastLine();
            double forwards = Math.min(attacking.heights().forwards(), limit);
            SectorHeights capped = attacking.heights().withForwards(forwards);
            return new Shape(capped, attacking.width());
        }

        private Map<FieldPlayer, PitchPoint> spotsOf(FieldLineups lineups, Map<MatchSide, Shape> shapes,
                PitchPoint ball) {
            Map<FieldPlayer, PitchPoint> spots = new LinkedHashMap<>();
            for (MatchSide side : MatchSide.values()) {
                Shape shape = shapes.get(side);
                for (Role sector : Role.values()) {
                    Map<FieldPlayer, PitchPoint> sectorSpots = spotsOfSector(lineups, side, sector, shape, ball);
                    spots.putAll(sectorSpots);
                }
            }
            return spots;
        }

        private Map<FieldPlayer, PitchPoint> spotsOfSector(FieldLineups lineups, MatchSide side, Role sector,
                Shape shape, PitchPoint ball) {
            List<Player> players = lineups.playersIn(side, sector);
            Map<FieldPlayer, PitchPoint> spots = new LinkedHashMap<>();
            for (int index = 0; index < players.size(); index++) {
                FieldPlayer fieldPlayer = new FieldPlayer(players.get(index), side);
                double slot = (index + MIDDLE) / players.size();
                PitchPoint spot = spotOf(side, sector, shape, ball, slot);
                spots.put(fieldPlayer, spot);
            }
            return spots;
        }

        private PitchPoint spotOf(MatchSide side, Role sector, Shape shape, PitchPoint ball, double slot) {
            double margin = config.sideMargin();
            double drift = driftTowardsTheBall(side, sector, ball);
            double across = MIDDLE + (slot - MIDDLE) * shape.width() + drift;
            double x = clamp(across, margin, 1.0 - margin);
            double height = shape.heights().heightOf(sector);
            double y = clamp(height, config.minLineHeight(), config.maxLineHeight());
            PitchPoint inTeamFrame = new PitchPoint(x, y);
            return facing(side, inTeamFrame);
        }

        private double driftTowardsTheBall(MatchSide side, Role sector, PitchPoint ball) {
            if (sector == Role.GOALKEEPER) {
                return 0.0;
            }
            PitchPoint ballInTeamFrame = facing(side, ball);
            return config.lateralShift() * (ballInTeamFrame.x() - MIDDLE);
        }

        private record Shape(SectorHeights heights, double width) {
        }
    }
}
